package app.juropolis.tvcontrol.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import app.juropolis.tvcontrol.data.net.PinnedTrustManager
import app.juropolis.tvcontrol.data.net.SsdpDiscovery
import app.juropolis.tvcontrol.data.roku.RokuProtocol
import app.juropolis.tvcontrol.data.roku.RokuRemoteController
import app.juropolis.tvcontrol.data.samsung.SamsungRemoteController
import app.juropolis.tvcontrol.domain.TvDevice
import app.juropolis.tvcontrol.domain.TvPlatform
import app.juropolis.tvcontrol.domain.normalizeDeviceId
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Searches the local network once for TVs of one platform and reports each with its stable
 * identity, so a saved TV that changed IP address can be found again. It runs its own short
 * search and never touches the controllers' discovery or connection state. Everything it opens
 * is closed when the search ends or is cancelled.
 */
internal class TvRelocator(context: Context) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(NsdManager::class.java)

    /**
     * Searches for TVs of [platform] for up to [durationMs]. An Android TV search ends as soon as a
     * TV matching [isTarget] answers, so a TV that only changed address reconnects within a second.
     */
    suspend fun scan(
        platform: TvPlatform,
        durationMs: Long = SCAN_MS,
        isTarget: (TvDevice) -> Boolean = { false },
    ): List<TvDevice> = withContext(Dispatchers.IO) {
        when (platform) {
            TvPlatform.ANDROID_TV -> scanAndroidTv(durationMs, isTarget)
            TvPlatform.WEBOS -> ssdp(WEBOS_TARGET, durationMs) { host, headers ->
                TvDevice(name = host, host = host, port = TvDevice.WEBOS_PORT, platform = TvPlatform.WEBOS,
                    deviceId = normalizeDeviceId(headers["USN"]))
            }
            TvPlatform.SAMSUNG -> ssdp(SamsungRemoteController.SEARCH_TARGETS, durationMs) { host, _ ->
                SamsungRemoteController.readDeviceInfo(host)?.let { info ->
                    TvDevice(name = host, host = host, port = TvDevice.SAMSUNG_PORT, platform = TvPlatform.SAMSUNG,
                        deviceId = info.id)
                }
            }
            TvPlatform.ROKU -> ssdp(RokuProtocol.SEARCH_TARGET, durationMs) { host, _ ->
                RokuRemoteController.readDeviceInfo(host)?.let { info ->
                    TvDevice(name = host, host = host, port = TvDevice.ROKU_PORT, platform = TvPlatform.ROKU,
                        deviceId = info.serial)
                }
            }
        }
    }

    private suspend fun ssdp(
        target: String,
        durationMs: Long,
        resolve: (String, Map<String, String>) -> TvDevice?,
    ): List<TvDevice> = ssdp(listOf(target), durationMs, resolve)

    private suspend fun ssdp(
        targets: List<String>,
        durationMs: Long,
        resolve: (String, Map<String, String>) -> TvDevice?,
    ): List<TvDevice> = coroutineScope {
        val discovery = SsdpDiscovery(appContext, this, targets, resolve)
        discovery.start()
        try {
            delay(durationMs)
        } finally {
            discovery.stop()
        }
        discovery.devices.value
    }

    /**
     * mDNS finds Android TVs; a short TLS handshake reads each one's certificate fingerprint. Each
     * TV is checked as soon as it's found, one at a time as older Android versions require.
     */
    private suspend fun scanAndroidTv(durationMs: Long, isTarget: (TvDevice) -> Boolean): List<TvDevice> {
        val manager = nsdManager ?: return emptyList()
        val found = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                found.trySend(serviceInfo)
            }
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        try {
            manager.discoverServices(ANDROID_TV_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (error: RuntimeException) {
            Log.w(TAG, "Android TV search could not start", error)
            return emptyList()
        }
        val devices = mutableListOf<TvDevice>()
        val seenNames = mutableSetOf<String>()
        val seenAddresses = mutableSetOf<Pair<String, Int>>()
        suspend fun check(service: NsdServiceInfo): Boolean {
            if (!seenNames.add(service.serviceName)) return false
            val address = resolve(manager, service) ?: return false
            if (!seenAddresses.add(address)) return false
            val (host, port) = address
            val fingerprint = probeFingerprint(host, port) ?: return false
            val device = TvDevice(name = host, host = host, port = port, serverCertificateFingerprint = fingerprint)
            devices += device
            return isTarget(device)
        }
        try {
            val matched = withTimeoutOrNull(durationMs) {
                for (service in found) if (check(service)) return@withTimeoutOrNull true
                false
            } ?: false
            if (!matched) {
                // TVs that answered near the end of the search are still checked.
                while (true) {
                    val service = found.tryReceive().getOrNull() ?: break
                    if (check(service)) break
                }
            }
        } finally {
            try {
                manager.stopServiceDiscovery(listener)
            } catch (_: RuntimeException) {
                // Already stopped.
            }
            found.close()
        }
        return devices
    }

    @Suppress("DEPRECATION")
    private suspend fun resolve(manager: NsdManager, service: NsdServiceInfo): Pair<String, Int>? =
        withTimeoutOrNull(RESOLVE_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                try {
                    manager.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                            if (continuation.isActive) continuation.resume(null)
                        }

                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            val host = resolved.host?.hostAddress
                            if (continuation.isActive) {
                                continuation.resume(host?.takeIf { resolved.port > 0 }?.let { it to resolved.port })
                            }
                        }
                    })
                } catch (error: RuntimeException) {
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        }

    companion object {
        private const val TAG = "TvRelocator"
        const val SCAN_MS = 5_000L
        private const val RESOLVE_TIMEOUT_MS = 2_500L
        private const val PROBE_TIMEOUT_MS = 2_500
        private const val ANDROID_TV_TYPE = "_androidtvremote2._tcp."
        private const val WEBOS_TARGET = "urn:lge-com:service:webos-second-screen:1"

        /**
         * Reads the certificate an Android TV presents on [port]. The fingerprint is recorded as
         * soon as the TV sends its certificate, even if the handshake then stops; nothing is sent.
         */
        fun probeFingerprint(host: String, port: Int): String? {
            val trustManager = PinnedTrustManager(expectedFingerprint = null)
            return try {
                val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), SecureRandom()) }
                Socket().use { plain ->
                    plain.connect(InetSocketAddress(host, port), PROBE_TIMEOUT_MS)
                    plain.soTimeout = PROBE_TIMEOUT_MS
                    (context.socketFactory.createSocket(plain, host, port, true) as SSLSocket).use { it.startHandshake() }
                }
                trustManager.receivedFingerprint
            } catch (error: Exception) {
                trustManager.receivedFingerprint
            }
        }
    }
}
