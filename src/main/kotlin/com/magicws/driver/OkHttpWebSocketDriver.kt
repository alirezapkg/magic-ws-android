package com.magicws.driver

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * OkHttp-backed [WebSocketDriver].
 *
 * OkHttp delivers messages on its own reader thread; this driver only enqueues
 * them and hands them to [onMessage] from [tick]. The version handshake is sent
 * by [com.magicws.MagicClient] from [onOpen], not here.
 */
class OkHttpWebSocketDriver(
    private val client: OkHttpClient = OkHttpClient(),
) : WebSocketDriver {

    private val receiveQueue = ConcurrentLinkedQueue<ByteArray>()
    private val connected = AtomicBoolean(false)

    @Volatile
    private var webSocket: WebSocket? = null

    override var onOpen: (() -> Unit)? = null
    override var onMessage: ((ByteArray) -> Unit)? = null
    override var onClose: (() -> Unit)? = null
    override var onError: ((String) -> Unit)? = null

    override val isConnected: Boolean get() = connected.get()

    override val localAddr: String get() = ""

    override fun connect(url: String) {
        if (connected.get()) return
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, Listener())
    }

    @Synchronized
    override fun send(data: ByteArray): Boolean {
        val socket = webSocket ?: return false
        if (!connected.get()) return false
        return socket.send(ByteString.of(*data))
    }

    override fun close(code: Int, reason: String) {
        connected.set(false)
        webSocket?.close(code, reason)
    }

    override fun tick(maxMessages: Int) {
        var delivered = 0
        while (delivered < maxMessages) {
            val data = receiveQueue.poll() ?: break
            onMessage?.invoke(data)
            delivered++
        }
    }

    private inner class Listener : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            connected.set(true)
            onOpen?.invoke()
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            receiveQueue.offer(bytes.toByteArray())
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            connected.set(false)
            onClose?.invoke()
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            connected.set(false)
            onError?.invoke(t.message ?: "webSocket failure")
            onClose?.invoke()
        }
    }
}