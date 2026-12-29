package com.vknxworks.reelctrl.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.Kind
import com.vknxworks.reelctrl.data.media.Media
import com.vknxworks.reelctrl.data.media.Mime
import com.vknxworks.reelctrl.data.media.shownTitle
import com.vknxworks.reelctrl.data.media.titleFromUri
import com.vknxworks.reelctrl.data.store.Entry
import com.vknxworks.reelctrl.data.store.PlaylistLogic
import com.vknxworks.reelctrl.player.QueueItem
import com.vknxworks.reelctrl.ui.nav.NowPlayingRoute
import com.vknxworks.reelctrl.ui.nav.OpenRequests
import com.vknxworks.reelctrl.ui.nav.PlayerRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Turning files, library items, playlist entries and addresses into things to play, and playing them. */
object Open {
    fun item(m: Media, subs: List<com.vknxworks.reelctrl.data.media.SubFile> = emptyList()) = QueueItem(
        uri = m.uri, title = m.title(), video = m.isVideo, artist = m.meta.artist ?: m.meta.albumArtist, album = m.meta.album,
        durationMs = m.meta.durationMs, mime = m.mime, cover = m.cover, subtitles = subs, size = m.size, name = m.name,
    )

    fun items(context: Context, list: List<Media>): List<QueueItem> {
        val lib = context.container.library
        return list.map { item(it, if (it.isVideo) lib.subtitlesFor(it.uri) else emptyList()) }
    }

    fun entry(q: QueueItem) = Entry(q.uri, q.title, q.artist, q.durationMs)
    fun entry(m: Media) = Entry(m.uri, m.title(), m.meta.artist, m.meta.durationMs)

    /** A playlist entry or a history record to play: from the library when it's there. */
    fun fromUri(context: Context, uri: String, title: String, artist: String?, video: Boolean?, durationMs: Long = 0): QueueItem {
        context.container.library.byUri(uri)?.let { return item(it, if (it.isVideo) context.container.library.subtitlesFor(uri) else emptyList()) }
        val name = uri.substringBefore('?').substringAfterLast('/')
        val kind = Mime.ofName(name)?.second
        return QueueItem(uri, shownTitle(title, uri), video ?: (kind != Kind.AUDIO), artist, durationMs = durationMs)
    }

    /**
     * Plays [list] from [start]; a video opens the player, music shows in the mini player ([nowPlaying]: opens
     * Now playing too).
     */
    fun play(context: Context, list: List<QueueItem>, start: Int = 0, fromMs: Long? = null, shuffle: Boolean = false, asAudio: Boolean = false, nowPlaying: Boolean = false) {
        if (list.isEmpty()) {
            Toast.makeText(context, R.string.nothing_to_play, Toast.LENGTH_SHORT).show()
            return
        }
        context.container.playback.play(list, start, fromMs, shuffle, asAudio)
        val first = list.getOrNull(start) ?: list.first()
        if (first.video && !asAudio && !shuffle) OpenRequests.pending.value = PlayerRoute
        else if (nowPlaying) OpenRequests.pending.value = NowPlayingRoute
    }

    /** Files other apps handed over or picked in the file picker: played (playlist files: their entries). */
    suspend fun files(context: Context, uris: List<Uri>, types: List<String?> = emptyList()): List<QueueItem> = withContext(Dispatchers.IO) {
        val out = mutableListOf<QueueItem>()
        uris.forEachIndexed { i, uri ->
            val (name, size) = nameAndSize(context, uri)
            val type = types.getOrNull(i) ?: runCatching { context.contentResolver.getType(uri) }.getOrNull()
            if (Mime.isPlaylist(name) || type in Mime.PLAYLIST_TYPES) {
                val text = readSmall(context, uri) ?: return@forEachIndexed
                val base = if (uri.scheme == "file") uri.toString().substringBeforeLast('/') + "/" else null
                out += PlaylistLogic.parse(text, base).second.map { fromUri(context, it.uri, it.title, it.artist, null, it.durationMs) }
            } else {
                val kind = Mime.ofName(name)?.second ?: if (type?.startsWith("audio/") == true) Kind.AUDIO else Kind.VIDEO
                val lib = context.container.library.byUri(uri.toString())
                out += lib?.let { item(it) } ?: QueueItem(uri.toString(), name.substringBeforeLast('.').ifEmpty { titleFromUri(uri.toString()) }, kind == Kind.VIDEO, size = size, name = name, mime = type)
            }
        }
        out
    }

    fun nameAndSize(context: Context, uri: Uri): Pair<String, Long> = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) (c.getString(0) ?: "") to (if (c.isNull(1)) 0L else c.getLong(1)) else null
        }
    }.getOrNull() ?: ((uri.lastPathSegment ?: uri.toString()).substringAfterLast('/') to 0L)

    fun readSmall(context: Context, uri: Uri, max: Int = 4 * 1024 * 1024): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > max) return@use null
            }
            out.toString(Charsets.UTF_8.name())
        }
    }.getOrNull()

    /** Lets the file picker's grant outlive this moment (for playlists and history). */
    fun keep(context: Context, uri: Uri) {
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }
}
