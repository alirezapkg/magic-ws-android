package com.magicws

import android.os.Handler
import android.os.Looper
import com.magicws.driver.OkHttpWebSocketDriver
import com.magicws.driver.WebSocketDriver

/** Lifecycle state of a [MagicClient]. */
enum class ConnectionState { Disconnected, Connecting, Connected, Reconnecting }

/**
 * High-level MagicWS client.
 *
 * The client sends the one-byte protocol version automatically as soon as the
 * socket opens, then exchanges `[u32 BE event id][payload]` frames. Incoming
 * payloads are delivered from [tick], so handlers run on the thread that calls
 * it (the main thread on Android).
 */
class MagicClient(driver: WebSocketDriver? = null) {

    private val driver: WebSocketDriver = driver ?: OkHttpWebSocketDriver()

    /** Main-thread handler, or null when no main looper exists (JVM unit tests). */
    private val mainHandler: Handler? = Looper.getMainLooper()?.let { Handler(it) }

    private val gate = Any()
    private var _state: ConnectionState = ConnectionState.Disconnected
    private var _isClosed: Boolean = true
    private var url: String? = null
    private var reconnectOptions: ReconnectOptions? = null
    private var reconnectAttempt: Int = 0
    private var reconnectScheduled: Boolean = false

    private var messageHandler: ((ByteArray) -> Unit)? = null
    private var closeHandler: (() -> Unit)? = null

    /** Fired once per transport error. */
    var onError: ((String) -> Unit)? = null

    /** Fired on a first (non-reconnect) open. */
    var onConnected: (() -> Unit)? = null

    /** Fired before each reconnect attempt. */
    var onReconnecting: (() -> Unit)? = null

    /** Fired once after a successful reconnect. */
    var onReconnected: (() -> Unit)? = null

    init {
        this.driver.onOpen = ::handleOpen
        this.driver.onMessage = ::handleMessage
        this.driver.onClose = ::handleClose
        this.driver.onError = ::handleError
    }

    val state: ConnectionState get() = synchronized(gate) { _state }

    val isConnected: Boolean get() = synchronized(gate) { !_isClosed && driver.isConnected }

    val isClosed: Boolean get() = synchronized(gate) { _isClosed }

    /** Installs the raw-message handler (payload already split from the header). */
    fun onMessage(fn: (ByteArray) -> Unit) {
        messageHandler = fn
    }

    /** Installs the connection-closed handler. */
    fun onClose(fn: () -> Unit) {
        closeHandler = fn
    }

    /** Connects to [url] and moves to [ConnectionState.Connecting]. */
    fun connect(url: String, options: ReconnectOptions? = null) = synchronized(gate) {
        this.url = url
        this.reconnectOptions = options
        reconnectAttempt = 0
        reconnectScheduled = false
        _isClosed = false
        _state = ConnectionState.Connecting
        driver.connect(url)
    }

    /** Forces an immediate reconnect attempt when the client is closed. */
    fun reconnect() = synchronized(gate) {
        val target = url ?: return@synchronized
        if (!_isClosed) return@synchronized
        _isClosed = false
        _state = ConnectionState.Connecting
        driver.connect(target)
    }

    private fun handleOpen() {
        driver.send(byteArrayOf(Protocol.Version))
        val wasReconnecting: Boolean
        synchronized(gate) {
            wasReconnecting = _state == ConnectionState.Reconnecting
            _state = ConnectionState.Connected
            reconnectAttempt = 0
            reconnectScheduled = false
        }
        postMain {
            if (wasReconnecting) onReconnected?.invoke() else onConnected?.invoke()
        }
    }

    private fun handleMessage(data: ByteArray) {
        messageHandler?.invoke(data)
    }

    private fun handleError(message: String) {
        postMain { onError?.invoke(message) }
    }

    private fun handleClose() {
        val shouldReconnect: Boolean
        synchronized(gate) {
            if (_isClosed && _state == ConnectionState.Disconnected) return
            _isClosed = true
            shouldReconnect = reconnectOptions != null && !reconnectScheduled && shouldReconnectNow()
            if (shouldReconnect) {
                reconnectScheduled = true
                _state = ConnectionState.Reconnecting
            } else {
                _state = ConnectionState.Disconnected
            }
        }
        postMain { closeHandler?.invoke() }
        if (shouldReconnect) scheduleReconnect()
    }

    private fun shouldReconnectNow(): Boolean {
        val options = reconnectOptions ?: return false
        if (options.forever) return true
        return reconnectAttempt < options.maxAttempts
    }

    private fun scheduleReconnect() {
        val options = reconnectOptions ?: return
        val attempt = synchronized(gate) {
            val current = reconnectAttempt
            reconnectAttempt = current + 1
            current
        }
        val base = options.initialDelaySeconds * 1000.0
        val scaled = base * Math.pow(options.backoffMultiplier.toDouble(), attempt.toDouble())
        val max = options.maxDelaySeconds * 1000.0
        val delayMs = Math.min(scaled, max).toLong()

        postMain { onReconnecting?.invoke() }

        delay(delayMs) {
            val shouldConnect = synchronized(gate) {
                if (!_isClosed || _state == ConnectionState.Reconnecting) {
                    _isClosed = false
                    reconnectScheduled = false
                    true
                } else {
                    false
                }
            }
            if (shouldConnect) {
                val target = url ?: return@delay
                driver.connect(target)
            }
        }
    }

    /** Runs [block] after [ms] on the main thread, or inline when no looper exists. */
    private fun delay(ms: Long, block: () -> Unit) {
        val handler = mainHandler
        if (handler != null) handler.postDelayed(block, ms) else block()
    }

    /** Runs [block] on the main thread, or inline when no main looper exists. */
    private fun postMain(block: () -> Unit) {
        val handler = mainHandler
        if (handler != null) handler.post(block) else block()
    }

    /** Queues [data] for delivery. Returns false when closed or the queue is full. */
    fun send(data: ByteArray): Boolean {
        if (!isConnected) return false
        return driver.send(data)
    }

    /** Local endpoint of the socket, or an empty string when unavailable. */
    fun localAddr(): String = driver.localAddr

    /** Closes the connection with the normal closure code (1000). */
    fun close() = close(1000, "")

    /** Closes the connection with a custom [code] and [reason]. */
    fun close(code: Int, reason: String) {
        val wasClosed: Boolean
        synchronized(gate) {
            wasClosed = _isClosed
            _isClosed = true
            _state = ConnectionState.Disconnected
        }
        driver.close(code, reason)
        if (!wasClosed) postMain { closeHandler?.invoke() }
    }

    /** Drains up to 64 queued payloads. */
    fun tick() = tick(64)

    /** Drains at most [maxMessages] queued payloads. */
    fun tick(maxMessages: Int) {
        driver.tick(maxMessages)
    }
}