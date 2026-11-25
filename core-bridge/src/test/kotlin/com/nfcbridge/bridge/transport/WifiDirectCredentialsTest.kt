package com.nfcbridge.bridge.transport

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WifiDirectCredentialsTest {

    @Test
    fun `encode and decode roundtrip preserves SoftAP and P2P fields`() {
        val original = WifiDirectCredentials(
            p2pAddress = "FA:8F:CA:11:22:33",
            ssid = "DIRECT-NB-HECTOR PC",
            passphrase = "Abc&123=XYZ"
        )

        val encoded = original.encode()
        val decoded = WifiDirectCredentials.decode(encoded)

        assertThat(decoded).isEqualTo(original)
        assertThat(decoded.hasSoftAp).isTrue()
        assertThat(decoded.hasP2p).isTrue()
    }

    @Test
    fun `decode returns empty credentials for blank or invalid token`() {
        assertThat(WifiDirectCredentials.decode(null)).isEqualTo(WifiDirectCredentials())
        assertThat(WifiDirectCredentials.decode("")).isEqualTo(WifiDirectCredentials())
        assertThat(WifiDirectCredentials.decode("malformed")).isEqualTo(WifiDirectCredentials())
    }
}
