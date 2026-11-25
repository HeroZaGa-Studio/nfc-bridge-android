package com.nfcbridge.bridge.transport

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PairingTokenCodecTest {

    @Test
    fun `withPermanentDeviceToken removes pair_token and sets permanent dev token`() {
        val initial = PairingTokenCodec.encode(
            mapOf(
                "pair" to "PAIR-9999",
                "relay" to "wss://nfc-relay.workers.dev",
                "channel" to "nb-1234"
            )
        )
        val updated = PairingTokenCodec.withPermanentDeviceToken(initial, "DEV-PERMANENT-KEY")
        val parsed = PairingTokenCodec.parse(updated)

        assertThat(parsed["pair"]).isNull()
        assertThat(parsed["dev"]).isEqualTo("DEV-PERMANENT-KEY")
        assertThat(parsed["relay"]).isEqualTo("wss://nfc-relay.workers.dev")
        assertThat(parsed["channel"]).isEqualTo("nb-1234")
    }

    @Test
    fun `buildHelloPayloadJson encodes device name and pair or device token`() {
        val token = PairingTokenCodec.encode(mapOf("pair" to "PAIR-ABCD"))
        val json = PairingTokenCodec.buildHelloPayloadJson("Morduuk", token).toString(Charsets.UTF_8)
        assertThat(json).contains("\"device_name\":\"Morduuk\"")
        assertThat(json).contains("\"pair_token\":\"PAIR-ABCD\"")

        val wsUrl = RelayBridgeTransport.buildWsUrl("https://my-relay.workers.dev/", "nb-abc")
        assertThat(wsUrl).isEqualTo("wss://my-relay.workers.dev/ws/nb-abc?role=mobile")
    }

    @Test
    fun `certSha256 is preserved across permanent token upgrade`() {
        val fp = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val initial = PairingTokenCodec.encode(mapOf("pair" to "PAIR-1234", "cert" to fp))
        val upgraded = PairingTokenCodec.withPermanentDeviceToken(initial, "DEV-SECRET")
        assertThat(PairingTokenCodec.extractCertSha256(upgraded)).isEqualTo(fp)
    }

    @Test
    fun `mergeUpdating strips stale pair_token when incoming reconnect has no pair`() {
        val existing = PairingTokenCodec.encode(mapOf("pair" to "PAIR-STALE", "dev" to "DEV-OK"))
        val merged = PairingTokenCodec.mergeUpdating(existing, "")
        val parsed = PairingTokenCodec.parse(merged)
        assertThat(parsed["pair"]).isNull()
        assertThat(parsed["dev"]).isEqualTo("DEV-OK")
    }
}
