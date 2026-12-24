package com.vknxworks.reelctrl.data.store

import kotlinx.serialization.Serializable

/**
 * Where you left off and what you played: one record per address (file or stream) with the position, the
 * length, whether it was played to the end and when it last played. The same records as ReelCtrl for Linux's
 * progress.json; the history is the same records, newest first.
 */
@Serializable
data class Record(
    val uri: String,
    val title: String = "",
    val artist: String? = null,
    val video: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val played: Boolean = false,
    /** Last played (ms since 1970); 0 = never (only marked). */
    val lastMs: Long = 0,
) {
    /** The position to start from, if it's worth resuming. */
    fun resumeAt(): Long? = positionMs.takeIf {
        !played && positionMs > NEAR_START_MS && (durationMs <= 0 || positionMs < durationMs - NEAR_START_MS)
    }

    /** How far through (0..1), for progress bars. */
    fun fraction(): Float = when {
        played -> 1f
        durationMs <= 0 -> 0f
        else -> (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    }

    companion object {
        /** Positions closer than this to the start or the end aren't worth resuming from. */
        const val NEAR_START_MS = 5_000L
        /** Played to here (share of the length) counts as played. */
        const val PLAYED_SHARE = 0.95
        const val KEEP = 500
    }
}

/** The progress records' rules, as ReelCtrl for Linux (data/resume.rs); pure, tested on the JVM. */
object ProgressLogic {
    fun note(
        map: Map<String, Record>, uri: String, title: String, artist: String?, video: Boolean,
        positionMs: Long, durationMs: Long, remember: Boolean, history: Boolean, now: Long,
    ): Map<String, Record> {
        if (!remember && !history) return map
        var r = map[uri] ?: Record(uri)
        r = r.copy(title = title, artist = artist, video = video, durationMs = if (durationMs > 0) durationMs else r.durationMs)
        if (remember) {
            r = r.copy(positionMs = positionMs.coerceAtLeast(0))
            if (r.durationMs > 0 && positionMs >= r.durationMs * Record.PLAYED_SHARE) {
                r = r.copy(played = true, positionMs = 0)
            } else if (positionMs > Record.NEAR_START_MS) {
                r = r.copy(played = false)
            }
        }
        if (history) r = r.copy(lastMs = now)
        return trim(map + (uri to r))
    }

    fun finished(map: Map<String, Record>, uri: String): Map<String, Record> {
        val r = map[uri] ?: return map
        return map + (uri to r.copy(played = true, positionMs = 0))
    }

    fun mark(map: Map<String, Record>, uri: String, title: String, video: Boolean, played: Boolean): Map<String, Record> {
        val r = map[uri] ?: Record(uri, title = title, video = video)
        return map + (uri to r.copy(played = played, positionMs = 0))
    }

    /** What was played, newest first. */
    fun history(map: Map<String, Record>): List<Record> = map.values.filter { it.lastMs > 0 }.sortedByDescending { it.lastMs }

    /** Videos with a position to carry on from, newest first. */
    fun continueWatching(map: Map<String, Record>): List<Record> = history(map).filter { it.video && it.resumeAt() != null }

    /** "Clear history": the history and positions go, played marks stay. */
    fun clearHistory(map: Map<String, Record>): Map<String, Record> =
        map.filterValues { it.played }.mapValues { it.value.copy(lastMs = 0, positionMs = 0) }

    /** What was noted while an [older] file couldn't be opened, together with it: of each video or song, the last one played. */
    fun join(now: List<Record>, older: List<Record>): List<Record> {
        val all = older.associateBy { it.uri }.toMutableMap()
        now.forEach { r -> if (r.lastMs >= (all[r.uri]?.lastMs ?: 0)) all[r.uri] = r }
        return trim(all).values.sortedByDescending { it.lastMs }
    }

    /** At most [Record.KEEP] records, the most recently played kept. */
    fun trim(map: Map<String, Record>): Map<String, Record> =
        if (map.size <= Record.KEEP) map else map.values.sortedByDescending { it.lastMs }.take(Record.KEEP).associateBy { it.uri }
}
