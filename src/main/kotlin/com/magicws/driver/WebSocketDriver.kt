package com.magicws.driver

/**
 * Transport abstraction behind [com.magicws.MagicClient].
 *
 * A driver owns the socket. Incoming payloads are queued by the driver and
 * delivered to [onMessage] only when [tick] is called, so handlers run on the
 * thread that drives the tick (the main thread on Android).
 */
interface WebSocketDriver {
    /** True while the socket is open. */
    val isConnected: Boolean

    /** Local endpoint of the socket, or an empty string when unavailable. */
    val localAddr: String

    /** Opens [url]. Implementations must fire [onOpen] once the socket is up. */
    fun connect(url: String)

    /** Queues [data] for delivery. Returns false when closed or the queue is full. */
    fun send(data: ByteArray): Boolean

    /** Closes the socket with a [code] and [reason]. */
    fun close(code: Int = 1000, reason: String = "")

    /** Drains at most [maxMessages] queued payloads, invoking [onMessage] for each. */
    fun tick(maxMessages: Int)

    /** Fired once the socket opens. */
    var onOpen: (() -> Unit)?

    /** Fired for each queued payload drained by [tick]. */
    var onMessage: ((ByteArray) -> Unit)?

    /** Fired once the socket closes (either side). */
    var onClose: (() -> Unit)?

    /** Fired on a transport error, with a human-readable message. */
    var onError: ((String) -> Unit)?
}