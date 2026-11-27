package com.nfcbridge.tools

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.tools.model.ChipFamily
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.model.ParsedNdefRecord
import com.nfcbridge.tools.model.TagScanResult
import com.nfcbridge.tools.storage.NfcPasswordVault
import com.nfcbridge.tools.storage.RawAesGcmVaultCipher
import com.nfcbridge.tools.tasks.TagTaskRule
import com.nfcbridge.tools.tasks.TaskActionType
import com.nfcbridge.tools.tasks.TaskTriggerType
import com.nfcbridge.tools.tasks.TasksEngine
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultAndTasksTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `password vault encrypts on disk and unlocks matching uid`() {
        val file = tempFolder.newFile("vault.enc").apply { delete() }
        val key = ByteArray(32) { (it + 1).toByte() }
        val vault = NfcPasswordVault(file, RawAesGcmVaultCipher(key))

        vault.savePassword(
            uidHex = "04:11:22:33:44:55:66",
            label = "Tarjeta Oficina",
            chipName = "NTAG215",
            passwordHex = "31323334"
        )

        assertThat(file.exists()).isTrue()
        // Verificar que no quede texto plano en disco
        assertThat(file.readBytes().toString(Charsets.UTF_8)).doesNotContain("Tarjeta Oficina")

        val reloaded = NfcPasswordVault(file, RawAesGcmVaultCipher(key))
        val match = reloaded.findByUid("04112233445566")
        assertThat(match).isNotNull()
        assertThat(match!!.passwordHex).isEqualTo("31323334")
    }

    @Test
    fun `tasks engine matches uid, ndef substring, and any-tag triggers accurately`() {
        val scan = TagScanResult(
            id = "s1",
            timestampMs = 1000L,
            uidHex = "04AABBCCDD1122",
            uidColonHex = "04:AA:BB:CC:DD:11:22",
            technologies = listOf("NfcA", "Ndef"),
            chipFamily = ChipFamily.NTAG_215,
            chipDisplayName = "NTAG215",
            ndefRecords = listOf(
                ParsedNdefRecord(
                    index = 0,
                    type = NdefRecordType.URI,
                    tnf = 1,
                    typeLabel = "URI",
                    summary = "https://homeassistant.local/trigger"
                )
            )
        )

        val rules = listOf(
            TagTaskRule(
                name = "Por UID",
                triggerType = TaskTriggerType.BY_UID,
                triggerFilter = "04:AA:BB:CC:DD:11:22",
                actionType = TaskActionType.WEBHOOK_HTTP
            ),
            TagTaskRule(
                name = "Por NDEF",
                triggerType = TaskTriggerType.BY_NDEF_CONTAINS,
                triggerFilter = "homeassistant",
                actionType = TaskActionType.OPEN_URL
            ),
            TagTaskRule(
                name = "Desactivada",
                enabled = false,
                triggerType = TaskTriggerType.ANY_TAG,
                actionType = TaskActionType.TOGGLE_SYNC_MODE
            ),
            TagTaskRule(
                name = "Otro UID",
                triggerType = TaskTriggerType.BY_UID,
                triggerFilter = "FFFFFFFF",
                actionType = TaskActionType.OPEN_APP
            )
        )

        val matched = TasksEngine.findMatchingRules(rules, scan)
        assertThat(matched.map { it.name }).containsExactly("Por UID", "Por NDEF")
    }
}
