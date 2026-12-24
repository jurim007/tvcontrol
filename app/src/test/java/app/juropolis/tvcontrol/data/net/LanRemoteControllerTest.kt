package app.juropolis.tvcontrol.data.net

import app.juropolis.tvcontrol.domain.RemoteCommand
import app.juropolis.tvcontrol.domain.TvConnectionPhase
import app.juropolis.tvcontrol.domain.TvDevice
import app.juropolis.tvcontrol.domain.TvInstalledApp
import app.juropolis.tvcontrol.domain.TvPlatform
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LanRemoteControllerTest {
    private val tv = TvDevice("Bedroom", "192.168.1.30", platform = TvPlatform.SAMSUNG)
    private val remote = FakeRemote()

    @After
    fun close() = remote.close()

    @Test
    fun arrowsPressedWhileReconnectingReachTheTv() {
        val notices = pressWhileReconnecting { startHolding(RemoteCommand.Up, holdId = 1); stopHolding(holdId = 1) }
        assertEquals(RemoteCommand.Up, remote.pressed.poll(5, TimeUnit.SECONDS))
        assertEquals(emptyList<String>(), notices)
    }

    @Test
    fun buttonsPressedWhileReconnectingReachTheTv() {
        val notices = pressWhileReconnecting { send(RemoteCommand.Mute) }
        assertEquals(RemoteCommand.Mute, remote.pressed.poll(5, TimeUnit.SECONDS))
        assertEquals(emptyList<String>(), notices)
    }

    @Test
    fun aTvTurnedOffFromTheAppIsRememberedAsOff() = runBlocking {
        remote.connect(tv)
        assertNull(remote.connectionState.value.turnedOffAt)
        remote.send(RemoteCommand.Power)
        val off = withTimeout(5_000) { remote.connectionState.first { it.phase == TvConnectionPhase.DISCONNECTED } }
        assertEquals(tv, off.device)
        assertNotNull(off.turnedOffAt)
    }

    /** Drops the connection, runs [press], then lets it reconnect. Returns the notices shown meanwhile. */
    private fun pressWhileReconnecting(press: FakeRemote.() -> Unit): List<String> = runBlocking {
        val notices = CopyOnWriteArrayList<String>()
        val collector = launch(Dispatchers.Unconfined) { remote.messages.collect(notices::add) }
        remote.connect(tv)
        remote.reachable.value = false
        remote.drop()
        remote.press()
        remote.reachable.value = true
        withTimeout(5_000) { remote.connectionState.first { it.phase == TvConnectionPhase.CONNECTED } }
        collector.cancel()
        notices
    }

    private class FakeSession(override val device: TvDevice) : LanRemoteController.Session {
        override val installedApps: List<TvInstalledApp>? = null
        override fun close() = Unit
    }

    private class FakeRemote : LanRemoteController<FakeSession>() {
        val pressed = LinkedBlockingQueue<RemoteCommand>()
        val reachable = MutableStateFlow(true)
        private var current: FakeSession? = null

        fun drop() = handleSessionClosed(checkNotNull(current), IOException("Connection reset"))

        override val tag = "FakeRemote"
        override val discoveredDevices = MutableStateFlow(emptyList<TvDevice>())
        override fun startDiscovery() = Unit
        override fun stopDiscovery() = Unit
        override fun supportedFeatures(device: TvDevice) = 0
        override suspend fun openSession(device: TvDevice, onClosed: (FakeSession, Throwable) -> Unit): FakeSession {
            reachable.first { it }
            return FakeSession(device).also { current = it }
        }
        override suspend fun pair(device: TvDevice, onPrompt: () -> Unit) = device
        override fun cancelPairingConnection() = Unit
        override suspend fun perform(session: FakeSession, command: RemoteCommand) {
            if (command == RemoteCommand.Power) releaseAfterPowerOff(session) else pressed += command
        }
        override suspend fun performHold(session: FakeSession, command: RemoteCommand, down: Boolean) = false
        override fun canHold(command: RemoteCommand) = command == RemoteCommand.Up
        override suspend fun isAlive(session: FakeSession) = true
    }
}
