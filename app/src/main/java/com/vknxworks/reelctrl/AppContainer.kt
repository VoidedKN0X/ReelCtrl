package com.vknxworks.reelctrl

import android.content.Context
import com.vknxworks.reelctrl.data.crypto.DataKeyStore
import com.vknxworks.reelctrl.data.crypto.KeystoreWrapper
import com.vknxworks.reelctrl.data.lock.LockReset
import com.vknxworks.reelctrl.data.lock.LockVault
import com.vknxworks.reelctrl.data.media.Art
import com.vknxworks.reelctrl.data.media.LibraryRepository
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manual dependency container; one per process. */
class AppContainer(val context: Context) {
    /**
     * Background work that outlives a screen (saving history, playlists and settings). A failure there (for
     * example a full disk) must never close the app, so it's dropped here instead of crashing.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    val settings = SettingsRepository(context, appScope) { say(R.string.save_failed_storage) }

    /**
     * The key history, positions, playlists and recent streams are encrypted with at rest. Nothing is asked of
     * the phone's secure hardware here: that happens on a background thread, the first time they're read.
     */
    private val dataKeys = DataKeyStore(context.filesDir, KeystoreWrapper("reelctrl_data_at_rest"))

    private fun notSaved() = say(R.string.not_saved)

    private fun say(text: Int) {
        android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_LONG).show() }
    }

    val progress = ProgressRepository(context.filesDir, dataKeys, appScope, ::notSaved)
    val playlists = PlaylistRepository(context.filesDir, dataKeys, appScope, ::notSaved)
    val streams = StreamsRepository(context.filesDir, dataKeys, appScope, ::notSaved)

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

    /** After the PIN was confirmed. Nothing is sealed with the lock here. Throws, still on, when it can't or the app locked. */
    fun disableLock() = vault.turnOff()

    /**
     * The key behind the PIN can't be used any more and the fingerprint doesn't open the lock either. Unlike "Forgot
     * PIN?" everything stays: nothing is encrypted with that key. The old lock stays until [pin] is saved, so cut off
     * before that, this can be done again.
     */
    suspend fun replaceLostLock(pin: String): Unit = withContext(Dispatchers.Default) { vault.setUp(pin) }

    /**
     * "Forgot PIN?": the PIN can't be recovered, and skipping it would make the lock pointless, so what the lock
     * protects (history, positions, playlists, recent streams) and every setting are erased with the lock.
     * The videos and music themselves are never touched.
     * It is written down before anything goes and finished at the next start when it is cut off ([LockReset]).
     */
    fun resetLock() {
        appScope.launch { runReset(LockReset.ERASE) }
    }

    /** At the start, before anything is shown: finishes a reset that was cut off. */
    fun finishReset() {
        vault.unfinishedReset?.let { appScope.launch { runReset(it) } }
    }

    private suspend fun runReset(what: String) {
        withContext(Dispatchers.Main) { playback.stop() }
        val ok = LockReset.run(vault, what, eraseAll = { LockReset.eraseApp(context) }) { error("ReelCtrl erases everything") }
        if (!ok) LockReset.tellFailed(context)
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
