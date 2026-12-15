package com.vknxworks.reelctrl.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import android.util.Size

/**
 * Thumbnails of videos and album art: from Android's thumbnail store (MediaStore and storage providers), else
 * a frame from about a third into the video (at most two minutes in), the picture inside a song, or the
 * cover picture in its folder. Kept in memory only.
 */
class Art(private val context: Context) {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    /** Addresses that have no picture, so they aren't tried again and again. */
    private val none = LruCache<String, Boolean>(2000)

    fun cached(uri: String, edge: Int): Bitmap? = cache.get("$edge|$uri")

    /** Blocking: call from a background thread. [cover]: a cover picture to use when the file has none. */
    fun load(uri: String, edge: Int, video: Boolean, cover: String? = null): Bitmap? {
        val key = "$edge|$uri"
        cache.get(key)?.let { return it }
        if (none.get(key) == true) return null
        val b = loadUncached(Uri.parse(uri), edge, video) ?: cover?.let { decodeFile(Uri.parse(it), edge) }
        if (b != null) cache.put(key, b) else none.put(key, true)
        return b
    }

    private fun loadUncached(uri: Uri, edge: Int, video: Boolean): Bitmap? {
        if (uri.scheme == "content") {
            runCatching { context.contentResolver.loadThumbnail(uri, Size(edge, edge), null) }.getOrNull()?.let { return it }
        }
        if (uri.scheme != "content" && uri.scheme != "file") return null
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, uri)
            if (video) {
                val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
                val at = minOf(d / 3, 120_000L) * 1000
                r.getScaledFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, edge, edge)
            } else {
                r.embeddedPicture?.let { decodeBytes(it, edge) }
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { r.release() }
        }
    }

    private fun decodeBytes(b: ByteArray, edge: Int): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(b, 0, b.size, o)
        var sample = 1
        while (o.outWidth / (sample * 2) >= edge && o.outHeight / (sample * 2) >= edge) sample *= 2
        BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    private fun decodeFile(uri: Uri, edge: Int): Bitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
            val s = info.size
            val scale = minOf(1f, edge.toFloat() / maxOf(s.width, s.height))
            d.setTargetSize((s.width * scale).toInt().coerceAtLeast(1), (s.height * scale).toInt().coerceAtLeast(1))
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }.getOrNull()

    fun clear() {
        cache.evictAll()
        none.evictAll()
    }
}
