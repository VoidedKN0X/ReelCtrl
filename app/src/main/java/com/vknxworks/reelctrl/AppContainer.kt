package com.vknxworks.reelctrl

import android.content.Context
import com.vknxworks.reelctrl.data.crypto.DataKeyStore
import com.vknxworks.reelctrl.data.crypto.KeystoreWrapper
import com.vknxworks.reelctrl.data.lock.LockVault
import com.vknxworks.reelctrl.data.media.Art
import com.vknxworks.reelctrl.data.media.LibraryRepository
import com.vknxworks.reelctrl.data.settings.Settings
import com.vknxworks.reelctrl.data.settings.SettingsRepository
import com.vknxworks.reelctrl.data.store.PlaylistRepository
import com.vknxworks.reelctrl.data.store.ProgressRepository
import com.vknxworks.reelctrl.data.store.StreamsRepository
import com.vknxworks.reelctrl.player.Diagnostics
import com.vknxworks.reelctrl.player.Playback
import com.vknxworks.reelctrl.ui.lock.AppLock
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext

/** Manual dependency container; one per process. */
class AppContainer(val context: Context) {
    /**
     * Background work that outlives a screen (saving history, playlists and settings). A failure there (for
     * example a full disk) must never close the app, so it's dropped here instead of crashing.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    val settings = SettingsRepository(context, appScope)

    /**
     * The key history, positions, playlists and recent streams are encrypted with at rest. Nothing is asked of
     * the phone's secure hardware here: that happens on a background thread, the first time they're read.
     */
    private val dataKeys = DataKeyStore(context.filesDir, KeystoreWrapper("reelctrl_data_at_rest"))

    val progress = ProgressRepository(context.filesDir, dataKeys, appScope)
    val playlists = PlaylistRepository(context.filesDir, dataKeys, appScope)
    val streams = StreamsRepository(context.filesDir, dataKeys, appScope)

    /** Every video and song on the phone and in the folders you added. */
    val library = LibraryRepository(context, appScope, settings.settings)

    /** Thumbnails and album art (in memory). */
    val art = Art(context)

    val diagnostics = Diagnostics(context.filesDir)

    /** The one player. */
    val playback = Playback(context, settings.settings, progress, diagnostics)

    /** The app lock's PIN and fingerprint key (the shared Ctrl series lock). */
    val vault = LockVault(context, "reelctrl")

    /** Turns the app lock on with [pin]. */
    suspend fun enableLock(pin: String) {
        // Unlocked first, so the lock screen doesn't flash up while the PIN is being saved.
        AppLock.markUnlocked()
        withContext(Dispatchers.Default) { vault.setUp(pin) }
    }

    /** Turns the app lock off (after the PIN was confirmed). */
    fun disableLock() {
        vault.disable()
    }

    /**
     * "Forgot PIN?": the PIN can't be recovered, and skipping it would make the lock pointless, so what the lock
     * protects (history, positions, playlists, recent streams) and every setting are deleted and the lock
     * turned off. The videos and music themselves are never touched.
     */
    suspend fun forgetEverything() {
        withContext(Dispatchers.Main) { playback.stop() }
        progress.reset()
        playlists.reset()
        streams.reset()
        diagnostics.clear()
        settings.update { Settings() }
        vault.disable()
        AppLock.markUnlocked()
    }

    fun onLocked() {
        vault.close()
    }

    fun onUnlocked() {
        AppLock.markUnlocked()
    }

    init {
        AppLock.onLocked = { onLocked() }
    }
}

val Context.container: AppContainer
    get() = (applicationContext as ReelCtrlApp).container
