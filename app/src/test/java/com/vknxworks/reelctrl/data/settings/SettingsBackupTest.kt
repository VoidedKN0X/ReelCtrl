package com.vknxworks.reelctrl.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The Linux tests (data/backup.rs, data/settings.rs) and files made by ReelCtrl for Linux. */
class SettingsBackupTest {
    private fun expectInvalid(text: String, newer: Boolean = false) {
        try {
            SettingsBackups.parse(text)
            fail("parsed: $text")
        } catch (e: BackupFormatException) {
            assertEquals(newer, e.newer)
        }
    }

    @Test
    fun roundTripAndStricterOnly() {
        val s = Settings(seekStep = 20, eqOn = true, lockTimeout = LockTimeout.MINUTES_5, hideRecents = true, folders = listOf("content://tree/x"))
        val text = SettingsBackups.export(s, wallpaperColour = false, reduceTransparency = true, appVersion = "0.1.0", now = "2026-01-02T10:00:00+01:00")
        assertFalse(text.contains("content://tree/x"))
        val b = SettingsBackups.parse(text)
        assertEquals(false, b.wallpaperColour)
        assertEquals(true, b.reduceTransparency)
        val cur = Settings(lockTimeout = LockTimeout.MINUTE_1)
        val back = SettingsBackups.apply(b, cur)
        assertEquals(20, back.seekStep)
        assertTrue(back.eqOn)
        // Lock again only gets sooner, the hide switches only turn on.
        assertEquals(LockTimeout.MINUTE_1, back.lockTimeout)
        assertTrue(back.hideRecents)
        assertEquals(emptyList<String>(), back.folders)
        val sooner = SettingsBackups.apply(b, Settings(lockTimeout = LockTimeout.RESTART))
        assertEquals(LockTimeout.MINUTES_5, sooner.lockTimeout)
        assertFalse(SettingsBackups.apply(SettingsBackups.parse(SettingsBackups.export(Settings(), true, false, "x", "y")), Settings(hideScreenshots = true)).hideScreenshots.not())
    }

    @Test
    fun rejectsOtherFiles() {
        expectInvalid("{}")
        expectInvalid("[]")
        expectInvalid("not json")
        expectInvalid("""{"format":"docctrl-settings","version":1}""")
        expectInvalid("""{"format":"reelctrl-settings","version":2}""", newer = true)
        expectInvalid("""{"format":"reelctrl-settings","version":1,"settings":[1]}""")
    }

    @Test
    fun partialAndUnknownKeys() {
        val partial = SettingsBackups.parse("""{"format":"reelctrl-settings","version":1,"settings":{"seekStep":5,"bogus":3}}""")
        assertEquals(5, SettingsBackups.apply(partial, Settings()).seekStep)
        // A wrong value keeps the current one; the others still restore.
        val wrong = SettingsBackups.parse("""{"format":"reelctrl-settings","version":1,"settings":{"seekStep":"x","pinchZoom":false,"seekStepBad":1}}""")
        val back = SettingsBackups.apply(wrong, Settings())
        assertEquals(10, back.seekStep)
        assertFalse(back.pinchZoom)
        // Out-of-range values are cleaned as on Linux.
        val bad = SettingsBackups.parse("""{"format":"reelctrl-settings","version":1,"settings":{"seekStep":7,"eqBands":[40.0],"videoSort":"x"}}""")
        val c = SettingsBackups.apply(bad, Settings())
        assertEquals(10, c.seekStep)
        assertEquals(10, c.eqBands.size)
        assertEquals(12.0, c.eqBands[0], 0.0)
        assertEquals("date", c.videoSort)
    }

    /** A file as ReelCtrl for Linux writes it (data/backup.rs export). */
    @Test
    fun readsLinuxFiles() {
        val linux = """
            {
              "format": "reelctrl-settings",
              "version": 1,
              "appVersion": "1.0.1",
              "createdAt": "2026-12-14T10:00:00+01:00",
              "lockTimeout": "MINUTES_15",
              "settings": {
                "useVideosFolder": true, "useMusicFolder": false, "extraFolders": ["/home/user/Films"],
                "videoGrid": false, "videoFolders": true, "videoSort": "name", "videoSortDesc": false,
                "songSort": "album", "audioView": "albums", "resumeVideo": false, "resumeAudio": true, "history": true,
                "autoplayNext": false, "backgroundVideo": true, "hardwareDecoding": false, "playbackDiagnostics": false,
                "keepScreenOn": true, "seekStep": 30, "gestureVolume": false, "gestureBrightness": true, "gestureSeek": true,
                "doubleTapSeek": true, "pinchZoom": true, "volumeBoost": true, "subtitleSize": 150, "subtitleColour": "yellow",
                "subtitlesAutoload": true, "subtitleLanguage": "nl", "audioLanguage": "en", "eqOn": true, "eqPreset": "rock",
                "eqBands": [8.0, 4.8, -5.6, -8.0, -3.2, 4.0, 8.8, 11.2, 11.2, 11.2], "eqPreamp": -3.0,
                "places": [{"name": "NAS", "uri": "smb://nas/films"}], "theme": "black", "wallpaperColour": false,
                "reduceTransparency": true
              }
            }
        """.trimIndent()
        val b = SettingsBackups.parse(linux)
        val s = SettingsBackups.apply(b, Settings())
        assertFalse(s.useMusicFolder)
        assertFalse(s.videoGrid)
        assertEquals("name", s.videoSort)
        assertEquals("albums", s.audioView)
        assertEquals(30, s.seekStep)
        assertEquals(150, s.subtitleSize)
        assertEquals("yellow", s.subtitleColour)
        assertEquals("nl", s.subtitleLanguage)
        assertEquals("rock", s.eqPreset)
        assertEquals(-3.0, s.eqPreamp, 0.0)
        assertTrue(s.backgroundVideo)
        assertFalse(s.hardwareDecoding)
        assertEquals(LockTimeout.IMMEDIATELY, s.lockTimeout)
        assertEquals(false, b.wallpaperColour)
        assertEquals(true, b.reduceTransparency)
    }

    /** What Android writes reads on Linux: the Linux keys, under "settings", lockTimeout by name. */
    @Test
    fun writesLinuxFormat() {
        val text = SettingsBackups.export(Settings(lockTimeout = LockTimeout.HOUR_1), wallpaperColour = true, reduceTransparency = false, appVersion = "0.1.0", now = "2026-12-15T10:00:00Z")
        assertTrue(text.contains("\"format\": \"reelctrl-settings\""))
        assertTrue(text.contains("\"lockTimeout\": \"HOUR_1\""))
        assertTrue(text.contains("\"seekStep\": 10"))
        assertTrue(text.contains("\"eqBands\""))
        assertFalse(text.contains("\"folders\""))
    }

    @Test
    fun settingsDecodeIsForgiving() {
        assertEquals(Settings(), Settings.decode(null))
        assertEquals(Settings(), Settings.decode("garbage"))
        val s = Settings.decode("""{"seekStep":20,"unknown":1}""")
        assertEquals(20, s.seekStep)
        assertTrue(s.resumeVideo)
        val again = Settings.decode(Settings.encode(s.copy(folders = listOf("a", "a"))))
        assertEquals(listOf("a"), again.folders)
    }
}
