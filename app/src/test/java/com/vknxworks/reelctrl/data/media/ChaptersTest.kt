package com.vknxworks.reelctrl.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Chapters from files made by scripts/make-test-media.sh (ffmpeg), and broken files. */
class ChaptersTest {
    private fun fixture(name: String) = ArraySource(javaClass.classLoader!!.getResourceAsStream("media/$name")!!.readBytes())

    private val expected = listOf(Chapter(0, "Opening"), Chapter(2000, "Middle part"), Chapter(4000, "The end"))

    @Test
    fun matroska() = assertEquals(expected, Chapters.read(fixture("chapters.mkv")))

    @Test
    fun mp4() = assertEquals(expected, Chapters.read(fixture("chapters.mp4")))

    @Test
    fun none() {
        assertTrue(Chapters.read(fixture("nochapters.mp4")).isEmpty())
        assertTrue(Chapters.read(ArraySource(ByteArray(0))).isEmpty())
        assertTrue(Chapters.read(ArraySource("hello".toByteArray())).isEmpty())
    }

    /** Truncated and scrambled files: a list (maybe empty), never an error. */
    @Test
    fun brokenFilesNeverThrow() {
        val r = Random(7)
        for (name in listOf("chapters.mkv", "chapters.mp4")) {
            val bytes = javaClass.classLoader!!.getResourceAsStream("media/$name")!!.readBytes()
            for (cut in listOf(4, 12, 40, 100, bytes.size / 2, bytes.size - 1)) Chapters.read(ArraySource(bytes.copyOf(cut)))
            repeat(200) {
                val b = bytes.copyOf()
                repeat(8) { b[r.nextInt(b.size)] = r.nextInt(256).toByte() }
                Chapters.read(ArraySource(b))
            }
        }
    }
}
