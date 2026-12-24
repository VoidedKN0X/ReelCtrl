package com.vknxworks.reelctrl.data.store

import com.vknxworks.reelctrl.data.crypto.DataKeyStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

/** Positions and history (progress.json), encrypted at rest. */
class ProgressRepository(dir: File, keys: DataKeyStore, scope: CoroutineScope, onNotSaved: () -> Unit = {}, retries: List<Long>? = null) {
    private val store = SealedStore(dir, "progress.json", ListSerializer(Record.serializer()), emptyList(), keys, scope, ProgressLogic::join, onNotSaved, retries)

    /** Every record by address. */
    val all: StateFlow<Map<String, Record>> = store.value.map { l -> l.associateBy { it.uri } }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    private fun change(f: (Map<String, Record>) -> Map<String, Record>) =
        store.update { l -> f(l.associateBy { it.uri }).values.sortedByDescending { it.lastMs } }

    fun get(uri: String): Record? = store.now().firstOrNull { it.uri == uri }

    fun note(uri: String, title: String, artist: String?, video: Boolean, positionMs: Long, durationMs: Long, remember: Boolean, history: Boolean) =
        change { ProgressLogic.note(it, uri, title, artist, video, positionMs, durationMs, remember, history, System.currentTimeMillis()) }

    fun finished(uri: String) = change { ProgressLogic.finished(it, uri) }
    fun mark(uri: String, title: String, video: Boolean, played: Boolean) = change { ProgressLogic.mark(it, uri, title, video, played) }
    fun forget(uri: String) = change { it - uri }

    /** Also what can't be opened now: it could otherwise come back later. */
    fun clearHistory() =
        if (store.aside.value) store.clear { l -> ProgressLogic.clearHistory(l.associateBy { it.uri }).values.toList() }
        else change { ProgressLogic.clearHistory(it) }
    fun reset() = store.clear()

    /** The file can't be opened now; [aside]: or an earlier one couldn't, and is kept. */
    val shut: StateFlow<Boolean> = store.shut
    val aside: StateFlow<Boolean> = store.aside
    fun retry() = store.retry()
}

/** Your playlists (playlists.json), encrypted at rest. */
class PlaylistRepository(dir: File, keys: DataKeyStore, scope: CoroutineScope, onNotSaved: () -> Unit = {}, retries: List<Long>? = null) {
    private val store = SealedStore(dir, "playlists.json", ListSerializer(Playlist.serializer()), emptyList(), keys, scope, PlaylistLogic::join, onNotSaved, retries)
    val all: StateFlow<List<Playlist>> = store.value

    fun get(id: Long) = store.now().firstOrNull { it.id == id }

    fun create(name: String, items: List<Entry>): Long {
        var id = 0L
        store.update { l -> PlaylistLogic.create(l, name, items, System.currentTimeMillis()).also { id = it.second }.first }
        return id
    }

    fun rename(id: Long, name: String) = store.update { l -> PlaylistLogic.change(l, id) { it.copy(name = name.trim()) } }
    fun delete(id: Long) = store.update { l -> l.filter { it.id != id } }
    fun add(id: Long, items: List<Entry>) = store.update { l -> PlaylistLogic.change(l, id) { it.copy(items = it.items + items) } }
    fun removeAt(id: Long, index: Int) = store.update { l -> PlaylistLogic.change(l, id) { PlaylistLogic.removeAt(it, index) } }
    fun move(id: Long, from: Int, to: Int) = store.update { l -> PlaylistLogic.change(l, id) { PlaylistLogic.move(it, from, to) } }
    fun reset() = store.clear()

    /** The file can't be opened now; [aside]: or an earlier one couldn't, and is kept. */
    val shut: StateFlow<Boolean> = store.shut
    val aside: StateFlow<Boolean> = store.aside
    fun retry() = store.retry()
}

/** Network streams you opened, newest first (at most 20), encrypted at rest. */
class StreamsRepository(dir: File, keys: DataKeyStore, scope: CoroutineScope, onNotSaved: () -> Unit = {}, retries: List<Long>? = null) {
    private val store = SealedStore(dir, "streams.json", ListSerializer(String.serializer()), emptyList(), keys, scope, { now, older -> (now + older).distinct().take(20) }, onNotSaved, retries)
    val all: StateFlow<List<String>> = store.value

    fun add(uri: String) = store.update { l -> (listOf(uri) + l.filter { it != uri }).take(20) }
    fun remove(uri: String) = store.update { l -> l - uri }
    fun reset() = store.clear()

    /** The file can't be opened now; [aside]: or an earlier one couldn't, and is kept. */
    val shut: StateFlow<Boolean> = store.shut
    val aside: StateFlow<Boolean> = store.aside
    fun retry() = store.retry()
}
