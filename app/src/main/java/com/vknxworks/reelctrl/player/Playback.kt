package com.vknxworks.reelctrl.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.vknxworks.reelctrl.data.media.signInFor
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.data.media.ByteSource
import com.vknxworks.reelctrl.data.media.Chapter
import com.vknxworks.reelctrl.data.media.Chapters
import com.vknxworks.reelctrl.data.media.Mime
import com.vknxworks.reelctrl.data.media.SubFile
import com.vknxworks.reelctrl.data.media.Times
import com.vknxworks.reelctrl.data.settings.Settings
import com.vknxworks.reelctrl.data.store.ProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.nio.ByteBuffer

/** Something in the queue: a file or a stream, with what to show for it. */
data class QueueItem(
    val uri: String,
    val title: String,
    val video: Boolean,
    val artist: String? = null,
    val album: String? = null,
    val durationMs: Long = 0,
    val mime: String? = null,
    /** A cover picture in the song's folder, when the file has none. */
    val cover: String? = null,
    val subtitles: List<SubFile> = emptyList(),
    val size: Long = 0,
    val name: String? = null,
)

/** An audio or subtitle track of what's playing. */
data class TrackChoice(val type: Int, val groupIndex: Int, val trackIndex: Int, val label: String, val selected: Boolean)

data class PlayState(
    val item: QueueItem? = null,
    val index: Int = -1,
    val count: Int = 0,
    val playing: Boolean = false,
    val playWhenReady: Boolean = false,
    val buffering: Boolean = false,
    val ended: Boolean = false,
    val durationMs: Long = 0,
    val live: Boolean = false,
    val speed: Float = 1f,
    val repeat: Int = Player.REPEAT_MODE_OFF,
    val shuffle: Boolean = false,
    val audioOnly: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val pixelRatio: Float = 1f,
    val error: String? = null,
    val sleepAtMs: Long? = null,
    val sleepAtEnd: Boolean = false,
    val abA: Long? = null,
    val abB: Long? = null,
    val subDelayMs: Long = 0,
    val audioDelayMs: Long = 0,
    val chapters: List<Chapter> = emptyList(),
    /** Where it carried on from, for a moment after it did ("Start over"). */
    val resumedAtMs: Long? = null,
    val software: Boolean = false,
    val audioTracks: List<TrackChoice> = emptyList(),
    val textTracks: List<TrackChoice> = emptyList(),
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val videoDecoder: String? = null,
    val audioDecoder: String? = null,
) {
    val hasMedia: Boolean get() = item != null
}

/**
 * The one player behind everything ReelCtrl plays (Media3's ExoPlayer, on the main thread): the queue, resume
 * and history, repeat and shuffle, speed, the sleep timer, A-B repeat, the delays, the equalizer, chapters,
 * the hardware decoder with a software fallback, and a watchdog that never leaves an endless spinner. The
 * [PlaybackService] puts it in a media session (notification, lock screen, headsets).
 */
class Playback(
    private val context: Context,
    private val settings: StateFlow<Settings>,
    private val progress: ProgressRepository,
    private val diag: Diagnostics,
) {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sound = SoundProcessor()
    @Volatile private var softwareOnly = false
    @Volatile private var subOffsetUs = 0L
    private var _player: ExoPlayer? = null
    private val items = HashMap<String, QueueItem>()
    private var nextId = 0L

    private val _state = MutableStateFlow(PlayState())
    val state: StateFlow<PlayState> = _state.asStateFlow()
    private val _position = MutableStateFlow(0L)
    /** The position, four times a second while playing. */
    val position: StateFlow<Long> = _position.asStateFlow()
    private val _queue = MutableStateFlow<List<QueueItem>>(emptyList())
    /** The queue in play order (shuffled when shuffle is on), and where the current item is in it. */
    val queue: StateFlow<List<QueueItem>> = _queue.asStateFlow()
    private val _queueIndex = MutableStateFlow(-1)
    val queueIndex: StateFlow<Int> = _queueIndex.asStateFlow()
    /** The volume above 100 % ("Volume up to 200 %"), 1..2. */
    private var boost = 1f
    /** The player wants to show the video (the video player screen is open). */
    var videoScreenOpen = false

    private var sleepJob: Job? = null
    private var tickJob: Job? = null
    private var lastNoteMs = 0L
    private var lastUri: String? = null
    private var lastPos = 0L
    private var lastDur = 0L
    private var stallSince = 0L
    private var stuckPos = -1L
    private var stuckSince = 0L
    private var kicked = false
    private var resumedJob: Job? = null
    private var controller: MediaController? = null

    val player: ExoPlayer
        get() = _player ?: build().also { _player = it }

    val hasPlayer: Boolean get() = _player != null

    init {
        scope.launch {
            settings.collect { s ->
                applySound(s)
                _player?.let { applySettings(it, s) }
            }
        }
    }

    private fun build(): ExoPlayer {
        val codecs = MediaCodecSelector { mime, secure, tunneling ->
            val all = MediaCodecUtil.getDecoderInfos(mime, secure, tunneling)
            if (softwareOnly && MimeTypes.isVideo(mime)) all.filter { it.softwareOnly }.ifEmpty { all } else all
        }
        val renderers = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf<AudioProcessor>(sound))
                    .build()
        }.setMediaCodecSelector(codecs).setEnableDecoderFallback(true)
        // A 30 s buffer for streams, as ReelCtrl for Linux.
        val load = DefaultLoadControl.Builder().setBufferDurationsMs(15_000, 30_000, 1_500, 3_000).build()
        // The player leaves out the name and password of an http address (name:password@host), so the server refused it.
        val data = ResolvingDataSource.Factory(DefaultDataSource.Factory(context)) { spec ->
            signInFor(spec.uri.toString())?.let { spec.withAdditionalHeaders(mapOf("Authorization" to it)) } ?: spec
        }
        val sources = DefaultMediaSourceFactory(data).setSubtitleParserFactory(SubtitleShift { subOffsetUs })
        val p = ExoPlayer.Builder(context, renderers)
            .setMediaSourceFactory(sources)
            .setLoadControl(load)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            // No playback metrics handed to Android's media metrics service: ReelCtrl is telemetry-free.
            .setUsePlatformDiagnostics(false)
            .build()
        p.addListener(listener)
        p.addAnalyticsListener(analytics)
        applySettings(p, settings.value)
        return p
    }

    private fun applySettings(p: ExoPlayer, s: Settings) {
        val params = p.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(s.audioLanguage.ifEmpty { null })
            .setPreferredTextLanguage(s.subtitleLanguage.ifEmpty { null })
            .build()
        if (params != p.trackSelectionParameters) p.trackSelectionParameters = params
        updatePauseAtEnd()
    }

    private fun applySound(s: Settings = settings.value) {
        sound.params = SoundParams(eqOn = s.eqOn, bands = s.eqBands, preampDb = s.eqPreamp, gain = boost, delayMs = _state.value.audioDelayMs)
    }

    // ---------- The service ----------

    /** Connects to the media session service, which starts it (notification, lock screen, headsets). */
    private fun ensureService() {
        if (controller?.isConnected == true) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            runCatching { future.get() }.onSuccess { c ->
                controller?.release()
                controller = c
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /** The service went away (closed from Recents while nothing played). */
    fun serviceStopped() {
        controller?.release()
        controller = null
    }

    // ---------- The queue ----------

    private fun mediaItem(q: QueueItem): MediaItem {
        val id = "q${nextId++}"
        items[id] = q
        val s = settings.value
        val subs = q.subtitles.mapIndexedNotNull { i, f ->
            val type = Mime.subtitleType(f.name) ?: return@mapIndexedNotNull null
            val lang = f.name.removeSuffix("." + f.name.substringAfterLast('.')).substringAfterLast('.', "").takeIf { it.length in 2..3 && it.all(Char::isLetter) }
            val preferred = s.subtitleLanguage.isNotEmpty() && lang == s.subtitleLanguage
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(f.uri))
                .setMimeType(type)
                .setLanguage(lang)
                .setLabel(f.name)
                .setSelectionFlags(if (s.subtitlesAutoload && (i == 0 || preferred)) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }
        val meta = MediaMetadata.Builder()
            .setTitle(q.title)
            .setArtist(q.artist)
            .setAlbumTitle(q.album)
            .setArtworkUri(if (q.uri.startsWith("content:") || q.uri.startsWith("file:")) Uri.parse(q.uri) else null)
            .setMediaType(if (q.video) MediaMetadata.MEDIA_TYPE_VIDEO else MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .build()
        val mime = when {
            q.uri.substringBefore('?').endsWith(".m3u8", true) -> MimeTypes.APPLICATION_M3U8
            q.uri.substringBefore('?').endsWith(".mpd", true) -> MimeTypes.APPLICATION_MPD
            q.uri.startsWith("rtsp:", true) -> MimeTypes.APPLICATION_RTSP
            else -> null
        }
        return MediaItem.Builder().setMediaId(id).setUri(q.uri).setMimeType(mime).setMediaMetadata(meta).setSubtitleConfigurations(subs).build()
    }

    fun itemOf(m: MediaItem?): QueueItem? = m?.mediaId?.let { items[it] }

    /** Plays [list] from [start]. [fromMs] null: where you left off (when that's on). */
    fun play(list: List<QueueItem>, start: Int = 0, fromMs: Long? = null, shuffle: Boolean = false, asAudio: Boolean = false) {
        if (list.isEmpty()) return
        noteNow()
        val p = player
        items.clear()
        val first = start.coerceIn(0, list.size - 1)
        var pos = fromMs ?: 0L
        var resumed: Long? = null
        if (fromMs == null) resumeAt(list[first])?.let { pos = it; resumed = it }
        resetPerItem()
        setAudioOnly(asAudio, quiet = true)
        softwareOnly = !settings.value.hardwareDecoding
        p.shuffleModeEnabled = shuffle
        p.setMediaItems(list.map(::mediaItem), if (shuffle && start == 0) C.INDEX_UNSET else first, if (shuffle && start == 0) C.TIME_UNSET else pos)
        if (shuffle && start == 0) {
            val firstShuffled = p.currentTimeline.getFirstWindowIndex(true)
            if (firstShuffled != C.INDEX_UNSET) p.seekTo(firstShuffled, 0)
        }
        p.prepare()
        p.play()
        _state.value = _state.value.copy(error = null)
        showResumed(resumed)
        ensureService()
        refresh()
    }

    /** Puts [list] right after what's playing. */
    fun playNext(list: List<QueueItem>) {
        if (list.isEmpty()) return
        val p = player
        if (p.mediaItemCount == 0) return play(list)
        p.addMediaItems((p.currentMediaItemIndex + 1).coerceAtMost(p.mediaItemCount), list.map(::mediaItem))
        refresh()
    }

    /** Adds [list] at the end of the queue. */
    fun addToQueue(list: List<QueueItem>) {
        if (list.isEmpty()) return
        val p = player
        if (p.mediaItemCount == 0) return play(list)
        p.addMediaItems(list.map(::mediaItem))
        refresh()
    }

    /** The queue position [i] (in play order) to the player's own index. */
    private fun playerIndex(i: Int): Int {
        val p = _player ?: return -1
        val order = playOrder(p)
        return order.getOrElse(i) { -1 }
    }

    private fun playOrder(p: Player): List<Int> {
        val t = p.currentTimeline
        if (t.isEmpty) return emptyList()
        val out = ArrayList<Int>(t.windowCount)
        var i = t.getFirstWindowIndex(p.shuffleModeEnabled)
        while (i != C.INDEX_UNSET && out.size < t.windowCount) {
            out.add(i)
            i = t.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, p.shuffleModeEnabled)
        }
        return out
    }

    fun playAt(queueIndex: Int) {
        val i = playerIndex(queueIndex).takeIf { it >= 0 } ?: return
        noteNow()
        player.seekTo(i, resumeAt(itemOf(player.getMediaItemAt(i))) ?: 0L)
        player.play()
    }

    fun removeAt(queueIndex: Int) {
        val i = playerIndex(queueIndex).takeIf { it >= 0 } ?: return
        player.removeMediaItem(i)
        refresh()
    }

    /** Moves an item one up or down in the play order. */
    fun move(queueIndex: Int, to: Int) {
        val p = _player ?: return
        val from = playerIndex(queueIndex)
        val dest = playerIndex(to)
        if (from < 0 || dest < 0) return
        p.moveMediaItem(from, dest)
        refresh()
    }

    /** "Play next" for something already in the queue. */
    fun moveNext(queueIndex: Int) {
        val p = _player ?: return
        val from = playerIndex(queueIndex).takeIf { it >= 0 } ?: return
        val cur = p.currentMediaItemIndex
        if (from == cur) return
        p.moveMediaItem(from, if (from < cur) cur else cur + 1)
        refresh()
    }

    fun stop() {
        noteNow()
        _player?.let {
            it.stop()
            it.clearMediaItems()
        }
        items.clear()
        resetPerItem()
        sleepJob?.cancel()
        _state.value = PlayState()
        refresh()
        // Nothing left to play: let go of the media session service, so the notification goes and the app can
        // be put away by Android like any other (the next thing played starts it again).
        controller?.release()
        controller = null
        runCatching { context.stopService(Intent(context, PlaybackService::class.java)) }
    }

    // ---------- Controls ----------

    fun togglePlay() {
        val p = _player ?: return
        if (p.playbackState == Player.STATE_IDLE && p.mediaItemCount > 0) {
            retry()
            return
        }
        if (p.playbackState == Player.STATE_ENDED) p.seekTo(p.currentMediaItemIndex, 0)
        if (p.isPlaying || p.playWhenReady) p.pause() else p.play()
    }

    fun pause() = _player?.pause()
    fun resume() = _player?.play()

    fun seekTo(ms: Long) {
        val p = _player ?: return
        p.seekTo(ms.coerceIn(0, if (p.duration > 0) p.duration else Long.MAX_VALUE))
        _position.value = p.currentPosition
    }

    fun seekBy(deltaMs: Long) = seekTo(((_player?.currentPosition ?: 0) + deltaMs).coerceAtLeast(0))

    fun next() {
        val p = _player ?: return
        if (p.hasNextMediaItem()) {
            noteNow()
            p.seekToNextMediaItem()
            p.play()
        }
    }

    /** Back to the start, or the previous item within the first 3 seconds (as most players do). */
    fun previous() {
        val p = _player ?: return
        noteNow()
        if (p.currentPosition > 3_000 || !p.hasPreviousMediaItem()) p.seekTo(0) else p.seekToPreviousMediaItem()
        p.play()
    }

    fun cycleRepeat() {
        val p = _player ?: return
        p.repeatMode = when (p.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setShuffle(on: Boolean) {
        _player?.shuffleModeEnabled = on
        refresh()
    }

    /** 0.25× to 4×, with the pitch kept. */
    fun setSpeed(speed: Float) {
        val v = (Math.round(speed * 100) / 100f).coerceIn(0.25f, 4f)
        _player?.playbackParameters = PlaybackParameters(v, 1f)
    }

    /** The sound only (the video isn't decoded), also in the background. */
    fun setAudioOnly(on: Boolean, quiet: Boolean = false) {
        val p = _player ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, on).build()
        _state.value = _state.value.copy(audioOnly = on)
        if (!quiet) refresh()
    }

    /** Volume above 100 % (1..2). */
    fun setBoost(gain: Float) {
        val g = gain.coerceIn(1f, 2f)
        if (g == boost) return
        boost = g
        applySound()
    }

    val currentBoost: Float get() = boost

    // ---------- Sleep timer, A-B repeat, delays ----------

    /** [minutes] null and [atEnd] false: off. */
    fun setSleep(minutes: Int?, atEnd: Boolean) {
        sleepJob?.cancel()
        val at = minutes?.let { System.currentTimeMillis() + it * 60_000L }
        _state.value = _state.value.copy(sleepAtMs = at, sleepAtEnd = atEnd)
        updatePauseAtEnd()
        if (at != null) {
            sleepJob = scope.launch {
                delay(at - System.currentTimeMillis())
                _player?.pause()
                _state.value = _state.value.copy(sleepAtMs = null)
                toast(R.string.sleep_paused)
            }
        }
    }

    /** A, then B, then off. Returns the new A and B. */
    fun abStep(): Pair<Long?, Long?> {
        val pos = _player?.currentPosition ?: return null to null
        val s = _state.value
        val (a, b) = when {
            s.abA == null -> pos to null
            s.abB == null -> if (pos > s.abA) s.abA to pos else null to null
            else -> null to null
        }
        _state.value = s.copy(abA = a, abB = b)
        startTicking()
        return a to b
    }

    fun setSubtitleDelay(ms: Long) {
        val v = ms.coerceIn(-60_000, 60_000)
        _state.value = _state.value.copy(subDelayMs = v)
        subOffsetUs = v * 1000
        reloadText()
    }

    fun setAudioDelay(ms: Long) {
        val v = ms.coerceIn(-10_000, 10_000)
        _state.value = _state.value.copy(audioDelayMs = v)
        applySound()
    }

    /** The subtitles read again (with the new delay): their track off and on. */
    private fun reloadText() {
        val p = _player ?: return
        val params = p.trackSelectionParameters
        if (params.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)) return
        p.trackSelectionParameters = params.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
        main.postDelayed({ _player?.trackSelectionParameters = params }, 60)
    }

    private fun resetPerItem() {
        subOffsetUs = 0
        _state.value = _state.value.copy(abA = null, abB = null, subDelayMs = 0, audioDelayMs = 0, chapters = emptyList(), resumedAtMs = null, videoDecoder = null, audioDecoder = null)
        applySound()
    }

    // ---------- Tracks ----------

    fun selectTrack(t: TrackChoice) {
        val p = _player ?: return
        val g = p.currentTracks.groups.getOrNull(t.groupIndex) ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(t.type, false)
            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, t.trackIndex))
            .build()
    }

    fun subtitlesOff() {
        val p = _player ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
    }

    /** A subtitle file added to what's playing (shown straight away). */
    fun addSubtitle(uri: Uri, name: String) {
        val p = _player ?: return
        val cur = p.currentMediaItem ?: return
        val q = itemOf(cur) ?: return
        val type = Mime.subtitleType(name) ?: MimeTypes.APPLICATION_SUBRIP
        val sub = MediaItem.SubtitleConfiguration.Builder(uri).setMimeType(type).setLabel(name).setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
        val pos = p.currentPosition
        val item = cur.buildUpon().setSubtitleConfigurations(cur.localConfiguration?.subtitleConfigurations.orEmpty().map { it.buildUpon().setSelectionFlags(0).build() } + sub).build()
        items[item.mediaId] = q.copy(subtitles = q.subtitles + SubFile(uri.toString(), name))
        p.replaceMediaItem(p.currentMediaItemIndex, item)
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).clearOverridesOfType(C.TRACK_TYPE_TEXT).build()
        p.seekTo(pos)
    }

    private fun tracksOf(t: Tracks, type: Int): List<TrackChoice> {
        val out = mutableListOf<TrackChoice>()
        var n = 0
        t.groups.forEachIndexed { gi, g ->
            if (g.type != type) return@forEachIndexed
            for (ti in 0 until g.length) {
                if (!g.isTrackSupported(ti)) continue
                n++
                out.add(TrackChoice(type, gi, ti, trackLabel(g.getTrackFormat(ti), n), g.isTrackSelected(ti)))
            }
        }
        return out
    }

    private fun trackLabel(f: Format, n: Int): String {
        val lang = f.language?.takeIf { it.isNotEmpty() && it != C.LANGUAGE_UNDETERMINED }?.let { java.util.Locale.forLanguageTag(it).displayLanguage.takeIf { d -> d.isNotEmpty() } ?: it }
        val parts = listOfNotNull(f.label?.takeIf { it.isNotBlank() }, lang?.takeIf { f.label?.contains(it, true) != true })
        val ch = if (f.channelCount > 0) when (f.channelCount) { 1 -> "mono"; 2 -> "stereo"; 6 -> "5.1"; 8 -> "7.1"; else -> "${f.channelCount} ch" } else null
        val base = parts.joinToString(" · ").ifEmpty { context.getString(R.string.track_n, n) }
        return listOfNotNull(base, ch).joinToString(" · ")
    }

    // ---------- Recovery ----------

    /** Try again after an error or a stuck stream, where it was. */
    fun retry() {
        val p = _player ?: return
        val pos = p.currentPosition
        _state.value = _state.value.copy(error = null)
        p.prepare()
        p.seekTo(pos)
        p.play()
    }

    /** Skips an item that won't play. */
    fun skipBroken() {
        val p = _player ?: return
        _state.value = _state.value.copy(error = null)
        if (p.hasNextMediaItem()) {
            p.seekToNextMediaItem()
            p.prepare()
            p.play()
        } else {
            stop()
        }
    }

    private fun restartInSoftware(reason: Int) {
        val p = _player ?: return
        softwareOnly = true
        diag.log(settings.value, "fallback to software decoding")
        toast(reason)
        val pos = p.currentPosition
        val idx = p.currentMediaItemIndex
        p.stop()
        p.prepare()
        p.seekTo(idx, pos)
        p.play()
        stallSince = 0
        stuckSince = 0
    }

    // ---------- Resume and history ----------

    private fun isLongAudio(q: QueueItem, durationMs: Long) = !q.video && maxOf(durationMs, q.durationMs) >= LONG_AUDIO_MS

    private fun resumeAt(q: QueueItem?): Long? {
        q ?: return null
        val s = settings.value
        val r = progress.get(q.uri) ?: return null
        val allowed = if (q.video) s.resumeVideo else s.resumeAudio && isLongAudio(q, r.durationMs)
        return if (allowed) r.resumeAt() else null
    }

    private fun showResumed(at: Long?) {
        resumedJob?.cancel()
        _state.value = _state.value.copy(resumedAtMs = at)
        if (at != null) {
            toast(context.getString(R.string.resumed_at, Times.duration(at)))
            resumedJob = scope.launch {
                delay(8_000)
                _state.value = _state.value.copy(resumedAtMs = null)
            }
        }
    }

    /** "Start over" after it resumed. */
    fun startOver() {
        seekTo(0)
        showResumed(null)
    }

    private fun note(q: QueueItem, pos: Long, dur: Long) {
        val s = settings.value
        val live = _state.value.live && q.uri == _state.value.item?.uri
        val remember = !live && if (q.video) s.resumeVideo else s.resumeAudio && isLongAudio(q, dur)
        progress.note(q.uri, q.title, q.artist, q.video, pos, if (dur > 0) dur else q.durationMs, remember, s.history)
    }

    /** Notes where the current item is (before it changes or stops). */
    private fun noteNow() {
        val p = _player ?: return
        val q = itemOf(p.currentMediaItem) ?: return
        if (p.playbackState == Player.STATE_IDLE && p.currentPosition == 0L) return
        note(q, p.currentPosition, p.duration.takeIf { it > 0 } ?: 0)
    }

    // ---------- Events ----------

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // The one before finished on its own: played.
            val prev = lastUri
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && prev != null) {
                val pq = items.values.firstOrNull { it.uri == prev }
                if (pq != null) note(pq, lastDur, lastDur)
                progress.finished(prev)
            } else if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT && prev != null) {
                progress.finished(prev)
            }
            val q = itemOf(mediaItem)
            if (q?.uri != prev) {
                resetPerItem()
                stallSince = 0
                stuckSince = 0
                kicked = false
                softwareOnly = !settings.value.hardwareDecoding
                val fromStart = (_player?.currentPosition ?: 0L) < 1_000
                if ((reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) && fromStart) {
                    resumeAt(q)?.let { at ->
                        _player?.seekTo(at)
                        showResumed(at)
                    }
                }
                loadChapters(q)
            }
            if (q != null) {
                lastUri = q.uri
                diag.log(settings.value, "item ${if (q.video) "video" else "audio"} ${q.mime ?: "?"}")
            }
            updatePauseAtEnd()
            refresh()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady) noteNow()
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM && _state.value.sleepAtEnd) {
                _state.value = _state.value.copy(sleepAtEnd = false)
                updatePauseAtEnd()
                toast(R.string.sleep_paused)
            }
            refresh()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                itemOf(_player?.currentMediaItem)?.let { q ->
                    note(q, lastDur, lastDur)
                    progress.finished(q.uri)
                }
                if (_state.value.sleepAtEnd) setSleep(null, false)
            }
            if (playbackState != Player.STATE_BUFFERING) stallSince = 0
            refresh()
        }

        override fun onPlayerError(error: PlaybackException) {
            val p = _player ?: return
            diag.log(settings.value, "error ${error.errorCodeName}")
            val decoder = error.errorCode in setOf(
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED, PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            )
            if (decoder && !softwareOnly) {
                restartInSoftware(R.string.hw_failed)
                return
            }
            val q = itemOf(p.currentMediaItem)
            val msg = when (error.errorCode) {
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> context.getString(R.string.cant_play, q?.title ?: "")
                // Network trouble in plain words.
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> context.getString(R.string.stream_bad_answer, generateSequence<Throwable>(error) { it.cause }.filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode ?: 0)
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> context.getString(R.string.stream_unreachable)
                else -> context.getString(R.string.playback_error, error.errorCodeName.removePrefix("ERROR_CODE_").lowercase().replace('_', ' '))
            }
            _state.value = _state.value.copy(error = msg)
            refresh()
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED, Player.EVENT_REPEAT_MODE_CHANGED,
                    Player.EVENT_PLAYBACK_PARAMETERS_CHANGED, Player.EVENT_TRACKS_CHANGED, Player.EVENT_VIDEO_SIZE_CHANGED,
                    Player.EVENT_IS_PLAYING_CHANGED,
                )
            ) refresh()
            if (player.isPlaying) startTicking()
        }
    }

    private val analytics = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
            _state.value = _state.value.copy(videoDecoder = decoderName)
            diag.log(settings.value, "video decoder $decoderName")
        }

        override fun onAudioDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
            _state.value = _state.value.copy(audioDecoder = decoderName)
        }

        override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
            if (droppedFrames >= 10) diag.log(settings.value, "dropped $droppedFrames frames in ${elapsedMs}ms")
        }
    }

    private fun updatePauseAtEnd() {
        val p = _player ?: return
        val q = itemOf(p.currentMediaItem)
        p.pauseAtEndOfMediaItems = _state.value.sleepAtEnd || (!settings.value.autoplayNext && q?.video == true)
    }

    private fun refresh() {
        val p = _player ?: return
        val q = itemOf(p.currentMediaItem)
        val vs: VideoSize = p.videoSize
        val order = playOrder(p)
        _queue.value = order.mapNotNull { itemOf(p.getMediaItemAt(it)) }
        _queueIndex.value = order.indexOf(p.currentMediaItemIndex)
        val tracks = p.currentTracks
        _state.value = _state.value.copy(
            item = q,
            index = p.currentMediaItemIndex,
            count = p.mediaItemCount,
            playing = p.isPlaying,
            playWhenReady = p.playWhenReady,
            buffering = p.playbackState == Player.STATE_BUFFERING,
            ended = p.playbackState == Player.STATE_ENDED,
            durationMs = p.duration.takeIf { it > 0 } ?: q?.durationMs ?: 0,
            live = p.isCurrentMediaItemLive || (p.isCurrentMediaItemDynamic && p.duration == C.TIME_UNSET),
            speed = p.playbackParameters.speed,
            repeat = p.repeatMode,
            shuffle = p.shuffleModeEnabled,
            videoWidth = vs.width,
            videoHeight = vs.height,
            pixelRatio = vs.pixelWidthHeightRatio,
            software = softwareOnly,
            audioTracks = tracksOf(tracks, C.TRACK_TYPE_AUDIO),
            textTracks = tracksOf(tracks, C.TRACK_TYPE_TEXT),
            videoCodec = p.videoFormat?.let { it.codecs ?: it.sampleMimeType },
            audioCodec = p.audioFormat?.let { it.codecs ?: it.sampleMimeType },
        )
        _position.value = p.currentPosition
        if (q == null) lastUri = null
    }

    /** Four times a second while playing: the position, A-B repeat, saving the position, the watchdog. */
    private fun startTicking() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            while (isActive) {
                val p = _player ?: break
                val s = _state.value
                val pos = p.currentPosition
                _position.value = pos
                if (p.duration > 0) {
                    lastPos = pos
                    lastDur = p.duration
                }
                // A-B repeat.
                if (s.abA != null && s.abB != null && pos >= s.abB) p.seekTo(s.abA)
                // Every 5 s: the position, for resume and history.
                val now = System.currentTimeMillis()
                if (p.isPlaying && now - lastNoteMs > 5_000) {
                    lastNoteMs = now
                    itemOf(p.currentMediaItem)?.let { note(it, pos, p.duration.takeIf { d -> d > 0 } ?: 0) }
                }
                watchdog(p, pos, now)
                val busy = p.isPlaying || p.playbackState == Player.STATE_BUFFERING
                if (!busy && s.abA == null) break
                delay(if (s.abB != null) 100 else 250)
            }
        }
    }

    /**
     * Never an endless spinner: buffering for [STALL_MS], or playing without moving for [STUCK_MS], starts the
     * same spot again in software once; the second time it stops with a message.
     */
    private fun watchdog(p: ExoPlayer, pos: Long, now: Long) {
        if (!p.playWhenReady) {
            stallSince = 0
            stuckSince = 0
            return
        }
        var stuck = false
        if (p.playbackState == Player.STATE_BUFFERING) {
            if (stallSince == 0L) stallSince = now else if (now - stallSince > STALL_MS) stuck = true
        } else stallSince = 0
        if (p.playbackState == Player.STATE_READY && p.isPlaying && !_state.value.live) {
            if (pos != stuckPos) {
                stuckPos = pos
                stuckSince = now
            } else if (now - stuckSince > STUCK_MS) stuck = true
        } else stuckSince = 0
        if (!stuck) return
        diag.log(settings.value, "stuck (${if (p.playbackState == Player.STATE_BUFFERING) "buffering" else "frozen"})")
        stallSince = 0
        stuckSince = 0
        if (!kicked) {
            kicked = true
            restartInSoftware(R.string.stuck_restart)
        } else {
            p.pause()
            _state.value = _state.value.copy(error = context.getString(R.string.stuck_give_up))
        }
    }

    private fun loadChapters(q: QueueItem?) {
        q ?: return
        val uri = Uri.parse(q.uri)
        if (uri.scheme != "content" && uri.scheme != "file") return
        scope.launch {
            val list = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd -> Chapters.read(PfdSource(pfd)) }
                }.getOrNull().orEmpty()
            }
            if (_state.value.item?.uri == q.uri) _state.value = _state.value.copy(chapters = list)
        }
    }

    fun toast(id: Int) = toast(context.getString(id))
    fun toast(text: String) {
        main.post { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
    }

    /** Saves where things are (the app goes to the background, the service stops). */
    fun saveNow() = noteNow()

    fun release() {
        noteNow()
        tickJob?.cancel()
        _player?.release()
        _player = null
        items.clear()
        _state.value = PlayState()
        _queue.value = emptyList()
        controller?.release()
        controller = null
    }

    private class PfdSource(pfd: ParcelFileDescriptor) : ByteSource {
        private val channel = FileInputStream(pfd.fileDescriptor).channel
        override val size: Long = runCatching { channel.size() }.getOrDefault(pfd.statSize)
        override fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int = channel.read(ByteBuffer.wrap(buf, off, len), pos)
    }

    companion object {
        const val STALL_MS = 20_000L
        const val STUCK_MS = 12_000L
        const val LONG_AUDIO_MS = 600_000L
    }
}
