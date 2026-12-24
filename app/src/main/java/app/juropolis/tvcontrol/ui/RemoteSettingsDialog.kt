package app.juropolis.tvcontrol.ui

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import app.juropolis.tvcontrol.BuildConfig
import app.juropolis.tvcontrol.domain.MAX_TV_SHORTCUTS
import app.juropolis.tvcontrol.domain.RemoteOption
import app.juropolis.tvcontrol.domain.TvAppShortcut
import app.juropolis.tvcontrol.domain.TvAppCatalog
import app.juropolis.tvcontrol.domain.TvInstalledApp
import app.juropolis.tvcontrol.domain.TvCapability
import app.juropolis.tvcontrol.domain.TvPlatform
import app.juropolis.tvcontrol.domain.TvConnectionPhase
import app.juropolis.tvcontrol.domain.TvConnectionState
import app.juropolis.tvcontrol.data.ShortcutImageDownloader
import app.juropolis.tvcontrol.ui.theme.RemoteAccent
import app.juropolis.tvcontrol.ui.theme.RemoteBorder
import app.juropolis.tvcontrol.ui.theme.RemoteMuted
import app.juropolis.tvcontrol.ui.theme.RemoteSurface
import app.juropolis.tvcontrol.ui.theme.RemoteSurfaceHighlight
import app.juropolis.tvcontrol.ui.theme.RemoteText
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RemoteSettingsDialog(
    shortcuts: List<TvAppShortcut>,
    options: Set<RemoteOption>,
    onOptionChange: (RemoteOption, Boolean) -> Unit,
    tclInputsEnabled: Boolean,
    onTclInputsChange: (String, Boolean) -> Unit,
    onRestoreDefaults: () -> Unit,
    onManageTvs: () -> Unit,
    onShortcutsChange: (List<TvAppShortcut>) -> Unit,
    tvName: String?,
    connectionState: TvConnectionState,
    platform: TvPlatform,
    capabilities: Set<TvCapability>,
    defaultShortcuts: List<TvAppShortcut>,
    installedApps: List<TvInstalledApp>?,
    isSupporter: Boolean,
    onOpenSupport: () -> Unit,
    onDismiss: () -> Unit,
) {
    var removeShortcut by remember { mutableStateOf<TvAppShortcut?>(null) }
    var restoreTarget by rememberSaveable { mutableStateOf<RestoreTarget?>(null) }
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    var addingShortcut by rememberSaveable { mutableStateOf(false) }
    var editingPackageName by rememberSaveable { mutableStateOf<String?>(null) }
    val editingShortcut = shortcuts.firstOrNull { it.packageName == editingPackageName }
    val overviewScroll = rememberScrollState()
    val scrollState = if (page == null) overviewScroll else key(page, addingShortcut, editingPackageName) {
        rememberScrollState()
    }
    var viewport by remember { mutableStateOf(Rect.Zero) }
    val menu = remember { InWindowMenuState() }
    val editing = addingShortcut || editingShortcut != null
    val goBack = {
        when {
            menu.isOpen -> menu.close()
            editing -> {
                addingShortcut = false
                editingPackageName = null
            }
            page != null -> page = null
            else -> onDismiss()
        }
    }
    Dialog(
        onDismissRequest = goBack,
        // The app form is left with Cancel or Back; a tap beside it must not throw away what's typed.
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = !editing),
    ) {
        ResizeDialogForKeyboard()
        KeepDialogFullScreen()
        SizeDialogWindow(maxWidth = 480.dp)
        InWindowMenuHost(menu) {
        CompositionLocalProvider(
            LocalInWindowMenu provides menu,
            LocalRemoteVibration provides (RemoteOption.VIBRATION in options),
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = dialogMaxHeight())
                .glassCard()
                .padding(18.dp),
        ) {
            val connectionDescription = when (connectionState.phase) {
                TvConnectionPhase.CONNECTED ->
                    "Connected to ${connectionState.device?.name ?: "TV"}"
                TvConnectionPhase.DISCOVERING -> "Searching for TVs"
                TvConnectionPhase.CONNECTING -> "Connecting to TV"
                TvConnectionPhase.PAIRING -> "Pairing with TV"
                TvConnectionPhase.ERROR -> connectionState.message?.substringBefore('\n') ?: "Connection error"
                TvConnectionPhase.DISCONNECTED -> "No TV connected"
            }
            val summaries = mapOf(
                SettingsPage.LAYOUT to "Choose which controls appear",
                SettingsPage.SHORTCUTS to "${shortcuts.size} of $MAX_TV_SHORTCUTS shortcuts",
                SettingsPage.BEHAVIOR to "Volume keys, vibration and screen",
                SettingsPage.DEVICES to connectionDescription,
            )
            GlassHeader(
                title = when {
                    editingShortcut != null -> "Edit TV app"
                    addingShortcut -> "Add TV app"
                    else -> page?.title ?: "Remote settings"
                },
                subtitle = when {
                    editingShortcut != null -> editingShortcut.name
                    addingShortcut -> "Type its name and pick it below"
                    else -> page?.let(summaries::getValue)
                        ?: tvName?.let { "Layout and shortcuts for $it" }
                        ?: "Layout, shortcuts and buttons"
                },
                // The form has Cancel and Back; closing everything from there would lose what's typed.
                onClose = if (editing) null else onDismiss,
            ) {
                if (page == null) {
                    IconBadge(Icons.Outlined.Settings)
                } else {
                    IconBadge(Icons.AutoMirrored.Filled.ArrowBack, description = "Back", onClick = goBack)
                }
            }
            Spacer(Modifier.height(16.dp))
            if (editing) {
                AddTvAppForm(
                    existingShortcuts = shortcuts,
                    initialShortcut = editingShortcut,
                    platform = platform,
                    installedApps = installedApps,
                    onSave = { shortcut ->
                        val oldPackageName = editingShortcut?.packageName
                        onShortcutsChange(
                            if (oldPackageName == null) {
                                shortcuts + shortcut
                            } else {
                                shortcuts.map { existing ->
                                    if (existing.packageName == oldPackageName) shortcut else existing
                                }
                            },
                        )
                        addingShortcut = false
                        editingPackageName = null
                    },
                    onCancel = {
                        addingShortcut = false
                        editingPackageName = null
                    },
                )
            } else Column(
                modifier = Modifier.weight(1f, fill = false)
                    .onGloballyPositioned { coordinates ->
                        val origin = coordinates.positionInRoot()
                        viewport = Rect(origin, androidx.compose.ui.geometry.Size(
                            coordinates.size.width.toFloat(), coordinates.size.height.toFloat(),
                        ))
                    }
                    .verticalScroll(scrollState),
            ) {
                when (page) {
                    null -> {
                        SettingsOverview(summaries) { page = it }
                        Spacer(Modifier.height(12.dp))
                        AboutSection(isSupporter = isSupporter, onOpenSupport = onOpenSupport)
                    }
                    SettingsPage.SHORTCUTS -> {
                        Text(
                            text = when (shortcuts.size) {
                                0 -> "Add the apps you open most, up to eight."
                                1 -> "Tap a shortcut to edit or remove it."
                                else -> "Tap a shortcut to edit or remove it. Touch and hold, then drag to reorder."
                            },
                            color = RemoteMuted,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        if (shortcuts.isNotEmpty()) {
                            SettingsCard {
                                Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                    ReorderableShortcuts(
                                        shortcuts = shortcuts,
                                        scrollState = scrollState,
                                        viewport = viewport,
                                        onReorder = onShortcutsChange,
                                        onEdit = { editingPackageName = it.packageName },
                                        onRemove = { removeShortcut = it },
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        PillButton(
                            label = if (shortcuts.size < MAX_TV_SHORTCUTS) "Add TV app" else "Eight app limit reached",
                            icon = Icons.Filled.Add.takeIf { shortcuts.size < MAX_TV_SHORTCUTS },
                            style = PillStyle.ACCENT,
                            enabled = shortcuts.size < MAX_TV_SHORTCUTS,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { addingShortcut = true },
                        )
                        if (shortcuts != defaultShortcuts) {
                            Spacer(Modifier.height(8.dp))
                            PillButton(
                                label = "Restore default shortcuts",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { restoreTarget = RestoreTarget.SHORTCUTS },
                            )
                        }
                    }
                    SettingsPage.DEVICES -> SettingsCard {
                        SettingsRow(Icons.Filled.Tv, "Manage TVs", "Switch, rename or remove a TV", onManageTvs)
                        connectionState.device?.takeIf { connectionState.offersTclInputs(tclInputsEnabled) }?.let { tv ->
                            SettingsDivider()
                            SettingsToggle(
                                title = "TCL Inputs via AVA Connect",
                                detail = "Open the native Inputs panel on ${tv.name}. Requires AVA Connect on the TV.",
                                enabled = tclInputsEnabled,
                            ) { onTclInputsChange(tv.id, it) }
                        }
                    }
                    SettingsPage.LAYOUT -> SettingsCard {
                        SettingsToggle(
                            title = "Show mode selector",
                            detail = "Switch between D-pad and Touchpad on the remote.",
                            enabled = RemoteOption.NAVIGATION_SELECTOR in options,
                        ) { onOptionChange(RemoteOption.NAVIGATION_SELECTOR, it) }
                        CONTROL_OPTIONS
                            // Settings for controls the TV can't do are hidden with the controls.
                            .filter { (option, _) -> OPTION_CAPABILITIES[option]?.let { it in capabilities } ?: true }
                            .forEach { (option, label) ->
                                SettingsDivider()
                                SettingsToggle(label, enabled = option in options) { onOptionChange(option, it) }
                            }
                    }
                    SettingsPage.BEHAVIOR -> SettingsCard {
                        if (TvCapability.VOLUME in capabilities) {
                            SettingsToggle(
                                title = "Phone volume buttons",
                                detail = "Adjust TV volume with the phone’s volume keys when connected.",
                                enabled = RemoteOption.PHONE_VOLUME in options,
                            ) { onOptionChange(RemoteOption.PHONE_VOLUME, it) }
                            SettingsDivider()
                        }
                        SettingsToggle(
                            title = "Vibrate on button press",
                            enabled = RemoteOption.VIBRATION in options,
                        ) { onOptionChange(RemoteOption.VIBRATION, it) }
                        SettingsDivider()
                        SettingsToggle(
                            title = "Keep screen on",
                            detail = "The phone doesn’t lock while the app is open. After 30 seconds untouched, the remote dims to suit the room’s light. A touch wakes it.",
                            enabled = RemoteOption.KEEP_SCREEN_ON in options,
                        ) { onOptionChange(RemoteOption.KEEP_SCREEN_ON, it) }
                    }
                }
            }
            if (page == null) {
                Spacer(Modifier.height(16.dp))
                PillRow {
                    PillButton(
                        label = "Restore defaults",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { restoreTarget = RestoreTarget.REMOTE },
                    )
                    PillButton(label = "Done", style = PillStyle.ACCENT, modifier = Modifier.weight(1f).fillMaxHeight(), onClick = onDismiss)
                }
            }
        }
        }
        }
    }
    removeShortcut?.let { shortcut ->
        ConfirmShortcutRemoval(shortcut, { removeShortcut = null }) {
            onShortcutsChange(shortcuts.filterNot { it.packageName == shortcut.packageName })
            removeShortcut = null
        }
    }
    restoreTarget?.let { target ->
        val resetRemote = target == RestoreTarget.REMOTE
        ConfirmDialog(
            icon = Icons.Outlined.RestartAlt,
            title = if (resetRemote) "Restore remote defaults?" else "Restore default shortcuts?",
            message = if (resetRemote) {
                "This resets the layout and button behavior and replaces the current TV’s shortcuts with its defaults. Your paired TVs stay saved."
            } else {
                "This replaces your shortcuts with ${defaultShortcuts.joinToString { it.name }}."
            },
            confirmLabel = "Restore",
            onDismiss = { restoreTarget = null },
            onConfirm = {
                restoreTarget = null
                if (resetRemote) onRestoreDefaults() else onShortcutsChange(defaultShortcuts)
            },
        )
    }
}

private enum class RestoreTarget { REMOTE, SHORTCUTS }

/** The TV capability each layout setting depends on. */
private val OPTION_CAPABILITIES = mapOf(
    RemoteOption.VOLUME to TvCapability.VOLUME,
    RemoteOption.CHANNEL to TvCapability.CHANNELS,
    RemoteOption.MUTE to TvCapability.MUTE,
    RemoteOption.SOURCE to TvCapability.SOURCE,
    RemoteOption.MICROPHONE to TvCapability.MICROPHONE,
)

private val CONTROL_OPTIONS = listOf(
    RemoteOption.TV_TYPE_BADGE to "Show TV type badge",
    RemoteOption.VOLUME to "Show volume buttons",
    RemoteOption.CHANNEL to "Show channel buttons",
    RemoteOption.MUTE to "Show Mute",
    RemoteOption.SOURCE to "Show Source",
    RemoteOption.TYPE to "Show Type",
    RemoteOption.SHORTCUTS to "Show app shortcuts",
    RemoteOption.MICROPHONE to "Show microphone",
)

@Composable
private fun SettingsOverview(summaries: Map<SettingsPage, String>, onOpen: (SettingsPage) -> Unit) {
    SettingsPage.entries.chunked(3).forEachIndexed { group, pages ->
        if (group > 0) Spacer(Modifier.height(12.dp))
        SettingsCard {
            pages.forEachIndexed { index, destination ->
                if (index > 0) SettingsDivider(start = 54.dp)
                SettingsRow(destination.icon, destination.title, summaries.getValue(destination)) { onOpen(destination) }
            }
        }
    }
}

/** The rounded card that groups settings. */
@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(GlassRowShape)
            .background(RemoteSurface)
            .border(1.dp, RemoteBorder.copy(alpha = 0.55f), GlassRowShape),
        content = content,
    )
}

@Composable
private fun SettingsDivider(start: Dp = 14.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = start, end = 14.dp),
        color = RemoteBorder.copy(alpha = 0.38f),
    )
}

/** A row that opens something. */
@Composable
private fun SettingsRow(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(23.dp), tint = RemoteAccent)
        Column(Modifier.weight(1f)) {
            Text(title, color = RemoteText, style = MaterialTheme.typography.titleMedium)
            Text(detail, color = RemoteMuted, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = RemoteMuted)
    }
}

private enum class SettingsPage(val title: String, val icon: ImageVector) {
    LAYOUT("Remote layout", Icons.Filled.Gamepad),
    SHORTCUTS("TV app shortcuts", Icons.Filled.Apps),
    BEHAVIOR("Button behavior", Icons.Filled.Tune),
    DEVICES("Devices", Icons.Filled.Tv),
}

/**
 * About, shown right on the settings overview: the app version and whether this copy has the
 * optional support purchase (the support row also opens the support sheet once the banner is gone),
 * and a link to the privacy policy.
 */
@Composable
private fun AboutSection(isSupporter: Boolean, onOpenSupport: () -> Unit) {
    Text(
        "About",
        color = RemoteMuted,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
    )
    SettingsCard {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.Info, null, Modifier.size(23.dp), tint = RemoteAccent)
            Column(Modifier.weight(1f)) {
                Text("TVControl", color = RemoteText, style = MaterialTheme.typography.titleMedium)
                Text("Version ${BuildConfig.VERSION_NAME}", color = RemoteMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        SettingsDivider(start = 54.dp)
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = "Support TVControl", onClick = onOpenSupport)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                if (isSupporter) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                null,
                Modifier.size(23.dp),
                tint = RemoteAccent,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    if (isSupporter) "Supporter" else "Free version",
                    color = RemoteText,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (isSupporter) "Lifetime license · Thank you!" else "Support development, remove the banner",
                    color = RemoteMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (isSupporter) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF52D18A), modifier = Modifier.size(22.dp))
            } else {
                Text(
                    "Support",
                    color = Color(0xFF15142A),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(RemoteAccent)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
        SettingsDivider(start = 54.dp)
        val uriHandler = LocalUriHandler.current
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = "Open the privacy policy") { uriHandler.openUri(PrivacyPolicyUrl) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.PrivacyTip, null, Modifier.size(23.dp), tint = RemoteAccent)
            Column(Modifier.weight(1f)) {
                Text("Privacy policy", color = RemoteText, style = MaterialTheme.typography.titleMedium)
                Text("tvcontrol.tech/privacy", color = RemoteMuted, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = RemoteMuted, modifier = Modifier.size(20.dp))
        }
    }
}

private const val PrivacyPolicyUrl = "https://tvcontrol.tech/privacy/"

@Composable
private fun SettingsToggle(
    title: String,
    enabled: Boolean,
    detail: String? = null,
    onChange: (Boolean) -> Unit,
) {
    val haptics = rememberRemoteHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = enabled, role = Role.Switch, onValueChange = {
                haptics.play(if (it) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                onChange(it)
            })
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = RemoteText, style = MaterialTheme.typography.titleMedium)
            if (detail != null) {
                Text(detail, color = RemoteMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Switch(checked = enabled, onCheckedChange = null)
    }
}

/** The form's fields scroll; its buttons stay in view, also above the keyboard. */
@Composable
private fun ColumnScope.AddTvAppForm(
    existingShortcuts: List<TvAppShortcut>,
    initialShortcut: TvAppShortcut?,
    platform: TvPlatform,
    installedApps: List<TvInstalledApp>?,
    onSave: (TvAppShortcut) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    var nameField by rememberSaveable(initialShortcut?.packageName, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialShortcut?.name.orEmpty()))
    }
    val name = nameField.text
    var packageField by rememberSaveable(initialShortcut?.packageName, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialShortcut?.packageName.orEmpty()))
    }
    var iconLinkField by rememberSaveable(initialShortcut?.packageName, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    var iconUri by rememberSaveable(initialShortcut?.packageName) {
        mutableStateOf(initialShortcut?.iconUri)
    }
    var nameFocused by remember { mutableStateOf(false) }
    var showNameSuggestions by rememberSaveable { mutableStateOf(false) }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    var iconLoadError by remember { mutableStateOf(false) }
    var processingImage by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                processingImage = true
                try {
                    iconUri = ShortcutImageDownloader.copyFromUri(context, uri)
                    iconLinkField = TextFieldValue()
                    iconLoadError = false
                } catch (_: IOException) {
                    iconLoadError = true
                } catch (_: SecurityException) {
                    iconLoadError = true
                } finally {
                    processingImage = false
                }
            }
        }
    }
    val selectedIconBitmap = rememberShortcutIconBitmap(iconUri, packageField.text.trim(), name.trim()).value

    // A new shortcut starts with its name, so the keyboard is ready for it.
    val nameFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initialShortcut == null) nameFocus.requestFocus() }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        GlassTextField(
            label = "App name",
            value = nameField,
            onValueChange = { entered ->
                if (entered.text != name) {
                    showNameSuggestions = true
                    validationMessage = null
                }
                nameField = entered
            },
            modifier = Modifier.focusRequester(nameFocus).onFocusChanged { nameFocused = it.isFocused },
            placeholder = "Netflix",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        val query = name.trim()
        if (nameFocused && showNameSuggestions && query.isNotEmpty()) {
            val otherPackageIds = existingShortcuts
                .filterNot { it.packageName == initialShortcut?.packageName }
                .map { it.packageName }
                .toSet()
            val suggestions = shortcutSuggestions(platform, installedApps, packageField.text.trim())
                .filter { suggestion -> suggestion.matchesQuery(query) }
                .filterNot { suggestion -> suggestion.allIds.any { it in otherPackageIds } }
                .sortedByDescending { it.name.startsWith(query, ignoreCase = true) }
                .take(4)
            if (suggestions.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                SettingsCard {
                    suggestions.forEachIndexed { index, app ->
                        if (index > 0) SettingsDivider(start = 48.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClickLabel = "Use ${app.name}", role = Role.Button) {
                                    nameField = TextFieldValue(app.name, TextRange(app.name.length))
                                    packageField = TextFieldValue(app.id)
                                    showNameSuggestions = false
                                    validationMessage = null
                                }
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ShortcutIcon(TvAppShortcut(app.name, app.id), Modifier.size(22.dp))
                            Text(app.name, color = RemoteText, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        GlassTextField(
            label = if (platform == TvPlatform.ANDROID_TV) "TV package ID" else "${platform.displayName} app ID",
            value = packageField,
            onValueChange = { entered ->
                if (entered.text != packageField.text) validationMessage = null
                packageField = entered
            },
            placeholder = if (platform == TvPlatform.ANDROID_TV) "com.example.tvapp" else appIdExample(platform).orEmpty(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
        )
        Spacer(Modifier.height(14.dp))
        GlassTextField(
            label = "Image link (optional)",
            value = iconLinkField,
            onValueChange = { entered ->
                if (entered.text != iconLinkField.text) validationMessage = null
                iconLinkField = entered
            },
            placeholder = "https://example.com/icon.svg",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(RemoteSurface, RoundedCornerShape(16.dp))
                    .border(1.dp, RemoteBorder.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (selectedIconBitmap == null) {
                    Icon(Icons.Filled.Tv, contentDescription = null, tint = RemoteMuted)
                } else {
                    Image(
                        bitmap = selectedIconBitmap.bitmap,
                        contentDescription = "Selected app icon",
                        colorFilter = selectedIconBitmap.tint,
                        modifier = Modifier
                            .size(40.dp)
                            .padding(3.dp),
                    )
                }
            }
            PillButton(
                label = if (iconUri == null) "Choose image" else "Change image",
                enabled = !processingImage,
                modifier = Modifier.weight(1f),
                onClick = {
                    imagePicker.launch(arrayOf("image/png", "image/jpeg", "image/webp", "image/svg+xml", "application/xml", "text/xml"))
                },
            )
            if (iconUri != null) {
                PillButton(
                    label = "Remove",
                    enabled = !processingImage,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        iconUri = null
                        iconLinkField = TextFieldValue()
                        iconLoadError = false
                    },
                )
            }
        }
        if (iconLoadError) {
            Text(
                text = "Could not load the image. Choose a valid PNG, JPEG, WebP, or SVG file.",
                color = ProblemTint,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            text = if (platform != TvPlatform.ANDROID_TV) {
                "Type the app’s name and pick it from the suggestions to fill in its ${platform.displayName} app ID. Apps installed on the connected TV are suggested. Choose a PNG, JPEG, WebP, or SVG file, or paste a direct HTTPS link to one."
            } else {
                "Pick a suggestion to fill in the package ID, or use the one shown in the TV app’s information screen. Images can be PNG, JPEG, WebP or SVG, from a file or a direct HTTPS link."
            },
            color = RemoteMuted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    validationMessage?.let { message ->
        Text(
            text = message,
            color = ProblemTint,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    Spacer(Modifier.height(16.dp))
    PillRow {
        PillButton(label = "Cancel", modifier = Modifier.weight(1f).fillMaxHeight(), onClick = onCancel)
        PillButton(
            label = when {
                !processingImage -> if (initialShortcut == null) "Add app" else "Save changes"
                iconLinkField.text.isNotBlank() -> "Downloading…"
                else -> "Loading image…"
            },
            style = PillStyle.ACCENT,
            enabled = !processingImage,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            onClick = {
                val normalizedPackage = packageField.text.trim()
                val normalizedImageUrl = iconLinkField.text.trim().takeIf(String::isNotEmpty)
                val imageUri = iconUri
                val imageUrlIsHttps = normalizedImageUrl?.let { value ->
                    val uri = value.toUri()
                    uri.scheme.equals("https", ignoreCase = true) &&
                        !uri.host.isNullOrBlank() &&
                        uri.userInfo == null
                } ?: true
                when {
                    name.isBlank() -> validationMessage = "Enter an app name."
                    platform == TvPlatform.ANDROID_TV && !PACKAGE_ID.matches(normalizedPackage) ->
                        validationMessage = "Enter a valid package ID, such as com.example.tvapp."
                    platform != TvPlatform.ANDROID_TV && !TV_APP_ID.matches(normalizedPackage) ->
                        validationMessage = "Enter a valid ${platform.displayName} app ID" +
                            (appIdExample(platform)?.let { ", such as $it." } ?: ".")
                    existingShortcuts.any {
                        it.packageName == normalizedPackage &&
                            it.packageName != initialShortcut?.packageName
                    } ->
                        validationMessage = if (platform != TvPlatform.ANDROID_TV) {
                            "That app ID is already in your shortcuts."
                        } else {
                            "That package ID is already in your shortcuts."
                        }
                    normalizedImageUrl != null && !imageUrlIsHttps ->
                        validationMessage = "Use a complete HTTPS link to an image."
                    normalizedImageUrl != null -> scope.launch {
                        processingImage = true
                        validationMessage = null
                        try {
                            val downloadedImage =
                                ShortcutImageDownloader.download(context, normalizedImageUrl)
                            onSave(
                                TvAppShortcut(
                                    name = name.trim(),
                                    packageName = normalizedPackage,
                                    iconUri = downloadedImage,
                                ),
                            )
                        } catch (_: IOException) {
                            validationMessage =
                                "Couldn’t load a PNG, JPEG, WebP, or SVG from that HTTPS link."
                        } finally {
                            processingImage = false
                        }
                    }
                    else -> onSave(
                        TvAppShortcut(
                            name = name.trim(),
                            packageName = normalizedPackage,
                            iconUri = imageUri,
                        ),
                    )
                }
            },
        )
    }
}

@Composable
private fun ReorderableShortcuts(
    shortcuts: List<TvAppShortcut>,
    scrollState: ScrollState,
    viewport: Rect,
    onReorder: (List<TvAppShortcut>) -> Unit,
    onEdit: (TvAppShortcut) -> Unit,
    onRemove: (TvAppShortcut) -> Unit,
) {
    val currentOnReorder by rememberUpdatedState(onReorder)
    val currentHaptics by rememberUpdatedState(rememberRemoteHaptics())
    val density = LocalDensity.current
    val rowHeight = with(density) { ShortcutRowHeight.roundToPx().toFloat() }
    val edgeSize = with(density) { 48.dp.toPx() }
    var listTop by remember { mutableStateOf(0f) }
    var pendingOrder by remember(shortcuts) { mutableStateOf<List<TvAppShortcut>?>(null) }
    val order = pendingOrder ?: shortcuts
    var drag by remember(order) { mutableStateOf<ShortcutDrag?>(null) }
    val draggedTop = drag?.top(rowHeight, scrollState.value, order.lastIndex)
    val target = draggedTop?.let { (it / rowHeight).roundToInt() }
    val projectedOrder = drag?.let { order.moveShortcut(it.origin, checkNotNull(target)) } ?: order
    val direction = drag?.let {
        when {
            it.pointerY < viewport.top + edgeSize -> -1
            it.pointerY > viewport.bottom - edgeSize -> 1
            else -> 0
        }
    } ?: 0

    LaunchedEffect(direction, scrollState) {
        if (direction == 0) return@LaunchedEffect
        while (drag != null && scrollState.scrollBy(direction * edgeSize / 8) != 0f) {
            delay(16)
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { listTop = it.positionInRoot().y }
            .pointerInput(order, rowHeight) {
                if (order.size < 2) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val origin = (down.position.y / rowHeight).toInt()
                    if (origin !in order.indices) return@awaitEachGesture
                    val startY = down.position.y + listTop
                    val startScroll = scrollState.value
                    val firstDrag = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                    var active = ShortcutDrag(origin, startY, firstDrag.position.y + listTop, startScroll)
                    drag = active
                    currentHaptics.play(Haptic.PICK_UP)
                    var slot = origin
                    try {
                        val dropped = verticalDrag(firstDrag.id) { change ->
                            active = active.copy(pointerY = change.position.y + listTop)
                            drag = active
                            change.consume()
                            // A small tick each time the shortcut moves past another one.
                            val nowSlot = (active.top(rowHeight, scrollState.value, order.lastIndex) / rowHeight).roundToInt()
                            if (nowSlot != slot) {
                                slot = nowSlot
                                currentHaptics.play(Haptic.DRAG_TICK)
                            }
                        }
                        if (dropped) {
                            currentHaptics.play(Haptic.DROP)
                            val destination = (active.top(rowHeight, scrollState.value, order.lastIndex) / rowHeight)
                                .roundToInt()
                            if (destination != origin) {
                                val reordered = order.moveShortcut(origin, destination)
                                pendingOrder = reordered
                                currentOnReorder(reordered)
                            }
                        }
                    } finally {
                        drag = null
                    }
                }
            },
    ) {
        order.forEachIndexed { index, shortcut ->
            key(shortcut.packageName) {
                val liftedTop = draggedTop.takeIf { drag?.origin == index }
                val isDragged = liftedTop != null
                val destination = projectedOrder.indexOf(shortcut) * rowHeight
                val rowTop by animateFloatAsState(
                    targetValue = liftedTop ?: destination,
                    animationSpec = if (isDragged) snap() else spring(dampingRatio = 0.86f, stiffness = 500f),
                    label = "shortcut position",
                )
                val moveActions = if (drag != null) emptyList() else buildList {
                    if (index > 0) add(CustomAccessibilityAction("Move up") {
                        val reordered = order.moveShortcut(index, index - 1)
                        pendingOrder = reordered
                        onReorder(reordered)
                        true
                    })
                    if (index < order.lastIndex) add(CustomAccessibilityAction("Move down") {
                        val reordered = order.moveShortcut(index, index + 1)
                        pendingOrder = reordered
                        onReorder(reordered)
                        true
                    })
                }
                ShortcutSettingsRow(
                    shortcut = shortcut,
                    canOpenMenu = { drag == null },
                    modifier = Modifier
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = (liftedTop ?: rowTop) - index * rowHeight
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDragged) RemoteSurfaceHighlight else Color.Transparent)
                        .semantics { customActions = moveActions },
                    onEdit = { onEdit(shortcut) },
                    onRemove = { onRemove(shortcut) },
                )
            }
        }
    }
}

private data class ShortcutDrag(
    val origin: Int,
    val startY: Float,
    val pointerY: Float,
    val startScroll: Int,
) {
    fun top(rowHeight: Float, scroll: Int, lastIndex: Int): Float =
        (origin * rowHeight + pointerY - startY + scroll - startScroll).coerceIn(0f, lastIndex * rowHeight)
}

private fun List<TvAppShortcut>.moveShortcut(from: Int, to: Int): List<TvAppShortcut> =
    toMutableList().apply { add(to, removeAt(from)) }

/** Grows a little with the phone's text size, so the two lines keep some space around them. */
private val ShortcutRowHeight: Dp
    @Composable get() = 58.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)

@Composable
private fun ShortcutSettingsRow(
    shortcut: TvAppShortcut,
    canOpenMenu: () -> Boolean,
    modifier: Modifier,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ShortcutRowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val menu = LocalInWindowMenu.current
        var tapPosition by remember { mutableStateOf<Offset?>(null) }
        var rowSize by remember { mutableStateOf(IntSize.Zero) }
        var rowOrigin by remember { mutableStateOf(Offset.Zero) }
        Box(
            Modifier
                .weight(1f)
                .onSizeChanged { rowSize = it }
                .onGloballyPositioned { rowOrigin = it.positionInRoot() },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight()
                    .pointerInput(shortcut.packageName) {
                        awaitEachGesture {
                            tapPosition = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial,
                            ).position
                        }
                    }
                    .clickable(
                        onClickLabel = "Manage ${shortcut.name}",
                        onClick = {
                            if (canOpenMenu() && menu != null) {
                                val point = tapPosition ?: Offset(rowSize.width / 2f, rowSize.height / 2f)
                                menu.open(
                                    anchor = rowOrigin + point,
                                    actions = listOf(MenuAction("Edit", onEdit), MenuAction("Remove", onRemove)),
                                )
                            }
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShortcutIcon(shortcut, Modifier.size(36.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(shortcut.name, color = RemoteText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(shortcut.packageName, color = RemoteMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun ConfirmShortcutRemoval(shortcut: TvAppShortcut, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    ConfirmDialog(
        icon = Icons.Outlined.Delete,
        title = "Remove ${shortcut.name}?",
        message = "This removes the shortcut from this TV.",
        confirmLabel = "Remove",
        danger = true,
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

@Composable
fun ShortcutIcon(
    shortcut: TvAppShortcut,
    modifier: Modifier = Modifier,
) {
    val bitmap by rememberShortcutIconBitmap(shortcut.iconUri, shortcut.packageName, shortcut.name)
    val icon = bitmap
    if (icon == null) {
        Icon(Icons.Filled.Tv, contentDescription = null, modifier = modifier, tint = RemoteText)
    } else {
        Image(
            bitmap = icon.bitmap,
            contentDescription = null,
            modifier = modifier,
            colorFilter = icon.tint,
        )
    }
}

private val PACKAGE_ID = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
private val TV_APP_ID = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")

/** A real app ID shown as an example in the editor; Samsung has no verified one. */
private fun appIdExample(platform: TvPlatform): String? = when (platform) {
    TvPlatform.WEBOS -> "netflix"
    TvPlatform.ROKU -> "12"
    TvPlatform.ANDROID_TV, TvPlatform.SAMSUNG -> null
}

private class ShortcutSuggestion(
    val name: String,
    val id: String,
    val title: String = name,
    val allIds: List<String> = listOf(id),
) {
    fun matchesQuery(query: String) =
        name.contains(query, ignoreCase = true) || title.contains(query, ignoreCase = true)
}

/**
 * Apps to suggest for the selected TV. A connected webOS TV suggests only the apps it has;
 * otherwise known apps with an ID on the TV's platform are suggested.
 */
private fun shortcutSuggestions(
    platform: TvPlatform,
    installedApps: List<TvInstalledApp>?,
    currentId: String,
): List<ShortcutSuggestion> {
    // A connected TV that lists its apps suggests only those; Android TV can't list them.
    if (platform != TvPlatform.ANDROID_TV && installedApps != null) {
        return installedApps.map { app ->
            ShortcutSuggestion(TvAppCatalog.match(app.id, app.title)?.name ?: app.title, app.id, app.title)
        }
    }
    return TvAppCatalog.apps.mapNotNull { app ->
        val ids = app.ids(platform)
        val id = ids.firstOrNull { it == currentId } ?: ids.firstOrNull() ?: return@mapNotNull null
        ShortcutSuggestion(app.name, id, allIds = ids)
    }
}

private data class ShortcutArtwork(val bitmap: ImageBitmap, val tint: ColorFilter?)

@Composable
private fun rememberShortcutIconBitmap(iconUri: String?, packageName: String, name: String?): State<ShortcutArtwork?> {
    val context = LocalContext.current
    val asset = shortcutIconAsset(packageName, name)
    return produceState<ShortcutArtwork?>(initialValue = null, iconUri, asset, context) {
        value = withContext(Dispatchers.IO) {
            val customIcon = iconUri?.let { reference ->
                loadIconBitmap(ShortcutImageDownloader.isRasterReference(reference)) {
                    ShortcutImageDownloader.openStoredImage(context, reference)
                }
            }
            customIcon ?: asset?.let { loadIconBitmap(false) { context.assets.open("shortcut-icons/$it") } }
        }
    }
}

private fun loadIconBitmap(raster: Boolean, openStream: () -> java.io.InputStream?): ShortcutArtwork? =
    try {
        openStream()?.use {
            val bitmap = if (raster) ShortcutImageDownloader.renderRaster(it) else ShortcutImageDownloader.renderSvg(it)
            ShortcutArtwork(bitmap.asImageBitmap(), if (raster) null else ColorFilter.tint(RemoteText))
        }
    } catch (_: IOException) {
        null
    } catch (error: SecurityException) {
        Log.w("RemoteSettings", "Shortcut icon permission is no longer available", error)
        null
    }
