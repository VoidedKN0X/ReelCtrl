package com.vknxworks.reelctrl.ui.player

import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.Times
import com.vknxworks.reelctrl.data.settings.EQ_PRESETS
import com.vknxworks.reelctrl.data.settings.SUBTITLE_COLOURS
import com.vknxworks.reelctrl.data.settings.SUBTITLE_SIZES
import com.vknxworks.reelctrl.player.PlayState
import com.vknxworks.reelctrl.ui.Open
import com.vknxworks.reelctrl.ui.components.ChoiceSheet
import com.vknxworks.reelctrl.ui.components.CtrlAlertDialog
import com.vknxworks.reelctrl.ui.components.CtrlBottomSheet
import com.vknxworks.reelctrl.ui.components.CtrlSwitch
import com.vknxworks.reelctrl.ui.components.CtrlTextField
import com.vknxworks.reelctrl.ui.components.SectionLabel
import com.vknxworks.reelctrl.ui.library.AddToPlaylistSheet
import com.vknxworks.reelctrl.ui.library.InfoLine
import com.vknxworks.reelctrl.ui.library.SheetAction
import com.vknxworks.reelctrl.ui.library.SheetTitle
import com.vknxworks.reelctrl.ui.lock.AppLock
import com.vknxworks.reelctrl.ui.nav.EqualizerRoute
import com.vknxworks.reelctrl.ui.nav.LocalNavigator
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import com.vknxworks.reelctrl.ui.theme.CtrlType
import com.vknxworks.reelctrl.ui.theme.PulseColors
import kotlinx.coroutines.launch

val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f)
val SLEEP_MINUTES = listOf(5, 10, 15, 30, 45, 60, 90)

/** Aspect ratios, as ReelCtrl for Linux names them. */
val ASPECTS = listOf("best", "fill", "stretch", "16:9", "4:3", "21:9", "1:1", "original")

@Composable
fun aspectLabel(a: String) = when (a) {
    "best" -> stringResource(R.string.aspect_best)
    "fill" -> stringResource(R.string.aspect_fill)
    "stretch" -> stringResource(R.string.aspect_stretch)
    "21:9" -> "2.35:1"
    "original" -> stringResource(R.string.aspect_original)
    else -> a
}

@Composable
fun speedLabel(s: Float) = if (kotlin.math.abs(s - 1f) < 0.001f) stringResource(R.string.normal) else "${(Math.round(s * 100) / 100f).toString().removeSuffix(".0")}×"

@Composable
fun presetName(key: String) = when (key) {
    "flat" -> stringResource(R.string.eq_flat)
    "classical" -> stringResource(R.string.eq_classical)
    "club" -> stringResource(R.string.eq_club)
    "dance" -> stringResource(R.string.eq_dance)
    "bass" -> stringResource(R.string.eq_bass)
    "bass_treble" -> stringResource(R.string.eq_bass_treble)
    "treble" -> stringResource(R.string.eq_treble)
    "headphones" -> stringResource(R.string.eq_headphones)
    "hall" -> stringResource(R.string.eq_hall)
    "live" -> stringResource(R.string.eq_live)
    "party" -> stringResource(R.string.eq_party)
    "pop" -> stringResource(R.string.eq_pop)
    "reggae" -> stringResource(R.string.eq_reggae)
    "rock" -> stringResource(R.string.eq_rock)
    "ska" -> stringResource(R.string.eq_ska)
    "soft" -> stringResource(R.string.eq_soft)
    "soft_rock" -> stringResource(R.string.eq_soft_rock)
    "techno" -> stringResource(R.string.eq_techno)
    else -> stringResource(R.string.eq_custom)
}

/** Small selectable pills (speed, size, colour). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: T?, onPick: (T) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) ->
            val sel = v == selected
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (sel) PulseColors.TabInk else CtrlColors.Text,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) PulseColors.TabFill else CtrlColors.Surface)
                    .border(1.dp, if (sel) PulseColors.TabFill else CtrlColors.ControlOutline, RoundedCornerShape(50))
                    .clickable { onPick(v) }.heightIn(min = 36.dp).padding(horizontal = 14.dp, vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun Label(text: String) = SectionLabel(text, Modifier.padding(start = 24.dp, top = 14.dp, bottom = 6.dp))

/** −/+ buttons for a delay (subtitles or sound): 0.1 s and 0.5 s steps, and back to in step. */
@Composable
private fun DelayRow(ms: Long, later: Int, earlier: Int, onChange: (Long) -> Unit) {
    val text = when {
        ms > 0 -> stringResource(later, Times.seconds(ms))
        ms < 0 -> stringResource(earlier, Times.seconds(ms))
        else -> stringResource(R.string.in_step)
    }
    Text(text, style = CtrlType.Data, color = CtrlColors.Text, modifier = Modifier.padding(start = 24.dp, bottom = 4.dp))
    Chips(listOf(-500L to "−0.5", -100L to "−0.1", 0L to "0", 100L to "+0.1", 500L to "+0.5"), null) { step -> onChange(if (step == 0L) 0 else ms + step) }
}

/** Audio and subtitles: the tracks, a subtitle file, the subtitles' look and both delays. */
@Composable
fun TracksSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val p = c.playback
    val st by p.state.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) p.addSubtitle(uri, Open.nameAndSize(context, uri).first)
    }
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        SheetTitle(stringResource(R.string.audio_and_subtitles))
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 20.dp)) {
            if (st.audioTracks.size > 1) {
                Label(stringResource(R.string.audio_track))
                Chips(st.audioTracks.map { it to it.label }, st.audioTracks.firstOrNull { it.selected }) { p.selectTrack(it) }
            }
            Label(stringResource(R.string.subtitles))
            val off = st.textTracks.none { it.selected }
            Chips(listOf(null to stringResource(R.string.off)) + st.textTracks.map { it to it.label }, if (off) null else st.textTracks.first { it.selected }) {
                if (it == null) p.subtitlesOff() else p.selectTrack(it)
            }
            SheetAction(Icons.Outlined.Subtitles, stringResource(R.string.add_subtitle), stringResource(R.string.add_subtitle_sub)) {
                AppLock.expectReturn()
                pick.launch(arrayOf("application/x-subrip", "text/*", "application/octet-stream", "*/*"))
            }
            Label(stringResource(R.string.subtitle_size))
            Chips(SUBTITLE_SIZES.map { it to "$it %" }, s.subtitleSize) { v -> c.appScope.launch { c.settings.update { it.copy(subtitleSize = v) } } }
            Label(stringResource(R.string.subtitle_colour))
            Chips(SUBTITLE_COLOURS.map { it.first to colourName(it.first) }, s.subtitleColour) { v -> c.appScope.launch { c.settings.update { it.copy(subtitleColour = v) } } }
            if (!st.live) {
                Label(stringResource(R.string.subtitle_delay))
                DelayRow(st.subDelayMs, R.string.subs_later, R.string.subs_earlier) { p.setSubtitleDelay(it) }
            }
            Label(stringResource(R.string.audio_delay))
            DelayRow(st.audioDelayMs, R.string.sound_later, R.string.sound_earlier) { p.setAudioDelay(it) }
            Text(stringResource(R.string.delays_note), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
        }
    }
}

@Composable
fun colourName(key: String) = when (key) {
    "yellow" -> stringResource(R.string.yellow)
    "green" -> stringResource(R.string.green)
    "cyan" -> stringResource(R.string.cyan)
    "grey" -> stringResource(R.string.grey)
    else -> stringResource(R.string.white)
}

/**
 * Playback options: speed, sleep timer, A-B repeat, jump to a time, chapters, repeat and shuffle, the equalizer,
 * and for videos screenshot, play as audio or show the video, aspect ratio; add to a playlist, information.
 */
@Composable
fun OptionsSheet(
    onDismiss: () -> Unit,
    aspect: String? = null,
    onAspect: ((String) -> Unit)? = null,
    onScreenshot: (() -> Unit)? = null,
    onChapters: () -> Unit,
    onInfo: () -> Unit,
) {
    val context = LocalContext.current
    val texts = LocalResources.current
    val c = context.container
    val p = c.playback
    val nav = LocalNavigator.current
    val st by p.state.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    var sleep by remember { mutableStateOf(false) }
    var jump by remember { mutableStateOf(false) }
    var aspects by remember { mutableStateOf(false) }
    var addTo by remember { mutableStateOf(false) }
    val q = st.item
    if (addTo && q != null) {
        AddToPlaylistSheet(listOf(Open.entry(q)), onDismiss = { addTo = false; onDismiss() })
        return
    }
    if (sleep) {
        val opts = listOf(0 to stringResource(R.string.off)) + SLEEP_MINUTES.map { it to pluralStringResource(R.plurals.n_minutes, it, it) } + listOf(-1 to stringResource(R.string.at_end_of_item))
        ChoiceSheet(stringResource(R.string.sleep_timer), opts, if (st.sleepAtEnd) -1 else if (st.sleepAtMs == null) 0 else null, onDismiss = { sleep = false; onDismiss() }) { m ->
            when (m) {
                0 -> p.setSleep(null, false)
                -1 -> { p.setSleep(null, true); p.toast(R.string.sleep_at_end) }
                else -> { p.setSleep(m, false); p.toast(texts.getString(R.string.sleep_set, pluralQuantity(context, m))) }
            }
            sleep = false
            onDismiss()
        }
        return
    }
    if (jump) {
        JumpDialog(onDismiss = { jump = false; onDismiss() })
        return
    }
    if (aspects && onAspect != null) {
        ChoiceSheet(stringResource(R.string.aspect_ratio), ASPECTS.map { it to aspectLabel(it) }, aspect, onDismiss = { aspects = false; onDismiss() }) {
            onAspect(it)
            aspects = false
            onDismiss()
        }
        return
    }
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        SheetTitle(stringResource(R.string.playback_options))
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Label(stringResource(R.string.speed))
            Chips(SPEEDS.map { it to speedLabel(it) }, SPEEDS.firstOrNull { kotlin.math.abs(it - st.speed) < 0.01f }) { p.setSpeed(it) }
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { p.setSpeed(st.speed - 0.05f) }) { Text("−0.05", color = CtrlColors.Text) }
                TextButton(onClick = { p.setSpeed(st.speed + 0.05f) }) { Text("+0.05", color = CtrlColors.Text) }
                Spacer(Modifier.width(8.dp))
                Text(speedLabel(st.speed), style = CtrlType.Data, color = CtrlColors.AccentText)
            }
            Spacer(Modifier.heightIn(min = 8.dp))
            val sleepText = when {
                st.sleepAtEnd -> stringResource(R.string.at_end_of_item)
                st.sleepAtMs != null -> stringResource(R.string.pauses_in, Times.duration(st.sleepAtMs!! - System.currentTimeMillis()))
                else -> stringResource(R.string.off)
            }
            SheetAction(Icons.Outlined.Bedtime, stringResource(R.string.sleep_timer), sleepText) { sleep = true }
            val abText = when {
                st.abA != null && st.abB != null -> stringResource(R.string.ab_repeating, Times.duration(st.abA!!), Times.duration(st.abB!!))
                st.abA != null -> stringResource(R.string.ab_a_at, Times.duration(st.abA!!))
                else -> stringResource(R.string.ab_tap)
            }
            if (!st.live) {
                SheetAction(Icons.Outlined.SyncAlt, stringResource(R.string.ab_repeat), abText) {
                    val (a, b) = p.abStep()
                    p.toast(if (a != null && b != null) R.string.ab_on else if (a != null) R.string.ab_a_set else R.string.ab_off)
                    onDismiss()
                }
                SheetAction(Icons.Outlined.AccessTime, stringResource(R.string.jump_to_time)) { jump = true }
            }
            if (st.chapters.isNotEmpty()) {
                SheetAction(Icons.AutoMirrored.Outlined.List, stringResource(R.string.chapters), pluralStringResource(R.plurals.n_chapters, st.chapters.size, st.chapters.size)) { onDismiss(); onChapters() }
            }
            SheetAction(
                if (st.repeat == Player.REPEAT_MODE_ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat, stringResource(R.string.repeat),
                stringResource(when (st.repeat) { Player.REPEAT_MODE_ALL -> R.string.repeat_all; Player.REPEAT_MODE_ONE -> R.string.repeat_one; else -> R.string.off }),
            ) { p.cycleRepeat() }
            if (st.count > 1) {
                Row(Modifier.fillMaxWidth().clickable { p.setShuffle(!st.shuffle) }.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Outlined.Shuffle, null, tint = CtrlColors.Text)
                    Spacer(Modifier.width(18.dp))
                    Text(stringResource(R.string.shuffle), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    CtrlSwitch(st.shuffle, onCheckedChange = null)
                }
            }
            SheetAction(Icons.Outlined.Equalizer, stringResource(R.string.equalizer), if (s.eqOn) presetName(s.eqPreset) else stringResource(R.string.off)) { onDismiss(); nav.navigate(EqualizerRoute) }
            if (q?.video == true) {
                if (onScreenshot != null && !st.audioOnly) SheetAction(Icons.Outlined.PhotoCamera, stringResource(R.string.screenshot), stringResource(R.string.screenshot_sub)) { onDismiss(); onScreenshot() }
                if (st.audioOnly) SheetAction(Icons.Outlined.Movie, stringResource(R.string.show_video)) { p.setAudioOnly(false); onDismiss() }
                else SheetAction(Icons.Outlined.Headphones, stringResource(R.string.play_as_audio), stringResource(R.string.play_as_audio_sub)) { p.setAudioOnly(true); onDismiss() }
                if (onAspect != null && !st.audioOnly) SheetAction(Icons.Outlined.AspectRatio, stringResource(R.string.aspect_ratio), aspectLabel(aspect ?: "best")) { aspects = true }
            }
            if (q != null) SheetAction(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.add_to_playlist)) { addTo = true }
            SheetAction(Icons.Outlined.Info, stringResource(R.string.information)) { onDismiss(); onInfo() }
        }
    }
}

private fun pluralQuantity(context: android.content.Context, m: Int) = context.resources.getQuantityString(R.plurals.n_minutes, m, m)

/** Jump to a time: hours, minutes and seconds. */
@Composable
fun JumpDialog(onDismiss: () -> Unit) {
    val p = LocalContext.current.container.playback
    var text by remember { mutableStateOf(Times.duration(p.player.currentPosition)) }
    val ms = Times.parse(text)
    CtrlAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.jump_to_time), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.jump_hint), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.heightIn(min = 12.dp))
                CtrlTextField(value = text, onValueChange = { text = it.take(12) }, singleLine = true, placeholder = { Text("0:00") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { ms?.let { p.seekTo(it) }; onDismiss() }, enabled = ms != null) { Text(stringResource(R.string.jump)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
    )
}

/** The chapters, the current one marked; tapping one jumps there. */
@Composable
fun ChaptersSheet(onDismiss: () -> Unit) {
    val p = LocalContext.current.container.playback
    val st by p.state.collectAsStateWithLifecycle()
    val pos by p.position.collectAsStateWithLifecycle()
    val current = st.chapters.indexOfLast { it.startMs <= pos }
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        SheetTitle(stringResource(R.string.chapters), pluralStringResource(R.plurals.n_chapters, st.chapters.size, st.chapters.size))
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            st.chapters.forEachIndexed { i, ch ->
                Row(Modifier.fillMaxWidth().clickable { p.seekTo(ch.startMs); onDismiss() }.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(Times.duration(ch.startMs), style = CtrlType.Data, color = if (i == current) CtrlColors.AccentText else CtrlColors.Muted, modifier = Modifier.width(72.dp))
                    Text(ch.title.ifBlank { stringResource(R.string.chapter_n, i + 1) }, style = MaterialTheme.typography.bodyLarge, color = if (i == current) CtrlColors.AccentText else CtrlColors.Text)
                }
            }
        }
    }
}

/** What's playing: file, size, length, picture size, codecs, the decoders in use. */
@Composable
fun PlayingInfoSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val p = context.container.playback
    val st by p.state.collectAsStateWithLifecycle()
    val q = st.item
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        SheetTitle(stringResource(R.string.information))
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (q == null) return@Column
            InfoLine(stringResource(R.string.title), q.title)
            if (q.uri.startsWith("http") || q.uri.startsWith("rtsp")) InfoLine(stringResource(R.string.address), com.vknxworks.reelctrl.data.media.shownAddress(q.uri))
            else InfoLine(stringResource(R.string.file), q.name ?: q.title)
            q.artist?.let { InfoLine(stringResource(R.string.artist), it) }
            q.album?.let { InfoLine(stringResource(R.string.album), it) }
            if (q.size > 0) InfoLine(stringResource(R.string.size), Formatter.formatShortFileSize(context, q.size))
            InfoLine(stringResource(R.string.length), if (st.live) stringResource(R.string.live) else Times.duration(st.durationMs))
            if (st.videoWidth > 0) InfoLine(stringResource(R.string.picture_size), "${st.videoWidth} × ${st.videoHeight}")
            val codecs = listOfNotNull(st.videoCodec, st.audioCodec).joinToString(", ")
            if (codecs.isNotEmpty()) InfoLine(stringResource(R.string.codecs), codecs)
            st.videoDecoder?.let { InfoLine(stringResource(if (st.software || it.startsWith("c2.android") || it.startsWith("OMX.google")) R.string.decoding_software else R.string.decoding_hardware), it) }
            st.audioDecoder?.let { InfoLine(stringResource(R.string.audio_track), it) }
            InfoLine(stringResource(R.string.playing_at), speedLabel(st.speed))
        }
    }
}

/** Unused-state helper for tracks: whether text tracks are switched off. */
fun PlayState.subtitlesOn() = textTracks.any { it.selected }

