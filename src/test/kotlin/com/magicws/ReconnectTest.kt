package com.magicws

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReconnectTest {

    @Test
    fun reconnectsAfterUnexpectedClose() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        var reconnected = 0
        client.onReconnected = { reconnected++ }
        client.connect(
            "ws://example/ws",
            ReconnectOptions().apply {
                maxAttempts = 3
                initialDelaySeconds = 0f
            },
        )
        assertTrue(client.isConnected)

        driver.emitClose()

        assertTrue(client.isConnected)
        assertEquals(1, reconnected)
    }

    @Test
    fun givesUpAfterMaxAttempts() {
        val driver = FakeWebSocketDriver().apply { autoOpen = false }
        val client = MagicClient(driver)
        var reconnected = 0
        client.onReconnected = { reconnected++ }
        client.connect(
            "ws://example/ws",
            ReconnectOptions().apply {
                maxAttempts = 2
                initialDelaySeconds = 0f
            },
        )

        repeat(3) { driver.emitClose() }

        assertEquals(0, reconnected)
        assertEquals(ConnectionState.Disconnected, client.state)
    }
}