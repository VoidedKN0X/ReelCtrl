package com.vknxworks.reelctrl.data.media

import java.net.URLDecoder

enum class Kind { VIDEO, AUDIO }

/** File types by extension (quick for thousands of files), as ReelCtrl for Linux (media/mime.rs). */
object Mime {
    private fun ext(name: String): String? = name.substringAfterLast('.', "").takeIf { it.isNotEmpty() && name.contains('.') }?.lowercase()

    /** The MIME type and kind of a video or audio file by its name; null for anything else. */
    fun ofName(name: String): Pair<String, Kind>? = when (ext(name)) {
        "mp4", "m4v" -> "video/mp4" to Kind.VIDEO
        "mkv" -> "video/x-matroska" to Kind.VIDEO
        "webm" -> "video/webm" to Kind.VIDEO
        "mov", "qt" -> "video/quicktime" to Kind.VIDEO
        "avi", "divx", "xvid" -> "video/x-msvideo" to Kind.VIDEO
        "wmv", "asf" -> "video/x-ms-wmv" to Kind.VIDEO
        "flv" -> "video/x-flv" to Kind.VIDEO
        "3gp", "3gpp" -> "video/3gpp" to Kind.VIDEO
        "3g2" -> "video/3gpp2" to Kind.VIDEO
        "ogv" -> "video/ogg" to Kind.VIDEO
        "ts", "mts", "m2ts", "m2t" -> "video/mp2t" to Kind.VIDEO
        "mpg", "mpeg", "vob", "m2v", "mpe" -> "video/mpeg" to Kind.VIDEO
        "rm", "rmvb" -> "application/vnd.rn-realmedia" to Kind.VIDEO
        "mxf" -> "application/mxf" to Kind.VIDEO
        "y4m" -> "video/x-raw" to Kind.VIDEO
        "mp3" -> "audio/mpeg" to Kind.AUDIO
        "m4a", "m4b", "aac" -> "audio/mp4" to Kind.AUDIO
        "flac" -> "audio/flac" to Kind.AUDIO
        "ogg", "oga" -> "audio/ogg" to Kind.AUDIO
        "opus" -> "audio/x-opus+ogg" to Kind.AUDIO
        "wav" -> "audio/x-wav" to Kind.AUDIO
        "aif", "aiff", "aifc" -> "audio/x-aiff" to Kind.AUDIO
        "wma" -> "audio/x-ms-wma" to Kind.AUDIO
        "ape" -> "audio/x-ape" to Kind.AUDIO
        "wv" -> "audio/x-wavpack" to Kind.AUDIO
        "mka" -> "audio/x-matroska" to Kind.AUDIO
        "ac3" -> "audio/ac3" to Kind.AUDIO
        "dts" -> "audio/vnd.dts" to Kind.AUDIO
        "amr" -> "audio/amr" to Kind.AUDIO
        "mid", "midi" -> "audio/midi" to Kind.AUDIO
        "mod", "xm", "it", "s3m" -> "audio/x-mod" to Kind.AUDIO
        "spx" -> "audio/x-speex" to Kind.AUDIO
        "dsf", "dff" -> "audio/x-dsf" to Kind.AUDIO
        else -> null
    }

    /** A subtitle file (loaded with a video, or added to it). */
    fun isSubtitle(name: String) = ext(name) in setOf("srt", "ass", "ssa", "vtt", "sub", "smi", "sami", "txt", "mpl", "dks", "qttext", "ttml", "dfxp")

    /** A playlist file (M3U, PLS). */
    fun isPlaylist(name: String) = ext(name) in setOf("m3u", "m3u8", "pls")

    val PLAYLIST_TYPES = listOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/x-scpls")

    /** Whether a MIME type (from a file picker or another app) is something ReelCtrl plays. */
    fun playableType(mime: String) = mime.startsWith("video/") || mime.startsWith("audio/") || mime in PLAYLIST_TYPES ||
        mime in setOf("application/ogg", "application/x-matroska", "application/vnd.rn-realmedia", "application/mxf", "application/x-flash-video")

    /** The subtitle MIME type Media3 reads for a file name (null: not one it knows). */
    fun subtitleType(name: String): String? = when (ext(name)) {
        "srt" -> "application/x-subrip"
        "ass", "ssa" -> "text/x-ssa"
        "vtt" -> "text/vtt"
        "ttml", "dfxp" -> "application/ttml+xml"
        else -> null
    }
}

private val PASSWORD = Regex("(?<=://)([^/?#:]*):([^/?#]*)@")
private val SECRET = Regex("([?&;#](?:[^=&;#]*(?:token|pass|pwd|key|auth|secret|sig|session|credential|ticket)[^=&;#]*|p|pw|t|s|sid|hash|code)=)[^&#]*", RegexOption.IGNORE_CASE)
private val PATH_PASSWORD = Regex("(/(?:live|movie|series)/[^/?#]+/)[^/?#]+(?=/\\d+(?:\\.\\w+)?(?:[?#]|$))")

/**
 * [uri] as it may be shown: without the password in front of the host, the keys in the query (token=, api_key= and the
 * like) and the password some television services put in the path (/live/name/password/123.ts).
 */
fun shownAddress(uri: String): String =
    uri.replace(PASSWORD, "$1:•••@").replace(SECRET, "$1•••").replace(PATH_PASSWORD, "$1•••")

private val SIGN_IN = Regex("^https?://([^/?#]+)@", RegexOption.IGNORE_CASE)

/**
 * The sign-in (HTTP Basic) for an address with a name and password in front of its host, or null. Never over plain
 * HTTP to a public address, where others could read it.
 */
fun signInFor(uri: String): String? {
    val both = SIGN_IN.find(uri)?.groupValues?.get(1) ?: return null
    if (PrivateHosts.isPublicPlainHttp(uri)) return null
    fun plain(s: String) = runCatching { URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }.getOrDefault(s)
    val pair = plain(both.substringBefore(':')) + ":" + plain(both.substringAfter(':', ""))
    return "Basic " + java.util.Base64.getEncoder().encodeToString(pair.toByteArray())
}

/** A saved [title] for [uri]. Versions before 0.1.8 could save "name:password@host" as the title of a stream. */
fun shownTitle(title: String, uri: String): String {
    val name = PASSWORD.find(uri)?.groupValues?.get(1)
    val leaks = title == uri || (name != null && listOf(name, runCatching { URLDecoder.decode(name, "UTF-8") }.getOrDefault(name)).any { title.startsWith("$it:") })
    return if (title.isEmpty() || leaks) titleFromUri(uri) else title
}

/**
 * A readable name for an address: the file name without its extension, unescaped; for a stream without a
 * file name, its host (media/mod.rs title_from_uri).
 */
fun titleFromUri(uri: String): String {
    val noQuery = uri.split('?', '#').first()
    val trimmed = noQuery.trimEnd('/')
    val lastRaw = trimmed.substringAfterLast('/')
    val decoded = runCatching { URLDecoder.decode(lastRaw.replace("+", "%2B"), "UTF-8") }.getOrDefault(lastRaw)
    // A document's id ("primary:Movies/film.mkv"): its last part.
    val last = if (uri.startsWith("content:")) decoded.substringAfterLast('/').substringAfterLast(':') else decoded
    val dot = last.lastIndexOf('.')
    val stem = if (dot > 0 && last.length - dot - 1 <= 5) last.substring(0, dot) else last
    if (stem.isEmpty()) return shownAddress(uri)
    if (!uri.startsWith("file:") && !uri.startsWith("content:") && trimmed.count { it == '/' } <= 2) {
        // http://host only, also with a slash behind it: the host, never the name and password in front of it.
        return trimmed.substringAfter("://").substringBefore('/').substringAfterLast('@').substringBefore(':').ifEmpty { shownAddress(uri) }
    }
    return stem
}
