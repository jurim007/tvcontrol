package app.juropolis.tvcontrol.ui

import app.juropolis.tvcontrol.data.net.actionFailureMessage
import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.juropolis.tvcontrol.data.AppShortcutPreferences
import app.juropolis.tvcontrol.data.TvRemoteRouter
import app.juropolis.tvcontrol.data.net.KnockResult
import app.juropolis.tvcontrol.data.net.OffTvWatch
import app.juropolis.tvcontrol.data.net.knock
import app.juropolis.tvcontrol.domain.PressAndHoldController
import app.juropolis.tvcontrol.domain.RemoteCommand
import app.juropolis.tvcontrol.domain.RemoteOption
import app.juropolis.tvcontrol.data.protocol.TvRemoteProtocol
import app.juropolis.tvcontrol.domain.TvAppCatalog
import app.juropolis.tvcontrol.domain.TvAppShortcut
import app.juropolis.tvcontrol.domain.TvConnectionPhase
import app.juropolis.tvcontrol.domain.TvConnectionState
import app.juropolis.tvcontrol.domain.TvDevice
import app.juropolis.tvcontrol.domain.TvPlatform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class RemoteViewModel(application: Application) : AndroidViewModel(application) {
    private val remoteController = TvRemoteRouter(application)
    private val pressAndHoldController =
        PressAndHoldController(remoteController)
    private val shortcutPreferences = AppShortcutPreferences(application)
    private val operationMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    private var voiceJob: Job? = null
    private var connectJob: Job? = null
    private var pairingJob: Job? = null
    private var returnJob: Job? = null
    /** The unreachable TV that Power is waking right now. */
    private var turningOn: TvDevice? = null
    private val offTvWatch = OffTvWatch()
    private var livenessJob: Job? = null
    @Volatile private var inBackground = false
    private var stopRecording: CompletableDeferred<Unit>? = null
    private val mutableVoiceState = MutableStateFlow(VoiceState.IDLE)
    internal val voiceState = mutableVoiceState.asStateFlow()

    internal val remoteLayout = shortcutPreferences.remoteLayout.stateIn(
        viewModelScope, SharingStarted.Eagerly, null,
    )
    val discoveredDevices = remoteController.discoveredDevices
    val connectionState = remoteController.connectionState
    val textBox = remoteController.textBox
    val tclInputsTvIds = shortcutPreferences.tclInputsTvIds.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptySet(),
    )
    val messages = merge(remoteController.messages, operationMessages)

    init {
        viewModelScope.launch {
            selectedSavedTv()?.let(::connect)
        }
        viewModelScope.launch {
            connectionState.collect { state ->
                saveDetectedShortcuts(state)
                saveDetectedGoogleTv(state)
                saveDetectedVoice(state)
            }
        }
    }

    /** The shortcuts "Restore defaults" uses for a TV, detected from its apps when possible. */
    internal fun defaultShortcuts(device: TvDevice?, state: TvConnectionState): List<TvAppShortcut> =
        TvAppCatalog.defaultShortcuts(
            device?.platform ?: TvPlatform.ANDROID_TV,
            state.installedApps?.takeIf { state.device?.id == device?.id },
        )

    /** Remembers whether a connected Android-based TV is Google TV, for its badge. */
    private suspend fun saveDetectedGoogleTv(state: TvConnectionState) {
        val device = state.device ?: return
        val googleTv = state.detectedGoogleTv ?: return
        if (device.platform != TvPlatform.ANDROID_TV) return
        try {
            shortcutPreferences.setGoogleTv(device.id, googleTv)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not save the TV type", error)
        }
    }

    /** Remembers whether a connected Android-based TV takes voice search, to show or hide the microphone. */
    private suspend fun saveDetectedVoice(state: TvConnectionState) {
        val device = state.device ?: return
        if (state.phase != TvConnectionPhase.CONNECTED || device.platform != TvPlatform.ANDROID_TV) return
        val hasVoice = state.supportedFeatures and TvRemoteProtocol.VOICE_FEATURES == TvRemoteProtocol.VOICE_FEATURES
        try {
            shortcutPreferences.setHasVoice(device.id, hasVoice)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not save voice support", error)
        }
    }

    /** Gives a newly connected TV that lists its apps shortcuts for the apps it actually has. */
    private suspend fun saveDetectedShortcuts(state: TvConnectionState) {
        val device = state.device ?: return
        if (state.phase != TvConnectionPhase.CONNECTED || device.platform == TvPlatform.ANDROID_TV) return
        if (state.installedApps == null) return
        try {
            if (!shortcutPreferences.hasSavedShortcuts(device.id)) {
                shortcutPreferences.saveShortcuts(device.id, defaultShortcuts(device, state))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            reportFailure("Could not save the TV’s app shortcuts", error)
        }
    }

    /** Explains why the Type box didn't open: typing needs a connected TV. */
    fun typingNeedsConnection() {
        operationMessages.tryEmit("No TV connected\nConnect to your TV first, then tap Type to type on it.")
    }

    fun send(command: RemoteCommand) {
        val state = connectionState.value
        val device = state.device
        // Already turning this TV on: another Power would turn it straight off again.
        if (command == RemoteCommand.Power && device != null && device.id == turningOn?.id) return
        if (command == RemoteCommand.Power && device?.platform == TvPlatform.ANDROID_TV &&
            state.phase == TvConnectionPhase.ERROR && !state.needsPairing
        ) {
            wakeAndTurnOn(device)
            return
        }
        val tvCommand = if (command == RemoteCommand.Source && device?.platform == TvPlatform.ANDROID_TV &&
            device.id in tclInputsTvIds.value
        ) {
            RemoteCommand.LaunchApp("com.tcl.suspension")
        } else {
            command
        }
        remoteController.send(tvCommand)
    }

    /**
     * Power on a Google TV that couldn't be reached, usually one in deep sleep (network standby):
     * the search for it wakes its network for a few seconds, which is enough to connect and send
     * Power. A TV with network standby off stays unreachable and the usual error shows.
     */
    private fun wakeAndTurnOn(device: TvDevice) {
        cancelRelocation()
        turningOn = device
        connectJob = viewModelScope.launch {
            try {
                val connected = remoteController.connectOrRelocate(
                    device,
                    maySearch = { !inBackground },
                    ignoreCooldown = true,
                ) { moved -> shortcutPreferences.relocateTv(device, moved) }
                rememberIdentity(connected)
                if (connectionState.value.tvAwake == false) remoteController.send(RemoteCommand.Power)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (connectionState.value.phase != TvConnectionPhase.ERROR) {
                    reportFailure("Could not connect to the TV", error)
                }
            } finally {
                if (turningOn === device) turningOn = null
            }
        }
    }

    fun setTclInputsEnabled(deviceId: String, enabled: Boolean) {
        viewModelScope.launch {
            try {
                shortcutPreferences.setTclInputsEnabled(deviceId, enabled)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportFailure("Could not save the Source setting", error)
            }
        }
    }

    fun saveShortcuts(tvId: String?, shortcuts: List<TvAppShortcut>) {
        viewModelScope.launch {
            try {
                shortcutPreferences.saveShortcuts(tvId, shortcuts)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportFailure("Could not save TV app shortcuts", error)
            }
        }
    }

    fun setTouchpadEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                shortcutPreferences.setTouchpadEnabled(enabled)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportFailure("Could not save the remote setting", error)
            }
        }
    }

    fun setRemoteOption(option: RemoteOption, enabled: Boolean) {
        viewModelScope.launch {
            try {
                shortcutPreferences.setRemoteOption(option, enabled)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportFailure("Could not save the remote setting", error)
            }
        }
    }

    fun restoreRemoteDefaults(tvId: String?) {
        viewModelScope.launch {
            try {
                shortcutPreferences.restoreRemoteDefaults(tvId)
                saveDetectedShortcuts(connectionState.value)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportFailure("Could not restore remote defaults", error)
            }
        }
    }

    fun canUsePhoneVolume(): Boolean {
        val state = connectionState.value
        val required = TvRemoteProtocol.FEATURE_KEY or TvRemoteProtocol.FEATURE_VOLUME
        return RemoteOption.PHONE_VOLUME in remoteLayout.value?.options.orEmpty() &&
            state.phase == TvConnectionPhase.CONNECTED &&
            state.supportedFeatures and required == required
    }

    fun startVoice() {
        if (voiceJob?.isCompleted == false || RemoteOption.MICROPHONE !in remoteLayout.value?.options.orEmpty()) return
        val stop = CompletableDeferred<Unit>()
        stopRecording = stop
        mutableVoiceState.value = VoiceState.STARTING
        voiceJob = viewModelScope.launch {
            try {
                pressAndHoldController.stop()
                remoteController.sendMicrophoneAudio(
                    stop,
                    onListening = { mutableVoiceState.value = VoiceState.LISTENING },
                    onFinishing = { mutableVoiceState.value = VoiceState.FINISHING },
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportFailure("Microphone unavailable", error)
            } finally {
                stopRecording = null
                mutableVoiceState.value = VoiceState.IDLE
            }
        }
    }

    fun stopVoice() {
        stopRecording?.complete(Unit)
    }

    fun cancelVoice() {
        voiceJob?.cancel()
    }

    fun microphonePermissionDenied() {
        operationMessages.tryEmit("Allow microphone access to use voice search.")
    }

    /** Restores the connection right away when the app returns from the background. */
    fun onAppForeground() {
        inBackground = false
        startLivenessChecks()
        viewModelScope.launch {
            val state = connectionState.value
            if (state.phase == TvConnectionPhase.ERROR && !state.needsPairing) {
                // Reconnecting gave up while the phone was locked; try the selected TV again now.
                selectedSavedTv()?.let(::connect)
            } else if (state.turnedOffAt != null) {
                // Turned off from the app; its own remote may have turned it back on since.
                val hasShutDown = SystemClock.elapsedRealtime() - state.turnedOffAt >= SHUTDOWN_MS
                if (hasShutDown) connectIfStillOff(state) { it }
            } else {
                remoteController.checkConnection()
            }
        }
    }

    /** Connects to the TV in [state], which was turned off from the app, if it answers and [isBackOn] agrees. */
    private suspend fun connectIfStillOff(state: TvConnectionState, isBackOn: (answersAsOn: Boolean) -> Boolean) {
        val device = state.device ?: return
        if (isBackOn(remoteController.answersAsOn(device)) && connectionState.value == state) connect(device)
    }

    private suspend fun selectedSavedTv(): TvDevice? {
        val selectedId = shortcutPreferences.selectedTvId.first()
        return shortcutPreferences.savedTvs.first().firstOrNull { it.id == selectedId }
    }

    fun startHolding(command: RemoteCommand) {
        pressAndHoldController.start(command)
    }

    fun stopHolding() {
        pressAndHoldController.stop()
    }

    fun startDiscovery() {
        returnJob?.cancel()
        remoteController.startDiscovery()
    }

    fun stopDiscovery() {
        remoteController.stopDiscovery()
    }

    fun beginPairing(device: TvDevice) {
        cancelRelocation()
        returnJob?.cancel()
        pairingJob = viewModelScope.launch {
            try {
                // webOS and Samsung TVs approve the connection on screen, and Roku needs no pairing.
                remoteController.beginPairing(device)?.let(::connectPaired)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (connectionState.value.phase != TvConnectionPhase.ERROR) {
                    reportFailure("Could not start TV pairing", error)
                }
            }
        }
    }

    fun completePairing(pin: String, deviceName: String) {
        viewModelScope.launch {
            try {
                connectPaired(remoteController.completePairing(pin, deviceName))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (connectionState.value.phase != TvConnectionPhase.ERROR) {
                    reportFailure("Could not pair with the TV", error)
                }
            }
        }
    }

    /** Saves a newly paired TV and connects to it; giving up on pairing no longer stops this. */
    private fun connectPaired(device: TvDevice) {
        connectJob = viewModelScope.launch {
            try {
                shortcutPreferences.saveTv(device)
                remoteController.connect(device)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (connectionState.value.phase != TvConnectionPhase.ERROR) {
                    reportFailure("Could not save or connect to the TV", error)
                }
            }
        }
    }

    fun cancelPairing() {
        pairingJob?.cancel()
        viewModelScope.launch {
            remoteController.cancelPendingPairing()
        }
    }

    /**
     * Goes back to the selected TV when the connection window closes without a new one: searching
     * and pairing let go of the TV that was there before.
     */
    fun onConnectionWindowClosed() {
        returnJob = viewModelScope.launch {
            connectJob?.join()
            val selected = selectedSavedTv() ?: return@launch
            if (connectionState.value.lost(selected)) connect(selected)
        }
    }

    fun connect(device: TvDevice) {
        // A search for a TV that moved is abandoned once another connection is asked for.
        cancelRelocation()
        connectJob = viewModelScope.launch {
            try {
                if (shortcutPreferences.selectTv(device.id)) {
                    val connected = remoteController.connectOrRelocate(device, maySearch = { !inBackground }) { moved ->
                        shortcutPreferences.relocateTv(device, moved)
                    }
                    rememberIdentity(connected)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (connectionState.value.phase != TvConnectionPhase.ERROR) {
                    reportFailure("Could not connect to the TV", error)
                }
            }
        }
    }

    /** Stops any search for a TV that moved; none starts again until the app returns. */
    fun onAppBackground() {
        inBackground = true
        livenessJob?.cancel()
        livenessJob = null
        cancelRelocation()
    }

    /**
     * While the app is open, checks now and then that a connected TV still answers, so the status
     * dot stops showing green soon after a TV drops off the network, for example when it sleeps
     * with network standby off. Each check is a quick request on the local network. A TV that
     * couldn't be reached is knocked on instead, so it connects once it's turned back on.
     */
    private fun startLivenessChecks() {
        livenessJob?.cancel()
        livenessJob = viewModelScope.launch {
            while (true) {
                delay(LIVENESS_INTERVAL_MS)
                val state = connectionState.value
                // Turned off from the app: notice when its own remote turns it back on.
                if (state.turnedOffAt != null) connectIfStillOff(state, offTvWatch::isBackOn) else offTvWatch.reset()
                // Samsung's connection already pings the TV every 15 seconds on its own, and its
                // check here would ask for the whole app list each time.
                if (state.phase == TvConnectionPhase.CONNECTED && state.device?.platform != TvPlatform.SAMSUNG) {
                    remoteController.checkConnection()
                }
                // A TV that couldn't be reached gets a knock, which doesn't wake a sleeping TV,
                // so the dot turns green soon after it's turned on with its own remote.
                if (state.phase == TvConnectionPhase.ERROR && !state.needsPairing && !remoteController.isRelocating) {
                    val device = state.device ?: continue
                    if (knock(device.host, device.port) == KnockResult.ANSWERED && connectionState.value.phase == TvConnectionPhase.ERROR) {
                        connect(device)
                    }
                }
            }
        }
    }

    /** Stops searching for a TV that moved. */
    private fun cancelRelocation() {
        if (remoteController.isRelocating) connectJob?.cancel()
    }

    /** Fills in the stable identifier of a TV saved before it was recorded, after it connects. */
    private suspend fun rememberIdentity(device: TvDevice) {
        if (device.stableId != null || connectionState.value.phase != TvConnectionPhase.CONNECTED) return
        try {
            remoteController.identify(device)?.let { shortcutPreferences.setDeviceId(device.id, it) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not read the TV's identifier", error)
        }
    }

    fun renameTv(deviceId: String, name: String) {
        viewModelScope.launch {
            try {
                shortcutPreferences.renameTv(deviceId, name)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportFailure("Could not rename the TV", error)
            }
        }
    }

    fun removeTv(deviceId: String) {
        viewModelScope.launch {
            try {
                shortcutPreferences.removeTv(deviceId)
                if (connectionState.value.device?.id == deviceId) {
                    remoteController.disconnect()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reportFailure("Could not remove the saved TV", error)
            }
        }
    }

    private fun reportFailure(action: String, error: Exception) {
        Log.e(TAG, action, error)
        operationMessages.tryEmit(actionFailureMessage(action, error))
    }

    override fun onCleared() {
        pressAndHoldController.stop()
        remoteController.close()
        super.onCleared()
    }

    private companion object {
        const val TAG = "TVControl"
        const val LIVENESS_INTERVAL_MS = 8_000L
        /** A TV still answers for a while after it's turned off. */
        const val SHUTDOWN_MS = 20_000L
    }
}

internal enum class VoiceState { IDLE, STARTING, LISTENING, FINISHING }
