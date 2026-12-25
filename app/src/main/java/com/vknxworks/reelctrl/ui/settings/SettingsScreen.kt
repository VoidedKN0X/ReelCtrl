package com.vknxworks.reelctrl.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.SwipeLeft
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.ui.components.screenBottom
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.lock.LockVault
import com.vknxworks.reelctrl.data.settings.LockTimeout
import com.vknxworks.reelctrl.data.settings.SEEK_STEPS
import com.vknxworks.reelctrl.data.settings.SUBTITLE_COLOURS
import com.vknxworks.reelctrl.data.settings.SUBTITLE_SIZES
import com.vknxworks.reelctrl.data.settings.Settings
import com.vknxworks.reelctrl.ui.browse.rememberAddFolder
import com.vknxworks.reelctrl.ui.components.ConfirmDialog
import com.vknxworks.reelctrl.ui.components.Group
import com.vknxworks.reelctrl.ui.components.GroupChoice
import com.vknxworks.reelctrl.ui.components.GroupRow
import com.vknxworks.reelctrl.ui.components.GroupSwitch
import com.vknxworks.reelctrl.ui.components.ScreenTopBar
import com.vknxworks.reelctrl.ui.lock.AppLock
import com.vknxworks.reelctrl.ui.lock.PinRequest
import com.vknxworks.reelctrl.ui.lock.findActivity
import com.vknxworks.reelctrl.ui.nav.EqualizerRoute
import com.vknxworks.reelctrl.ui.nav.LocalNavigator
import com.vknxworks.reelctrl.ui.player.colourName
import com.vknxworks.reelctrl.ui.player.presetName
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import com.vknxworks.reelctrl.ui.theme.PulseAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** The languages offered for subtitles and sound (as ReelCtrl for Linux), named in the phone's language. */
val LANGUAGES = listOf("en", "nl", "fr", "de", "es", "it", "pt", "ja", "zh", "ko", "ru", "pl", "sv", "da", "no", "fi", "tr", "ar")

fun languageName(code: String): String =
    Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }

/**
 * Settings, opened from the You page: the library, playback, gestures, subtitles and languages, the equalizer,
 * appearance, backup, privacy and security.
 */
@Composable
fun SettingsScreen() {
    val c = LocalContext.current.container
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val set: ((Settings) -> Settings) -> Unit = { transform -> c.appScope.launch { c.settings.update(transform) } }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.settings))
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .screenBottom()
                .padding(top = 4.dp, bottom = 24.dp),
        ) {
            LibraryGroup(settings, set)
            PlaybackGroup(settings, set)
            GesturesGroup(settings, set)
            SubtitlesGroup(settings, set)
            AppearanceGroup()
            BackupGroup()
            PrivacyAndSecurityGroup(settings, set)
        }
    }
}

/** What's in the library: everything on the phone (with permission), the folders you added. */
@Composable
private fun LibraryGroup(s: Settings, set: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val add = rememberAddFolder()
    val askVideo = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) { set { it.copy(useVideosFolder = true) }; c.library.reload() } }
    val askAudio = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) { set { it.copy(useMusicFolder = true) }; c.library.reload() } }
    val scanning by c.library.scanning.collectAsStateWithLifecycle()
    Group(stringResource(R.string.library), footer = stringResource(R.string.library_footer)) {
        GroupSwitch(stringResource(R.string.videos_on_phone), stringResource(R.string.videos_on_phone_sub), checked = s.useVideosFolder && c.library.canReadVideos(), icon = Icons.Outlined.VideoLibrary) { on ->
            if (on && !c.library.canReadVideos()) { AppLock.expectReturn(); askVideo.launch(Manifest.permission.READ_MEDIA_VIDEO) } else set { it.copy(useVideosFolder = on) }
        }
        GroupSwitch(stringResource(R.string.music_on_phone), stringResource(R.string.music_on_phone_sub), checked = s.useMusicFolder && c.library.canReadAudio(), icon = Icons.Outlined.LibraryMusic) { on ->
            if (on && !c.library.canReadAudio()) { AppLock.expectReturn(); askAudio.launch(Manifest.permission.READ_MEDIA_AUDIO) } else set { it.copy(useMusicFolder = on) }
        }
        s.folders.forEach { f ->
            val name = remember(f) { c.library.folderName(Uri.parse(f)) }
            GroupRow(name, stringResource(R.string.folder_sub), icon = Icons.Outlined.Folder, trailing = {
                TextButton(onClick = {
                    // The access goes once the folder is off the saved list, or it would stay there without it.
                    c.appScope.launch {
                        if (c.settings.update { st -> st.copy(folders = st.folders - f) }) {
                            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(f), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                        }
                    }
                }) { Text(stringResource(R.string.remove), color = CtrlColors.Error) }
            })
        }
        GroupRow(stringResource(R.string.add_folder), stringResource(R.string.add_folder_sub), icon = Icons.Outlined.CreateNewFolder, onClick = add)
        GroupRow(
            stringResource(R.string.read_library_again),
            stringResource(if (scanning) R.string.reading_library else R.string.read_library_again_sub),
            icon = Icons.Outlined.Autorenew,
            onClick = { c.art.clear(); c.library.reload(forget = true) },
        )
    }
}

@Composable
private fun PlaybackGroup(s: Settings, set: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val saveLog = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val app = context.applicationContext
        c.appScope.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(c.diagnostics.text().toByteArray()) } ?: error("no stream") } }.isSuccess
            withContext(Dispatchers.Main) { Toast.makeText(app, if (ok) R.string.saved else R.string.save_failed, Toast.LENGTH_SHORT).show() }
        }
    }
    Group(stringResource(R.string.playback)) {
        GroupSwitch(stringResource(R.string.resume_videos), stringResource(R.string.resume_videos_sub), checked = s.resumeVideo, icon = Icons.Outlined.PlayCircle) { on -> set { it.copy(resumeVideo = on) } }
        GroupSwitch(stringResource(R.string.resume_audio), stringResource(R.string.resume_audio_sub), checked = s.resumeAudio, icon = Icons.Outlined.Headphones) { on -> set { it.copy(resumeAudio = on) } }
        GroupSwitch(stringResource(R.string.keep_history), stringResource(R.string.keep_history_sub), checked = s.history, icon = Icons.Outlined.History) { on -> set { it.copy(history = on) } }
        GroupSwitch(stringResource(R.string.autoplay_next), stringResource(R.string.autoplay_next_sub), checked = s.autoplayNext, icon = Icons.Outlined.FastForward) { on -> set { it.copy(autoplayNext = on) } }
        GroupSwitch(stringResource(R.string.background_video), stringResource(R.string.background_video_sub), checked = s.backgroundVideo, icon = Icons.Outlined.Headphones) { on -> set { it.copy(backgroundVideo = on) } }
        GroupSwitch(stringResource(R.string.keep_screen_on), stringResource(R.string.keep_screen_on_sub), checked = s.keepScreenOn, icon = Icons.Outlined.LightMode) { on -> set { it.copy(keepScreenOn = on) } }
        GroupSwitch(stringResource(R.string.hardware_decoding), stringResource(R.string.hardware_decoding_sub), checked = s.hardwareDecoding, icon = Icons.Outlined.Memory) { on -> set { it.copy(hardwareDecoding = on) } }
        GroupRow(stringResource(R.string.equalizer), if (s.eqOn) presetName(s.eqPreset) else stringResource(R.string.off), icon = Icons.Outlined.Equalizer, showChevron = true, onClick = { nav.navigate(EqualizerRoute) })
        GroupSwitch(stringResource(R.string.diagnostics), stringResource(R.string.diagnostics_sub), checked = s.playbackDiagnostics, icon = Icons.Outlined.BugReport) { on ->
            if (!on) c.diagnostics.clear()
            set { it.copy(playbackDiagnostics = on) }
        }
        if (s.playbackDiagnostics) {
            GroupRow(stringResource(R.string.save_log), stringResource(R.string.save_log_sub), icon = Icons.Outlined.Save, onClick = { AppLock.expectReturn(); saveLog.launch("reelctrl-playback.log") })
        }
    }
}

@Composable
private fun GesturesGroup(s: Settings, set: ((Settings) -> Settings) -> Unit) {
    Group(stringResource(R.string.gestures), footer = stringResource(R.string.gestures_footer)) {
        GroupSwitch(stringResource(R.string.swipe_volume), checked = s.gestureVolume, icon = Icons.AutoMirrored.Outlined.VolumeUp) { on -> set { it.copy(gestureVolume = on) } }
        GroupSwitch(stringResource(R.string.swipe_brightness), checked = s.gestureBrightness, icon = Icons.Outlined.BrightnessMedium) { on -> set { it.copy(gestureBrightness = on) } }
        GroupSwitch(stringResource(R.string.swipe_seek), checked = s.gestureSeek, icon = Icons.Outlined.SwipeLeft) { on -> set { it.copy(gestureSeek = on) } }
        GroupSwitch(stringResource(R.string.double_tap_seek), checked = s.doubleTapSeek, icon = Icons.Outlined.TouchApp) { on -> set { it.copy(doubleTapSeek = on) } }
        val steps = SEEK_STEPS.map { it to pluralStringResource(R.plurals.n_seconds, it, it) }
        GroupChoice(stringResource(R.string.double_tap_jumps), steps, s.seekStep, icon = Icons.Outlined.Timer) { v -> set { it.copy(seekStep = v) } }
        GroupSwitch(stringResource(R.string.pinch_zoom), checked = s.pinchZoom, icon = Icons.Outlined.ZoomIn) { on -> set { it.copy(pinchZoom = on) } }
        GroupSwitch(stringResource(R.string.volume_boost), stringResource(R.string.volume_boost_sub), checked = s.volumeBoost, icon = Icons.AutoMirrored.Outlined.VolumeUp) { on -> set { it.copy(volumeBoost = on) } }
    }
}

@Composable
private fun SubtitlesGroup(s: Settings, set: ((Settings) -> Settings) -> Unit) {
    val langs = listOf("" to stringResource(R.string.as_the_file_says)) + LANGUAGES.map { it to languageName(it) }
    Group(stringResource(R.string.subtitles_and_languages)) {
        GroupSwitch(stringResource(R.string.load_subtitle_files), stringResource(R.string.load_subtitle_files_sub), checked = s.subtitlesAutoload, icon = Icons.Outlined.Subtitles) { on -> set { it.copy(subtitlesAutoload = on) } }
        GroupChoice(stringResource(R.string.subtitle_size), SUBTITLE_SIZES.map { it to "$it %" }, s.subtitleSize, icon = Icons.Outlined.FormatSize) { v -> set { it.copy(subtitleSize = v) } }
        GroupChoice(stringResource(R.string.subtitle_colour), SUBTITLE_COLOURS.map { it.first to colourName(it.first) }, s.subtitleColour, icon = Icons.Outlined.FormatColorText) { v -> set { it.copy(subtitleColour = v) } }
        GroupChoice(stringResource(R.string.subtitle_language), langs, s.subtitleLanguage, icon = Icons.Outlined.Language) { v -> set { it.copy(subtitleLanguage = v) } }
        GroupChoice(stringResource(R.string.audio_language), langs, s.audioLanguage, icon = Icons.Outlined.RecordVoiceOver) { v -> set { it.copy(audioLanguage = v) } }
    }
}

@Composable
private fun AppearanceGroup() {
    Group(stringResource(R.string.pulse_appearance)) {
        GroupSwitch(
            stringResource(R.string.pulse_wallpaper),
            stringResource(R.string.pulse_wallpaper_subtitle),
            checked = PulseAccent.enabled,
            onChange = { PulseAccent.set(it) },
        )
        GroupSwitch(
            stringResource(R.string.island_reduce_transparency),
            stringResource(R.string.island_reduce_transparency_subtitle),
            checked = PulseAccent.reduceTransparency,
            onChange = { PulseAccent.changeReduceTransparency(it) },
        )
    }
}

/** Privacy and security: offline, the shared Ctrl series app lock, the history, hiding ReelCtrl in screenshots. */
@Composable
private fun PrivacyAndSecurityGroup(settings: Settings, set: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val bioAvailable = remember { AppLock.biometricAvailable(context) }
    val lockOn = c.vault.enabled
    var confirmClear by remember { mutableStateOf(false) }
    Group(stringResource(R.string.group_privacy)) {
        GroupRow(stringResource(R.string.network), stringResource(R.string.network_sub), icon = Icons.Outlined.Wifi)
        GroupSwitch(
            stringResource(R.string.app_lock),
            stringResource(R.string.app_lock_subtitle),
            checked = lockOn,
            icon = Icons.Outlined.Lock,
        ) { on -> AppLock.request = if (on) PinRequest.ENABLE else PinRequest.DISABLE }
        if (lockOn) {
            GroupRow(
                stringResource(R.string.lock_change_pin),
                stringResource(R.string.lock_change_pin_subtitle, LockVault.PIN_MIN),
                icon = Icons.Outlined.Password,
                showChevron = true,
                onClick = { AppLock.request = PinRequest.CHANGE },
            )
            GroupSwitch(
                stringResource(R.string.lock_fingerprint),
                stringResource(if (bioAvailable || c.vault.biometricEnabled) R.string.lock_fingerprint_subtitle else R.string.lock_fingerprint_unavailable),
                checked = c.vault.biometricEnabled,
                icon = Icons.Outlined.Fingerprint,
            ) { on ->
                if (!on) {
                    c.vault.disableBiometric()
                } else if (bioAvailable) {
                    val activity = context.findActivity()
                    val cipher = c.vault.biometricEnrolCipher()
                    if (activity == null || cipher == null) {
                        Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                    } else {
                        AppLock.biometricPrompt(
                            activity,
                            context.getString(R.string.lock_fingerprint_enable_title),
                            context.getString(R.string.lock_fingerprint_enable_subtitle),
                            cipher,
                        ) { unlocked ->
                            if (!c.vault.finishBiometricEnrol(unlocked)) {
                                Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
            GroupChoice(
                stringResource(R.string.lock_again),
                LockTimeout.entries.map { it to stringResource(it.label) },
                settings.lockTimeout,
                icon = Icons.Outlined.Timer,
            ) { t -> set { it.copy(lockTimeout = t) } }
        }
        GroupRow(stringResource(R.string.clear_history), stringResource(R.string.clear_history_sub), icon = Icons.Outlined.DeleteSweep, onClick = { confirmClear = true })
        GroupSwitch(
            stringResource(R.string.hide_screenshots),
            stringResource(R.string.hide_screenshots_subtitle),
            checked = settings.hideScreenshots,
            icon = Icons.Outlined.VisibilityOff,
        ) { on -> set { it.copy(hideScreenshots = on) } }
        GroupSwitch(
            stringResource(R.string.hide_recents),
            stringResource(R.string.hide_recents_subtitle),
            checked = settings.hideRecents,
            icon = Icons.Outlined.Layers,
        ) { on -> set { it.copy(hideRecents = on) } }
    }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.clear_history_title),
            body = stringResource(R.string.clear_history_body) + (if (c.progress.aside.collectAsStateWithLifecycle().value || c.streams.aside.collectAsStateWithLifecycle().value) " " + stringResource(R.string.clear_history_aside) else ""),
            confirm = stringResource(R.string.clear),
            onDismiss = { confirmClear = false },
            onConfirm = {
                c.progress.clearHistory()
                c.streams.reset()
                confirmClear = false
                Toast.makeText(context, R.string.history_cleared, Toast.LENGTH_SHORT).show()
            },
        )
    }
}
