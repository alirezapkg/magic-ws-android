package com.magicws

/**
 * Wire-protocol constants shared by every MagicWS implementation.
 *
 * The wire format is deliberately tiny: a 32-bit event id (big-endian) followed
 * by an opaque payload. The version byte is sent once, right after the
 * WebSocket upgrade.
 */
object Protocol {
    /** Protocol version understood by this client. Sent as a single byte. */
    const val Version: Byte = 1

    /** Size of the event-id prefix in bytes. */
    const val HeaderLen: Int = 4
}