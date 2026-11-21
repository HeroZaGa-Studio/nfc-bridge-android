package com.nfcbridge.bridge

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.nfc.TransceiveResult
import com.nfcbridge.bridge.transport.BridgeTransport
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.protocol.codec.FrameCodec
import com.nfcbridge.protocol.model.MessageType
import com.nfcbridge.protocol.model.NfcBridgeFrame
import com.nfcbridge.protocol.model.TransceiveStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    fun `when transport connects LED turns GREEN and sends HELLO_SYN`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.RED)

        // Simular conexión establecida
        fakeTransport._state.value = ConnectionState.Connected("192.168.1.100:45362")

        assertThat(engine.ledStatus.value).isEqualTo(LedStatus.GREEN)
        assertThat(fakeTransport.sentFrames).hasSize(1)
        assertThat(fakeTransport.sentFrames[0].type).isEqualTo(MessageType.HELLO_SYN)

        engine.stop()
    }

    @Test
    fun `when bridge is paused LED turns AMBER`() = testScope.runTest {
        val fakeTransport = FakeBridgeTransport()
        val nfcManager = NfcReaderManager(scope = this)
        val engine = BridgeEngine(nfcManager, fakeTransport, scope = this)

        engine.start()
        fakeTransport._state.value = ConnectionState.Connected("127.0.0.1:45362")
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
}
