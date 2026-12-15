package com.vknxworks.reelctrl.data.settings

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class BackupFormatException(val newer: Boolean) : Exception()

/**
 * A ReelCtrl settings file, the same format as ReelCtrl for Linux ("reelctrl-settings" v1: the settings
 * under "settings", "Lock again" by name beside them), so a file from either restores on the other. Never
 * the PIN, history, positions, playlists, recent streams or library folders (folder permissions belong to
 * this phone). A file from an older or newer version restores what it knows; privacy only gets stricter.
 */
class SettingsBackup(
    val version: Int,
    val appVersion: String?,
    val createdAt: String?,
    val lockTimeout: String?,
    val settings: JsonObject,
    /** Android's "Hide in screenshots" and "Hide in recent apps" (ReelCtrl for Linux ignores them). */
    val hideScreenshots: Boolean?,
    val hideRecents: Boolean?,
) {
    /** "Colour from wallpaper" and "Reduce transparency", kept by the theme rather than [Settings]. */
    val wallpaperColour: Boolean? get() = settings["wallpaperColour"]?.let { (it as? JsonPrimitive)?.booleanOrNull }
    val reduceTransparency: Boolean? get() = settings["reduceTransparency"]?.let { (it as? JsonPrimitive)?.booleanOrNull }
}

object SettingsBackups {
    const val FORMAT = "reelctrl-settings"
    const val VERSION = 1
    const val MAX_BYTES = 256 * 1024

    private val pretty = Json { prettyPrint = true; encodeDefaults = true }

    /** Keys that are this phone's own and never go into (or come from) a file. */
    private val LOCAL = setOf("folders", "lockTimeout", "hideScreenshots", "hideRecents", "recentStreams", "extraFolders", "places")

    fun export(s: Settings, wallpaperColour: Boolean, reduceTransparency: Boolean, appVersion: String, now: String): String {
        val all = Settings.json.encodeToJsonElement(Settings.serializer(), s).jsonObject
        val settings = buildJsonObject {
            all.forEach { (k, v) -> if (k !in LOCAL) put(k, v) }
            put("wallpaperColour", wallpaperColour)
            put("reduceTransparency", reduceTransparency)
        }
        val root = buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("appVersion", appVersion)
            put("createdAt", now)
            put("lockTimeout", s.lockTimeout.name)
            put("hideScreenshots", s.hideScreenshots)
            put("hideRecents", s.hideRecents)
            put("settings", settings)
        }
        return pretty.encodeToString(JsonElement.serializer(), root)
    }

    fun parse(text: String): SettingsBackup {
        val root = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: throw BackupFormatException(newer = false)
        fun str(k: String) = (root[k] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        fun bool(k: String) = (root[k] as? JsonPrimitive)?.booleanOrNull
        // The format has to be in the file itself.
        if (str("format") != FORMAT) throw BackupFormatException(newer = false)
        val version = root["version"]?.let { (it as? JsonPrimitive)?.intOrNull } ?: VERSION
        if (version > VERSION) throw BackupFormatException(newer = true)
        val settings = when (val s = root["settings"]) {
            null -> JsonObject(emptyMap())
            is JsonObject -> s
            else -> throw BackupFormatException(newer = false)
        }
        return SettingsBackup(version, str("appVersion"), str("createdAt"), str("lockTimeout"), settings, bool("hideScreenshots"), bool("hideRecents"))
    }

    /**
     * [b] restored over [cur]: every setting the file has replaces the current one (anything unknown or
     * invalid keeps the current value); "Lock again" only gets sooner and the hide switches only turn on.
     */
    fun apply(b: SettingsBackup, cur: Settings): Settings {
        val base = Settings.json.encodeToJsonElement(Settings.serializer(), cur).jsonObject.toMutableMap()
        for ((k, v) in b.settings) if (k !in LOCAL && k in base) base[k] = v
        val merged = runCatching { Settings.json.decodeFromJsonElement(Settings.serializer(), JsonObject(base)) }.getOrNull()
            // One wrong value spoils the whole object; then the settings go over one by one.
            ?: b.settings.entries.fold(cur) { acc, (k, v) ->
                if (k in LOCAL) return@fold acc
                val one = Settings.json.encodeToJsonElement(Settings.serializer(), acc).jsonObject.toMutableMap()
                if (k !in one) return@fold acc
                one[k] = v
                runCatching { Settings.json.decodeFromJsonElement(Settings.serializer(), JsonObject(one)) }.getOrDefault(acc)
            }
        val lock = LockTimeout.entries.firstOrNull { it.name == b.lockTimeout }
        return merged.copy(
            folders = cur.folders,
            lockTimeout = if (lock != null && lock.ordinal <= cur.lockTimeout.ordinal) lock else cur.lockTimeout,
            hideScreenshots = cur.hideScreenshots || b.hideScreenshots == true,
            hideRecents = cur.hideRecents || b.hideRecents == true,
        ).clean()
    }
}
