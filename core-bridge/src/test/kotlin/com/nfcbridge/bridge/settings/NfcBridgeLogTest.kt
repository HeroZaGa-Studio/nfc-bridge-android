package com.nfcbridge.bridge.settings

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.ui.settings.AppSettingsState
import com.nfcbridge.ui.settings.NfcBridgeLog
import org.junit.Before
import org.junit.Test

class NfcBridgeLogTest {

    @Before
    fun setUp() {
        NfcBridgeLog.clear()
    }

    @Test
    fun logAndLogError_filterErrorsSeparatelyFromNormalEvents() {
        NfcBridgeLog.clear()
        NfcBridgeLog.log("Nav", "Tools tab -> SYNC")
        NfcBridgeLog.logError("Transport", "TCP connect failure", IllegalStateException("socket closed"))

        val allEntries = NfcBridgeLog.getEntries(errorsOnly = false)
        val errorEntries = NfcBridgeLog.getEntries(errorsOnly = true)

        assertThat(allEntries.any { it.contains("[Nav] Tools tab -> SYNC") }).isTrue()
        assertThat(errorEntries.any { it.contains("[ERROR/Transport] TCP connect failure") }).isTrue()
        assertThat(errorEntries.none { it.contains("[Nav] Tools tab -> SYNC") }).isTrue()
        assertThat(NfcBridgeLog.hasRecordedCrash()).isTrue()
    }

    @Test
    fun clear_resetsRecordedCrashState() {
        NfcBridgeLog.logError("BridgeEngine", "Forced failure")
        assertThat(NfcBridgeLog.hasRecordedCrash()).isTrue()

        NfcBridgeLog.clear()
        assertThat(NfcBridgeLog.hasRecordedCrash()).isFalse()
        assertThat(NfcBridgeLog.errorCount()).isEqualTo(0)
    }

    @Test
    fun crashLog_preservesFullStackTraceWhenFilteredToErrorsOnly() {
        NfcBridgeLog.clear()
        NfcBridgeLog.log("Nav", "Selected READ")
        val rootCause = IllegalStateException("root cause detail")
        val crash = IllegalArgumentException("Key READ was used multiple times", rootCause)
        NfcBridgeLog.logUnhandledCrash(Thread.currentThread(), crash)
        NfcBridgeLog.log("Nav", "After crash")

        val errorEntries = NfcBridgeLog.getEntries(errorsOnly = true)

        assertThat(errorEntries.any { it.contains("[CRASH] Uncaught exception") }).isTrue()
        assertThat(errorEntries.any { it.contains("Caused by: java.lang.IllegalStateException: root cause detail") }).isTrue()
        assertThat(errorEntries.any { it.trimStart().startsWith("at ") }).isTrue()
        assertThat(errorEntries.none { it.contains("[Nav]") }).isTrue()
        assertThat(NfcBridgeLog.errorCount()).isEqualTo(1)
    }

    @Test
    fun defaultAppSettingsState_keepsNotificationOnDisconnectDisabledByDefault() {
        val state = AppSettingsState()
        assertThat(state.keepNotificationOnDisconnect).isFalse()
    }
}
