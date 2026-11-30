package com.nfcbridge.bridge

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.model.PcProfileRepository
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.ui.theme.AccentContrastUtils
import com.nfcbridge.ui.theme.SurfaceCard
import com.nfcbridge.ui.theme.SurfaceCardLight
import androidx.compose.ui.graphics.Color
import com.nfcbridge.bridge.nfc.TransceiveResult
import com.nfcbridge.bridge.transport.BridgeTransport
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.model.MessageType
import com.nfcbridge.protocol.model.NfcBridgeFrame
import com.nfcbridge.protocol.model.TransceiveStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

@OptIn(ExperimentalCoroutinesApi::class)
class BridgeEngineTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    /**
     * Fake de BridgeTransport para pruebas deterministas sin red física.
     */
    private class FakeBridgeTransport : BridgeTransport {
        override val transportType: TransportType = TransportType.TCP

        val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
        override val connectionState: StateFlow<ConnectionState> = _state.asStateFlow()

        val _incoming = MutableSharedFlow<NfcBridgeFrame>(extraBufferCapacity = 16)
        override val incomingFrames: SharedFlow<NfcBridgeFrame> = _incoming.asSharedFlow()

        val sentFrames = mutableListOf<NfcBridgeFrame>()

        override suspend fun connect(target: String, port: Int): Boolean {
            _state.value = ConnectionState.Connected("$target:$port")
            return true
        }

        override suspend fun sendFrame(frame: NfcBridgeFrame): Boolean {
            sentFrames.add(frame)
            return true
        }

        override suspend fun disconnect() {
            _state.value = ConnectionState.Disconnected
        }
    }

    @Test
    fun `when transport connects LED turns AMBER and sends HELLO_SYN, turns GREEN on HELLO_ACK`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.RED)

        // Simular conexión establecida (esperando handshake)
        fakeTransport._state.value = ConnectionState.Connected("192.168.1.100:45362")

        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.AMBER)
        assertThat(fakeTransport.sentFrames).hasSize(1)
        assertThat(fakeTransport.sentFrames[0].type).isEqualTo(MessageType.HELLO_SYN)

        // Simular respuesta HELLO_ACK desde PC
        val helloAck = NfcBridgeFrame(
            type = MessageType.HELLO_ACK,
            sequenceId = 1,
            payload = """{"pc_name":"Master PC Race","status":"ready"}""".toByteArray(Charsets.UTF_8)
        )
        fakeTransport._incoming.emit(helloAck)

        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.GREEN)
        assertThat(engine.profileRepository.activeProfile.value?.name).isEqualTo("Master PC Race")

        engine.stop()
    }

    @Test
    fun `when bridge is paused LED turns AMBER`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        fakeTransport._state.value = ConnectionState.Connected("127.0.0.1:45362")
        fakeTransport._incoming.emit(
            NfcBridgeFrame(
                type = MessageType.HELLO_ACK,
                sequenceId = 1,
                payload = """{"pc_name":"Master PC Race","status":"ready"}""".toByteArray(Charsets.UTF_8)
            )
        )
        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.GREEN)

        engine.setPaused(true)
        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.AMBER)
        assertThat(engine.isPaused.value).isTrue()

        engine.setPaused(false)
        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.GREEN)

        engine.stop()
    }

    @Test
    fun `when HEARTBEAT is received responds immediately with HEARTBEAT_ACK`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        fakeTransport._state.value = ConnectionState.Connected("127.0.0.1:45362")
        fakeTransport.sentFrames.clear() // Limpiar HELLO_SYN

        // PC envía HEARTBEAT con sequenceId = 99
        val heartbeatFrame = NfcBridgeFrame(
            type = MessageType.HEARTBEAT,
            sequenceId = 99
        )
        fakeTransport._incoming.emit(heartbeatFrame)

        assertThat(fakeTransport.sentFrames).hasSize(1)
        val ack = fakeTransport.sentFrames[0]
        assertThat(ack.type).isEqualTo(MessageType.HEARTBEAT_ACK)
        assertThat(ack.sequenceId).isEqualTo(99)

        engine.stop()
    }

    @Test
    fun `when USB priority is released profile is updated and bridge disconnected`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        fakeTransport._state.value = ConnectionState.Connected("127.0.0.1:45362")
        engine.profileRepository.setUsbPriority(true)
        assertThat(engine.profileRepository.activeProfile.value?.isUsbPrioritized).isTrue()

        // Usuario pulsa "Desactivar puente USB"
        engine.releaseUsbBridge()

        assertThat(engine.profileRepository.activeProfile.value?.isUsbPrioritized).isFalse()
        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.RED)

        engine.stop()
    }

    @Test
    fun `when selecting another profile in repository active profile switches cleanly`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        val newPc = com.nfcbridge.bridge.model.PcProfile(
            id = "A1B2-C3D4-E5F6",
            name = "Living Room PC",
            lastUsedEndpoint = "192.168.1.50"
        )
        engine.profileRepository.addOrUpdateProfile(newPc)
        engine.profileRepository.selectProfile("A1B2-C3D4-E5F6")

        assertThat(engine.profileRepository.activeProfile.value?.name).isEqualTo("Living Room PC")
        assertThat(engine.profileRepository.activeProfile.value?.id).isEqualTo("A1B2-C3D4-E5F6")
    }

    @Test
    fun `when HELLO_ACK arrives liveLatencyMs is measured and resets on disconnect`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        assertThat(engine.liveLatencyMs.value).isNull()

        fakeTransport._state.value = ConnectionState.Connected("192.168.15.3:45362")
        fakeTransport._incoming.emit(
            NfcBridgeFrame(
                type = MessageType.HELLO_ACK,
                sequenceId = 1,
                payload = """{"pc_name":"HECTOR-MASTER","status":"ready"}""".toByteArray(Charsets.UTF_8)
            )
        )

        assertThat(engine.liveLatencyMs.value).isAtLeast(1L)

        engine.disconnect()
        assertThat(engine.liveLatencyMs.value).isNull()

        engine.stop()
    }

    @Test
    fun `when pause changes locally or remotely DEVICE_STATE syncs without echo loop`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        fakeTransport._state.value = ConnectionState.Connected("192.168.15.3:45362")
        fakeTransport._incoming.emit(
            NfcBridgeFrame(
                type = MessageType.HELLO_ACK,
                sequenceId = 1,
                payload = """{"pc_name":"HECTOR-MASTER","status":"ready"}""".toByteArray(Charsets.UTF_8)
            )
        )
        fakeTransport.sentFrames.clear()

        // Pausar en Android debe enviar DEVICE_STATE al Driver
        engine.setPaused(true)
        assertThat(engine.isPaused.value).isTrue()
        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.AMBER)
        assertThat(fakeTransport.sentFrames.count { it.type == MessageType.DEVICE_STATE }).isEqualTo(1)

        // Recibir DEVICE_STATE desde PC debe reanudar sin reenviar otro DEVICE_STATE
        fakeTransport._incoming.emit(
            NfcBridgeFrame(
                type = MessageType.DEVICE_STATE,
                sequenceId = 2,
                payload = """{"paused":false}""".toByteArray(Charsets.UTF_8)
            )
        )
        assertThat(engine.isPaused.value).isFalse()
        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.GREEN)
        assertThat(fakeTransport.sentFrames.count { it.type == MessageType.DEVICE_STATE }).isEqualTo(1)

        engine.stop()
    }

    @Test
    fun `when DISCONNECT arrives from PC profile stays saved in disconnected state`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        fakeTransport._state.value = ConnectionState.Connected("192.168.15.3:45362")
        fakeTransport._incoming.emit(
            NfcBridgeFrame(
                type = MessageType.HELLO_ACK,
                sequenceId = 1,
                payload = """{"pc_name":"HECTOR-MASTER","status":"ready"}""".toByteArray(Charsets.UTF_8)
            )
        )
        val profileBefore = engine.profileRepository.activeProfile.value
        assertThat(profileBefore?.name).isEqualTo("HECTOR-MASTER")

        fakeTransport._incoming.emit(
            NfcBridgeFrame(
                type = MessageType.DISCONNECT,
                sequenceId = 2,
                payload = """{"reason":"manual_disconnect"}""".toByteArray(Charsets.UTF_8)
            )
        )

        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.RED)
        assertThat(engine.profileRepository.savedProfiles.value).hasSize(1)
        assertThat(engine.profileRepository.activeProfile.value?.name).isEqualTo("HECTOR-MASTER")
        assertThat(engine.profileRepository.activeProfile.value?.status).isEqualTo(com.nfcbridge.ui.components.LedState.DISCONNECTED)

        engine.stop()
    }

    @Test
    fun `when transport drops unexpectedly profile disconnects cleanly and stays saved`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        fakeTransport._state.value = ConnectionState.Connected("192.168.15.3:45362")
        fakeTransport._incoming.emit(
            NfcBridgeFrame(
                type = MessageType.HELLO_ACK,
                sequenceId = 1,
                payload = """{"pc_name":"HECTOR-MASTER","status":"ready"}""".toByteArray(Charsets.UTF_8)
            )
        )
        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.GREEN)

        // Simular cierre abrupto del driver (EOF / caída sin frame DISCONNECT)
        fakeTransport._state.value = ConnectionState.Disconnected

        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.RED)
        assertThat(engine.profileRepository.savedProfiles.value).hasSize(1)
        assertThat(engine.profileRepository.activeProfile.value?.status).isEqualTo(com.nfcbridge.ui.components.LedState.DISCONNECTED)

        engine.stop()
    }

    @Test
    fun `when USB_PRIORITY_HINT arrives it emits usbAutoPriorityHint`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        val received = mutableListOf<Boolean>()
        val collectJob = launch {
            engine.usbAutoPriorityHint.collect { received.add(it) }
        }

        engine.start()
        fakeTransport._state.value = ConnectionState.Connected("192.168.15.3:45362")
        fakeTransport._incoming.emit(
            NfcBridgeFrame(
                type = MessageType.USB_PRIORITY_HINT,
                sequenceId = 1,
                payload = """{"auto_usb_priority":false}""".toByteArray(Charsets.UTF_8)
            )
        )
        fakeTransport._incoming.emit(
            NfcBridgeFrame(
                type = MessageType.USB_PRIORITY_HINT,
                sequenceId = 2,
                payload = """{"auto_usb_priority":true}""".toByteArray(Charsets.UTF_8)
            )
        )

        assertThat(received).containsExactly(false, true).inOrder()
        collectJob.cancel()
        engine.stop()
    }

    @Test
    fun `when switching profiles with moveToTop false list order is preserved`() = testScope.runTest {
        val repo = PcProfileRepository(context = null)
        val p1 = PcProfile(id = "P1", name = "PC-One", transportType = TransportType.TCP, lastUsedEndpoint = "10.0.0.1", lastPort = 45362)
        val p2 = PcProfile(id = "P2", name = "PC-Two", transportType = TransportType.TCP, lastUsedEndpoint = "10.0.0.2", lastPort = 45362)
        val p3 = PcProfile(id = "P3", name = "PC-Three", transportType = TransportType.TCP, lastUsedEndpoint = "10.0.0.3", lastPort = 45362)

        // Most recently added sits at index 0: [P3, P2, P1]
        repo.addOrUpdateProfile(p1)
        repo.addOrUpdateProfile(p2)
        repo.addOrUpdateProfile(p3)
        repo.selectProfile("P3")
        assertThat(repo.savedProfiles.value.map { it.id }).containsExactly("P3", "P2", "P1").inOrder()

        // Navigating toward older without reordering keeps [P3, P2, P1]
        repo.selectProfile("P2", moveToTop = false)
        assertThat(repo.activeProfile.value?.id).isEqualTo("P2")
        assertThat(repo.savedProfiles.value.map { it.id }).containsExactly("P3", "P2", "P1").inOrder()

        repo.addOrUpdateProfile(p1.copy(name = "PC-One-Updated"), moveToTop = false)
        repo.selectProfile("P1", moveToTop = false)
        assertThat(repo.activeProfile.value?.id).isEqualTo("P1")
        assertThat(repo.savedProfiles.value.map { it.id }).containsExactly("P3", "P2", "P1").inOrder()
    }

    @Test
    fun `accent outline and content adapt cleanly for low contrast extremes and pastels`() {
        val pureBlack = Color(0xFF000000)
        assertThat(AccentContrastUtils.isLowSurfaceContrast(pureBlack, SurfaceCard)).isTrue()
        val darkContent = AccentContrastUtils.resolveReadableAccentContent(pureBlack, darkTheme = true, surfaceColor = SurfaceCard)
        val darkOutline = AccentContrastUtils.resolveAccentOutline(pureBlack, darkTheme = true, surfaceColor = SurfaceCard)
        assertThat(AccentContrastUtils.contrastRatio(darkContent, SurfaceCard)).isAtLeast(3.5f)
        assertThat(AccentContrastUtils.contrastRatio(darkOutline, SurfaceCard)).isAtLeast(2.8f)

        val pureWhite = Color(0xFFFFFFFF)
        assertThat(AccentContrastUtils.isLowSurfaceContrast(pureWhite, SurfaceCardLight)).isTrue()
        val lightContent = AccentContrastUtils.resolveReadableAccentContent(pureWhite, darkTheme = false, surfaceColor = SurfaceCardLight)
        val lightOutline = AccentContrastUtils.resolveAccentOutline(pureWhite, darkTheme = false, surfaceColor = SurfaceCardLight)
        assertThat(AccentContrastUtils.contrastRatio(lightContent, SurfaceCardLight)).isAtLeast(3.5f)
        assertThat(AccentContrastUtils.contrastRatio(lightOutline, SurfaceCardLight)).isAtLeast(2.8f)

        val pastelSky = Color(0xFFADC6F0)
        assertThat(AccentContrastUtils.isLowSurfaceContrast(pastelSky, SurfaceCardLight)).isTrue()
        val pastelOutline = AccentContrastUtils.resolveAccentOutline(pastelSky, darkTheme = false, surfaceColor = SurfaceCardLight)
        val pastelContent = AccentContrastUtils.resolveReadableAccentContent(pastelSky, darkTheme = false, surfaceColor = SurfaceCardLight)
        assertThat(AccentContrastUtils.contrastRatio(pastelOutline, SurfaceCardLight)).isAtLeast(2.8f)
        assertThat(AccentContrastUtils.contrastRatio(pastelContent, SurfaceCardLight)).isAtLeast(3.5f)
        assertThat(pastelOutline.blue).isGreaterThan(pastelOutline.red)
        assertThat(pastelContent.blue).isGreaterThan(pastelContent.red)

        val electricBlue = Color(0xFF3B82F6)
        assertThat(AccentContrastUtils.isLowSurfaceContrast(electricBlue, SurfaceCard)).isFalse()
        assertThat(AccentContrastUtils.isLowSurfaceContrast(electricBlue, SurfaceCardLight)).isFalse()
        assertThat(AccentContrastUtils.resolveReadableAccentContent(electricBlue, darkTheme = true, surfaceColor = SurfaceCard)).isEqualTo(electricBlue)
    }
}
