package app.juropolis.tvcontrol.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RemoteColorScheme = darkColorScheme(
    primary = RemoteAccent,
    onPrimary = RemoteBackground,
    background = RemoteBackground,
    onBackground = RemoteText,
    surface = RemoteSurface,
    onSurface = RemoteText,
    secondary = RemoteMuted,
    // Whatever Android draws itself, such as switches and text selection, in the same colors.
    surfaceVariant = RemoteSurfaceHighlight,
    onSurfaceVariant = RemoteMuted,
    surfaceContainer = RemoteSurface,
    surfaceContainerHigh = RemoteSurface,
    surfaceContainerHighest = RemoteSurfaceHighlight,
    outline = Color(0xFF6D6F92),
    outlineVariant = RemoteBorder,
    error = Color(0xFFFF9A9A),
)

@Composable
fun TVControlTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RemoteColorScheme,
        content = content,
    )
}

