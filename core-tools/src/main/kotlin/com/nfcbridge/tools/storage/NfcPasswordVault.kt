package com.nfcbridge.tools.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class VaultPasswordEntry(
    val id: String,
    val uidHex: String,
    val label: String,
    val chipName: String = "",
    val passwordHex: String,
    val packHex: String = "8080",
    val createdAtMs: Long,
    val updatedAtMs: Long
)

interface VaultCipher {
    fun encrypt(plainBytes: ByteArray): ByteArray
    fun decrypt(cipherBytes: ByteArray): ByteArray?
}

/**
 * Cifrado AES-256-GCM respaldado por Android Keystore.
 */
class AndroidKeystoreVaultCipher(
    private val keyAlias: String = "nfc_bridge_tools_vault_aes"
) : VaultCipher {
    override fun encrypt(plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainBytes)
        return byteArrayOf(iv.size.toByte()) + iv + encrypted
    }

    override fun decrypt(cipherBytes: ByteArray): ByteArray? {
        if (cipherBytes.size < 14) return null
        val ivLen = cipherBytes[0].toInt() and 0xFF
        if (ivLen < 8 || 1 + ivLen >= cipherBytes.size) return null
        val iv = cipherBytes.copyOfRange(1, 1 + ivLen)
        val payload = cipherBytes.copyOfRange(1 + ivLen, cipherBytes.size)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            cipher.doFinal(payload)
        } catch (_: Exception) {
            null
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = (ks.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }
}

/**
 * Cifrado AES-256-GCM en memoria para tests unitarios JVM y exportación cifrada.
 */
class RawAesGcmVaultCipher(rawKey32Bytes: ByteArray) : VaultCipher {
    private val key = SecretKeySpec(rawKey32Bytes.copyOf(32), "AES")
    private val random = SecureRandom()

    override fun encrypt(plainBytes: ByteArray): ByteArray {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainBytes)
        return byteArrayOf(iv.size.toByte()) + iv + encrypted
    }

    override fun decrypt(cipherBytes: ByteArray): ByteArray? {
        if (cipherBytes.size < 14) return null
        val ivLen = cipherBytes[0].toInt() and 0xFF
        if (ivLen < 8 || 1 + ivLen >= cipherBytes.size) return null
        val iv = cipherBytes.copyOfRange(1, 1 + ivLen)
        val payload = cipherBytes.copyOfRange(1 + ivLen, cipherBytes.size)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.doFinal(payload)
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Bóveda cifrada local de contraseñas NFC (`UID + Etiqueta + Contraseña`).
 */
class NfcPasswordVault(
    private val storageFile: File,
    private val cipher: VaultCipher
) {
    constructor(context: Context) : this(
        storageFile = File(context.filesDir, "tools_password_vault.enc"),
        cipher = AndroidKeystoreVaultCipher()
    )

    private val lock = Any()
    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _entries = MutableStateFlow<List<VaultPasswordEntry>>(load())
    val entries: StateFlow<List<VaultPasswordEntry>> = _entries.asStateFlow()

    fun savePassword(
        uidHex: String,
        label: String,
        chipName: String,
        passwordHex: String,
        packHex: String = "8080",
        existingId: String? = null
    ): VaultPasswordEntry {
        val normUid = normalizeUid(uidHex)
        val normPwd = passwordHex.replace(" ", "").replace(":", "").uppercase()
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val cur = _entries.value.toMutableList()
            val prev = existingId?.let { targetId -> cur.firstOrNull { it.id == targetId } }
                ?: cur.firstOrNull { normalizeUid(it.uidHex) == normUid }
            val saved = VaultPasswordEntry(
                id = prev?.id ?: UUID.randomUUID().toString(),
                uidHex = normUid,
                label = label.trim().ifBlank { "Tag $normUid" },
                chipName = chipName,
                passwordHex = normPwd,
                packHex = packHex.ifBlank { "8080" },
                createdAtMs = prev?.createdAtMs ?: now,
                updatedAtMs = now
            )
            cur.removeAll { it.id == saved.id || normalizeUid(it.uidHex) == normUid }
            cur.add(0, saved)
            _entries.value = cur
            persist(cur)
            return saved
        }
    }

    fun findByUid(uidHex: String): VaultPasswordEntry? {
        val norm = normalizeUid(uidHex)
        return _entries.value.firstOrNull { normalizeUid(it.uidHex) == norm }
    }

    fun removeEntry(id: String) {
        synchronized(lock) {
            val updated = _entries.value.filterNot { it.id == id }
            _entries.value = updated
            persist(updated)
        }
    }

    fun exportSyncJson(): String = json.encodeToString(_entries.value)

    fun importSyncJson(raw: String): Int {
        val incoming = json.decodeFromString<List<VaultPasswordEntry>>(raw)
        synchronized(lock) {
            val byUid = _entries.value.associateBy { normalizeUid(it.uidHex) }.toMutableMap()
            var count = 0
            for (e in incoming) {
                val k = normalizeUid(e.uidHex)
                if (k.isNotEmpty() && e.passwordHex.isNotBlank()) {
                    byUid[k] = e.copy(uidHex = k)
                    count++
                }
            }
            val merged = byUid.values.sortedByDescending { it.updatedAtMs }
            _entries.value = merged
            persist(merged)
            return count
        }
    }

    private fun load(): List<VaultPasswordEntry> {
        if (!storageFile.exists()) return emptyList()
        return try {
            val plain = cipher.decrypt(storageFile.readBytes()) ?: return emptyList()
            json.decodeFromString<List<VaultPasswordEntry>>(plain.toString(Charsets.UTF_8))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist(list: List<VaultPasswordEntry>) {
        try {
            val raw = json.encodeToString(list).toByteArray(Charsets.UTF_8)
            storageFile.writeBytes(cipher.encrypt(raw))
        } catch (_: Exception) {}
    }

    private fun normalizeUid(uid: String): String =
        uid.replace(":", "").replace("-", "").replace(" ", "").uppercase()
}
