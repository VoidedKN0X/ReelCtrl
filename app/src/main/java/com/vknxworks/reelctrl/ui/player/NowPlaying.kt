package com.vknxworks.reelctrl.ui.player

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.Times
import com.vknxworks.reelctrl.data.settings.EQ_BANDS
import com.vknxworks.reelctrl.data.settings.EQ_PRESETS
import com.vknxworks.reelctrl.data.settings.Settings
import com.vknxworks.reelctrl.ui.Open
import com.vknxworks.reelctrl.ui.components.ChoiceSheet
import com.vknxworks.reelctrl.ui.components.CtrlBottomSheet
import com.vknxworks.reelctrl.ui.components.CtrlProgressBar
import com.vknxworks.reelctrl.ui.components.CtrlSquareButton
import com.vknxworks.reelctrl.ui.components.Group
import com.vknxworks.reelctrl.ui.components.GroupRow
import com.vknxworks.reelctrl.ui.components.GroupSwitch
import com.vknxworks.reelctrl.ui.components.MessageView
import com.vknxworks.reelctrl.ui.components.NameDialog
import com.vknxworks.reelctrl.ui.components.ScreenTopBar
import com.vknxworks.reelctrl.ui.components.SectionLabel
import com.vknxworks.reelctrl.ui.components.textLines
import com.vknxworks.reelctrl.ui.library.MediaRowFrame
import com.vknxworks.reelctrl.ui.library.SheetAction
import com.vknxworks.reelctrl.ui.library.SheetTitle
import com.vknxworks.reelctrl.ui.library.Thumb
import com.vknxworks.reelctrl.ui.nav.EqualizerRoute
import com.vknxworks.reelctrl.ui.nav.LocalNavigator
import com.vknxworks.reelctrl.ui.nav.NowPlayingRoute
import com.vknxworks.reelctrl.ui.nav.PlayerRoute
import com.vknxworks.reelctrl.ui.nav.QueueRoute
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import com.vknxworks.reelctrl.ui.theme.CtrlType
import com.vknxworks.reelctrl.ui.theme.PulseColors
import com.vknxworks.reelctrl.ui.theme.glass
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The mini player floating above the tabs: art, title, play/pause and next; tap for Now playing. */
@Composable
fun MiniPlayer() {
    val p = LocalContext.current.container.playback
    val nav = LocalNavigator.current
    val st by p.state.collectAsStateWithLifecycle()
    val pos by p.position.collectAsStateWithLifecycle()
    val q = st.item ?: return
    Column(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).clickable {
            nav.navigate(if (q.video && !st.audioOnly) PlayerRoute else NowPlayingRoute)
        },
    ) {
        Row(Modifier.padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(q.uri.takeIf { it.startsWith("content:") || it.startsWith("file:") }, q.video, Modifier.size(44.dp), cover = q.cover, edge = 160, shape = RoundedCornerShape(12.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(q.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = if (q.video && st.audioOnly) stringResource(R.string.video_as_audio) else q.artist
                if (!sub.isNullOrBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { p.togglePlay() }) {
                Icon(if (st.playWhenReady && !st.ended) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, stringResource(if (st.playWhenReady && !st.ended) R.string.pause else R.string.play))
            }
            if (st.index < st.count - 1) IconButton(onClick = { p.next() }) { Icon(Icons.Outlined.SkipNext, stringResource(R.string.next)) }
            else IconButton(onClick = { p.stop() }) { Icon(Icons.Outlined.Stop, stringResource(R.string.stop)) }
        }
        if (!st.live && st.durationMs > 0) {
            CtrlProgressBar((pos.toFloat() / st.durationMs).coerceIn(0f, 1f), Modifier.padding(horizontal = 14.dp).padding(bottom = 8.dp).height(3.dp), color = CtrlColors.Accent)
        }
    }
}

/** Now playing: the art, seek bar, shuffle, previous/next, repeat; queue, equalizer and options. */
@Composable
fun NowPlayingScreen() {
    val context = LocalContext.current
    val c = context.container
    val p = c.playback
    val nav = LocalNavigator.current
    val st by p.state.collectAsStateWithLifecycle()
    val pos by p.position.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<String?>(null) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    val q = st.item
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.now_playing), actions = {
            if (q != null) CtrlSquareButton(Icons.Outlined.MoreVert, stringResource(R.string.playback_options), onClick = { sheet = "options" })
        })
        if (q == null) {
            MessageView(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.nothing_playing))
            return@Column
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 28.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Thumb(q.uri.takeIf { it.startsWith("content:") || it.startsWith("file:") }, q.video, Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1f), cover = q.cover, edge = 720, shape = RoundedCornerShape(28.dp))
            Spacer(Modifier.height(22.dp))
            Text(q.title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold), textAlign = TextAlign.Center, maxLines = textLines(2), overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(q.artist, q.album).joinToString(" · ").ifEmpty { if (q.video && st.audioOnly) stringResource(R.string.video_as_audio) else "" }
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, textAlign = TextAlign.Center, maxLines = textLines(2), overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            if (st.live) {
                Text(stringResource(R.string.live).uppercase(), style = CtrlType.Label, color = CtrlColors.AccentText)
            } else {
                val dur = st.durationMs.coerceAtLeast(1)
                Slider(
                    value = dragging ?: (pos.toFloat() / dur).coerceIn(0f, 1f),
                    onValueChange = { dragging = it },
                    onValueChangeFinished = { dragging?.let { p.seekTo((it * dur).toLong()) }; dragging = null },
                    // Its start is so close to the edge that pulling it went back instead.
                    modifier = Modifier.systemGestureExclusion(),
                    colors = SliderDefaults.colors(thumbColor = PulseColors.Strong, activeTrackColor = PulseColors.Strong, inactiveTrackColor = CtrlColors.ProgressTrack),
                )
                Row(Modifier.fillMaxWidth()) {
                    Text(Times.duration(dragging?.let { (it * dur).toLong() } ?: pos), style = CtrlType.Data, color = CtrlColors.Muted)
                    Spacer(Modifier.weight(1f))
                    Text(Times.duration(st.durationMs), style = CtrlType.Data, color = CtrlColors.Muted)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { p.setShuffle(!st.shuffle) }, modifier = Modifier.semantics { toggleableState = ToggleableState(st.shuffle) }) { Icon(Icons.Outlined.Shuffle, stringResource(R.string.shuffle), tint = if (st.shuffle) CtrlColors.AccentText else CtrlColors.Muted) }
                IconButton(onClick = { p.previous() }, modifier = Modifier.size(56.dp)) { Icon(Icons.Outlined.SkipPrevious, stringResource(R.string.previous), Modifier.size(32.dp)) }
                Box(
                    Modifier.size(76.dp).clip(CircleShape).background(PulseColors.Strong).clickable { p.togglePlay() },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (st.playWhenReady && !st.ended) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, stringResource(if (st.playWhenReady) R.string.pause else R.string.play), Modifier.size(36.dp), tint = PulseColors.OnStrong) }
                IconButton(onClick = { p.next() }, enabled = st.index < st.count - 1 || st.repeat == Player.REPEAT_MODE_ALL, modifier = Modifier.size(56.dp)) { Icon(Icons.Outlined.SkipNext, stringResource(R.string.next), Modifier.size(32.dp)) }
                val repeatState = stringResource(
                    when (st.repeat) { Player.REPEAT_MODE_ONE -> R.string.repeat_one; Player.REPEAT_MODE_ALL -> R.string.repeat_all; else -> R.string.off },
                )
                IconButton(onClick = { p.cycleRepeat() }, modifier = Modifier.semantics { stateDescription = repeatState }) {
                    Icon(if (st.repeat == Player.REPEAT_MODE_ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat, stringResource(R.string.repeat), tint = if (st.repeat != Player.REPEAT_MODE_OFF) CtrlColors.AccentText else CtrlColors.Muted)
                }
            }
            Spacer(Modifier.height(14.dp))
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillAction(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.queue)) { nav.navigate(QueueRoute) }
                PillAction(Icons.Outlined.Equalizer, if (s.eqOn) presetName(s.eqPreset) else stringResource(R.string.equalizer)) { nav.navigate(EqualizerRoute) }
                if (q.video) PillAction(Icons.Outlined.Movie, stringResource(R.string.show_video)) { p.setAudioOnly(false); nav.navigate(PlayerRoute) }
                else if (st.sleepAtMs != null || st.sleepAtEnd) PillAction(Icons.Outlined.Bedtime, if (st.sleepAtEnd) stringResource(R.string.at_end_of_item) else Times.duration(st.sleepAtMs!! - System.currentTimeMillis())) { sheet = "options" }
            }
            st.error?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Error, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.material3.TextButton(onClick = { p.retry() }) { Text(stringResource(R.string.try_again)) }
                    if (st.index < st.count - 1) androidx.compose.material3.TextButton(onClick = { p.skipBroken() }) { Text(stringResource(R.string.play_next_one)) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    when (sheet) {
        "options" -> OptionsSheet(onDismiss = { if (sheet == "options") sheet = null }, onChapters = { sheet = "chapters" }, onInfo = { sheet = "info" })
        "chapters" -> ChaptersSheet { sheet = null }
        "info" -> PlayingInfoSheet { sheet = null }
    }
}

@Composable
private fun PillAction(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(CtrlColors.Surface).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = textLines(1), overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)))
    }
}

/** The queue: tap to play, move up or down, play next, remove; save it as a playlist. */
@Composable
fun QueueScreen() {
    val context = LocalContext.current
    val texts = LocalResources.current
    val c = context.container
    val p = c.playback
    val queue by p.queue.collectAsStateWithLifecycle()
    val current by p.queueIndex.collectAsStateWithLifecycle()
    var menuFor by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(Unit) { if (current > 2) list.scrollToItem(current - 1) }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.queue), actions = {
            if (queue.isNotEmpty()) CtrlSquareButton(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.save_as_playlist), onClick = { saving = true })
        })
        if (queue.isEmpty()) {
            MessageView(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.nothing_playing))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            itemsIndexed(queue) { i, q ->
                MediaRowFrame(
                    onClick = { p.playAt(i) }, onMore = { menuFor = i },
                    thumb = { Thumb(q.uri.takeIf { it.startsWith("content:") || it.startsWith("file:") }, q.video, Modifier.size(48.dp), cover = q.cover, edge = 160, shape = RoundedCornerShape(10.dp)) },
                    title = q.title, subtitle = listOfNotNull(q.artist, Times.duration(q.durationMs).takeIf { q.durationMs > 0 }).joinToString(" · "),
                    highlight = i == current,
                )
            }
        }
    }
    menuFor?.let { i ->
        val q = queue.getOrNull(i)
        if (q == null) {
            menuFor = null
        } else {
            CtrlBottomSheet(onDismissRequest = { menuFor = null }) {
                SheetTitle(q.title, q.artist)
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
                    SheetAction(Icons.Outlined.PlayArrow, stringResource(R.string.play)) { p.playAt(i); menuFor = null }
                    if (i != current) SheetAction(Icons.Outlined.SkipNext, stringResource(R.string.play_next)) { p.moveNext(i); menuFor = null }
                    if (i > 0) SheetAction(Icons.Outlined.ArrowUpward, stringResource(R.string.move_up)) { p.move(i, i - 1); menuFor = null }
                    if (i < queue.size - 1) SheetAction(Icons.Outlined.ArrowDownward, stringResource(R.string.move_down)) { p.move(i, i + 1); menuFor = null }
                    SheetAction(Icons.Outlined.RemoveCircleOutline, stringResource(R.string.remove_from_queue), color = CtrlColors.Error) { p.removeAt(i); menuFor = null }
                }
            }
        }
    }
    if (saving) {
        NameDialog(stringResource(R.string.save_as_playlist), "", onDismiss = { saving = false }) { name ->
            c.playlists.create(name, queue.map(Open::entry))
            Toast.makeText(context, texts.getString(R.string.saved_as, name), Toast.LENGTH_SHORT).show()
            saving = false
        }
    }
}

/** The equalizer: on or off, 18 presets, ten bands and a preamp, for everything ReelCtrl plays. */
@Composable
fun EqualizerScreen() {
    val c = LocalContext.current.container
    val s by c.settings.settings.collectAsStateWithLifecycle()
    var presets by remember { mutableStateOf(false) }
    fun set(f: (Settings) -> Settings) = c.appScope.launch { c.settings.update(f) }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.equalizer))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Group(footer = stringResource(R.string.eq_footer)) {
                GroupSwitch(stringResource(R.string.equalizer), checked = s.eqOn, icon = Icons.Outlined.Equalizer) { on -> set { it.copy(eqOn = on) } }
                GroupRow(stringResource(R.string.preset), presetName(s.eqPreset), showChevron = true, onClick = { presets = true })
            }
            Group(stringResource(R.string.preamp)) {
                EqSlider("", s.eqPreamp, -20f, 20f, s.eqOn) { v -> set { it.copy(eqPreamp = v) } }
            }
            Group(stringResource(R.string.bands)) {
                EQ_BANDS.forEachIndexed { i, hz ->
                    EqSlider(if (hz >= 1000) "${(hz / 100) / 10.0}".removeSuffix(".0") + " kHz" else "$hz Hz", s.eqBands[i], -24f, 12f, s.eqOn) { v ->
                        set { it.copy(eqBands = it.eqBands.toMutableList().also { b -> b[i] = v }, eqPreset = "custom") }
                    }
                }
                GroupRow(stringResource(R.string.reset), onClick = { set { it.copy(eqBands = List(10) { 0.0 }, eqPreamp = 0.0, eqPreset = "flat") } })
            }
        }
    }
    if (presets) {
        ChoiceSheet(stringResource(R.string.preset), EQ_PRESETS.map { it.first to presetName(it.first) }, s.eqPreset, onDismiss = { presets = false }) { k ->
            presets = false
            set { st -> st.copy(eqPreset = k, eqBands = EQ_PRESETS.first { it.first == k }.second, eqOn = true) }
        }
    }
}

@Composable
private fun EqSlider(label: String, value: Double, min: Float, max: Float, enabled: Boolean, onChange: (Double) -> Unit) {
    var v by remember(value) { mutableStateOf(value.toFloat()) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (label.isNotEmpty()) Text(label, style = CtrlType.Data, color = CtrlColors.Muted, modifier = Modifier.width(64.dp))
        Slider(
            value = v, onValueChange = { v = (it * 10).roundToInt() / 10f }, onValueChangeFinished = { onChange(v.toDouble()) },
            valueRange = min..max, enabled = enabled, modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = PulseColors.Strong, activeTrackColor = PulseColors.Strong, inactiveTrackColor = CtrlColors.ProgressTrack),
        )
        Text("%+.1f dB".format(v), style = CtrlType.Data, color = CtrlColors.Text, modifier = Modifier.width(72.dp), textAlign = TextAlign.End)
    }
}
