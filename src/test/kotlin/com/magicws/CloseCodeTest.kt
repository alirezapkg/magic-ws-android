package com.magicws

import org.junit.Assert.assertEquals
import org.junit.Test

class CloseCodeTest {

    @Test
    fun customCloseCodeAndReason() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        client.connect("ws://example/ws")

        client.close(4001, "bye")

        assertEquals(4001, driver.lastCloseCode)
        assertEquals("bye", driver.lastCloseReason)
    }

    @Test
    fun defaultCloseUses1000() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        client.connect("ws://example/ws")

        client.close()

        assertEquals(1000, driver.lastCloseCode)
    }
}