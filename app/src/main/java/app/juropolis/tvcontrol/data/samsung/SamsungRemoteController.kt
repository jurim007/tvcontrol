package app.juropolis.tvcontrol.data.samsung

import android.content.Context
import android.util.Log
import app.juropolis.tvcontrol.data.net.LanHttpClient
import app.juropolis.tvcontrol.data.net.LanRemoteController
import app.juropolis.tvcontrol.data.net.PinnedTrustManager
import app.juropolis.tvcontrol.data.net.SsdpDiscovery
import app.juropolis.tvcontrol.data.net.TvCommandException
import app.juropolis.tvcontrol.data.net.TvPairingRequiredException
import app.juropolis.tvcontrol.data.net.pinnedHttpClient
import app.juropolis.tvcontrol.data.protocol.TvRemoteProtocol
import app.juropolis.tvcontrol.domain.RemoteCommand
import app.juropolis.tvcontrol.domain.TvAppCatalog
import app.juropolis.tvcontrol.domain.TvDevice
import app.juropolis.tvcontrol.domain.TvInstalledApp
import app.juropolis.tvcontrol.domain.TvPlatform
import java.io.EOFException
import java.io.IOException
import app.juropolis.tvcontrol.data.net.TvUnreachableException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONException
import org.json.JSONObject

/** Controls Samsung Tizen TVs (2016 and later) over their WebSocket remote API. */
internal class SamsungRemoteController(context: Context) : LanRemoteController<SamsungRemoteController.SamsungSession>() {
    override val tag = "SamsungRemote"

    private val discovery = SsdpDiscovery(context, scope, SEARCH_TARGETS) { host, headers ->
        // Older, pre-Tizen Samsung TVs also answer; only Tizen TVs serve the v2 API. A TV that
        // names itself as Samsung but keeps that API closed is still listed if it takes remotes.
        val info = readDeviceInfo(host)
            ?: if (isSamsungReply(headers) && acceptsRemotes(host)) SamsungProtocol.DeviceInfo(null, emptyList(), null) else null
            ?: return@SsdpDiscovery null
        TvDevice(
            name = info.name ?: DEFAULT_NAME,
            host = host,
            port = TvDevice.SAMSUNG_PORT,
            platform = TvPlatform.SAMSUNG,
            macAddresses = info.macAddresses,
            deviceId = info.id,
        )
    }
    override val discoveredDevices: StateFlow<List<TvDevice>> = discovery.devices

    @Volatile
    private var pairingSocket: SamsungSocket? = null

    override fun startDiscovery() {
        discovery.start()
        setDiscovering(true)
    }

    override fun stopDiscovery() {
        discovery.stop()
        setDiscovering(false)
    }

    override fun supportedFeatures(device: TvDevice): Int = SUPPORTED_FEATURES

    override suspend fun pair(device: TvDevice, onPrompt: () -> Unit): TvDevice {
        // Optional: some models keep this closed but still accept remotes on 8002.
        val info = readDeviceInfo(device.host)
        val trustManager = PinnedTrustManager(expectedFingerprint = null)
        val socket = SamsungSocket(pinnedHttpClient(baseClient, trustManager), device.host, TvDevice.SAMSUNG_PORT, token = null)
        pairingSocket = socket
        try {
            socket.awaitOpen()
            onPrompt()
            val event = socket.awaitEvent(
                setOf(SamsungProtocol.EVENT_CONNECT, SamsungProtocol.EVENT_UNAUTHORIZED, SamsungProtocol.EVENT_TIMEOUT),
                PROMPT_TIMEOUT_MS,
            ) ?: throw IOException("The TV didn’t answer the connection request.")
            if (event.optString("event") != SamsungProtocol.EVENT_CONNECT) {
                throw TvCommandException("${device.name} declined the connection. Try again and choose Allow on the TV.")
            }
            return device.copy(
                name = info?.name ?: device.name,
                port = TvDevice.SAMSUNG_PORT,
                platform = TvPlatform.SAMSUNG,
                serverCertificateFingerprint = trustManager.receivedFingerprint
                    ?: throw IOException("The TV certificate was not received."),
                clientKey = SamsungProtocol.connectToken(event),
                macAddresses = info?.macAddresses.orEmpty().ifEmpty { device.macAddresses },
                deviceId = info?.id ?: device.deviceId,
            )
        } finally {
            socket.close()
            if (pairingSocket === socket) pairingSocket = null
        }
    }

    override fun cancelPairingConnection() {
        pairingSocket?.close()
        pairingSocket = null
    }

    override suspend fun openSession(device: TvDevice, onClosed: (SamsungSession, Throwable) -> Unit): SamsungSession {
        val client = pinnedHttpClient(baseClient, PinnedTrustManager(device.serverCertificateFingerprint))
        var session: SamsungSession? = null
        val socket = SamsungSocket(client, device.host, device.port, device.clientKey) { error ->
            session?.let { onClosed(it, error) }
        }
        try {
            socket.awaitOpen()
            val event = socket.awaitEvent(
                setOf(SamsungProtocol.EVENT_CONNECT, SamsungProtocol.EVENT_UNAUTHORIZED, SamsungProtocol.EVENT_TIMEOUT),
                CONNECT_TIMEOUT_MS,
            ) ?: throw IOException("The TV didn’t accept the connection.")
            when (event.optString("event")) {
                SamsungProtocol.EVENT_CONNECT -> Unit
                // A TV that asks again has forgotten this remote.
                else -> throw TvPairingRequiredException()
            }
            val apps = readInstalledApps(socket)
            return SamsungSession(device, socket, apps?.apps, apps?.types.orEmpty()).also { session = it }
        } catch (error: Exception) {
            socket.close()
            throw error
        }
    }

    private suspend fun readInstalledApps(socket: SamsungSocket): SamsungProtocol.InstalledApps? {
        socket.discard(SamsungProtocol.EVENT_INSTALLED_APPS)
        socket.send(SamsungProtocol.installedAppsRequest())
        val event = socket.awaitEvent(setOf(SamsungProtocol.EVENT_INSTALLED_APPS), APPS_TIMEOUT_MS) ?: return null
        return SamsungProtocol.parseInstalledApps(event)
    }

    override suspend fun isAlive(session: SamsungSession): Boolean {
        session.socket.discard(SamsungProtocol.EVENT_INSTALLED_APPS)
        session.socket.send(SamsungProtocol.installedAppsRequest())
        return session.socket.awaitEvent(setOf(SamsungProtocol.EVENT_INSTALLED_APPS), APPS_TIMEOUT_MS) != null
    }

    override fun canHold(command: RemoteCommand): Boolean =
        SamsungProtocol.keyName(command) != null && command != RemoteCommand.Power

    override suspend fun performHold(session: SamsungSession, command: RemoteCommand, down: Boolean): Boolean {
        val key = SamsungProtocol.keyName(command) ?: return false
        val action = if (down) SamsungProtocol.KeyAction.PRESS else SamsungProtocol.KeyAction.RELEASE
        session.socket.send(SamsungProtocol.key(key, action))
        return true
    }

    override suspend fun perform(session: SamsungSession, command: RemoteCommand) {
        val socket = session.socket
        when (command) {
            RemoteCommand.Power -> {
                socket.send(SamsungProtocol.key("KEY_POWER"))
                releaseAfterPowerOff(session)
            }
            is RemoteCommand.SendText -> sendText(session, command.text)
            is RemoteCommand.Enter -> if (socket.imeActive) {
                if (command.text.isNotBlank()) sendText(session, command.text)
                socket.send(SamsungProtocol.inputEnd())
                session.textAnnounced = false
            } else if (command.text.isNotBlank()) {
                throw TvCommandException(NO_TEXT_FIELD)
            } else {
                socket.send(SamsungProtocol.key("KEY_ENTER"))
            }
            RemoteCommand.Delete ->
                throw TvCommandException("Samsung TVs can’t delete text from the phone. Use the TV’s on-screen keyboard.")
            is RemoteCommand.LaunchApp -> launch(session, command.packageName)
            else -> {
                val key = SamsungProtocol.keyName(command) ?: throw TvCommandException("This TV does not support that remote command.")
                socket.send(SamsungProtocol.key(key))
            }
        }
    }

    private fun sendText(session: SamsungSession, text: String) {
        if (!session.socket.imeActive) throw TvCommandException(NO_TEXT_FIELD)
        if (!session.textAnnounced) {
            session.socket.send(SamsungProtocol.textReceived())
            session.textAnnounced = true
        }
        session.socket.send(SamsungProtocol.inputString(text))
    }

    /** Launches through the REST API first, as samsungtvws does, then over the WebSocket. */
    private fun launch(session: SamsungSession, shortcutId: String) {
        val appId = TvAppCatalog.resolveId(TvPlatform.SAMSUNG, shortcutId, session.installedApps)
        val launched = try {
            LanHttpClient.post(session.device.host, TvDevice.SAMSUNG_REST_PORT, "/api/v2/applications/$appId").isSuccessful
        } catch (error: IOException) {
            Log.d(tag, "REST launch of $appId failed", error)
            false
        }
        if (!launched) {
            if (session.installedApps != null && session.installedApps.none { it.id == appId }) {
                throw TvCommandException("That app isn’t installed on ${session.device.name}.")
            }
            session.socket.send(SamsungProtocol.launchApp(appId, session.appTypes[appId]))
        }
    }

    internal class SamsungSession(
        override val device: TvDevice,
        internal val socket: SamsungSocket,
        override val installedApps: List<TvInstalledApp>?,
        internal val appTypes: Map<String, Int>,
    ) : Session {
        @Volatile
        internal var textAnnounced = false

        override fun close() = socket.close()
    }

    /** The WebSocket to the TV's remote channel, with waiters for the events it sends. */
    internal class SamsungSocket(
        client: OkHttpClient,
        host: String,
        port: Int,
        token: String?,
        private val onClosed: (Throwable) -> Unit = {},
    ) {
        private val opened = CompletableDeferred<Unit>()
        private val closed = AtomicBoolean(false)
        private val waiters = mutableListOf<Pair<Set<String>, CompletableDeferred<JSONObject>>>()
        /** Events nobody was waiting for yet; the TV may answer before the wait starts. */
        private val unclaimed = ArrayDeque<JSONObject>()

        @Volatile
        var imeActive = false
            private set

        private val webSocket: WebSocket = client.newWebSocket(
            Request.Builder().url(SamsungProtocol.channelUrl(host, port, token)).build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    opened.complete(Unit)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val event = try {
                        JSONObject(text)
                    } catch (_: JSONException) {
                        return
                    }
                    when (event.optString("event")) {
                        SamsungProtocol.EVENT_IME_START -> imeActive = true
                        SamsungProtocol.EVENT_IME_END -> imeActive = false
                        SamsungProtocol.EVENT_ERROR -> Log.w(TAG, "TV error: ${event.optJSONObject("data")?.optString("message")}")
                    }
                    val name = event.optString("event")
                    val matched = synchronized(waiters) {
                        waiters.firstOrNull { (names, _) -> name in names }?.also { waiters.remove(it) } ?: run {
                            unclaimed.addLast(event)
                            if (unclaimed.size > MAX_UNCLAIMED) unclaimed.removeFirst()
                            null
                        }
                    }
                    matched?.second?.complete(event)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(NORMAL_CLOSURE, null)
                    fail(EOFException("The TV closed the connection."))
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    fail(EOFException("The TV closed the connection."))
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    fail(t)
                }
            },
        )

        suspend fun awaitOpen() {
            withTimeoutOrNull(OPEN_TIMEOUT_MS) { opened.await() }
                ?: throw TvUnreachableException().also { close() }
        }

        /** Waits for the next event named in [names], or returns null after [timeoutMs]. */
        suspend fun awaitEvent(names: Set<String>, timeoutMs: Long): JSONObject? {
            val waiter = CompletableDeferred<JSONObject>()
            synchronized(waiters) {
                val earlier = unclaimed.firstOrNull { it.optString("event") in names }
                if (earlier != null) {
                    unclaimed.remove(earlier)
                    return earlier
                }
                waiters += names to waiter
            }
            if (closed.get()) throw EOFException("The TV connection is closed.")
            return try {
                withTimeoutOrNull(timeoutMs) { waiter.await() }
            } finally {
                synchronized(waiters) { waiters.removeAll { it.second === waiter } }
            }
        }

        /** Forgets earlier events named [name], so the next wait sees only a new one. */
        fun discard(name: String) {
            synchronized(waiters) { unclaimed.removeAll { it.optString("event") == name } }
        }

        fun send(message: JSONObject) {
            if (closed.get() || !webSocket.send(message.toString())) throw IOException("The TV connection is closed.")
        }

        fun close() {
            if (closed.compareAndSet(false, true)) {
                webSocket.close(NORMAL_CLOSURE, null)
                failWaiters(EOFException("The TV connection is closed."))
            }
        }

        private fun fail(error: Throwable) {
            opened.completeExceptionally(error)
            if (closed.compareAndSet(false, true)) {
                failWaiters(error)
                onClosed(error)
            }
        }

        private fun failWaiters(error: Throwable) {
            val pending = synchronized(waiters) { waiters.toList().also { waiters.clear() } }
            pending.forEach { (_, waiter) -> waiter.completeExceptionally(error) }
        }

        private companion object {
            const val TAG = "SamsungSocket"
            const val NORMAL_CLOSURE = 1000
            const val OPEN_TIMEOUT_MS = 8_000L
            const val MAX_UNCLAIMED = 16
        }
    }

    internal companion object {
        /**
         * What Samsung TVs answer SSDP searches for. Not every model lists the remote receiver, so
         * this also asks for the TV agent and media renderer, as Home Assistant does; every reply is
         * then checked against the TV's own API, so other renderers on the network are skipped.
         */
        val SEARCH_TARGETS = listOf(
            "urn:samsung.com:device:RemoteControlReceiver:1",
            "urn:samsung.com:service:MainTVAgent2:1",
            "urn:schemas-upnp-org:service:RenderingControl:1",
        )
        private const val DEFAULT_NAME = "Samsung TV"
        private const val PROMPT_TIMEOUT_MS = 90_000L
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val APPS_TIMEOUT_MS = 5_000L
        private const val NO_TEXT_FIELD = "Select a text field on the TV first."

        const val SUPPORTED_FEATURES =
            TvRemoteProtocol.FEATURE_KEY or
                TvRemoteProtocol.FEATURE_IME or
                TvRemoteProtocol.FEATURE_POWER or
                TvRemoteProtocol.FEATURE_VOLUME or
                TvRemoteProtocol.FEATURE_APP_LINK

        private val baseClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.SECONDS)
                .pingInterval(15, TimeUnit.SECONDS)
                .build()
        }

        /** Whether an SSDP reply comes from a Samsung TV service rather than any media renderer. */
        internal fun isSamsungReply(headers: Map<String, String>): Boolean =
            listOf("ST", "USN", "SERVER").any { headers[it].orEmpty().contains("samsung", ignoreCase = true) }

        /** Whether the TV's remote port takes connections. */
        private fun acceptsRemotes(host: String): Boolean = try {
            Socket().use { it.connect(InetSocketAddress(host, TvDevice.SAMSUNG_PORT), 1_500); true }
        } catch (error: IOException) {
            false
        }

        /** For reading TV info over HTTPS: the TV's self-signed certificate is accepted, as nothing secret is sent. */
        private val infoClient: OkHttpClient by lazy {
            pinnedHttpClient(
                OkHttpClient.Builder()
                    .connectTimeout(3, TimeUnit.SECONDS)
                    .readTimeout(3, TimeUnit.SECONDS)
                    .callTimeout(4, TimeUnit.SECONDS)
                    .build(),
                PinnedTrustManager(expectedFingerprint = null),
            )
        }

        /**
         * Reads the TV's `/api/v2/` description; null when the address isn't a Tizen TV. Newer
         * models answer it only over HTTPS on 8002, older ones only over HTTP on 8001, so both are
         * tried, HTTPS first, as Home Assistant does.
         */
        fun readDeviceInfo(host: String): SamsungProtocol.DeviceInfo? =
            readDeviceInfoSecure(host) ?: readDeviceInfoPlain(host)

        private fun readDeviceInfoSecure(host: String): SamsungProtocol.DeviceInfo? = try {
            if (!LanHttpClient.isLocalAddress(InetAddress.getByName(host))) {
                null
            } else {
                val url = HttpUrl.Builder().scheme("https").host(host).port(TvDevice.SAMSUNG_PORT)
                    .addPathSegments("api/v2/").build()
                infoClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (response.isSuccessful) response.body?.string()?.let(SamsungProtocol::parseDeviceInfo) else null
                }
            }
        } catch (error: IOException) {
            null
        } catch (error: IllegalArgumentException) {
            null
        }

        private fun readDeviceInfoPlain(host: String): SamsungProtocol.DeviceInfo? = try {
            val response = LanHttpClient.get(host, TvDevice.SAMSUNG_REST_PORT, "/api/v2/", timeoutMs = 3_000)
            if (response.isSuccessful) SamsungProtocol.parseDeviceInfo(response.text) else null
        } catch (error: IOException) {
            null
        }
    }
}
