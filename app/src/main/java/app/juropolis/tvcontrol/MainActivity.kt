package app.juropolis.tvcontrol

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.juropolis.tvcontrol.domain.RemoteCommand
import app.juropolis.tvcontrol.domain.TvConnectionPhase
import app.juropolis.tvcontrol.ui.RemoteViewModel
import app.juropolis.tvcontrol.ui.RemoteActivity
import app.juropolis.tvcontrol.ui.RemoteScreen
import app.juropolis.tvcontrol.ui.StartupSplash
import app.juropolis.tvcontrol.ui.SupportViewModel
import app.juropolis.tvcontrol.ui.theme.TVControlTheme

/** The narrow side of the smallest tablets, in dp: Android's own line between phones and tablets. */
private const val TABLET_MIN_WIDTH_DP = 600

class MainActivity : ComponentActivity() {
    private val remoteViewModel by lazy { ViewModelProvider(this)[RemoteViewModel::class.java] }
    private val supportViewModel by lazy { ViewModelProvider(this)[SupportViewModel::class.java] }
    private val tvVolumeKeys = mutableSetOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        // The system's launch screen is only the background; StartupSplash draws the logo.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        keepPhonesUpright()
        val freshStart = savedInstanceState == null
        // Start connecting to the TV now, while the first screen is still being set up.
        remoteViewModel
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        hideSystemBars()
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)

        // Keep the launch window until Compose has applied the saved layout.
        var remoteReady = false
        val decorView = window.decorView
        decorView.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!remoteReady) return false
                decorView.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
        setContent {
            TVControlTheme {
                val layout by remoteViewModel.remoteLayout.collectAsStateWithLifecycle()
                val connection by remoteViewModel.connectionState.collectAsStateWithLifecycle()
                var showSplash by rememberSaveable { mutableStateOf(freshStart) }
                layout?.let { savedLayout ->
                    Box(Modifier.fillMaxSize()) {
                        // The remote is there underneath, connecting, while the logo plays.
                        RemoteScreen(
                            layout = savedLayout,
                            viewModel = remoteViewModel,
                            support = supportViewModel,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (showSplash) {
                            StartupSplash(
                                ready = connection.phase == TvConnectionPhase.CONNECTED,
                                onFinished = { showSplash = false },
                            )
                        }
                    }
                    SideEffect { remoteReady = true }
                }
            }
        }
    }

    /**
     * Phones stay in portrait, however they're held; tablets and unfolded foldables rotate freely.
     * Decided here and not in the manifest, which can't tell them apart.
     */
    private fun keepPhonesUpright() {
        // The whole screen's narrow side, so an app window in split screen isn't taken for a phone.
        val narrowSideDp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val screen = windowManager.maximumWindowMetrics.bounds
            minOf(screen.width(), screen.height()) / resources.displayMetrics.density
        } else {
            resources.configuration.smallestScreenWidthDp.toFloat()
        }
        requestedOrientation = if (narrowSideDp < TABLET_MIN_WIDTH_DP) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        RemoteActivity.onTouch(event)
        return super.dispatchTouchEvent(event)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        // Keys such as the phone's volume buttons count as using the remote, for Keep screen on.
        RemoteActivity.mark()
    }

    override fun onResume() {
        super.onResume()
        // A purchase may have finished, been refunded or been made on another device meanwhile.
        supportViewModel.refresh()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Dialogs and the keyboard can bring the bars back; hide them again on return.
        if (hasFocus) hideSystemBars()
    }

    /** Full screen: the status and navigation bars appear over the remote only when swiped in. */
    private fun hideSystemBars() {
        window.hideSystemBars()
    }

    // Overriding dispatchKeyEvent is the standard way to catch the volume keys. Lint flags it only
    // because androidx.core marks its own ComponentActivity override as library-internal.
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val command = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> RemoteCommand.VolumeUp
            KeyEvent.KEYCODE_VOLUME_DOWN -> RemoteCommand.VolumeDown
            else -> return super.dispatchKeyEvent(event)
        }
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0) {
                    tvVolumeKeys.remove(event.keyCode)
                    if (remoteViewModel.canUsePhoneVolume()) tvVolumeKeys.add(event.keyCode)
                }
                if (event.keyCode in tvVolumeKeys) {
                    if (remoteViewModel.canUsePhoneVolume()) remoteViewModel.send(command)
                    return true
                }
            }
            KeyEvent.ACTION_UP -> if (tvVolumeKeys.remove(event.keyCode)) return true
        }
        return super.dispatchKeyEvent(event)
    }
}

/** Hides the status and navigation bars; a swipe from the edge shows them briefly over the content. */
internal fun android.view.Window.hideSystemBars() {
    WindowCompat.getInsetsController(this, decorView).apply {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.systemBars())
    }
}
