package com.magicws

import org.junit.Assert.assertEquals
import org.junit.Test

class ClientEventsTest {

    private fun frame(eventName: String, payload: ByteArray): ByteArray {
        val packet = ByteArray(4 + payload.size)
        FNV1a.writeHeader(packet, FNV1a.hash(eventName))
        System.arraycopy(payload, 0, packet, 4, payload.size)
        return packet
    }

    @Test
    fun onReceivesPayloadWithHeaderStripped() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        val events = ClientEvents(client)

        var received: ByteArray? = null
        events.on("chat_message") { received = it }

        driver.enqueue(frame("chat_message", "hello".toByteArray()))
        client.tick(10)

        assertEquals("hello", String(received!!))
    }

    @Test
    fun shortMessageIsIgnored() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        val events = ClientEvents(client)

        var called = false
        events.on("chat_message") { called = true }

        driver.enqueue(byteArrayOf(0, 0, 0))
        client.tick(10)

        assertEquals(false, called)
    }

    @Test
    fun emitBuildsWellFormedFrame() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        val events = ClientEvents(client)
        client.connect("ws://example/ws")

        events.emit("chat_message", "hi".toByteArray())

        val sent = driver.sent.last()
        assertEquals(0x7805ec3bu.toLong(), FNV1a.readHeader(sent).toLong())
        assertEquals("hi", String(sent.copyOfRange(4, sent.size)))
    }

    @Test
    fun reRegisteringReplacesHandler() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        val events = ClientEvents(client)

        var first = 0
        var second = 0
        events.on("ping") { first++ }
        events.on("ping") { second++ }

        driver.enqueue(frame("ping", ByteArray(0)))
        client.tick(10)

        assertEquals(0, first)
        assertEquals(1, second)
    }

    @Test
    fun tickBudgetLimitsHandlersPerCall() {
        val driver = FakeWebSocketDriver()
        val client = MagicClient(driver)
        val events = ClientEvents(client)
        var count = 0
        events.on("x") { count++ }

        val frame = frame("x", ByteArray(0))
        repeat(200) { driver.enqueue(frame) }

        client.tick(10)
        assertEquals(10, count)

        client.tick()
        assertEquals(10 + 64, count)
    }
}