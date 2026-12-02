package com.magicws

import org.junit.Assert.assertEquals
import org.junit.Test

class Fnv1aTest {

    @Test
    fun referenceVectors() {
        assertEquals(0x811c9dc5u.toLong(), FNV1a.hash("").toLong())
        assertEquals(0xe40c292cu.toLong(), FNV1a.hash("a").toLong())
        assertEquals(0xbf9cf968u.toLong(), FNV1a.hash("foobar").toLong())
        assertEquals(0x4c7fd63cu.toLong(), FNV1a.hash("player_move").toLong())
        assertEquals(0x7805ec3bu.toLong(), FNV1a.hash("chat_message").toLong())
    }

    @Test
    fun headerRoundTrip() {
        val buffer = ByteArray(Protocol.HeaderLen)
        FNV1a.writeHeader(buffer, 0xdeadbeefu)
        assertEquals(0xdeadbeefu.toLong(), FNV1a.readHeader(buffer).toLong())
    }

    @Test
    fun headerRoundTripAtOffset() {
        val buffer = ByteArray(8)
        FNV1a.writeHeader(buffer, 0x01020304u, offset = 4)
        assertEquals(0x01020304u.toLong(), FNV1a.readHeader(buffer, offset = 4).toLong())
    }

    @Test
    fun protocolConstants() {
        assertEquals(1, Protocol.Version.toInt())
        assertEquals(4, Protocol.HeaderLen)
    }
}