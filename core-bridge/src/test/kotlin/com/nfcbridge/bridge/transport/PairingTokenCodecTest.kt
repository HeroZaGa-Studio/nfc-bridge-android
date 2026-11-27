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

    @Test
    fun `decryptRelayEnvelope decodes AES-GCM v1 envelope and buildHelloPayloadJson sends mobile_id`() {
        val domain = "NFC-BRIDGE-RELAY-LINK-ENVELOPE-V1|v1|2026".toByteArray(Charsets.UTF_8)
        val keyBytes = java.security.MessageDigest.getInstance("SHA-256").digest(domain)
        val nonce = ByteArray(12) { (it + 1).toByte() }
        val plain = """{"c":"nb-12345678","n":"HECTOR-MASTER","r":"wss://nfc-bridge.hectorzaga96.workers.dev","p":"PAIR-TEST"}"""
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            javax.crypto.Cipher.ENCRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(keyBytes, "AES"),
            javax.crypto.spec.GCMParameterSpec(128, nonce)
        )
        cipher.updateAAD("nb-link-v1".toByteArray(Charsets.UTF_8))
        val sealed = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = nonce + sealed
        val envelope = "v1." + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(combined)

        val decoded = PairingTokenCodec.decryptRelayEnvelope(envelope)
        assertThat(decoded).isNotNull()
        assertThat(decoded?.channel).isEqualTo("nb-12345678")
        assertThat(decoded?.pcName).isEqualTo("HECTOR-MASTER")
        assertThat(decoded?.relayWs).isEqualTo("wss://nfc-bridge.hectorzaga96.workers.dev")
        assertThat(decoded?.pairToken).isEqualTo("PAIR-TEST")

        // Compact v2 binary envelope
        val chBin = byteArrayOf(0xb6.toByte(), 0xf7.toByte(), 0xea.toByte(), 0xcb.toByte(), 0x54, 0x57, 0x5f, 0x75)
        val pairBin = byteArrayOf(0xf5.toByte(), 0x61, 0x16, 0x29)
        val pcBin = "HECTOR-MASTER".toByteArray(Charsets.UTF_8)
        val v2Plain = byteArrayOf(0x03.toByte(), chBin.size.toByte()) +
            chBin +
            byteArrayOf(pairBin.size.toByte()) +
            pairBin +
            byteArrayOf(pcBin.size.toByte()) +
            pcBin +
            byteArrayOf(0x00.toByte())
        val nonce2 = ByteArray(12) { (it + 2).toByte() }
        cipher.init(
            javax.crypto.Cipher.ENCRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(keyBytes, "AES"),
            javax.crypto.spec.GCMParameterSpec(128, nonce2)
        )
        cipher.updateAAD("nb-link-v1".toByteArray(Charsets.UTF_8))
        val v2Envelope = "v2." + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(nonce2 + cipher.doFinal(v2Plain))
        val v2Decoded = PairingTokenCodec.decryptRelayEnvelope(v2Envelope)
        assertThat(v2Decoded).isNotNull()
        assertThat(v2Decoded?.channel).isEqualTo("nb-b6f7eacb54575f75")
        assertThat(v2Decoded?.pcName).isEqualTo("HECTOR-MASTER")
        assertThat(v2Decoded?.relayWs).isEmpty()
        assertThat(v2Decoded?.pairToken).isEqualTo("PAIR-F5611629")
        assertThat(v2Envelope.length).isLessThan(90)

        val hello = PairingTokenCodec.buildHelloPayloadJson(
            deviceName = "HectorZaG",
            rawTokenPin = null,
            isPaused = false,
            mobileId = "ABCD-1234-EF56",
            transport = "bluetooth",
            deviceOs = "android"
        ).toString(Charsets.UTF_8)
        assertThat(hello).contains(""""mobile_id":"ABCD-1234-EF56"""")
        assertThat(hello).contains(""""transport":"bluetooth"""")
        assertThat(hello).contains(""""device_os":"android"""")

        val switchJson = """{"transport":"tcp","pc_name":"HECTOR-MASTER","tcp_ip":"192.168.15.3","tcp_port":45362,"bt_mac":"00:1A:7D:DA:71:15","relay_url":"https://nfc-bridge.hectorzaga96.workers.dev","relay_channel":"nb-1234","pair_token":"PAIR-SW1"}"""
        val dir = PairingTokenCodec.parseSwitchTransportDirective(switchJson.toByteArray(Charsets.UTF_8))
        assertThat(dir).isNotNull()
        assertThat(dir?.transport).isEqualTo("tcp")
        assertThat(dir?.pcName).isEqualTo("HECTOR-MASTER")
        assertThat(dir?.tcpIp).isEqualTo("192.168.15.3")
        assertThat(dir?.tcpPort).isEqualTo(45362)
        assertThat(dir?.btMac).isEqualTo("00:1A:7D:DA:71:15")
        assertThat(dir?.pairToken).isEqualTo("PAIR-SW1")

        val revokedJson = """{"pc_name":"HECTOR-MASTER","transport":"bluetooth","channel":"nb-1234","endpoint":"Bluetooth (00:11:22:33:44:55)","revoked_device_id":"dev-e3cadb8679a9","remaining_device_ids":["dev-111122223333"],"active":false}"""
        val revoked = PairingTokenCodec.parseProfileRevokedDirective(revokedJson.toByteArray(Charsets.UTF_8))
        assertThat(revoked).isNotNull()
        assertThat(revoked?.pcName).isEqualTo("HECTOR-MASTER")
        assertThat(revoked?.transport).isEqualTo("bluetooth")
        assertThat(revoked?.channel).isEqualTo("nb-1234")
        assertThat(revoked?.isActive).isFalse()
        assertThat(revoked?.revokedDeviceId).isEqualTo("dev-e3cadb8679a9")
        assertThat(revoked?.remainingDeviceIds).containsExactly("dev-111122223333")
        assertThat(PairingTokenCodec.devicePublicId("DEV-test123")).isEqualTo("dev-e3cadb8679a9")
    }
}
