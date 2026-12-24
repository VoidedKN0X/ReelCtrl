package com.vknxworks.reelctrl.data

import com.vknxworks.reelctrl.data.crypto.DataKeyStore
import com.vknxworks.reelctrl.data.crypto.KeyWrapper
import com.vknxworks.reelctrl.data.crypto.SealedFile
import com.vknxworks.reelctrl.data.store.Entry
import com.vknxworks.reelctrl.data.store.PlaylistRepository
import com.vknxworks.reelctrl.data.store.ProgressRepository
import com.vknxworks.reelctrl.data.store.StreamsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** Playlists, positions and history, and recent streams when the phone's secure storage works, is busy, or lost its key. */
class StoresTest {
    private class Phone : KeyWrapper {
        var busy = false
        private var now = 0
        var dead = emptySet<Int>()
        fun kill() { dead = (1..now).toSet() }
        override fun wrap(plain: ByteArray) = if (busy) throw IOException("busy") else plain.reversedArray() + (++now).toByte()
        override fun unwrap(wrapped: ByteArray): ByteArray = when {
            busy -> throw IOException("busy")
            wrapped.last().toInt() in dead -> throw IllegalStateException("lost")
            else -> wrapped.dropLast(1).reversed().toByteArray()
        }
        override fun isBusy(error: Throwable) = error is IOException
    }

    private lateinit var dir: File
    private val phone = Phone()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val songs = listOf(Entry("content://media/1", "One"), Entry("content://media/2", "Two"))

    @Before fun setUp() { dir = Files.createTempDirectory("reel").toFile() }
    @After fun tearDown() { scope.cancel(); dir.deleteRecursively() }

    private fun keys() = DataKeyStore(dir, phone)
    private fun playlists(retries: List<Long> = emptyList()) = PlaylistRepository(dir, keys(), scope, retries = retries)
    private fun progress() = ProgressRepository(dir, keys(), scope, retries = emptyList())
    private fun until(what: () -> Boolean) = runBlocking { withTimeout(5_000) { while (!what()) delay(10) } }
    private fun files(name: String) = dir.listFiles()!!.filter { it.name.startsWith(name) }
    private fun names(r: PlaylistRepository) = r.get(-1).let { r.all.value.map { it.name } }
    private fun made(name: String) {
        val r = playlists()
        r.create(name, songs)
        // On the disk, not only in memory.
        until { File(dir, "playlists.json").exists() && names(playlists()).contains(name) }
    }

    @Test fun aPlaylistIsKeptSealed() {
        made("Road")
        val bytes = File(dir, "playlists.json").readBytes()
        assertTrue(SealedFile.isSealed(bytes))
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("Road"))
        assertEquals(songs, playlists().get(1)!!.items)
    }

    @Test fun whatIsMadeWhileThePhoneIsBusyJoinsTheRest() {
        made("Road")
        val before = File(dir, "playlists.json").readBytes()
        phone.busy = true
        val r = playlists(retries = listOf(400L, 400L, 400L))
        assertTrue(names(r).isEmpty())
        assertTrue(r.shut.value)
        val id = r.create("Work", songs.take(1))
        assertEquals("Work", r.get(id)!!.name)
        assertArrayEquals(before, File(dir, "playlists.json").readBytes())
        phone.busy = false
        until { !r.shut.value && r.all.value.size == 2 }
        // Both had number 1: the new one keeps it, a page may be showing it.
        assertEquals("Work", r.get(id)!!.name)
        assertEquals(2, r.all.value.map { it.id }.distinct().size)
        until { names(playlists()).toSet() == setOf("Road", "Work") }
        assertEquals(1, files("playlists.json").size)
    }

    @Test fun withALostKeyTheOldFileIsKeptAndComesBack() {
        made("Road")
        phone.kill()
        val before = File(dir, "playlists.json").readBytes()
        val r = playlists()
        assertTrue(names(r).isEmpty())
        assertTrue(r.aside.value)
        r.create("Work", songs)
        until { files("playlists.json.unreadable").size == 1 && File(dir, "playlists.json").exists() }
        assertArrayEquals(before, files("playlists.json.unreadable").single().readBytes())
        assertEquals(listOf("Work"), names(playlists()))
        phone.dead = emptySet()
        assertEquals(setOf("Road", "Work"), names(playlists()).toSet())
        assertTrue(files("playlists.json.unreadable").isEmpty())
        assertEquals(setOf("Road", "Work"), names(playlists()).toSet())
    }

    @Test fun aDamagedFileIsNotWrittenOver() {
        File(dir, "playlists.json").writeText("[{\"id\":1,\"na")
        val r = playlists()
        assertTrue(names(r).isEmpty())
        r.create("Work", songs)
        until { files("playlists.json.unreadable").size == 1 }
        assertEquals("[{\"id\":1,\"na", files("playlists.json.unreadable").single().readText())
    }

    @Test fun clearingTheHistoryAlsoClearsWhatCantBeOpened() {
        val p = progress()
        p.note("content://media/1", "One", null, true, 60_000, 600_000, remember = true, history = true)
        until { File(dir, "progress.json").exists() }
        phone.kill()
        val q = progress()
        assertNull(q.get("content://media/1"))
        assertTrue(q.aside.value)
        q.mark("content://media/2", "Two", true, true)
        q.clearHistory()
        assertTrue(q.get("content://media/2")!!.played)
        until { !q.aside.value && File(dir, "progress.json").exists() }
        phone.dead = emptySet()
        until { progress().get("content://media/2")?.played == true }
        assertNull(progress().get("content://media/1"))
        assertTrue(files("progress.json.unreadable").isEmpty())
    }

    @Test fun recentStreamsStart() {
        val s = StreamsRepository(dir, keys(), scope, retries = emptyList())
        s.add("https://example.org/live.m3u8")
        until { File(dir, "streams.json").exists() }
        s.reset()
        until { s.all.value.isEmpty() && !File(dir, "streams.json").exists() }
    }
}
