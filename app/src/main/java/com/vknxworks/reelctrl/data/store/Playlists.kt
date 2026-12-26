package com.vknxworks.reelctrl.data.store

import com.vknxworks.reelctrl.data.media.titleFromUri
import kotlinx.serialization.Serializable
import java.net.URLEncoder

@Serializable
data class Entry(
    val uri: String,
    val title: String = "",
    val artist: String? = null,
    val durationMs: Long = 0,
)

/** A playlist made in ReelCtrl: the same fields as ReelCtrl for Linux's playlists.json. */
@Serializable
data class Playlist(
    val id: Long,
    val name: String = "",
    val items: List<Entry> = emptyList(),
    val createdMs: Long = 0,
)

/** Playlist operations and M3U/PLS files, as ReelCtrl for Linux (data/playlists.rs); pure, tested on the JVM. */
object PlaylistLogic {
    /** Playlists made while [older] ones couldn't be opened, together with them. Two may have been given the same number. */
    fun join(now: List<Playlist>, older: List<Playlist>): List<Playlist> {
        var next = ((now + older).maxOfOrNull { it.id } ?: 0) + 1
        val back = older.filter { o -> now.none { it.createdMs == o.createdMs && (o.createdMs != 0L || it.name == o.name) } }
        return back.map { o -> if (now.any { it.id == o.id }) o.copy(id = next++) else o } + now
    }

    fun create(lists: List<Playlist>, name: String, items: List<Entry>, now: Long): Pair<List<Playlist>, Long> {
        val id = (lists.maxOfOrNull { it.id } ?: 0) + 1
        return lists + Playlist(id, name.trim(), items, now) to id
    }

    fun change(lists: List<Playlist>, id: Long, f: (Playlist) -> Playlist) = lists.map { if (it.id == id) f(it) else it }

    fun removeAt(p: Playlist, index: Int) = if (index in p.items.indices) p.copy(items = p.items.toMutableList().apply { removeAt(index) }) else p

    fun move(p: Playlist, from: Int, to: Int): Playlist {
        if (from !in p.items.indices || to !in p.items.indices) return p
        val l = p.items.toMutableList()
        val e = l.removeAt(from)
        l.add(to, e)
        return p.copy(items = l)
    }

    /** An extended M3U playlist (UTF-8): #EXTINF lines with length and title, then the address. */
    fun toM3u(p: Playlist): String = buildString {
        append("#EXTM3U\n")
        append("#PLAYLIST:").append(p.name.replace('\n', ' ')).append('\n')
        for (e in p.items) {
            val title = if (!e.artist.isNullOrEmpty()) "${e.artist} - ${e.title}" else e.title
            append("#EXTINF:").append(if (e.durationMs > 0) e.durationMs / 1000 else -1).append(',').append(title.replace('\n', ' ')).append('\n')
            append(e.uri).append('\n')
        }
    }

    private fun resolve(s: String, base: String?): String {
        val t = s.trim()
        return when {
            t.contains("://") -> t
            t.startsWith("/") -> "file://" + t.split('/').joinToString("/") { escape(it) }
            base != null -> base + t.split('/').joinToString("/") { escape(it) }
            else -> t
        }
    }

    private fun escape(part: String) = URLEncoder.encode(part, "UTF-8").replace("+", "%20")

    private fun mulSec(v: Long): Long = if (v > Long.MAX_VALUE / 1000) Long.MAX_VALUE else v * 1000

    /** Reads an M3U/M3U8 or PLS playlist. Relative paths are taken from [base] (the playlist's folder URI, ending in /). */
    fun parse(text: String, base: String?): Pair<String?, List<Entry>> {
        var name: String? = null
        var out = mutableListOf<Entry>()
        if (text.trimStart().lowercase().startsWith("[playlist]")) {
            // PLS: FileN=, TitleN=, LengthN=
            val files = sortedMapOf<Long, Entry>()
            for (line in text.lines()) {
                val eq = line.indexOf('=')
                if (eq < 0) continue
                val k = line.substring(0, eq).trim().lowercase()
                val v = line.substring(eq + 1)
                fun num(p: String) = if (k.startsWith(p)) k.removePrefix(p).toLongOrNull()?.takeIf { it >= 0 && it <= UInt.MAX_VALUE.toLong() } else null
                num("file")?.let { n -> files[n] = (files[n] ?: Entry("")).copy(uri = resolve(v, base)) } ?: num("title")?.let { n ->
                    files[n] = (files[n] ?: Entry("")).copy(title = v.trim())
                } ?: num("length")?.let { n ->
                    files[n] = (files[n] ?: Entry("")).copy(durationMs = v.trim().toLongOrNull()?.coerceAtLeast(0)?.let(::mulSec) ?: 0)
                }
            }
            out = files.values.filter { it.uri.isNotEmpty() }.toMutableList()
        } else {
            var pending: Pair<Long, String>? = null
            for (line in text.lines()) {
                val l = line.trim().trimStart('\uFEFF')
                if (l.isEmpty()) continue
                when {
                    l.startsWith("#EXTINF:") -> {
                        val rest = l.removePrefix("#EXTINF:")
                        val comma = rest.indexOf(',')
                        val len = (if (comma >= 0) rest.substring(0, comma) else rest).trim().split(Regex("\\s+")).firstOrNull()?.toLongOrNull() ?: -1
                        pending = len to (if (comma >= 0) rest.substring(comma + 1).trim() else "")
                    }
                    l.startsWith("#PLAYLIST:") -> name = l.removePrefix("#PLAYLIST:").trim()
                    !l.startsWith("#") -> {
                        val (len, title) = pending ?: (-1L to "")
                        pending = null
                        out.add(Entry(resolve(l, base), title, null, if (len > 0) mulSec(len) else 0))
                    }
                }
            }
        }
        val entries = out.map { e ->
            if (e.title.isEmpty()) {
                e.copy(title = titleFromUri(e.uri))
            } else {
                val i = e.title.indexOf(" - ")
                if (e.artist == null && i > 0 && i + 3 < e.title.length) e.copy(artist = e.title.substring(0, i), title = e.title.substring(i + 3)) else e
            }
        }
        return name to entries
    }
}
