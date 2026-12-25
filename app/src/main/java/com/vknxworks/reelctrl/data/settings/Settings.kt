package com.vknxworks.reelctrl.data.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Double-tap jumps, in seconds. */
val SEEK_STEPS = listOf(5, 10, 20, 30)

/** Text subtitle sizes, percent of normal. */
val SUBTITLE_SIZES = listOf(75, 100, 125, 150, 175, 200)

/** Subtitle colours: name and RGB. */
val SUBTITLE_COLOURS = listOf("white" to 0xFFFFFF, "yellow" to 0xFFEB3B, "green" to 0x69F0AE, "cyan" to 0x80DEEA, "grey" to 0xBDBDBD)

/** The ten bands of the equalizer (as GStreamer's equalizer-10bands in ReelCtrl for Linux), Hz. */
val EQ_BANDS = listOf(29, 59, 119, 237, 474, 947, 1889, 3770, 7523, 15011)

val VIDEO_SORTS = listOf("name", "date", "length", "size")
val SONG_SORTS = listOf("name", "artist", "album", "date", "length")
val AUDIO_VIEWS = listOf("artists", "albums", "songs", "genres")

/** Seconds away before the app lock asks again, as ReelCtrl for Linux stores them; -1 = only after a restart. */
val LOCK_SECONDS = mapOf(
    LockTimeout.IMMEDIATELY to 0L, LockTimeout.MINUTE_1 to 60L, LockTimeout.MINUTES_5 to 300L,
    LockTimeout.MINUTES_15 to 900L, LockTimeout.HOUR_1 to 3600L, LockTimeout.RESTART to -1L,
)

/**
 * ReelCtrl's settings, with the same names and defaults as ReelCtrl for Linux (its settings.json), so a
 * settings file moves between the two. Android-only: [folders] (folder permissions belong to this phone),
 * [hideScreenshots] and [hideRecents]. Linux-only fields that have no meaning here (its own folder paths,
 * GVfs network places, its theme choice) aren't kept.
 */
@Serializable
data class Settings(
    // Library
    /** Every video on the phone (MediaStore) is in the library. */
    val useVideosFolder: Boolean = true,
    /** Every song on the phone (MediaStore) is in the library. */
    val useMusicFolder: Boolean = true,
    val videoGrid: Boolean = true,
    val videoFolders: Boolean = false,
    val videoSort: String = "date",
    val videoSortDesc: Boolean = true,
    val songSort: String = "name",
    val audioView: String = "artists",
    // Playback
    val resumeVideo: Boolean = true,
    val resumeAudio: Boolean = true,
    val history: Boolean = true,
    val autoplayNext: Boolean = true,
    val backgroundVideo: Boolean = false,
    val hardwareDecoding: Boolean = true,
    val playbackDiagnostics: Boolean = false,
    val keepScreenOn: Boolean = true,
    // Gestures
    val seekStep: Int = 10,
    val gestureVolume: Boolean = true,
    val gestureBrightness: Boolean = true,
    val gestureSeek: Boolean = true,
    val doubleTapSeek: Boolean = true,
    val pinchZoom: Boolean = true,
    val volumeBoost: Boolean = false,
    // Subtitles and languages
    val subtitleSize: Int = 100,
    val subtitleColour: String = "white",
    val subtitlesAutoload: Boolean = true,
    val subtitleLanguage: String = "",
    val audioLanguage: String = "",
    // Equalizer
    val eqOn: Boolean = false,
    val eqPreset: String = "flat",
    val eqBands: List<Double> = List(10) { 0.0 },
    val eqPreamp: Double = 0.0,
    // Android only
    /** Library folders: tree URIs picked in the system's folder picker. */
    val folders: List<String> = emptyList(),
    val lockTimeout: LockTimeout = LockTimeout.IMMEDIATELY,
    /** "Hide in screenshots": FLAG_SECURE (screenshots, recordings and the Recents preview). */
    val hideScreenshots: Boolean = false,
    /** "Hide in recent apps": a blank card in Recents. */
    val hideRecents: Boolean = false,
) {
    /** Out-of-range values back to their defaults, as ReelCtrl for Linux does (settings::clean). */
    fun clean(): Settings = copy(
        seekStep = seekStep.takeIf { it in SEEK_STEPS } ?: 10,
        subtitleSize = subtitleSize.takeIf { it in SUBTITLE_SIZES } ?: 100,
        subtitleColour = subtitleColour.takeIf { c -> SUBTITLE_COLOURS.any { it.first == c } } ?: "white",
        videoSort = videoSort.takeIf { it in VIDEO_SORTS } ?: "date",
        songSort = songSort.takeIf { it in SONG_SORTS } ?: "name",
        audioView = audioView.takeIf { it in AUDIO_VIEWS } ?: "artists",
        eqBands = (eqBands + List(10) { 0.0 }).take(10).map { if (it.isNaN()) 0.0 else it.coerceIn(-24.0, 12.0) },
        eqPreamp = if (eqPreamp.isNaN()) 0.0 else eqPreamp.coerceIn(-20.0, 20.0),
        eqPreset = eqPreset.takeIf { p -> p == "custom" || EQ_PRESETS.any { it.first == p } } ?: "flat",
        folders = folders.distinct(),
    )

    val subtitleRgb: Int get() = SUBTITLE_COLOURS.firstOrNull { it.first == subtitleColour }?.second ?: 0xFFFFFF

    companion object {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true; explicitNulls = false }

        /** What is saved. Throws when that is damaged: it is never the defaults then. */
        fun read(text: String?): Settings = text?.let { json.decodeFromString(serializer(), it) }?.clean() ?: Settings()

        fun decode(text: String?): Settings = runCatching { read(text) }.getOrNull() ?: Settings()

        fun encode(s: Settings): String = json.encodeToString(serializer(), s)
    }
}

/** Equalizer presets (the same curves as VLC's, capped at +12 dB), dB per band; as ReelCtrl for Linux. */
val EQ_PRESETS: List<Pair<String, List<Double>>> = listOf(
    "flat" to List(10) { 0.0 },
    "classical" to listOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, -7.2, -7.2, -7.2, -9.6),
    "club" to listOf(0.0, 0.0, 8.0, 5.6, 5.6, 5.6, 3.2, 0.0, 0.0, 0.0),
    "dance" to listOf(9.6, 7.2, 2.4, 0.0, 0.0, -5.6, -7.2, -7.2, 0.0, 0.0),
    "bass" to listOf(-8.0, 9.6, 9.6, 5.6, 1.6, -4.0, -8.0, -10.4, -11.2, -11.2),
    "bass_treble" to listOf(7.2, 5.6, 0.0, -7.2, -4.8, 1.6, 8.0, 11.2, 12.0, 12.0),
    "treble" to listOf(-9.6, -9.6, -9.6, -4.0, 2.4, 11.2, 12.0, 12.0, 12.0, 12.0),
    "headphones" to listOf(4.8, 11.2, 5.6, -3.2, -2.4, 1.6, 4.8, 9.6, 12.0, 12.0),
    "hall" to listOf(10.4, 10.4, 5.6, 5.6, 0.0, -4.8, -4.8, -4.8, 0.0, 0.0),
    "live" to listOf(-4.8, 0.0, 4.0, 5.6, 5.6, 5.6, 4.0, 2.4, 2.4, 2.4),
    "party" to listOf(7.2, 7.2, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 7.2, 7.2),
    "pop" to listOf(-1.6, 4.8, 7.2, 8.0, 5.6, 0.0, -2.4, -2.4, -1.6, -1.6),
    "reggae" to listOf(0.0, 0.0, 0.0, -5.6, 0.0, 6.4, 6.4, 0.0, 0.0, 0.0),
    "rock" to listOf(8.0, 4.8, -5.6, -8.0, -3.2, 4.0, 8.8, 11.2, 11.2, 11.2),
    "ska" to listOf(-2.4, -4.8, -4.0, 0.0, 4.0, 5.6, 8.8, 9.6, 11.2, 9.6),
    "soft" to listOf(4.8, 1.6, 0.0, -2.4, 0.0, 4.0, 8.0, 9.6, 11.2, 12.0),
    "soft_rock" to listOf(4.0, 4.0, 2.4, 0.0, -4.0, -5.6, -3.2, 0.0, 2.4, 8.8),
    "techno" to listOf(8.0, 5.6, 0.0, -5.6, -4.8, 0.0, 8.0, 9.6, 9.6, 8.8),
)
