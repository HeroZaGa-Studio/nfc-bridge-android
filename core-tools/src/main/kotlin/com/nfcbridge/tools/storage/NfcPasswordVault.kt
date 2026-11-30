package com.nfcbridge.tools.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.nfcbridge.ui.settings.NfcBridgeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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

private fun aesGcmDecrypt(cipherBytes: ByteArray, key: SecretKey): ByteArray? {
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

    override fun decrypt(cipherBytes: ByteArray): ByteArray? =
        try {
            aesGcmDecrypt(cipherBytes, getOrCreateSecretKey())
        } catch (e: Exception) {
            NfcBridgeLog.logError("PasswordVault", "Keystore decrypt failed", e)
            null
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

    override fun decrypt(cipherBytes: ByteArray): ByteArray? = aesGcmDecrypt(cipherBytes, key)
}

/**
 * Bóveda cifrada local de contraseñas NFC (`UID + Etiqueta + Contraseña`).
 */
class NfcPasswordVault(
    private val storageFile: File,
    private val cipher: VaultCipher,
    private val ioScope: CoroutineScope? = null
) {
    constructor(context: Context, ioScope: CoroutineScope? = null) : this(
        storageFile = File(context.filesDir, "tools_password_vault.enc"),
        cipher = AndroidKeystoreVaultCipher(),
        ioScope = ioScope
    )

    private val lock = Any()
    private val fileLock = Any()
    private var mutatedBeforeLoad = false
    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _entries = MutableStateFlow(if (ioScope == null) load() else emptyList())
    val entries: StateFlow<List<VaultPasswordEntry>> = _entries.asStateFlow()

    init {
        ioScope?.launch(Dispatchers.IO) {
            val loaded = load()
            synchronized(lock) {
                if (!mutatedBeforeLoad && _entries.value.isEmpty() && loaded.isNotEmpty()) {
                    _entries.value = loaded
                }
            }
        }
    }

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
            mutatedBeforeLoad = true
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
            schedulePersist(cur)
            return saved
        }
    }

    fun findByUid(uidHex: String): VaultPasswordEntry? {
        val norm = normalizeUid(uidHex)
        return _entries.value.firstOrNull { normalizeUid(it.uidHex) == norm }
    }

    fun removeEntry(id: String) {
        synchronized(lock) {
            mutatedBeforeLoad = true
            val updated = _entries.value.filterNot { it.id == id }
            _entries.value = updated
            schedulePersist(updated)
        }
    }

    private fun schedulePersist(list: List<VaultPasswordEntry>) {
        if (ioScope != null) {
            ioScope.launch(Dispatchers.IO) { persist(list) }
        } else {
            persist(list)
        }
    }

    private fun load(): List<VaultPasswordEntry> {
        if (!storageFile.exists()) return emptyList()
        return try {
            val bytes = synchronized(fileLock) {
                if (!storageFile.exists()) return emptyList()
                storageFile.readBytes()
            }
            val plain = cipher.decrypt(bytes) ?: return emptyList()
            json.decodeFromString<List<VaultPasswordEntry>>(plain.toString(Charsets.UTF_8))
        } catch (e: Exception) {
            NfcBridgeLog.logError("PasswordVault", "Failed to load password vault", e)
            emptyList()
        }
    }

    private fun persist(list: List<VaultPasswordEntry>) {
        try {
            val raw = json.encodeToString(list).toByteArray(Charsets.UTF_8)
            val encrypted = cipher.encrypt(raw)
            synchronized(fileLock) {
                storageFile.writeBytes(encrypted)
            }
        } catch (e: Exception) {
            NfcBridgeLog.logError("PasswordVault", "Failed to persist password vault", e)
        }
    }

    private fun normalizeUid(uid: String): String =
        uid.replace(":", "").replace("-", "").replace(" ", "").uppercase()
}
