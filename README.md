# magic-ws-android

Android client for [magic-ws](https://github.com/alirezapkg/magic-ws), a
lightweight binary WebSocket framework for real-time games.

The wire format is deliberately tiny — a 32-bit event id (big-endian) followed
by an opaque payload, with a one-byte `0x01` version handshake right after the
WebSocket upgrade. Event ids are the 32-bit FNV-1a hash of an ASCII name, so
this client is wire-compatible with the Rust server and the Unity client.

```text
+----------------------+-------------------+
| event id (u32, BE)   | payload (n bytes) |
+----------------------+-------------------+
```

## Requirements

- **Kotlin**, `minSdk` **21**, `targetSdk` latest.
- One runtime dependency: `com.squareup.okhttp3:okhttp` (WebSocket built in).
- No `unsafe`/JNI.

## Install

Published on [JitPack](https://jitpack.io/#alirezapkg/magic-ws-android). Add the
JitPack repository to your root `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

Then add the dependency in `app/build.gradle.kts`:

```kotlin
implementation("com.github.alirezapkg:magic-ws-android:1.0.0")
```

For local development you can also include the module directly
(`includeBuild` / `implementation(project(":magic-ws-android"))`) or copy
`src/main/kotlin/com/magicws` into your project.

## Quick start

```kotlin
class ChatActivity : Activity() {
    private val client = MagicClient()
    private val events = ClientEvents(client)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        events.on("chat_message") { payload ->
            val text = String(payload, Charsets.UTF_8)
            runOnUiThread { /* update UI */ }
        }

        client.onConnected = { /* connected */ }
        client.onError = { message -> /* log */ }

        client.connect("ws://127.0.0.1:8080/ws")
    }

    override fun onDestroy() {
        client.close()
        super.onDestroy()
    }
}
```

Call `client.tick()` from the main thread (for example from a `Handler` posted
every frame, or `onResume`/`Choreographer`) to deliver queued messages:

```kotlin
client.tick()        // drains up to 64 messages
client.tick(10)      // drains at most 10 (bound frame time)
```

## API

### `MagicClient`

```kotlin
val state: ConnectionState          // Disconnected / Connecting / Connected / Reconnecting
val isConnected: Boolean            // socket open and not closed
val isClosed: Boolean               // Close() called or connection ended

fun connect(url: String, options: ReconnectOptions? = null)
fun reconnect()
fun close()                         // normal closure (1000)
fun close(code: Int, reason: String)
fun send(data: ByteArray): Boolean  // false when closed / queue full
fun onMessage(fn: (ByteArray) -> Unit)
fun onClose(fn: () -> Unit)
var onError: ((String) -> Unit)?
var onConnected: (() -> Unit)?
var onReconnecting: (() -> Unit)?
var onReconnected: (() -> Unit)?
fun localAddr(): String
fun tick()
fun tick(maxMessages: Int)
```

The client sends the one-byte protocol version (`0x01`) automatically as soon
as the socket opens, so you never touch the handshake.

### `ClientEvents`

```kotlin
val events = ClientEvents(client)
events.on("player_move") { payload -> /* ... */ }
events.emit("player_move", payload)
```

Registering the same name twice replaces the previous handler. Incoming
messages shorter than the 4-byte header are ignored.

### `ReconnectOptions`

```kotlin
client.connect("ws://127.0.0.1:8080/ws", ReconnectOptions().apply {
    maxAttempts = 5
    initialDelaySeconds = 0.5f
    maxDelaySeconds = 10f
    backoffMultiplier = 2f
    forever = false
})
```

`onReconnecting` fires before each retry, `onReconnected` once after a
successful reconnect.

### Raw ids

```kotlin
val id = FNV1a.hash("player_move")     // 0x4c7fd63c
val got = FNV1a.readHeader(buffer, 0)
FNV1a.writeHeader(buffer, id, 0)
```

### Custom driver

Pass any `WebSocketDriver` to `MagicClient(driver)` to plug in a custom
transport (the interface lives in `com.magicws.driver`).

## Protocol

| | This client | Rust server | Unity client |
|---|---|---|---|
| Version byte | `0x01` | `0x01` | `0x01` |
| Frame | `[u32 BE][payload]` | same | same |
| Hash | FNV-1a 32 | same | same |

## Testing

```bash
./gradlew test
```

Unit tests cover FNV-1a reference vectors, header round-trips, state
transitions, `tick` budgeting, concurrent `send`, auto-reconnect and custom
close codes.

## License

MIT — see [LICENSE](LICENSE).