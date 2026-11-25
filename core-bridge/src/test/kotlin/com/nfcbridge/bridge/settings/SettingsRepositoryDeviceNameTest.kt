package com.nfcbridge.bridge.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SettingsRepositoryDeviceNameTest {

    @Test
    fun `hyperOS 3 prefers live net hostname suffix even when frozen persist name shares prefix`() {
        val resolved = SettingsRepository.resolveXiaomiPropDeviceName(
            sdkInt = 36,
            miuiVersion = "3.0.8.0.WNLMIXM",
            persistName = "HectorZaGa Pro",
            hostnameSuffix = "HectorZaG"
        )
        assertThat(resolved).isEqualTo("HectorZaG")
    }

    @Test
    fun `legacy MIUI 14 recovers full persist name when hostname is truncated`() {
        val resolved = SettingsRepository.resolveXiaomiPropDeviceName(
            sdkInt = 33,
            miuiVersion = "14.0.5.0",
            persistName = "Héctor Zamu",
            hostnameSuffix = "HéctorZam"
        )
        assertThat(resolved).isEqualTo("Héctor Zamu")
    }
}
