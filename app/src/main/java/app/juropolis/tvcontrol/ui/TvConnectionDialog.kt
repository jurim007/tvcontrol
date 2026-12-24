package app.juropolis.tvcontrol.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.juropolis.tvcontrol.domain.TvConnectionPhase
import app.juropolis.tvcontrol.domain.TvConnectionState
import app.juropolis.tvcontrol.domain.TvDevice
import app.juropolis.tvcontrol.domain.TvPlatform
import app.juropolis.tvcontrol.domain.isValidTvAddress
import app.juropolis.tvcontrol.domain.tvTypeLabel
import app.juropolis.tvcontrol.ui.theme.RemoteAccent
import app.juropolis.tvcontrol.ui.theme.RemoteBorder
import app.juropolis.tvcontrol.ui.theme.RemoteMuted
import app.juropolis.tvcontrol.ui.theme.RemoteSurface
import app.juropolis.tvcontrol.ui.theme.RemoteText
import kotlinx.coroutines.delay

private val CodeShape = RoundedCornerShape(12.dp)

/**
 * Finds TVs, pairs with them and manages the saved ones, in the same glass card as the typing box.
 *
 * Connect mode lists nearby TVs as they're found and offers adding one by address. Pairing shows
 * either the code entry (Android TV) or a prompt to choose Allow on the TV (LG and Samsung).
 */
@Composable
fun TvConnectionDialog(
    savedTvs: List<TvDevice>,
    discoveredDevices: List<TvDevice>,
    connectionState: TvConnectionState,
    manageOnly: Boolean,
    repairDevice: TvDevice?,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onBeginPairing: (TvDevice) -> Unit,
    onCompletePairing: (pin: String, name: String) -> Unit,
    onConnect: (TvDevice) -> Unit,
    onRename: (deviceId: String, name: String) -> Unit,
    onRemove: (String) -> Unit,
    onCancelPairing: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberRemoteHaptics()
    var pendingName by rememberSaveable { mutableStateOf(repairDevice?.name.orEmpty()) }
    var pin by rememberSaveable { mutableStateOf("") }
    var manualHost by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var pairingStarted by rememberSaveable { mutableStateOf(false) }
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var removingId by rememberSaveable { mutableStateOf<String?>(null) }
    // Bumped each time the search (re)starts, so the "not seeing your TV?" tips wait again.
    var searchRound by remember { mutableStateOf(0) }
    // Whether this pairing has moved past the state it started from, so an earlier connection to
    // another TV isn't mistaken for this one succeeding.
    var sawProgress by rememberSaveable { mutableStateOf(false) }
    // Bumped each time the app comes back to the screen.
    var returns by remember { mutableStateOf(0) }
    // Why the last attempt failed; kept here because restarting the search resets the TV state.
    var failure by remember { mutableStateOf<String?>(null) }

    fun close() {
        onStopDiscovery()
        if (pairingStarted) onCancelPairing()
        onDismiss()
    }

    fun pair(device: TvDevice) {
        haptics.play(Haptic.TAP)
        localError = null
        failure = null
        pairingStarted = true
        sawProgress = false
        pendingName = device.name
        pin = ""
        onBeginPairing(device)
    }

    fun backToList() {
        onCancelPairing()
        pairingStarted = false
        sawProgress = false
        pin = ""
        searchRound++
        onStartDiscovery()
    }

    // Leaving the app cancels pairing (see RemoteScreen). A new TV is then picked from the list
    // again; a saved one is asked again as soon as the app is back.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        val paired = sawProgress && connectionState.phase in setOf(TvConnectionPhase.CONNECTING, TvConnectionPhase.CONNECTED)
        if (!paired) {
            pairingStarted = false
            sawProgress = false
            pin = ""
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { returns++ }
    LaunchedEffect(manageOnly, repairDevice?.id, returns) {
        if (repairDevice != null && !pairingStarted && failure == null) {
            pairingStarted = true
            onBeginPairing(repairDevice)
        } else if (repairDevice == null && !manageOnly) {
            onStartDiscovery()
        }
    }

    val phase = connectionState.phase
    if (pairingStarted && !sawProgress && phase != TvConnectionPhase.CONNECTED) sawProgress = true
    val connected = pairingStarted && sawProgress && phase == TvConnectionPhase.CONNECTED
    LaunchedEffect(phase, pairingStarted, sawProgress) {
        when {
            !pairingStarted || !sawProgress -> Unit
            phase == TvConnectionPhase.CONNECTED -> {
                haptics.play(Haptic.SUCCESS)
                // Long enough to see it worked, then back to the remote.
                delay(1_100)
                onStopDiscovery()
                onDismiss()
            }
            phase == TvConnectionPhase.ERROR -> {
                haptics.play(Haptic.ERROR)
                failure = connectionState.message ?: "Could not connect to that TV."
                pairingStarted = false
                sawProgress = false
                // Pairing stops the search; resume it so the list stays fresh under the error.
                if (repairDevice == null) {
                    searchRound++
                    onStartDiscovery()
                }
            }
            else -> Unit
        }
    }

    Dialog(
        onDismissRequest = ::close,
        // A tap beside the window must not cancel pairing halfway through the code.
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = pin.isEmpty()),
    ) {
        ResizeDialogForKeyboard()
        KeepDialogFullScreen()
        SizeDialogWindow(maxWidth = 480.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = dialogMaxHeight())
                // The same see-through glass as the typing box and Remote settings.
                .glassCard()
                .padding(18.dp),
        ) {
            val pairingDevice = connectionState.device.takeIf { pairingStarted } ?: repairDevice
            // Everything from tapping a TV until it's connected, except a failure, which goes back
            // to the list with the reason on top.
            val inPairing = !manageOnly && pairingStarted && phase != TvConnectionPhase.ERROR
            GlassHeader(
                title = when {
                    manageOnly -> "Manage TVs"
                    connected -> "Connected"
                    inPairing -> "Pairing"
                    else -> "Connect to a TV"
                },
                subtitle = when {
                    manageOnly -> if (savedTvs.isEmpty()) "No TVs saved yet" else "Tap a TV to switch to it"
                    inPairing -> pairingDevice?.name ?: pendingName.ifBlank { "Your TV" }
                    else -> "On the same Wi-Fi as this phone"
                },
                onClose = ::close,
            ) { IconBadge(Icons.Outlined.Tv) }
            Spacer(Modifier.height(16.dp))

            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                when {
                    manageOnly -> ManageList(
                        savedTvs = savedTvs,
                        connectionState = connectionState,
                        onConnect = { haptics.play(Haptic.TAP); onConnect(it) },
                        onRename = { renamingId = it.id },
                        onRemove = { removingId = it.id },
                    )
                    connected -> ConnectedState(pairingDevice?.name)
                    inPairing && phase == TvConnectionPhase.PAIRING && connectionState.pairingReady -> CodeEntry(
                        name = pendingName,
                        onNameChange = { pendingName = it },
                        pin = pin,
                        onPinChange = { pin = it },
                        onSubmit = {
                            haptics.play(Haptic.TAP)
                            onCompletePairing(pin, pendingName)
                        },
                    )
                    inPairing -> WaitingState(
                        device = pairingDevice,
                        message = connectionState.message,
                        connecting = phase == TvConnectionPhase.CONNECTING,
                    )
                    else -> {
                        failure?.let { message ->
                            ErrorCard(
                                message = message,
                                onRetry = repairDevice?.let { device -> { pin = ""; pair(device) } },
                            )
                            Spacer(Modifier.height(14.dp))
                        }
                        if (repairDevice == null) NearbyList(
                            devices = discoveredDevices,
                            searchRound = searchRound,
                            onPair = ::pair,
                        )
                        if (repairDevice == null) Spacer(Modifier.height(16.dp))
                        if (repairDevice == null) AddByAddress(
                            value = manualHost,
                            onValueChange = { manualHost = it; localError = null },
                            error = localError,
                            onAdd = {
                                val host = manualHost.trim()
                                if (!isValidTvAddress(host)) {
                                    haptics.play(Haptic.ERROR)
                                    localError = "Enter a valid IP address, like 192.168.1.20."
                                } else {
                                    pair(TvDevice(name = host, host = host))
                                }
                            },
                        )
                    }
                }
            }

            // Bottom actions only where there's a step to finish or leave.
            if (inPairing && !connected) {
                Spacer(Modifier.height(16.dp))
                PillRow {
                    if (repairDevice == null) {
                        PillButton(label = "Back", modifier = Modifier.weight(1f).fillMaxHeight(), onClick = {
                            haptics.play(Haptic.TAP)
                            backToList()
                        })
                    }
                    if (phase == TvConnectionPhase.PAIRING && connectionState.pairingReady) {
                        PillButton(
                            label = "Pair and connect",
                            style = PillStyle.ACCENT,
                            enabled = pin.length == PIN_LENGTH,
                            modifier = Modifier.weight(1.6f).fillMaxHeight(),
                            onClick = {
                                haptics.play(Haptic.TAP)
                                onCompletePairing(pin, pendingName)
                            },
                        )
                    }
                }
            }
        }
    }

    savedTvs.firstOrNull { it.id == renamingId }?.let { device ->
        RenameTvDialog(device, onDismiss = { renamingId = null }) { name ->
            onRename(device.id, name)
            renamingId = null
        }
    }
    savedTvs.firstOrNull { it.id == removingId }?.let { device ->
        ConfirmDialog(
            icon = Icons.Outlined.Delete,
            title = "Remove ${device.name}?",
            message = "You’ll need to pair this TV again to use it.",
            confirmLabel = "Remove",
            danger = true,
            onDismiss = { removingId = null },
            onConfirm = {
                onRemove(device.id)
                removingId = null
            },
        )
    }
}

/** A small dot with a ring that keeps spreading out from it while the search runs. */
@Composable
private fun SearchPulse() {
    val transition = rememberInfiniteTransition(label = "search pulse")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_600), RepeatMode.Restart),
        label = "pulse",
    )
    Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(16.dp)
                .scale(0.4f + progress * 0.6f)
                .alpha(1f - progress)
                .border(1.5.dp, RemoteAccent, CircleShape),
        )
        Box(Modifier.size(6.dp).background(RemoteAccent, CircleShape))
    }
}

@Composable
private fun NearbyList(devices: List<TvDevice>, searchRound: Int, onPair: (TvDevice) -> Unit) {
    var showTips by remember { mutableStateOf(false) }
    LaunchedEffect(searchRound, devices.isEmpty()) {
        showTips = false
        if (devices.isEmpty()) {
            delay(TIPS_AFTER_MS)
            showTips = true
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Nearby TVs", color = RemoteMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        SearchPulse()
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (devices.isEmpty()) "Searching" else "${devices.size} found",
            color = RemoteMuted,
            fontSize = 12.sp,
        )
    }
    Spacer(Modifier.height(8.dp))
    if (devices.isEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GlassRowShape)
                .background(RemoteSurface.copy(alpha = 0.7f))
                .border(1.dp, RemoteBorder.copy(alpha = 0.35f), GlassRowShape)
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(color = RemoteAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text("Looking for TVs that are turned on…", color = RemoteMuted, fontSize = 14.sp)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            devices.forEach { device ->
                key(device.id) {
                    // Each TV slides in as it's found.
                    val appear = remember { MutableTransitionState(false).apply { targetState = true } }
                    AnimatedVisibility(
                        visibleState = appear,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 3 } + expandVertically(tween(260)),
                    ) {
                        TvCard(
                            device = device,
                            detail = listOf(device.platform.displayName, device.host).joinToString(" · "),
                            onClickLabel = "Pair with ${device.name}",
                            onClick = { onPair(device) },
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = RemoteMuted,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    AnimatedVisibility(visible = showTips, enter = fadeIn(tween(260)) + expandVertically(tween(260)), exit = fadeOut(tween(150))) {
        Column(
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .clip(GlassRowShape)
                .background(RemoteAccent.copy(alpha = 0.06f))
                .border(1.dp, RemoteAccent.copy(alpha = 0.18f), GlassRowShape)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = RemoteAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Not seeing your TV?", color = RemoteText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(8.dp))
            TIPS.forEach { tip ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("•", color = RemoteMuted, fontSize = 13.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(tip, color = RemoteMuted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun TvCard(
    device: TvDevice,
    detail: String,
    onClickLabel: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GlassRowShape)
            .background(if (highlighted) RemoteAccent.copy(alpha = 0.08f) else RemoteSurface)
            .border(1.dp, if (highlighted) RemoteAccent.copy(alpha = 0.35f) else RemoteBorder.copy(alpha = 0.55f), GlassRowShape)
            .clickable(onClickLabel = onClickLabel, onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(Icons.Outlined.Tv, tint = if (highlighted) SuccessTint else RemoteAccent, size = 38)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = device.name,
                color = RemoteText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(detail, color = RemoteMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
private fun AddByAddress(value: String, onValueChange: (String) -> Unit, error: String?, onAdd: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val border by animateColorAsState(
        targetValue = when {
            error != null -> ProblemTint.copy(alpha = 0.7f)
            focused -> RemoteAccent.copy(alpha = 0.6f)
            else -> RemoteBorder.copy(alpha = 0.55f)
        },
        animationSpec = tween(160),
        label = "address border",
    )
    val canAdd = value.isNotBlank()
    Text("Or add by IP address", color = RemoteMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(GlassRowShape)
            .background(RemoteSurface)
            .border(1.dp, border, GlassRowShape)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text("192.168.1.20", color = RemoteMuted.copy(alpha = 0.7f), fontSize = 16.sp)
            BasicTextField(
                value = value,
                onValueChange = { onValueChange(it.trim()) },
                singleLine = true,
                textStyle = TextStyle(color = RemoteText, fontSize = 16.sp),
                cursorBrush = SolidColor(RemoteAccent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onGo = { if (canAdd) onAdd() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = "TV IP address or host name" },
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(42.dp)
                .alpha(if (canAdd) 1f else 0.35f)
                .clip(CircleShape)
                .background(RemoteAccent)
                .clickable(enabled = canAdd, onClickLabel = "Add TV", onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = OnAccent, modifier = Modifier.size(20.dp))
        }
    }
    AnimatedVisibility(visible = error != null) {
        Text(error.orEmpty(), color = ProblemTint, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
    }
}

/** Waiting on the TV: either connecting, or for someone to choose Allow on it. */
@Composable
private fun WaitingState(device: TvDevice?, message: String?, connecting: Boolean) {
    val asksOnTv = message?.startsWith("Accept") == true
    val transition = rememberInfiniteTransition(label = "waiting")
    val breathe by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "breathe",
    )
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(96.dp)
                    .scale(breathe)
                    .background(RemoteAccent.copy(alpha = 0.08f), CircleShape)
                    .border(1.dp, RemoteAccent.copy(alpha = 0.22f), CircleShape),
            )
            if (asksOnTv) {
                Icon(Icons.Outlined.Tv, contentDescription = null, tint = RemoteAccent, modifier = Modifier.size(40.dp))
            } else {
                CircularProgressIndicator(color = RemoteAccent, strokeWidth = 2.5.dp, modifier = Modifier.size(40.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = when {
                asksOnTv -> "Choose Allow on the TV"
                connecting -> "Connecting…"
                else -> "Reaching the TV…"
            },
            color = RemoteText,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                asksOnTv -> "A request from TVControl is showing on ${device?.name ?: "the TV"}. Use the TV’s own remote to accept it."
                device?.platform == TvPlatform.ANDROID_TV -> "Starting secure pairing. A code will show on the TV."
                else -> message ?: "This takes a few seconds."
            },
            color = RemoteMuted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

/** Six boxes for the code the TV shows, filled as it's typed. */
@Composable
private fun CodeEntry(
    name: String,
    onNameChange: (String) -> Unit,
    pin: String,
    onPinChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    var codeFocused by remember { mutableStateOf(false) }
    Text("Enter the code shown on the TV", color = RemoteText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(10.dp))
    BasicTextField(
        value = pin,
        onValueChange = { entered -> onPinChange(entered.uppercase().filter { it in "0123456789ABCDEF" }.take(PIN_LENGTH)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Ascii,
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (pin.length == PIN_LENGTH) onSubmit() }),
        cursorBrush = SolidColor(Color.Transparent),
        textStyle = TextStyle(color = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { codeFocused = it.isFocused }
            .semantics { contentDescription = "TV pairing code" },
        decorationBox = { _ ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(PIN_LENGTH) { index ->
                    val char = pin.getOrNull(index)
                    val current = codeFocused && index == pin.length.coerceAtMost(PIN_LENGTH - 1)
                    val border by animateColorAsState(
                        targetValue = when {
                            current -> RemoteAccent
                            char != null -> RemoteAccent.copy(alpha = 0.4f)
                            else -> RemoteBorder.copy(alpha = 0.55f)
                        },
                        animationSpec = tween(140),
                        label = "code box",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(CodeShape)
                            .background(RemoteSurface)
                            .border(if (current) 1.5.dp else 1.dp, border, CodeShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = char,
                            transitionSpec = { (fadeIn(tween(120)) + scaleIn(tween(160), initialScale = 0.6f)) togetherWith fadeOut(tween(80)) },
                            label = "code char",
                        ) { shown ->
                            Text(
                                text = shown?.toString().orEmpty(),
                                color = RemoteText,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        },
    )
    Spacer(Modifier.height(16.dp))
    var nameField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(name)) }
    GlassTextField(
        label = "TV name",
        value = nameField,
        onValueChange = {
            nameField = it.shortenedTo(MAX_TV_NAME_LENGTH)
            onNameChange(nameField.text)
        },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
    )
}

@Composable
private fun ConnectedState(name: String?) {
    val appear = remember { MutableTransitionState(false).apply { targetState = true } }
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(visibleState = appear, enter = fadeIn(tween(200)) + scaleIn(tween(320), initialScale = 0.5f)) {
            Box(
                Modifier
                    .size(72.dp)
                    .background(SuccessTint.copy(alpha = 0.14f), CircleShape)
                    .border(1.dp, SuccessTint.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = SuccessTint, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Connected to ${name ?: "the TV"}", color = RemoteText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GlassRowShape)
            .background(ProblemTint.copy(alpha = 0.08f))
            .border(1.dp, ProblemTint.copy(alpha = 0.3f), GlassRowShape)
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = ProblemTint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            // Messages are a short title, a line break, then what to do.
            val title = message.substringBefore('\n')
            val detail = message.substringAfter('\n', "")
            Text(title, color = RemoteText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
            if (detail.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(detail, color = RemoteMuted, fontSize = 13.sp, lineHeight = 18.sp)
            }
            if (onRetry != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Try again",
                    color = RemoteAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onRetry).padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ManageList(
    savedTvs: List<TvDevice>,
    connectionState: TvConnectionState,
    onConnect: (TvDevice) -> Unit,
    onRename: (TvDevice) -> Unit,
    onRemove: (TvDevice) -> Unit,
) {
    if (savedTvs.isEmpty()) {
        Text("Pair a TV and it will show up here.", color = RemoteMuted, fontSize = 14.sp)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        savedTvs.forEach { device ->
            val connected = connectionState.phase == TvConnectionPhase.CONNECTED && connectionState.device?.id == device.id
            TvCard(
                device = device,
                detail = listOfNotNull(if (connected) "Connected" else null, tvTypeLabel(device, connectionState), device.host)
                    .joinToString(" · "),
                onClickLabel = "Connect to ${device.name}",
                onClick = { onConnect(device) },
                highlighted = connected,
            ) {
                IconButton(onClick = { onRename(device) }) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Rename ${device.name}", tint = RemoteMuted, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { onRemove(device) }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remove ${device.name}", tint = RemoteMuted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun RenameTvDialog(device: TvDevice, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    val haptics = rememberRemoteHaptics()
    // Opens with the name selected and the keyboard up, ready to type a new one.
    var name by rememberSaveable(device.id, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(device.name, TextRange(0, device.name.length)))
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val trimmed = name.text.trim()
    val canSave = trimmed.isNotEmpty() && trimmed != device.name
    fun save() {
        haptics.play(Haptic.TAP)
        onRename(trimmed)
    }
    GlassDialog(onDismissRequest = onDismiss, dismissOnTapOutside = name.text == device.name) {
        GlassHeader(title = "Rename TV", subtitle = device.name, onClose = onDismiss) { IconBadge(Icons.Outlined.Edit) }
        Spacer(Modifier.height(16.dp))
        GlassTextField(
            label = "TV name",
            value = name,
            onValueChange = { name = it.shortenedTo(MAX_TV_NAME_LENGTH) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canSave) save() }),
            modifier = Modifier.focusRequester(focusRequester),
        )
        Spacer(Modifier.height(16.dp))
        PillRow {
            PillButton(label = "Cancel", modifier = Modifier.weight(1f).fillMaxHeight(), onClick = {
                haptics.play(Haptic.TAP)
                onDismiss()
            })
            PillButton(label = "Save", style = PillStyle.ACCENT, enabled = canSave, modifier = Modifier.weight(1f).fillMaxHeight(), onClick = ::save)
        }
    }
}

/** The same field with its text cut to [length], keeping the cursor where it was. */
private fun TextFieldValue.shortenedTo(length: Int): TextFieldValue =
    if (text.length <= length) this else copy(text = text.take(length))

private const val MAX_TV_NAME_LENGTH = 40
private const val PIN_LENGTH = 6
private const val TIPS_AFTER_MS = 8_000L

private val TIPS = listOf(
    "Turn the TV on and connect it to the same Wi-Fi as this phone, not a guest network.",
    "Samsung: on the TV, open Settings → General → External Device Manager → Device Connection Manager and allow new devices.",
    "Still nothing? Type the TV’s IP address below. You’ll find it in the TV’s network settings.",
)

