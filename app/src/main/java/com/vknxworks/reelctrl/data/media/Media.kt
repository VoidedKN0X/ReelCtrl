package com.vknxworks.reelctrl.data.media

/** What a file's tags say (MediaStore or the file itself). */
data class Meta(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val genre: String? = null,
    val track: Int = 0,
    val disc: Int = 0,
    val year: Int? = null,
    val durationMs: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
)

/**
 * A video or song in the library. [uri] is its content URI (MediaStore or a folder you added), [folder] the
 * folder it's in as shown ("Movies/Holidays"), [folderKey] the folder's identity for grouping.
 */
data class Media(
    val uri: String,
    val name: String,
    val kind: Kind,
    val size: Long,
    /** Seconds since 1970. */
    val mtime: Long,
    val folder: String,
    val folderKey: String,
    val meta: Meta = Meta(),
    val mime: String? = null,
    /** In MediaStore (can go to the wastebasket). */
    val mediaStore: Boolean = false,
    /** A cover picture next to it (cover.jpg …), for music in folders you added. */
    val cover: String? = null,
) {
    private val stem: String get() = name.substringBeforeLast('.').ifEmpty { name }

    val isVideo: Boolean get() = kind == Kind.VIDEO

    /** Videos show their file name (as most players do); music its title tag. */
    fun title(): String = if (kind == Kind.AUDIO) meta.title?.takeIf { it.isNotBlank() } ?: stem else stem

    /** The artist the music is filed under (the album artist when there is one). */
    fun artistName(unknown: String): String = meta.albumArtist?.takeIf { it.isNotBlank() } ?: meta.artist?.takeIf { it.isNotBlank() } ?: unknown
    fun albumName(unknown: String): String = meta.album?.takeIf { it.isNotBlank() } ?: unknown
    fun genreName(unknown: String): String = meta.genre?.takeIf { it.isNotBlank() } ?: unknown
}

/** The words shown for missing tags, in the phone's language. */
data class Unknowns(val artist: String = "Unknown artist", val album: String = "Unknown album", val genre: String = "Unknown genre")

data class Album(val key: String, val name: String, val artist: String, val year: Int?, val songs: List<Media>)

data class Group(val name: String, val albums: Int, val songs: List<Media>)

/** Grouping, sorting and searching the library, as ReelCtrl for Linux (media/library.rs). */
object LibraryLogic {
    fun sortKey(s: String): String = s.lowercase().let { if (it.startsWith("the ")) it.removePrefix("the ") else it }

    fun albumKey(m: Media, u: Unknowns) = m.artistName(u.artist).lowercase() + "\u0001" + m.albumName(u.album).lowercase()

    private val albumOrder = compareBy<Media>({ it.meta.disc }, { it.meta.track }, { sortKey(it.title()) })

    fun albums(songs: List<Media>, u: Unknowns): List<Album> {
        val map = sortedMapOf<String, MutableList<Media>>()
        for (s in songs) map.getOrPut(albumKey(s, u)) { mutableListOf() }.add(s)
        return map.map { (key, list) ->
            val first = list.first()
            Album(key, first.albumName(u.album), first.artistName(u.artist), list.firstNotNullOfOrNull { it.meta.year }, list.sortedWith(albumOrder))
        }.sortedWith(compareBy({ sortKey(it.name) }, { sortKey(it.artist) }))
    }

    private fun groups(songs: List<Media>, u: Unknowns, name: (Media) -> String): List<Group> {
        val map = sortedMapOf<String, Pair<String, MutableList<Media>>>()
        for (s in songs) {
            val n = name(s)
            map.getOrPut(sortKey(n)) { n to mutableListOf() }.second.add(s)
        }
        return map.values.map { (n, list) ->
            val sorted = list.sortedWith(compareBy({ sortKey(it.albumName(u.album)) }, { it.meta.disc }, { it.meta.track }))
            Group(n, sorted.map { albumKey(it, u) }.toSet().size, sorted)
        }
    }

    fun artists(songs: List<Media>, u: Unknowns) = groups(songs, u) { it.artistName(u.artist) }
    fun genres(songs: List<Media>, u: Unknowns) = groups(songs, u) { it.genreName(u.genre) }

    /** Videos by folder: (folder name, its videos), folders by name. */
    fun videoFolders(videos: List<Media>): List<Pair<String, List<Media>>> =
        videos.groupBy { it.folderKey }.values.map { it.first().folder to it }
            .sortedBy { sortKey(it.first.trimEnd('/').substringAfterLast('/')) }

    fun sortVideos(v: List<Media>, by: String, desc: Boolean): List<Media> {
        val sorted = when (by) {
            "name" -> v.sortedBy { sortKey(it.title()) }
            "length" -> v.sortedBy { it.meta.durationMs }
            "size" -> v.sortedBy { it.size }
            else -> v.sortedBy { it.mtime }
        }
        return if (desc) sorted.reversed() else sorted
    }

    fun sortSongs(v: List<Media>, by: String, u: Unknowns): List<Media> = when (by) {
        "artist" -> v.sortedWith(compareBy({ sortKey(it.artistName(u.artist)) }, { sortKey(it.albumName(u.album)) }, { it.meta.disc }, { it.meta.track }))
        "album" -> v.sortedWith(compareBy<Media> { sortKey(it.albumName(u.album)) }.then(albumOrder))
        "date" -> v.sortedByDescending { it.mtime }
        "length" -> v.sortedBy { it.meta.durationMs }
        else -> v.sortedBy { sortKey(it.title()) }
    }

    /** Matches a search: every word somewhere in the title, artist, album or file name. */
    fun matches(m: Media, query: String): Boolean {
        val hay = listOf(m.title(), m.meta.artist.orEmpty(), m.meta.albumArtist.orEmpty(), m.meta.album.orEmpty(), m.name).joinToString(" ").lowercase()
        return query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.all { hay.contains(it) }
    }
}
