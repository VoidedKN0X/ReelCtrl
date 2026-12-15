package com.vknxworks.reelctrl.data.media

/** A chapter: where it starts and its title (may be empty). */
data class Chapter(val startMs: Long, val title: String)

/** Random access to a file's bytes. */
interface ByteSource {
    val size: Long
    /** Reads up to [len] bytes at [pos]; the number read, or -1 at the end. */
    fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int
}

class ArraySource(private val bytes: ByteArray) : ByteSource {
    override val size: Long get() = bytes.size.toLong()
    override fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int {
        if (pos >= bytes.size) return -1
        val n = minOf(len.toLong(), bytes.size - pos).toInt()
        System.arraycopy(bytes, pos.toInt(), buf, off, n)
        return n
    }
}

/**
 * Chapters from the file itself, which Media3 doesn't read: Matroska/WebM (the Chapters element) and MP4/MOV
 * (the Nero "chpl" box that most tools write). Anything broken or hostile gives an empty list, never an error.
 */
object Chapters {
    private const val MAX_CHAPTERS = 1000

    fun read(src: ByteSource): List<Chapter> = runCatching {
        val head = bytes(src, 0, 12) ?: return emptyList()
        when {
            head.size >= 4 && u32(head, 0) == 0x1A45DFA3L -> matroska(src)
            head.size >= 8 && String(head, 4, 4, Charsets.ISO_8859_1) in setOf("ftyp", "moov", "mdat", "free", "wide", "skip") -> mp4(src)
            else -> emptyList()
        }
    }.getOrDefault(emptyList()).filter { it.startMs >= 0 }.sortedBy { it.startMs }.take(MAX_CHAPTERS)

    private fun bytes(src: ByteSource, pos: Long, len: Int): ByteArray? {
        if (len < 0 || pos < 0) return null
        val buf = ByteArray(len)
        var got = 0
        while (got < len) {
            val n = src.read(pos + got, buf, got, len - got)
            if (n <= 0) break
            got += n
        }
        return if (got == len) buf else buf.copyOf(got)
    }

    private fun u32(b: ByteArray, i: Int): Long =
        ((b[i].toLong() and 0xFF) shl 24) or ((b[i + 1].toLong() and 0xFF) shl 16) or ((b[i + 2].toLong() and 0xFF) shl 8) or (b[i + 3].toLong() and 0xFF)

    private fun u64(b: ByteArray, i: Int): Long = (u32(b, i) shl 32) or u32(b, i + 4)

    // ---------- Matroska ----------

    private class Vint(val value: Long, val length: Int, val unknown: Boolean)

    private fun vint(src: ByteSource, pos: Long, keepMarker: Boolean): Vint? {
        val first = bytes(src, pos, 1)?.takeIf { it.size == 1 }?.get(0)?.toInt()?.and(0xFF) ?: return null
        if (first == 0) return null
        val len = Integer.numberOfLeadingZeros(first) - 23
        if (len !in 1..8) return null
        val b = bytes(src, pos, len)?.takeIf { it.size == len } ?: return null
        var v = if (keepMarker) first.toLong() else (first and (0xFF shr len)).toLong()
        var allOnes = (first and (0xFF shr len)) == (0xFF shr len)
        for (i in 1 until len) {
            val x = b[i].toLong() and 0xFF
            if (x != 0xFFL) allOnes = false
            v = (v shl 8) or x
        }
        return Vint(v, len, !keepMarker && allOnes)
    }

    private class El(val id: Long, val dataPos: Long, val size: Long, val unknown: Boolean)

    private fun element(src: ByteSource, pos: Long): El? {
        val id = vint(src, pos, keepMarker = true) ?: return null
        val size = vint(src, pos + id.length, keepMarker = false) ?: return null
        return El(id.value, pos + id.length + size.length, size.value, size.unknown)
    }

    private fun children(src: ByteSource, start: Long, end: Long, f: (El) -> Boolean) {
        var pos = start
        var count = 0
        while (pos < end && count++ < 100_000) {
            val e = element(src, pos) ?: return
            if (!f(e)) return
            if (e.unknown) return
            val next = e.dataPos + e.size
            if (next <= pos) return
            pos = next
        }
    }

    private fun uint(src: ByteSource, e: El): Long {
        if (e.size !in 1..8) return 0
        val b = bytes(src, e.dataPos, e.size.toInt()) ?: return 0
        return b.fold(0L) { acc, x -> (acc shl 8) or (x.toLong() and 0xFF) }
    }

    private fun matroska(src: ByteSource): List<Chapter> {
        val out = mutableListOf<Chapter>()
        children(src, 0, src.size) { top ->
            if (top.id == 0x18538067L) {
                val end = if (top.unknown) src.size else minOf(src.size, top.dataPos + top.size)
                children(src, top.dataPos, end) { e ->
                    when (e.id) {
                        0x1043A770L -> { chaptersElement(src, e, out); false }
                        // Clusters of unknown size end the walk; others are skipped by their size.
                        else -> true
                    }
                }
                false
            } else true
        }
        return out
    }

    private fun chaptersElement(src: ByteSource, chapters: El, out: MutableList<Chapter>) {
        var editionDone = false
        children(src, chapters.dataPos, chapters.dataPos + chapters.size) { edition ->
            if (edition.id == 0x45B9L && !editionDone) {
                // The first edition only (the default one in nearly every file).
                editionDone = true
                children(src, edition.dataPos, edition.dataPos + edition.size) { atom ->
                    if (atom.id == 0xB6L) {
                        var start = -1L
                        var title = ""
                        var hidden = false
                        children(src, atom.dataPos, atom.dataPos + atom.size) { c ->
                            when (c.id) {
                                0x91L -> start = uint(src, c) / 1_000_000
                                0x98L -> hidden = uint(src, c) != 0L
                                0x80L -> if (title.isEmpty()) children(src, c.dataPos, c.dataPos + c.size) { d ->
                                    if (d.id == 0x85L && d.size in 0..4096) title = bytes(src, d.dataPos, d.size.toInt())?.toString(Charsets.UTF_8)?.trimEnd('\u0000')?.trim().orEmpty()
                                    true
                                }
                            }
                            true
                        }
                        if (start >= 0 && !hidden) out.add(Chapter(start, title))
                    }
                    out.size < MAX_CHAPTERS
                }
            }
            true
        }
    }

    // ---------- MP4 ----------

    private fun boxes(src: ByteSource, start: Long, end: Long, f: (type: String, dataPos: Long, dataEnd: Long) -> Boolean) {
        var pos = start
        var count = 0
        while (pos + 8 <= end && count++ < 10_000) {
            val h = bytes(src, pos, 16) ?: return
            if (h.size < 8) return
            var size = u32(h, 0)
            val type = String(h, 4, 4, Charsets.ISO_8859_1)
            var header = 8
            if (size == 1L) {
                if (h.size < 16) return
                size = u64(h, 8)
                header = 16
            } else if (size == 0L) {
                size = end - pos
            }
            if (size < header) return
            val boxEnd = minOf(end, pos + size)
            if (!f(type, pos + header, boxEnd)) return
            pos += size
        }
    }

    private fun mp4(src: ByteSource): List<Chapter> {
        val out = mutableListOf<Chapter>()
        boxes(src, 0, src.size) { type, start, end ->
            if (type == "moov") {
                boxes(src, start, end) { t2, s2, e2 ->
                    if (t2 == "udta") boxes(src, s2, e2) { t3, s3, e3 ->
                        if (t3 == "chpl") chpl(src, s3, e3, out)
                        true
                    }
                    true
                }
                false
            } else true
        }
        return out
    }

    private fun chpl(src: ByteSource, start: Long, end: Long, out: MutableList<Chapter>) {
        val len = (end - start).coerceAtMost(1L shl 20).toInt()
        val b = bytes(src, start, len) ?: return
        var i = 0
        if (b.size < 5) return
        val version = b[0].toInt()
        i += 4
        if (version != 0) i += 4
        if (i >= b.size) return
        val n = b[i].toInt() and 0xFF
        i += 1
        repeat(n) {
            if (i + 9 > b.size) return
            val start100ns = u64(b, i)
            i += 8
            val l = b[i].toInt() and 0xFF
            i += 1
            if (i + l > b.size) return
            val title = String(b, i, l, Charsets.UTF_8)
            i += l
            out.add(Chapter(start100ns / 10_000, title))
        }
    }
}
