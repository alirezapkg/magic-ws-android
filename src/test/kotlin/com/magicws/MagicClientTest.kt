package com.magicws

import com.magicws.driver.WebSocketDriver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.ConcurrentLinkedQueue

/** In-memory [WebSocketDriver] used by the unit tests. */
class FakeWebSocketDriver : WebSocketDriver {
    var connected = false
    var autoOpen = true
    var lastCloseCode = 1000
    var lastCloseReason = ""
    val sent: MutableList<ByteArray> = Collections.synchronizedList(ArrayList())
    val receiveQueue = ConcurrentLinkedQueue<ByteArray>()

    override var onOpen: (() -> Unit)? = null
    override var onMessage: ((ByteArray) -> Unit)? = null
    override var onClose: (() -> Unit)? = null
    override var onError: ((String) -> Unit)? = null

    override val isConnected: Boolean get() = connected
    override val localAddr: String get() = "fake"

    override fun connect(url: String) {
        if (autoOpen) open()
    }

    fun open() {
        connected = true
        onOpen?.invoke()
    }

    override fun send(data: ByteArray): Boolean {
        if (!connected) return false
        sent.add(data)
        return true
    }

    override fun close(code: Int, reason: String) {
        connected = false
        lastCloseCode = code
        lastCloseReason = reason
        onClose?.invoke()
    }

    override fun tick(maxMessages: Int) {
        var delivered = 0
        while (delivered < maxMessages) {
            val data = receiveQueue.poll() ?: break
            onMessage?.invoke(data)
            delivered++
        }
    }

    fun enqueue(data: ByteArray) {
        receiveQueue.offer(data)
    }

    fun emitClose() {
        connected = false
        onClose?.invoke()
    }
}

class MagicClientTest {

    @Test
    fun stateTransitions() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)

        assertEquals(ConnectionState.Disconnected, client.state)

        client.connect("ws://example/ws")
        assertEquals(ConnectionState.Connected, client.state)
        assertTrue(client.isConnected)

        client.close()
        assertEquals(ConnectionState.Disconnected, client.state)
        assertTrue(client.isClosed)
    }

    @Test
    fun connectingStateBeforeOpen() {
        val driver = FakeWebSocketDriver().apply { autoOpen = false }
        val client = MagicClient(driver)

        client.connect("ws://example/ws")
        assertEquals(ConnectionState.Connecting, client.state)
        assertFalse(client.isConnected)
    }

    @Test
    fun onErrorFiresOncePerError() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        var count = 0
        client.onError = { count++ }

        driver.onError?.invoke("boom")
        driver.onError?.invoke("boom again")

        assertEquals(2, count)
    }

    @Test
    fun versionHandshakeSentOnOpen() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)

        client.connect("ws://example/ws")

        val first = driver.sent.first()
        assertEquals(1, first.size)
        assertEquals(Protocol.Version, first[0])
    }

    @Test
    fun concurrentSendDoesNotThrow() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        client.connect("ws://example/ws")

        val threads = (0 until 100).map {
            Thread { repeat(50) { client.send(byteArrayOf(1, 2, 3)) } }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        assertTrue(client.isConnected)
    }

    @Test
    fun sendAfterCloseReturnsFalse() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        client.connect("ws://example/ws")
        client.close()

        assertFalse(client.send(byteArrayOf(1)))
    }
}