package com.vknxworks.reelctrl.data.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Linux tests of data/resume.rs and data/playlists.rs, and more. */
class StoreTest {
    @Test
    fun resumeRules() {
        var r = Record("x", positionMs = 60_000, durationMs = 600_000)
        assertEquals(60_000L, r.resumeAt())
        r = r.copy(positionMs = 3_000)
        assertNull(r.resumeAt())
        r = r.copy(positionMs = 597_000)
        assertNull(r.resumeAt())
        r = r.copy(positionMs = 100_000, played = true)
        assertNull(r.resumeAt())
        assertEquals(1f, r.fraction(), 0f)
    }

    @Test
    fun notingPositionsAndHistory() {
        var m = ProgressLogic.note(emptyMap(), "a", "A", null, true, 60_000, 600_000, remember = true, history = true, now = 10)
        assertEquals(60_000L, m["a"]!!.resumeAt())
        assertEquals(10L, m["a"]!!.lastMs)
        // Past 95 %: played, from the start next time.
        m = ProgressLogic.note(m, "a", "A", null, true, 590_000, 600_000, remember = true, history = true, now = 20)
        assertTrue(m["a"]!!.played)
        assertEquals(0L, m["a"]!!.positionMs)
        // Neither remember nor history: nothing kept.
        assertEquals(m, ProgressLogic.note(m, "b", "B", null, false, 1, 2, remember = false, history = false, now = 30))
        // History only: no position.
        m = ProgressLogic.note(m, "c", "C", "Artist", false, 50_000, 0, remember = false, history = true, now = 40)
        assertEquals(0L, m["c"]!!.positionMs)
        assertEquals(listOf("c", "a"), ProgressLogic.history(m).map { it.uri })
        m = ProgressLogic.note(m, "v", "V", null, true, 30_000, 100_000, remember = true, history = true, now = 50)
        assertEquals(listOf("v"), ProgressLogic.continueWatching(m).map { it.uri })
        val cleared = ProgressLogic.clearHistory(m)
        assertEquals(setOf("a"), cleared.keys)
        assertTrue(cleared["a"]!!.played)
        assertTrue(ProgressLogic.history(cleared).isEmpty())
        val marked = ProgressLogic.mark(cleared, "z", "Z", true, true)
        assertTrue(marked["z"]!!.played)
        assertFalse(ProgressLogic.mark(marked, "z", "Z", true, false)["z"]!!.played)
    }

    @Test
    fun keepsAtMost500() {
        var m = emptyMap<String, Record>()
        for (i in 0 until 520) m = ProgressLogic.note(m, "u$i", "t", null, true, 10_000, 100_000, true, true, i.toLong())
        assertEquals(500, m.size)
        assertFalse(m.containsKey("u0"))
        assertTrue(m.containsKey("u519"))
    }

    @Test
    fun m3uRoundTrip() {
        val p = Playlist(1, "Road", listOf(Entry("file:///m/a%20b.mp3", "Song", "Band", 61_000), Entry("https://example.org/live", "Radio", null, 0)))
        val text = PlaylistLogic.toM3u(p)
        val (name, items) = PlaylistLogic.parse(text, null)
        assertEquals("Road", name)
        assertEquals(p.items, items)
        val (_, rel) = PlaylistLogic.parse("one.mp3\nsub dir/two.ogg\n", "file:///music/")
        assertEquals("file:///music/one.mp3", rel[0].uri)
        assertEquals("file:///music/sub%20dir/two.ogg", rel[1].uri)
        val (_, pls) = PlaylistLogic.parse("[playlist]\nFile1=http://x/s\nTitle1=Stream\nLength1=-1\nNumberOfEntries=1\n", null)
        assertEquals("Stream", pls[0].title)
        assertEquals("http://x/s", pls[0].uri)
    }

    @Test
    fun hostilePlaylistsNeverThrow() {
        for (text in listOf(
            "",
            "﻿",
            "#EXTM3U\n#EXTINF:99999999999999999999,x\nfile.mp3\n#EXTINF:9223372036854775807,Big\nb.mp3",
            "[playlist]\nFile1=a.mp3\nLength1=9223372036854775807\nFile99999999999=b\nTitle1= - \nFile2=",
            "#EXTINF:\n#EXTINF:,\n \n%%%\n../../x\n/abs/path é.mp3\nhttp://h/😀",
            "[playlist]\n=\n==\nfile=\nFileX=y",
        )) {
            PlaylistLogic.parse(text, "file:///m/")
            PlaylistLogic.parse(text, null)
        }
        val (_, e) = PlaylistLogic.parse("[playlist]\nFile1=a.mp3\nLength1=9223372036854775807", null)
        assertEquals(Long.MAX_VALUE, e[0].durationMs)
    }

    @Test
    fun playlistEdits() {
        val (lists, id) = PlaylistLogic.create(emptyList(), " Mix ", listOf(Entry("a"), Entry("b"), Entry("c")), 5)
        assertEquals(1L, id)
        assertEquals("Mix", lists[0].name)
        val (two, id2) = PlaylistLogic.create(lists, "Two", emptyList(), 6)
        assertEquals(2L, id2)
        val moved = PlaylistLogic.move(two[0], 0, 2)
        assertEquals(listOf("b", "c", "a"), moved.items.map { it.uri })
        assertEquals(moved, PlaylistLogic.move(moved, 0, 9))
        assertEquals(listOf("b", "a"), PlaylistLogic.removeAt(moved, 1).items.map { it.uri })
    }
}
