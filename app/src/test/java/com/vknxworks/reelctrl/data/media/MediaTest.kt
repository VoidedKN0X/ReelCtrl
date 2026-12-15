package com.vknxworks.reelctrl.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Linux tests of media/mime.rs, media/mod.rs and media/library.rs. */
class MediaTest {
    @Test
    fun kinds() {
        assertEquals("video/x-matroska" to Kind.VIDEO, Mime.ofName("a.MKV"))
        assertEquals(Kind.AUDIO, Mime.ofName("song.flac")?.second)
        assertNull(Mime.ofName("notes.txt"))
        assertNull(Mime.ofName("noextension"))
        assertTrue(Mime.isSubtitle("film.en.srt") && !Mime.isSubtitle("film.mkv"))
        assertTrue(Mime.isPlaylist("x.m3u8") && Mime.playableType("audio/x-mpegurl"))
        assertEquals("application/x-subrip", Mime.subtitleType("a.SRT"))
    }

    @Test
    fun titles() {
        assertEquals("My Film", titleFromUri("file:///home/a/Videos/My%20Film.mkv"))
        assertEquals("stream", titleFromUri("https://example.org/live/stream.m3u8?token=1"))
        assertEquals("radio.example.org", titleFromUri("https://radio.example.org"))
        assertEquals("show.s01e01", titleFromUri("smb://nas/share/show.s01e01.mp4"))
        assertEquals("film", titleFromUri("content://com.android.externalstorage.documents/tree/primary%3AMovies/document/primary%3AMovies%2Ffilm.mkv"))
    }

    private fun song(title: String, artist: String, album: String, track: Int) = Media(
        uri = "file:///$title", name = "$title.mp3", kind = Kind.AUDIO, size = 1, mtime = 0, folder = "m", folderKey = "m",
        meta = Meta(title = title, artist = artist, album = album, track = track),
    )

    @Test
    fun groups() {
        val u = Unknowns()
        val songs = listOf(song("b", "The Band", "First", 2), song("a", "The Band", "First", 1), song("c", "Solo", "Other", 1))
        val al = LibraryLogic.albums(songs, u)
        assertEquals(2, al.size)
        assertEquals("First", al[0].name)
        assertEquals("a", al[0].songs[0].title())
        val ar = LibraryLogic.artists(songs, u)
        assertEquals("The Band", ar[0].name)
        assertEquals(1, ar[0].albums)
        assertTrue(LibraryLogic.matches(songs[2], "solo oth"))
        assertFalse(LibraryLogic.matches(songs[2], "band"))
        val genres = LibraryLogic.genres(songs, u)
        assertEquals(listOf("Unknown genre"), genres.map { it.name })
        assertEquals(listOf("a", "b", "c"), LibraryLogic.sortSongs(songs, "name", u).map { it.title() })
        assertEquals(listOf("a", "b", "c"), LibraryLogic.sortSongs(songs, "artist", u).map { it.title() })
    }

    @Test
    fun videoSortAndFolders() {
        fun v(name: String, folder: String, size: Long, mtime: Long, d: Long) = Media("u$name", "$name.mp4", Kind.VIDEO, size, mtime, folder, folder, Meta(durationMs = d))
        val list = listOf(v("b", "Movies/B", 3, 1, 10), v("a", "Movies/A", 1, 3, 30), v("c", "Movies/A", 2, 2, 20))
        assertEquals(listOf("a", "c", "b"), LibraryLogic.sortVideos(list, "date", true).map { it.title() })
        assertEquals(listOf("a", "b", "c"), LibraryLogic.sortVideos(list, "name", false).map { it.title() })
        assertEquals(listOf("b", "c", "a"), LibraryLogic.sortVideos(list, "length", false).map { it.title() })
        assertEquals(listOf("b", "c", "a"), LibraryLogic.sortVideos(list, "size", true).map { it.title() })
        assertEquals(listOf("Movies/A", "Movies/B"), LibraryLogic.videoFolders(list).map { it.first })
    }

    @Test
    fun times() {
        assertEquals("1:05:30", Times.duration(3_930_000))
        assertEquals("4:07", Times.duration(247_000))
        assertEquals(3_930_000L, Times.parse("1:05:30"))
        assertEquals(720_000L, Times.parse("12:00"))
        assertEquals(90_000L, Times.parse(" 90 "))
        assertNull(Times.parse("1:2:3:4"))
        assertNull(Times.parse("abc"))
        assertNull(Times.parse("-5"))
        assertNull(Times.parse("99999999999999999999"))
        assertNull(Times.parse("9223372036854775807"))
        assertEquals("0.5", Times.seconds(-500))
    }
}
