package com.vknxworks.reelctrl.data.store

import com.vknxworks.reelctrl.data.crypto.DataKeyStore
import com.vknxworks.reelctrl.data.crypto.SealedFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * A value kept as JSON in ReelCtrl's private storage, encrypted at rest with the app's data key
 * ([DataKeyStore], [SealedFile]). Changes show at once in [value] and are written in the background, one at a
 * time. A sealed file that can't be opened (the key is gone, the file is damaged) is never overwritten: it's
 * moved aside as `<name>.unreadable` and an empty value starts.
 */
class SealedStore<T>(
    private val dir: File,
    private val name: String,
    private val serializer: KSerializer<T>,
    private val empty: T,
    private val keys: DataKeyStore,
    private val scope: CoroutineScope,
) {
    private val file = File(dir, name)
    private val tmp = File(dir, "$name.tmp")
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    /** Writes one at a time, in order. */
    private val writer = Dispatchers.IO.limitedParallelism(1)
    private var loaded = false
    private var blocked = false
    private val state = MutableStateFlow(empty)
    private val ready = MutableStateFlow(false)

    val value: StateFlow<T> = state.asStateFlow()
    val isReady: StateFlow<Boolean> = ready.asStateFlow()

    init {
        scope.launch(writer) { ensureLoaded() }
    }

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        readFile()?.let { state.value = it }
        ready.value = true
    }

    /** The value, read from storage first if it wasn't yet. */
    fun now(): T {
        ensureLoaded()
        return state.value
    }

    /** Changes the value and saves it in the background. */
    fun update(f: (T) -> T) {
        val v = synchronized(this) {
            ensureLoaded()
            f(state.value).also { state.value = it }
        }
        scope.launch(writer) { if (!blocked && state.value === v) write(v) }
    }

    /** Empties it, including a file that was moved aside. */
    fun clear() {
        synchronized(this) {
            loaded = true
            state.value = empty
        }
        scope.launch(writer) {
            dir.listFiles().orEmpty().filter { it.name.startsWith("$name.unreadable") }.forEach { it.delete() }
            blocked = false
            file.delete()
        }
    }

    private fun readFile(): T? {
        if (!file.exists()) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        val plain = if (SealedFile.isSealed(bytes)) {
            val key = keys.get(create = false)
            key?.let { runCatching { SealedFile.open(it, bytes) }.getOrNull() } ?: run {
                val moved = runCatching {
                    var aside = File(dir, "$name.unreadable")
                    if (aside.exists()) aside = File(dir, "$name.unreadable.${System.currentTimeMillis()}")
                    file.renameTo(aside)
                }.getOrDefault(false)
                if (!moved) blocked = true
                return null
            }
        } else bytes
        return runCatching { json.decodeFromString(serializer, String(plain, Charsets.UTF_8)) }.getOrNull()
    }

    private fun write(v: T) {
        runCatching {
            val plain = json.encodeToString(serializer, v).toByteArray(Charsets.UTF_8)
            val sealed = keys.get(create = true)?.let { SealedFile.sealChecked(it, plain) } ?: return
            SealedFile.writeAtomic(file, tmp, sealed)
        }
    }
}
