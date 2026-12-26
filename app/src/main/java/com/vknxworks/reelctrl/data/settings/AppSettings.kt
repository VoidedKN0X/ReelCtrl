package com.vknxworks.reelctrl.data.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vknxworks.reelctrl.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import java.io.File
import java.io.IOException

/** Only for [SettingsRepository.safe]: nothing else reads or writes it. */
private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "reelctrl")

/** How long ReelCtrl can be in the background before the app lock asks again (-1: only after a restart). */
enum class LockTimeout(@StringRes val label: Int, val millis: Long) {
    IMMEDIATELY(R.string.lock_again_immediately, 0L),
    MINUTE_1(R.string.lock_again_1m, 60_000L),
    MINUTES_5(R.string.lock_again_5m, 5 * 60_000L),
    MINUTES_15(R.string.lock_again_15m, 15 * 60_000L),
    HOUR_1(R.string.lock_again_1h, 60 * 60_000L),
    RESTART(R.string.lock_again_restart, -1L),
}

/** [onNotSaved]: a change couldn't be saved, usually because the phone's storage is full. */
class SettingsRepository(context: Context, scope: CoroutineScope, private val onNotSaved: () -> Unit) {
    private val key = stringPreferencesKey("settings")

    /**
     * The saved settings. While they can't be read, the defaults count with everything that hides something on, and nothing new
     * is kept in the history or as a position: you may have turned that off. What is there already stays.
     */
    val safe = SafePrefs(
        context.appDataStore,
        File(context.filesDir, "datastore/reelctrl.preferences_pb"),
        usable = { p -> runCatching { Settings.read(p[key]) }.isSuccess },
    ) {
        it[key] = Settings.encode(Settings(hideScreenshots = true, hideRecents = true, history = false, resumeVideo = false, resumeAudio = false))
    }

    private val now = RealSettings(safe, scope) { Settings.decode(it[key]) }

    /** The settings; the careful ones until the saved ones have been read (see [loaded]). */
    val settings: StateFlow<Settings> = now.settings

    /** False while [settings] are only the careful ones, never yours. */
    val real: StateFlow<Boolean> = now.real

    /** The saved settings for a settings file, read now and waited for; null when they can't be read. */
    suspend fun ownOrNull(): Settings? = safe.dataOrCautious.first().takeIf { it !== safe.cautious }?.let { Settings.decode(it[key]) }

    /** True once the saved settings are in [settings], or it is known that they can't be read. */
    val loaded: Flow<Boolean> = combine(now.real, safe.unreadable) { real, not -> real || not }

    private val _notSaved = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** A change that couldn't be saved although the settings can be read: the app says so ([com.vknxworks.reelctrl.ui.components.NotSavedNotice]). */
    val notSaved: SharedFlow<Unit> = _notSaved

    /** Saves a change. False: it couldn't be saved, everything stays as it was, and the user was told. */
    suspend fun update(transform: (Settings) -> Settings): Boolean = try {
        safe.edit { p -> p[key] = Settings.encode(transform(Settings.read(p[key])).clean()) }
        true
    } catch (e: SettingsUnreadableException) {
        // The notice shows again by itself.
        false
    } catch (e: IOException) {
        if (!safe.unreadable.value) _notSaved.tryEmit(Unit)
        onNotSaved()
        false
    }
}
