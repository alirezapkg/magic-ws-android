package com.magicws

/**
 * 32-bit FNV-1a hashing and the 4-byte big-endian frame header helpers.
 *
 * The hash must keep producing the same values as the Rust and Unity clients so
 * that event names map to identical ids on every platform. Names are ASCII in
 * practice, so iterating the UTF-16 code units (as the Unity client does) and
 * iterating the bytes (as the Rust client does) agree bit for bit.
 */
object FNV1a {
    private const val OffsetBasis: UInt = 2166136261u // 0x811c9dc5
    private const val Prime: UInt = 16777619u // 0x01000193

    /** Hashes [name] with 32-bit FNV-1a. */
    fun hash(name: String): UInt {
        var hash = OffsetBasis
        for (ch in name) {
            hash = hash xor ch.code.toUInt()
            hash *= Prime
        }
        return hash
    }

    /** Reads the 4-byte big-endian event id at [offset]. */
    fun readHeader(buffer: ByteArray, offset: Int = 0): UInt {
        return ((buffer[offset].toUInt() and 0xFFu) shl 24) or
            ((buffer[offset + 1].toUInt() and 0xFFu) shl 16) or
            ((buffer[offset + 2].toUInt() and 0xFFu) shl 8) or
            (buffer[offset + 3].toUInt() and 0xFFu)
    }

    /** Writes [hash] as a 4-byte big-endian value at [offset]. */
    fun writeHeader(buffer: ByteArray, hash: UInt, offset: Int = 0) {
        buffer[offset] = (hash shr 24).toByte()
        buffer[offset + 1] = (hash shr 16).toByte()
        buffer[offset + 2] = (hash shr 8).toByte()
        buffer[offset + 3] = hash.toByte()
    }
}