package com.vknxworks.reelctrl.data.media

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.vknxworks.reelctrl.data.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** A subtitle file next to a video (in a folder you added). */
data class SubFile(val uri: String, val name: String)

/** A file or folder in a folder you added (Browse). */
data class DocEntry(val uri: String, val name: String, val folder: Boolean, val mime: String?, val size: Long, val mtime: Long)

/**
 * The library: every video and song on the phone that MediaStore knows (with "Videos on this phone" and
 * "Music on this phone" on and their permission given), plus the folders you added with the system's folder
 * picker (also USB sticks, SD cards and any storage app that offers folders). MediaStore already has the
 * tags; files in added folders have theirs read in the background, one at a time.
 */
class LibraryRepository(private val context: Context, private val scope: CoroutineScope, private val settings: StateFlow<Settings>) {
    private val resolver: ContentResolver = context.contentResolver
    private val _items = MutableStateFlow<List<Media>>(emptyList())
    private val _scanning = MutableStateFlow(false)
    private val _loaded = MutableStateFlow(false)
    private var job: Job? = null
    private val metaCache = HashMap<String, Meta>()
    private val subs = HashMap<String, List<SubFile>>()

    val items: StateFlow<List<Media>> = _items.asStateFlow()
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    /** True once the first look at the library is done (until then the tabs say "Looking for …"). */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = reloadSoon()
    }

    init {
        // Again whenever the library's settings change (folders, the two switches).
        scope.launch {
            settings.map { Triple(it.useVideosFolder, it.useMusicFolder, it.folders) }.distinctUntilChanged().collect { reload() }
        }
        runCatching { resolver.registerContentObserver(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), true, observer) }
    }

    fun byUri(uri: String): Media? = _items.value.firstOrNull { it.uri == uri }

    /** Subtitle files next to a video, for videos in folders you added. */
    fun subtitlesFor(uri: String): List<SubFile> = synchronized(subs) { subs[uri].orEmpty() }

    fun canReadVideos() = context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
    fun canReadAudio() = context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED

    private var soon: Job? = null
    private fun reloadSoon() {
        soon?.cancel()
        soon = scope.launch { delay(1500); reload() }
    }

    /** Looks at everything again. [forget]: the tags of files in added folders are read again too. */
    fun reload(forget: Boolean = false) {
        job?.cancel()
        if (forget) synchronized(metaCache) { metaCache.clear() }
        job = scope.launch(Dispatchers.IO) {
            _scanning.value = true
            try {
                val s = settings.value
                val fromStore = buildList {
                    if (s.useVideosFolder && canReadVideos()) addAll(queryVideos())
                    if (s.useMusicFolder && canReadAudio()) addAll(queryAudio())
                }
                val storeKeys = fromStore.mapTo(HashSet()) { it.folderKey + "/" + it.name }
                val newSubs = HashMap<String, List<SubFile>>()
                val fromTrees = s.folders.flatMap { tree -> runCatching { walkTree(Uri.parse(tree), newSubs) }.getOrDefault(emptyList()) }
                    // A file MediaStore already has shows once.
                    .filter { (it.folderKey + "/" + it.name) !in storeKeys }
                    .distinctBy { it.uri }
                synchronized(subs) { subs.clear(); subs.putAll(newSubs) }
                var list = fromStore + fromTrees
                _items.value = list
                _loaded.value = true
                // Tags of files in added folders, published every second or so.
                var last = System.currentTimeMillis()
                list = list.toMutableList()
                for (i in list.indices) {
                    if (!isActive) return@launch
                    val m = list[i]
                    if (m.mediaStore) continue
                    val key = "${m.uri}|${m.size}|${m.mtime}"
                    val meta = synchronized(metaCache) { metaCache[key] } ?: readMeta(m).also { synchronized(metaCache) { metaCache[key] = it } }
                    list[i] = m.copy(meta = meta)
                    if (System.currentTimeMillis() - last > 1200) {
                        last = System.currentTimeMillis()
                        _items.value = list.toList()
                    }
                }
                _items.value = list.toList()
            } finally {
                _scanning.value = false
                _loaded.value = true
            }
        }
    }

    // ---------- MediaStore ----------

    private fun volumeKey(volume: String?) = when (volume) {
        null, MediaStore.VOLUME_EXTERNAL_PRIMARY -> "primary"
        else -> volume.lowercase()
    }

    private fun queryVideos(): List<Media> {
        val out = mutableListOf<Media>()
        val cols = arrayOf(
            MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED, MediaStore.Video.Media.RELATIVE_PATH, MediaStore.Video.Media.VOLUME_NAME,
            MediaStore.Video.Media.DURATION, MediaStore.Video.Media.WIDTH, MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE, MediaStore.Video.Media.ORIENTATION,
        )
        runCatching {
            resolver.query(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL), cols, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: continue
                    val rel = c.getString(4).orEmpty()
                    val vol = c.getString(5)
                    val rot = c.getInt(10)
                    var w = c.getInt(7)
                    var h = c.getInt(8)
                    if (rot == 90 || rot == 270) w = h.also { h = w }
                    out.add(
                        Media(
                            uri = ContentUris.withAppendedId(MediaStore.Video.Media.getContentUri(vol ?: MediaStore.VOLUME_EXTERNAL_PRIMARY), id).toString(),
                            name = name, kind = Kind.VIDEO, size = c.getLong(2), mtime = c.getLong(3),
                            folder = rel.trimEnd('/').ifEmpty { "/" }, folderKey = volumeKey(vol) + ":" + rel.trimEnd('/'),
                            meta = Meta(durationMs = c.getLong(6), width = w, height = h),
                            mime = c.getString(9), mediaStore = true,
                        ),
                    )
                }
            }
        }
        return out
    }

    private fun queryAudio(): List<Media> {
        val out = mutableListOf<Media>()
        val cols = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED, MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.VOLUME_NAME,
            MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ARTIST, MediaStore.Audio.Media.GENRE,
            MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.DISC_NUMBER, MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.MIME_TYPE,
        )
        // Music, audio books and podcasts; not ringtones, notification sounds or recordings.
        val where = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.IS_AUDIOBOOK} != 0 OR ${MediaStore.Audio.Media.IS_PODCAST} != 0"
        runCatching {
            resolver.query(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL), cols, where, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: continue
                    val rel = c.getString(4).orEmpty()
                    val vol = c.getString(5)
                    val trackRaw = c.getInt(12)
                    val disc = c.getString(13)?.substringBefore('/')?.trim()?.toIntOrNull() ?: (trackRaw / 1000)
                    fun tag(i: Int) = c.getString(i)?.trim()?.takeIf { it.isNotEmpty() && it != MediaStore.UNKNOWN_STRING }
                    out.add(
                        Media(
                            uri = ContentUris.withAppendedId(MediaStore.Audio.Media.getContentUri(vol ?: MediaStore.VOLUME_EXTERNAL_PRIMARY), id).toString(),
                            name = name, kind = Kind.AUDIO, size = c.getLong(2), mtime = c.getLong(3),
                            folder = rel.trimEnd('/').ifEmpty { "/" }, folderKey = volumeKey(vol) + ":" + rel.trimEnd('/'),
                            meta = Meta(
                                title = tag(7), artist = tag(8), album = tag(9), albumArtist = tag(10), genre = tag(11),
                                track = trackRaw % 1000, disc = disc, year = c.getInt(14).takeIf { it > 0 }, durationMs = c.getLong(6),
                            ),
                            mime = c.getString(15), mediaStore = true,
                        ),
                    )
                }
            }
        }
        return out
    }

    // ---------- Added folders ----------

    /** The files and folders in [dir] (a document in a tree you added), folders first, by name. */
    fun list(tree: Uri, docId: String): List<DocEntry> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val out = mutableListOf<DocEntry>()
        runCatching {
            resolver.query(children, DOC_COLS, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    if (name.startsWith(".")) continue
                    val mime = c.getString(2)
                    out.add(DocEntry(DocumentsContract.buildDocumentUriUsingTree(tree, id).toString(), name, mime == DocumentsContract.Document.MIME_TYPE_DIR, mime, c.getLong(3), c.getLong(4) / 1000))
                }
            }
        }
        return out.sortedWith(compareBy({ !it.folder }, { LibraryLogic.sortKey(it.name) }))
    }

    private fun walkTree(tree: Uri, subsOut: MutableMap<String, List<SubFile>>): List<Media> {
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val out = mutableListOf<Media>()
        val stack = ArrayDeque<Pair<String, Int>>()
        stack.add(rootId to 0)
        val seen = HashSet<String>()
        while (stack.isNotEmpty() && out.size < 50_000) {
            val (dir, depth) = stack.removeLast()
            if (depth > 16 || !seen.add(dir)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, dir)
            val files = mutableListOf<Triple<String, String, Array<Any?>>>()
            var nomedia = false
            resolver.query(children, DOC_COLS, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    if (name == ".nomedia") nomedia = true
                    if (name.startsWith(".")) continue
                    val mime = c.getString(2)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        stack.add(id to depth + 1)
                    } else {
                        files.add(Triple(id, name, arrayOf(mime, c.getLong(3), c.getLong(4))))
                    }
                }
            }
            if (nomedia) continue
            val folderName = folderLabel(dir)
            val folderKey = folderKeyOf(dir)
            val cover = files.mapNotNull { (id, name, _) ->
                val stem = name.substringBeforeLast('.').lowercase()
                val ext = name.substringAfterLast('.', "").lowercase()
                COVER_NAMES.indexOf(stem).takeIf { it >= 0 && ext in setOf("jpg", "jpeg", "png", "webp") }?.let { it to id }
            }.minByOrNull { it.first }?.second?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it).toString() }
            val subFiles = files.filter { Mime.isSubtitle(it.second) }
            for ((id, name, extra) in files) {
                val (mime, kind) = Mime.ofName(name) ?: continue
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString()
                out.add(
                    Media(
                        uri = uri, name = name, kind = kind, size = extra[1] as Long, mtime = (extra[2] as Long) / 1000,
                        folder = folderName, folderKey = folderKey, mime = (extra[0] as String?)?.takeIf { it.startsWith("video/") || it.startsWith("audio/") } ?: mime,
                        cover = if (kind == Kind.AUDIO) cover else null,
                    ),
                )
                if (kind == Kind.VIDEO) {
                    val stem = name.substringBeforeLast('.') + "."
                    val mine = subFiles.filter { it.second.startsWith(stem, ignoreCase = true) }
                    if (mine.isNotEmpty()) subsOut[uri] = mine.map { SubFile(DocumentsContract.buildDocumentUriUsingTree(tree, it.first).toString(), it.second) }
                }
            }
        }
        return out
    }

    /** "primary:Movies/Holidays" → "Movies/Holidays"; other providers: their own id. */
    private fun folderLabel(docId: String) = docId.substringAfter(':', docId).trimEnd('/').ifEmpty { "/" }

    private fun folderKeyOf(docId: String): String {
        val vol = docId.substringBefore(':', "")
        return if (vol.isNotEmpty()) vol.lowercase() + ":" + docId.substringAfter(':') else docId
    }

    private fun readMeta(m: Media): Meta {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, Uri.parse(m.uri))
            fun s(k: Int) = r.extractMetadata(k)?.trim()?.takeIf { it.isNotEmpty() }
            var w = s(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            var h = s(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = s(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) w = h.also { h = w }
            Meta(
                title = s(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = s(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = s(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                albumArtist = s(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                genre = s(MediaMetadataRetriever.METADATA_KEY_GENRE),
                track = s(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0,
                disc = s(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0,
                year = s(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull(),
                durationMs = s(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0,
                width = w, height = h,
            )
        } catch (_: Exception) {
            Meta()
        } finally {
            runCatching { r.release() }
        }
    }

    /** The name of a folder you added, for Settings and Browse. */
    fun folderName(tree: Uri): String = runCatching {
        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        resolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: DocumentsContract.getTreeDocumentId(tree).substringAfter(':').ifEmpty { tree.lastPathSegment.orEmpty() }

    companion object {
        private val DOC_COLS = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        private val COVER_NAMES = listOf("cover", "folder", "front", "albumart", "album", "albumartsmall")
    }
}
