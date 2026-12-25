package com.vknxworks.reelctrl.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadSettingsTest {
    @Test
    fun nothingSavedIsAFirstStart() = assertEquals(Settings(), Settings.read(null))

    @Test
    fun whatIsSavedComesBack() {
        val mine = Settings(hideScreenshots = true, history = false, folders = listOf("content://a"))
        assertEquals(mine, Settings.read(Settings.encode(mine)))
    }

    @Test
    fun damagedSettingsAreNotTheDefaults() {
        for (bad in listOf("", "{", Settings.encode(Settings(history = false)).dropLast(5))) {
            assertTrue(bad, runCatching { Settings.read(bad) }.isFailure)
        }
    }

    @Test
    fun anUnknownNameIsNoDamage() = assertEquals(false, Settings.read("""{"history":false,"something_newer":3}""").history)
}
