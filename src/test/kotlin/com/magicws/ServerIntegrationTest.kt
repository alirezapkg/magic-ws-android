package com.magicws

import com.magicws.driver.OkHttpWebSocketDriver
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * End-to-end test against a real MagicWS server.
 *
 * The test is skipped unless a server is listening on [HOST]:[PORT]. Start one
 * with `cargo run --example test_server` from the Rust repo, then run:
 *
 * ```
 * ./gradlew testDebugUnitTest --tests com.magicws.ServerIntegrationTest
 * ```
 */
class ServerIntegrationTest {

    private val host = "127.0.0.1"
    private val port = 8080

    private fun serverUp(): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, port), 300) }
        true
    } catch (t: Throwable) {
        false
    }

    private fun noProxyClient(): OkHttpWebSocketDriver =
        OkHttpWebSocketDriver(
            OkHttpClient.Builder().proxy(Proxy.NO_PROXY).build(),
        )

    @Test
    fun echoRoundTripAgainstRustServer() {
        assumeTrue("no server on $host:$port", serverUp())

        val client = MagicClient(noProxyClient())
        val events = ClientEvents(client)
        val latch = CountDownLatch(1)
        var echoed: ByteArray? = null
        events.on("echo") { payload ->
            echoed = payload
            latch.countDown()
        }

        client.connect("ws://$host:$port/ws")

        val deadline = System.currentTimeMillis() + 5_000
        while (!client.isConnected && System.currentTimeMillis() < deadline) {
            client.tick()
            Thread.sleep(10)
        }
        assertTrue("client did not connect", client.isConnected)

        events.emit("echo", "hello from android".toByteArray())

        val end = System.currentTimeMillis() + 5_000
        while (latch.count > 0 && System.currentTimeMillis() < end) {
            client.tick()
            Thread.sleep(10)
        }

        assertTrue("no echo within 5s", latch.await(1, TimeUnit.SECONDS))
        assertEquals("hello from android", String(echoed!!, Charsets.UTF_8))

        client.close()
    }
}