package com.vknxworks.reelctrl

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.reelctrl.ui.lock.AppLockGate
import com.vknxworks.reelctrl.ui.lock.GuardWindow
import com.vknxworks.reelctrl.ui.lock.AppLock
import com.vknxworks.reelctrl.ui.lock.lockCovering
import com.vknxworks.reelctrl.ui.nav.AppRoot
import com.vknxworks.reelctrl.ui.nav.OpenRequests
import com.vknxworks.reelctrl.ui.nav.HistoryRoute
import com.vknxworks.reelctrl.ui.nav.AudioRoute
import com.vknxworks.reelctrl.ui.nav.NowPlayingRoute
import com.vknxworks.reelctrl.ui.nav.PipState
import com.vknxworks.reelctrl.ui.nav.PlayerRoute
import com.vknxworks.reelctrl.ui.components.NotSavedNotice
import com.vknxworks.reelctrl.ui.components.SettingsNotice
import com.vknxworks.reelctrl.ui.nav.StreamRoute
import com.vknxworks.reelctrl.ui.Open
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.util.Rational
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.vknxworks.reelctrl.ui.theme.ReelCtrlTheme

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_NOW_PLAYING = "com.vknxworks.reelctrl.NOW_PLAYING"
        const val ACTION_STREAM = "com.vknxworks.reelctrl.STREAM"
        const val ACTION_MUSIC = "com.vknxworks.reelctrl.MUSIC"
        const val ACTION_HISTORY = "com.vknxworks.reelctrl.HISTORY"
        private const val KEY_HANDLED = "handled_intent"
    }

    override fun onResume() {
        super.onResume()
        // The lock's time-away check (side trips such as a file picker end here).
        val c = container
        AppLock.onMainScreenShown(c.vault.enabled, c.settings.settings.value.lockTimeout.millis)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent)
    }

    /**
     * What other apps and the system ask for: a video, song or playlist to play (a tap in a file manager, Open
     * with, a link to a stream), the screen behind the media notification, or a launcher shortcut.
     */
    private fun take(intent: Intent?) {
        intent ?: return
        handled = (handled - intentKey(intent) + intentKey(intent)).takeLast(10)
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                if (uri.scheme !in setOf("content", "file", "http", "https", "rtsp")) return
                // Once only, also after the activity is recreated.
                intent.action = null
                val type = intent.type
                lifecycleScope.launch {
                    if (uri.scheme == "content" || uri.scheme == "file") {
                        val list = Open.files(this@MainActivity, listOf(uri), listOf(type))
                        Open.play(this@MainActivity, list, nowPlaying = true)
                    } else {
                        container.streams.add(uri.toString())
                        Open.play(this@MainActivity, listOf(Open.fromUri(this@MainActivity, uri.toString(), "", null, type?.startsWith("audio/") != true)), nowPlaying = true)
                    }
                }
            }
            ACTION_NOW_PLAYING -> {
                intent.action = null
                val st = container.playback.state.value
                if (st.hasMedia) OpenRequests.pending.value = if (st.item?.video == true && !st.audioOnly) PlayerRoute else NowPlayingRoute
            }
            ACTION_STREAM -> { intent.action = null; OpenRequests.pending.value = StreamRoute }
            ACTION_MUSIC -> { intent.action = null; OpenRequests.pending.value = AudioRoute }
            ACTION_HISTORY -> { intent.action = null; OpenRequests.pending.value = HistoryRoute }
        }
    }

    /**
     * What the last intent taken was, kept across process death: Android brings back a task whose process was
     * killed with the intent that reopened it as the activity's own, so a file or stream opened then must be
     * played, while an intent already taken, handed back again after a restart, must not be played twice.
     */
    private var handled: List<String> = emptyList()

    private fun intentKey(i: Intent): String = listOf(i.action, i.dataString, i.type).joinToString("|")

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(KEY_HANDLED, ArrayList(handled))
    }

    /** Picture-in-picture when you leave the player while a video plays. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (wantsPip()) runCatching { enterPictureInPictureMode(pipParams()) }
    }

    private fun wantsPip(): Boolean {
        val p = container.playback
        val st = p.state.value
        return p.videoScreenOpen && st.item?.video == true && !st.audioOnly && st.playWhenReady
    }

    fun pipParams(): PictureInPictureParams {
        val st = container.playback.state.value
        val w = st.videoWidth.takeIf { it > 0 } ?: 16
        val h = st.videoHeight.takeIf { it > 0 } ?: 9
        val r = (w * st.pixelRatio / h).let { if (it.isNaN()) 16f / 9 else it }.coerceIn(1 / 2.39f, 2.39f)
        return PictureInPictureParams.Builder()
            .setAspectRatio(Rational((r * 1000).toInt(), 1000))
            .setSeamlessResizeEnabled(true)
            .build()
    }

    fun enterPip() {
        runCatching { enterPictureInPictureMode(pipParams()) }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PipState.inPip = isInPictureInPictureMode
        val c = container
        val timeout = c.settings.settings.value.lockTimeout.millis
        if (isInPictureInPictureMode) {
            // In picture-in-picture the app never leaves the screen for the app-wide check: count it as leaving.
            AppLock.onBackground(c.vault.enabled, timeout)
        } else if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
            AppLock.onForeground(c.vault.enabled, timeout)
        }
    }

    override fun onStop() {
        super.onStop()
        // The picture-in-picture window closed: the video stops (the sound doesn't carry on by itself).
        if (PipState.inPip && isFinishing.not()) {
            val p = container.playback
            if (p.videoScreenOpen && !p.state.value.audioOnly) p.pause()
        }
        container.playback.saveNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handled = savedInstanceState?.getStringArrayList(KEY_HANDLED).orEmpty()
        if (savedInstanceState == null || intent.action != null && intentKey(intent) !in handled) take(intent)
        enableEdgeToEdge()
        val c = container
        // Hidden from screenshots until the saved settings say otherwise, and no frame drawn before they're in.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val firstFrame = FirstFrameGate(this)
        setContent {
            // Follows the phone's dark theme setting. Status and navigation bars take the background colour,
            // with light icons in dark and dark icons in light.
            val dark = isSystemInDarkTheme()
            DisposableEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose { }
            }
            // Read before the settings: once this is true, the settings read below are the saved ones.
            val loaded by c.settings.loaded.collectAsStateWithLifecycle(false)
            val settings by c.settings.settings.collectAsStateWithLifecycle()
            SideEffect { if (loaded) firstFrame.ready = true }
            // "Hide in screenshots": FLAG_SECURE (also blanks the Recents preview). Always on, whatever the
            // switch says, while the lock screen or a PIN screen shows.
            val secure = !loaded || settings.hideScreenshots || lockCovering(c.vault)
            // "Hide in recent apps": a blank Recents card; screenshots still work. Always with the app lock on,
            // so Recents never shows what's behind the lock.
            val blankRecents = settings.hideRecents || c.vault.enabled
            // No overlays over the lock and PIN screens, and their content hidden from accessibility misuse.
            GuardWindow(lockCovering(c.vault), sensitive = true)
            LaunchedEffect(secure, blankRecents) {
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                setRecentsScreenshotEnabled(!blankRecents)
            }
            ReelCtrlTheme(dark) {
                // Nothing of the app is shown while the app lock is locked (picture-in-picture shows only the video).
                AppLockGate(bypass = PipState.inPip) {
                    AppRoot()
                    if (!PipState.inPip) SettingsNotice(c.settings.safe)
                    NotSavedNotice(c.settings.notSaved)
                }
            }
        }
    }
}

/** The Ctrl / Signal backgrounds behind the status and navigation bars: dark #08080A, light #F5F5F1. */
private val DARK_BAR = android.graphics.Color.rgb(8, 8, 10)
private val LIGHT_BAR = android.graphics.Color.rgb(245, 245, 241)

/**
 * Holds back the window's first frame until the saved settings have been applied to what is drawn, so the
 * app doesn't flash its default settings first. The system's start screen stays up for those few
 * milliseconds; after [MAX_WAIT_MS] the frame is drawn regardless.
 */
internal class FirstFrameGate(activity: ComponentActivity) {
    /** Set once a composition has run with the saved settings. */
    @Volatile
    var ready = false

    init {
        val content: View = activity.findViewById(android.R.id.content)
        val started = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ready && SystemClock.uptimeMillis() - started < MAX_WAIT_MS) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    private companion object {
        const val MAX_WAIT_MS = 500L
    }
}
