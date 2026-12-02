package com.magicws

import java.util.concurrent.ConcurrentHashMap

/**
 * Maps event names to handlers and does the FNV-1a hashing and framing for you.
 *
 * Registering the same name twice replaces the previous handler. Incoming
 * messages shorter than the 4-byte header are ignored.
 */
class ClientEvents(private val client: MagicClient) {

    private val handlers = ConcurrentHashMap<UInt, (ByteArray) -> Unit>()

    init {
        client.onMessage(::handleRawMessage)
    }

    /** Registers [handler] for [eventName], replacing any previous one. */
    fun on(eventName: String, handler: (ByteArray) -> Unit) {
        handlers[FNV1a.hash(eventName)] = handler
    }

    /** Encodes `[u32 BE id][payload]` for [eventName] and queues it. */
    fun emit(eventName: String, payload: ByteArray) {
        val hash = FNV1a.hash(eventName)
        val packet = ByteArray(Protocol.HeaderLen + payload.size)
        FNV1a.writeHeader(packet, hash, 0)
        System.arraycopy(payload, 0, packet, Protocol.HeaderLen, payload.size)
        client.send(packet)
    }

    private fun handleRawMessage(data: ByteArray) {
        if (data.size < Protocol.HeaderLen) return
        val hash = FNV1a.readHeader(data, 0)
        val handler = handlers[hash] ?: return
        val payload = data.copyOfRange(Protocol.HeaderLen, data.size)
        handler(payload)
    }
}