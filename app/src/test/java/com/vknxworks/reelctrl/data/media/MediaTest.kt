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

    @Test
    fun aPasswordIsNeverPartOfATitle() {
        for (u in listOf("rtsp://alice:s3cret@cam.example.org", "rtsp://alice:s3cret@cam.example.org/", "rtsp://alice:s3cret@cam.example.org:554/", "http://alice@example.org:s3cret@cam.example.org/", "http://alice:s3%40c%2Fret@cam.example.org/?token=s3cret")) {
            assertEquals(u, "cam.example.org", titleFromUri(u))
        }
        assertEquals("cam.example.org", shownTitle("alice:s3cret@cam.example", "rtsp://alice:s3cret@cam.example.org/"))
        assertEquals("cam.example.org", shownTitle("al ice:s3cret@cam", "rtsp://al%20ice:s3cret@cam.example.org/"))
        assertEquals("cam.example.org", shownTitle("", "rtsp://alice:s3cret@cam.example.org/"))
        assertEquals("Front door", shownTitle("Front door", "rtsp://alice:s3cret@cam.example.org/"))
        assertEquals("News: today", shownTitle("News: today", "https://example.org/news.mp4"))
    }

    @Test
    fun aShownAddressHasNoSecrets() {
        assertEquals("rtsp://alice:•••@cam.example.org:554/h264", shownAddress("rtsp://alice:s3cret@cam.example.org:554/h264"))
        assertEquals("https://alice:•••@example.org/a", shownAddress("https://alice:s3%40c%2Fret@example.org/a"))
        assertEquals("https://alice@example.org:•••@example.org/a", shownAddress("https://alice@example.org:s3cret@example.org/a"))
        assertEquals("https://example.org/a?token=•••&start=5", shownAddress("https://example.org/a?token=s3cret&start=5"))
        assertEquals("https://example.org/a?id=1&api_key=•••", shownAddress("https://example.org/a?id=1&api_key=s3;cret=="))
        assertEquals("https://example.org/a?username=alice&password=•••#x", shownAddress("https://example.org/a?username=alice&password=s3cret#x"))
        assertEquals("https://example.org/a?X-Amz-Signature=•••&u=alice&p=•••", shownAddress("https://example.org/a?X-Amz-Signature=s3cret&u=alice&p=enc:s3cret"))
        assertEquals("http://tv.example.org:8080/live/alice/•••/123.ts", shownAddress("http://tv.example.org:8080/live/alice/s3cret/123.ts"))
        // Nothing secret: as it is.
        for (u in listOf("https://example.org:8443/live/news/today/stream.m3u8?quality=high", "http://192.168.0.10:8000/x@y.mp3", "content://a.b/tree/primary%3AMovies")) assertEquals(u, shownAddress(u))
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
        assertEquals(90_000L, Times.parse("1,30"))
        assertEquals(90_000L, Times.parse("1.30"))
        assertEquals(90_000L, Times.parse(" 90 "))
        assertNull(Times.parse("1:2:3:4"))
        assertNull(Times.parse("abc"))
        assertNull(Times.parse("-5"))
        assertNull(Times.parse("99999999999999999999"))
        assertNull(Times.parse("9223372036854775807"))
        assertEquals("0.5", Times.seconds(-500))
    }

    @Test fun theSignInOfAnAddress() {
        fun open(uri: String) = signInFor(uri)?.let { assertTrue(it.startsWith("Basic ")); String(java.util.Base64.getDecoder().decode(it.removePrefix("Basic "))) }
        assertEquals("alice:s3cret", open("http://alice:s3cret@192.168.0.10:8080/live/cam.m3u8"))
        assertEquals("alice:s3cret", open("https://alice:s3cret@cam.example.org/"))
        assertEquals("alice:p@ss:w+rd é", open("https://alice:p%40ss:w+rd%20%C3%A9@cam.example.org/a?b=c@d"))
        assertEquals("alice:p@ss", open("https://alice:p@ss@cam.example.org/"))
        assertEquals("alice:100%", open("https://alice:100%@cam.example.org/"))
        assertEquals("alice:", open("https://alice@cam.example.org/"))
        // Readable on the way: not sent.
        assertNull(open("http://alice:s3cret@cam.example.org/"))
        assertNull(open("HTTP://alice:s3cret@cam.example.org/"))
        assertNull(open("http://alice:s3cret@[2001:db8::1]:8080/a.mp4"))
        assertEquals("alice:s3cret", open("HTTP://alice:s3cret@[fd00::1]:8080/a.mp4"))
        for (none in listOf("https://cam.example.org/a@b", "https://cam.example.org/?u=a:b@c", "rtsp://alice:s3cret@192.168.0.10/", "content://media/1", "")) assertNull(open(none))
    }
}
