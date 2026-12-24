package com.vknxworks.reelctrl.data.store

import com.vknxworks.reelctrl.data.crypto.DataKeyStore
import com.vknxworks.reelctrl.data.crypto.Kept
import com.vknxworks.reelctrl.data.crypto.KeptFile
import com.vknxworks.reelctrl.data.crypto.SealedFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * A value kept as JSON in ReelCtrl's private storage, encrypted at rest with the app's data key ([DataKeyStore],
 * [SealedFile]) and never written unencrypted. Changes show at once in [value] and are written in the background, one at
 * a time.
 *
 * ReelCtrl goes on when the file can't be opened ([shut], [aside]): what is saved meanwhile and what can't be opened are
 * put together ([merge]) once it opens again. Nothing that can't be opened is ever written over.
 */
class SealedStore<T : Any>(
    dir: File,
    name: String,
    serializer: KSerializer<T>,
    private val empty: T,
    keys: DataKeyStore,
    private val scope: CoroutineScope,
    merge: (now: T, older: T) -> T,
    onNotSaved: () -> Unit = {},
    retries: List<Long>? = null,
) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val state = MutableStateFlow(empty)
    private val file = KeptFile(dir, name, keys, empty, { json.decodeFromString(serializer, it) }, { json.encodeToString(serializer, it) }, merge)
    private val kept =
        if (retries == null) Kept(file, empty, keys, scope, { state.value = it }, goOn = true, onNotSaved = onNotSaved)
        else Kept(file, empty, keys, scope, { state.value = it }, goOn = true, onNotSaved = onNotSaved, retries = retries)

    val value: StateFlow<T> = state.asStateFlow()

    /** The file can't be opened now. */
    val shut: StateFlow<Boolean> = kept.unreadable

    /** Something that can't be opened is there: the file, or an earlier one kept aside. */
    val aside: StateFlow<Boolean> = kept.aside

    init {
        kept.start()
    }

    private fun waitForFirstRead() {
        if (!kept.ready.value) runBlocking { kept.ready.first { it } }
    }

    /** The value, once it has been read from storage. */
    fun now(): T {
        waitForFirstRead()
        return state.value
    }

    /** Changes the value at once and saves it in the background. */
    fun update(f: (T) -> T) {
        waitForFirstRead()
        kept.post(f)
    }

    fun retry() = kept.retry()

    /** Empties it, with every copy that can't be opened, and keeps [rest] of what there is. */
    fun clear(rest: (T) -> T = { empty }) {
        waitForFirstRead()
        val left = rest(state.value)
        state.value = left
        scope.launch {
            runCatching { kept.wipe() }
            if (left != empty) kept.change { left }
        }
    }
}
