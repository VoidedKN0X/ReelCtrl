package com.vknxworks.reelctrl.ui.player

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Environment
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.text.CueGroup
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import com.vknxworks.reelctrl.MainActivity
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.Times
import com.vknxworks.reelctrl.ui.lock.findActivity
import com.vknxworks.reelctrl.ui.nav.LocalNavigator
import com.vknxworks.reelctrl.ui.nav.PipState
import com.vknxworks.reelctrl.ui.theme.CtrlType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The video player: full screen and always dark. Gestures (brightness on the left, volume on the right, seek
 * sideways, double-tap to jump or pause, pinch to zoom), locked controls, aspect ratio, subtitles and audio
 * tracks with their delays, the playback options, screenshots, picture-in-picture and Play as audio.
 */
@Composable
fun PlayerScreen() {
    val context = LocalContext.current
    val texts = LocalResources.current
    val smallestWidth = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp
    val c = context.container
    val p = c.playback
    val nav = LocalNavigator.current
    val activity = context.findActivity()
    val st by p.state.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val inPip = PipState.inPip
    var controls by remember { mutableStateOf(true) }
    var locked by rememberSaveable { mutableStateOf(false) }
    var aspect by rememberSaveable { mutableStateOf("best") }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var sheet by remember { mutableStateOf<String?>(null) }
    var texture by remember { mutableStateOf<SurfaceView?>(null) }
    var touchedAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val scope = rememberCoroutineScope()
    var feedbackJob by remember { mutableStateOf<Job?>(null) }
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    fun flash(text: String) {
        feedback = text
        feedbackJob?.cancel()
        feedbackJob = scope.launch { delay(900); feedback = null }
    }

    // While the player shows: the screen kept on, system bars hidden, brightness of its own, the rotation
    // following the video; all put back when leaving.
    DisposableEffect(Unit) {
        p.videoScreenOpen = true
        val window = activity?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets?.hide(WindowInsetsCompat.Type.systemBars())
        val oldOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose {
            p.videoScreenOpen = false
            insets?.show(WindowInsetsCompat.Type.systemBars())
            window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = oldOrientation
            // Leaving the player: the video carries on as audio, or pauses (Settings > Playback).
            val now = p.state.value
            if (activity?.isChangingConfigurations != true && now.item?.video == true && !now.audioOnly && !PipState.inPip) {
                if (c.settings.settings.value.backgroundVideo) p.setAudioOnly(true) else p.pause()
            }
            p.setBoost(1f)
        }
    }
    // Also while a stream stalls and loads on: the screen mustn't turn off in the middle of a film.
    val showing = st.playing || (st.playWhenReady && st.buffering)
    LaunchedEffect(showing, s.keepScreenOn) {
        val w = activity?.window ?: return@LaunchedEffect
        if (showing && s.keepScreenOn) w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    val landscape = st.videoWidth > 0 && st.videoWidth * st.pixelRatio >= st.videoHeight
    LaunchedEffect(landscape, st.videoWidth, st.audioOnly) {
        val a = activity ?: return@LaunchedEffect
        if (st.videoWidth > 0 && !st.audioOnly && smallestWidth < 600) {
            a.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    // The controls hide after a few seconds of playing.
    LaunchedEffect(controls, st.playing, touchedAt, sheet) {
        if (controls && st.playing && sheet == null) {
            delay(3_500)
            controls = false
        }
    }
    // Nothing to show any more (the queue was cleared): back.
    LaunchedEffect(st.hasMedia) { if (!st.hasMedia) nav.back() }
    BackHandler(enabled = locked) { flash(texts.getString(R.string.controls_locked)) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (st.item?.video == true && !st.audioOnly) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val density = LocalDensity.current
                val cw = with(density) { maxWidth.toPx() }
                val ch = with(density) { maxHeight.toPx() }
                val (w, h) = videoSize(st.videoWidth * st.pixelRatio, st.videoHeight.toFloat(), cw, ch, aspect)
                // The screen turned (or the window changed size): hand the surface to the player again, so the
                // decoder draws into the resized surface straight away.
                LaunchedEffect(cw, ch) {
                    delay(150)
                    texture?.let { sv -> p.player.clearVideoSurfaceView(sv); p.player.setVideoSurfaceView(sv) }
                }
                // A SurfaceView (the phone's compositor draws the video: the least power); zoom and moving
                // change its size and place.
                AndroidView(
                    factory = { ctx -> SurfaceView(ctx).also { sv -> texture = sv; p.player.setVideoSurfaceView(sv) } },
                    onRelease = { sv -> p.player.clearVideoSurfaceView(sv); if (texture === sv) texture = null },
                    modifier = Modifier
                        .offset { IntOffset(pan.x.roundToInt(), pan.y.roundToInt()) }
                        .requiredSize(with(density) { (w * zoom).toDp() }, with(density) { (h * zoom).toDp() }),
                )
            }
            Subtitles(s.subtitleSize, s.subtitleRgb)
        } else if (st.item != null) {
            AudioOnlyView(st.item!!.title, st.item!!.video, onShowVideo = { p.setAudioOnly(false) })
        }

        if (!inPip) {
            // Gestures over the whole picture.
            Box(
                Modifier.fillMaxSize().pointerInput(locked, s, aspect) {
                    playerGestures(
                        locked = locked,
                        s = s,
                        onTap = { controls = !controls; touchedAt = System.currentTimeMillis() },
                        onLockedTap = { controls = true; touchedAt = System.currentTimeMillis() },
                        onDoubleTap = { side ->
                            when (side) {
                                0 -> if (s.doubleTapSeek) { p.seekBy(-s.seekStep * 1000L); flash("−${s.seekStep} s") }
                                2 -> if (s.doubleTapSeek) { p.seekBy(s.seekStep * 1000L); flash("+${s.seekStep} s") }
                                else -> p.togglePlay()
                            }
                        },
                        onBrightness = { delta ->
                            val w = activity?.window ?: return@playerGestures
                            val cur = w.attributes.screenBrightness.takeIf { it >= 0 } ?: systemBrightness(context)
                            val v = (cur + delta).coerceIn(0.01f, 1f)
                            w.attributes = w.attributes.apply { screenBrightness = v }
                            flash(texts.getString(R.string.brightness_n, (v * 100).roundToInt()))
                        },
                        onVolume = { delta ->
                            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
                            val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max * p.currentBoost
                            val top = if (s.volumeBoost) 2f else 1f
                            val v = (volumeAcc(cur, delta)).coerceIn(0f, top)
                            if (v <= 1f) {
                                p.setBoost(1f)
                                val idx = (v * max).roundToInt()
                                if (idx != audio.getStreamVolume(AudioManager.STREAM_MUSIC)) audio.setStreamVolume(AudioManager.STREAM_MUSIC, idx, 0)
                            } else {
                                audio.setStreamVolume(AudioManager.STREAM_MUSIC, max.toInt(), 0)
                                p.setBoost(v)
                            }
                            flash(texts.getString(R.string.volume_n, (v * 100).roundToInt()))
                        },
                        onSeekPreview = { ms -> flash((if (ms >= 0) "+" else "−") + Times.duration(abs(ms)) + "\n" + Times.duration((p.player.currentPosition + ms).coerceAtLeast(0))) },
                        onSeek = { ms -> p.seekBy(ms) },
                        onZoom = { z, pn ->
                            zoom = (zoom * z).coerceIn(1f, 6f)
                            pan = if (zoom <= 1.01f) Offset.Zero else pan + pn
                        },
                        live = st.live,
                    )
                },
            )

            feedback?.let { f ->
                Text(
                    f, style = MaterialTheme.typography.titleLarge, color = Color.White,
                    modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 72.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 18.dp, vertical = 10.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            if (st.buffering && st.error == null) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)

            st.error?.let { err ->
                ErrorPanel(err, onRetry = { p.retry() }, onNext = if (st.index < st.count - 1) ({ p.skipBroken() }) else null, modifier = Modifier.align(Alignment.Center))
            }

            if (locked) {
                AnimatedVisibility(controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.CenterStart).safeDrawingPadding().padding(16.dp)) {
                    RoundButton(Icons.Outlined.Lock, stringResource(R.string.unlock_controls)) {
                        locked = false
                        flash(texts.getString(R.string.controls_unlocked))
                        controls = true
                    }
                }
            } else {
                AnimatedVisibility((controls || !st.playing) && st.error == null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
                    Controls(
                        onBack = { nav.back() },
                        onLock = { locked = true; controls = false; flash(texts.getString(R.string.controls_locked)) },
                        onTracks = { sheet = "tracks" },
                        onOptions = { sheet = "options" },
                        onAspect = {
                            aspect = ASPECTS[(ASPECTS.indexOf(aspect) + 1) % ASPECTS.size]
                            zoom = 1f
                            pan = Offset.Zero
                        },
                        aspectText = aspectLabel(aspect),
                        onPip = { (activity as? MainActivity)?.enterPip() },
                        onAudio = { p.setAudioOnly(true) },
                        onTouch = { touchedAt = System.currentTimeMillis() },
                    )
                }
            }
            if (st.error == null) st.resumedAtMs?.let {
                Text(
                    stringResource(R.string.start_over), style = MaterialTheme.typography.labelLarge, color = Color.Black,
                    modifier = Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(start = 20.dp, bottom = 110.dp)
                        .clip(RoundedCornerShape(50)).background(Color.White).clickable { p.startOver() }.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }

    when (sheet) {
        "tracks" -> TracksSheet { sheet = null }
        "options" -> OptionsSheet(
            onDismiss = { if (sheet == "options") sheet = null },
            aspect = aspect,
            onAspect = { aspect = it; zoom = 1f; pan = Offset.Zero },
            onScreenshot = { texture?.let { screenshot(context, it, st.item?.title ?: "ReelCtrl") } },
            onChapters = { sheet = "chapters" },
            onInfo = { sheet = "info" },
        )
        "chapters" -> ChaptersSheet { sheet = null }
        "info" -> PlayingInfoSheet { sheet = null }
    }
}

/** Volume steps: a swipe across the screen's height is the whole range. */
private fun volumeAcc(cur: Float, delta: Float) = cur + delta

private fun systemBrightness(context: Context): Float = runCatching {
    android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f
}.getOrDefault(0.5f)

/** The picture's size on screen for an aspect choice ([vw]×[vh] the video, [cw]×[ch] the screen). */
fun videoSize(vw: Float, vh: Float, cw: Float, ch: Float, aspect: String): Pair<Float, Float> {
    if (vw <= 0 || vh <= 0 || cw <= 0 || ch <= 0) return cw to ch
    val ratio = when (aspect) {
        "16:9" -> 16f / 9f
        "4:3" -> 4f / 3f
        "21:9" -> 2.35f
        "1:1" -> 1f
        else -> vw / vh
    }
    return when (aspect) {
        "stretch" -> cw to ch
        "fill" -> if (cw / ch > ratio) cw to cw / ratio else ch * ratio to ch
        "original" -> vw to vh
        else -> if (cw / ch > ratio) ch * ratio to ch else cw to cw / ratio
    }
}

/** Subtitles over the picture, in the chosen size and colour (styled ASS subtitles keep their own look). */
@Composable
private fun Subtitles(sizePercent: Int, rgb: Int) {
    val p = LocalContext.current.container.playback
    val colour = (0xFF000000.toInt() or rgb)
    AndroidView(
        factory = { ctx ->
            SubtitleView(ctx).also { v ->
                val listener = object : Player.Listener {
                    override fun onCues(cueGroup: CueGroup) = v.setCues(cueGroup.cues)
                }
                v.tag = listener
                p.player.addListener(listener)
                v.setCues(p.player.currentCues.cues)
            }
        },
        update = { v ->
            v.setApplyEmbeddedStyles(true)
            v.setStyle(CaptionStyleCompat(colour, Color.Transparent.toArgb(), Color.Transparent.toArgb(), CaptionStyleCompat.EDGE_TYPE_OUTLINE, Color.Black.toArgb(), null))
            v.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * sizePercent / 100f)
        },
        onRelease = { v -> (v.tag as? Player.Listener)?.let { p.player.removeListener(it) } },
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
    )
}

@Composable
private fun AudioOnlyView(title: String, video: Boolean, onShowVideo: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Outlined.Headphones, null, Modifier.size(64.dp), tint = Color.White.copy(alpha = 0.7f))
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(stringResource(R.string.video_as_audio), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f))
        if (video) {
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.show_video), style = MaterialTheme.typography.labelLarge, color = Color.Black,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White).clickable(onClick = onShowVideo).padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun ErrorPanel(text: String, onRetry: () -> Unit, onNext: (() -> Unit)?, modifier: Modifier) {
    Column(
        modifier.widthIn(max = 420.dp).padding(24.dp).clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(alpha = 0.8f)).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.wont_play), style = MaterialTheme.typography.titleLarge, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.try_again), color = Color.Black, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White).clickable(onClick = onRetry).padding(horizontal = 18.dp, vertical = 10.dp),
            )
            if (onNext != null) {
                Text(
                    stringResource(R.string.play_next_one), color = Color.White, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.2f)).clickable(onClick = onNext).padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, size: Int = 48, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, Modifier.size((size * 0.5f).dp), tint = Color.White) }
}

@Composable
private fun Controls(
    onBack: () -> Unit,
    onLock: () -> Unit,
    onTracks: () -> Unit,
    onOptions: () -> Unit,
    onAspect: () -> Unit,
    aspectText: String,
    onPip: () -> Unit,
    onAudio: () -> Unit,
    onTouch: () -> Unit,
) {
    val p = LocalContext.current.container.playback
    val st by p.state.collectAsStateWithLifecycle()
    val pos by p.position.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf<Float?>(null) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
        Row(Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = Color.White) }
            Text(st.item?.title.orEmpty(), style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
            IconButton(onClick = onTracks) { Icon(Icons.Outlined.Subtitles, stringResource(R.string.audio_and_subtitles), tint = Color.White) }
            IconButton(onClick = onOptions) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.playback_options), tint = Color.White) }
        }
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            RoundButton(Icons.Outlined.SkipPrevious, stringResource(R.string.previous), 52) { p.previous(); onTouch() }
            RoundButton(if (st.playWhenReady && !st.ended) Icons.Outlined.Pause else if (st.ended) Icons.Outlined.Replay else Icons.Outlined.PlayArrow, stringResource(if (st.playWhenReady) R.string.pause else R.string.play), 72) { p.togglePlay(); onTouch() }
            RoundButton(Icons.Outlined.SkipNext, stringResource(R.string.next), 52) { p.next(); onTouch() }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            st.chapters.lastOrNull { it.startMs <= pos }?.title?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(start = 8.dp))
            }
            if (st.live) {
                Text(stringResource(R.string.live).uppercase(), style = CtrlType.Label, color = Color.White, modifier = Modifier.padding(8.dp))
            } else {
                val dur = st.durationMs.coerceAtLeast(1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Times.duration(dragging?.let { (it * dur).toLong() } ?: pos), style = CtrlType.Data, color = Color.White)
                    Slider(
                        value = dragging ?: (pos.toFloat() / dur).coerceIn(0f, 1f),
                        onValueChange = { dragging = it; onTouch() },
                        onValueChangeFinished = { dragging?.let { p.seekTo((it * dur).toLong()) }; dragging = null },
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.3f)),
                    )
                    Text(Times.duration(st.durationMs), style = CtrlType.Data, color = Color.White)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onLock) { Icon(Icons.Outlined.LockOpen, stringResource(R.string.lock_controls), tint = Color.White) }
                Row(Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAspect).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AspectRatio, stringResource(R.string.aspect_ratio), tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text(aspectText, style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
                Spacer(Modifier.weight(1f))
                if (st.speed != 1f) Text(speedLabel(st.speed), style = CtrlType.Data, color = Color.White, modifier = Modifier.padding(end = 8.dp))
                IconButton(onClick = onAudio) { Icon(Icons.Outlined.Headphones, stringResource(R.string.play_as_audio), tint = Color.White) }
                IconButton(onClick = onPip) { Icon(Icons.Outlined.PictureInPictureAlt, stringResource(R.string.pip), tint = Color.White) }
            }
        }
    }
}

/**
 * The player's gestures: a tap shows or hides the controls; a double tap on the left or right jumps, in the
 * middle pauses; up and down on the left half sets the brightness, on the right half the volume; sideways
 * seeks; two fingers zoom and move the picture.
 */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.playerGestures(
    locked: Boolean,
    s: com.vknxworks.reelctrl.data.settings.Settings,
    onTap: () -> Unit,
    onLockedTap: () -> Unit,
    onDoubleTap: (side: Int) -> Unit,
    onBrightness: (Float) -> Unit,
    onVolume: (Float) -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSeek: (Long) -> Unit,
    onZoom: (Float, Offset) -> Unit,
    live: Boolean,
) {
    var lastTapAt = 0L
    var lastTapSide = -1
    var pendingTap: Job? = null
    val slop = viewConfiguration.touchSlop
    kotlinx.coroutines.coroutineScope {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = down.position
            val side = when {
                start.x < size.width / 3f -> 0
                start.x > size.width * 2f / 3f -> 2
                else -> 1
            }
            var mode = 0 // 0 undecided, 1 brightness, 2 volume, 3 seek, 4 zoom
            var total = Offset.Zero
            var seekMs = 0L
            var moved = false
            while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) break
                if (locked) continue
                if (pressed.size >= 2 && s.pinchZoom) {
                    mode = 4
                    moved = true
                    onZoom(event.calculateZoom(), event.calculatePan())
                    event.changes.forEach { it.consume() }
                    continue
                }
                if (mode == 4) continue
                val ch = event.changes.first()
                val d = ch.positionChange()
                total += d
                if (mode == 0 && total.getDistance() > slop) {
                    moved = true
                    mode = if (abs(total.x) > abs(total.y)) {
                        if (s.gestureSeek && !live) 3 else -1
                    } else if (start.x < size.width / 2f) {
                        if (s.gestureBrightness) 1 else -1
                    } else {
                        if (s.gestureVolume) 2 else -1
                    }
                }
                when (mode) {
                    1 -> { onBrightness(-d.y / (size.height * 0.8f)); ch.consume() }
                    2 -> { onVolume(-d.y / (size.height * 0.8f) * (if (s.volumeBoost) 2f else 1f)); ch.consume() }
                    3 -> {
                        // A swipe across the screen is 90 s, quicker swipes reach further.
                        seekMs = (total.x / size.width * 90_000).toLong()
                        onSeekPreview(seekMs)
                        ch.consume()
                    }
                }
            }
            if (locked) {
                onLockedTap()
                return@awaitEachGesture
            }
            if (mode == 3 && seekMs != 0L) onSeek(seekMs)
            if (moved) return@awaitEachGesture
            val now = System.currentTimeMillis()
            if (now - lastTapAt < 300 && lastTapSide == side) {
                pendingTap?.cancel()
                lastTapAt = 0
                onDoubleTap(side)
            } else {
                lastTapAt = now
                lastTapSide = side
                pendingTap?.cancel()
                pendingTap = launch {
                    delay(if (s.doubleTapSeek || side == 1) 260 else 0)
                    onTap()
                }
            }
        }
    }
}

/** Saves the picture as it is now in Pictures/ReelCtrl. */
private fun screenshot(context: Context, sv: SurfaceView, title: String) {
    val c = context.container
    val vs = c.playback.player.videoSize
    val w = (if (vs.width > 0) vs.width else sv.width).coerceIn(1, 4096)
    val h = (if (vs.height > 0) vs.height else sv.height).coerceIn(1, 4096)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val failed = { Toast.makeText(context, R.string.screenshot_failed, Toast.LENGTH_SHORT).show() }
    runCatching {
        PixelCopy.request(sv, bmp, { result ->
            if (result == PixelCopy.SUCCESS) save(context, bmp, title) else failed()
        }, android.os.Handler(android.os.Looper.getMainLooper()))
    }.onFailure { failed() }
}

private fun save(context: Context, bmp: Bitmap, title: String) {
    val c = context.container
    val name = title.replace(Regex("[/\\\\:*?\"<>|]"), "_").take(60) + " " + SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.ROOT).format(Date()) + ".png"
    c.appScope.launch {
        val ok = runCatching {
            withContext(Dispatchers.IO) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ReelCtrl")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val r = context.contentResolver
                val uri = r.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: error("no uri")
                r.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: error("no stream")
                r.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
        }.isSuccess
        withContext(Dispatchers.Main) {
            Toast.makeText(context, if (ok) context.getString(R.string.saved_name, name) else context.getString(R.string.screenshot_failed), Toast.LENGTH_SHORT).show()
        }
    }
}
