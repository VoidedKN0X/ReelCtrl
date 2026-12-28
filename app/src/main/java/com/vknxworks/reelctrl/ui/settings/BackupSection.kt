package com.vknxworks.reelctrl.ui.settings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vknxworks.reelctrl.BuildConfig
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.settings.BackupFormatException
import com.vknxworks.reelctrl.data.settings.SettingsBackup
import com.vknxworks.reelctrl.data.settings.SettingsBackups
import com.vknxworks.reelctrl.ui.components.CtrlAlertDialog
import com.vknxworks.reelctrl.ui.components.Group
import com.vknxworks.reelctrl.ui.components.GroupRow
import com.vknxworks.reelctrl.ui.lock.AppLock
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import com.vknxworks.reelctrl.ui.theme.PulseAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * Export and import of ReelCtrl's settings as a JSON file in a place you pick (the same format as ReelCtrl for
 * Linux). The file never holds the app lock's PIN, history, positions, playlists, recent streams or library folders;
 * importing one says what it replaces and asks first, and privacy settings only get stricter.
 */
@Composable
fun BackupGroup() {
    val context = LocalContext.current
    val c = context.container
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<SettingsBackup?>(null) }

    fun toast(id: Int) = Toast.makeText(context, id, Toast.LENGTH_LONG).show()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val app = context.applicationContext
        // In the app's scope, so leaving Settings right after picking the file doesn't cut the file short.
        c.appScope.launch {
            // Read now: Android may have ended the app behind its file page. What only counts while yours can't be read isn't yours.
            val own = c.settings.ownOrNull()
            if (own == null) {
                withContext(Dispatchers.IO) { com.vknxworks.reelctrl.data.ChosenFile.deleteIfEmpty(app.contentResolver, uri) }
                withContext(Dispatchers.Main) { Toast.makeText(app, R.string.settings_unreadable, Toast.LENGTH_LONG).show() }
                return@launch
            }
            val ok = runCatching {
                val text = SettingsBackups.export(own, PulseAccent.enabled, PulseAccent.reduceTransparency, BuildConfig.VERSION_NAME, OffsetDateTime.now().withNano(0).toString())
                withContext(Dispatchers.IO) {
                    com.vknxworks.reelctrl.data.ChosenFile.write(app.contentResolver, uri) { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
            }.isSuccess
            // Nothing got as far as the file: a new one is still empty then.
            if (!ok) withContext(Dispatchers.IO) { com.vknxworks.reelctrl.data.ChosenFile.deleteIfEmpty(app.contentResolver, uri) }
            withContext(Dispatchers.Main) {
                Toast.makeText(app, if (ok) R.string.backup_saved else R.string.backup_save_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) { readSmall(context, uri) } ?: throw BackupFormatException(newer = false)
                SettingsBackups.parse(text)
            }
            result.onSuccess { pending = it }.onFailure { e ->
                toast(if (e is BackupFormatException && e.newer) R.string.backup_too_new else R.string.backup_not_valid)
            }
        }
    }

    Group(stringResource(R.string.backup_title), footer = stringResource(R.string.backup_footer)) {
        GroupRow(
            stringResource(R.string.backup_save),
            stringResource(R.string.backup_save_sub),
            icon = Icons.Outlined.FileDownload,
            onClick = { AppLock.expectReturn(); save.launch("reelctrl-settings-${LocalDate.now()}.json") },
        )
        GroupRow(
            stringResource(R.string.backup_restore),
            stringResource(R.string.backup_restore_sub),
            icon = Icons.Outlined.FileUpload,
            onClick = { AppLock.expectReturn(); open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
        )
    }

    pending?.let { b ->
        CtrlAlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.backup_restore_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.backup_restore_body, b.createdAt?.take(10) ?: "?"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    val app = context.applicationContext
                    // In the app's scope, so leaving Settings straight away doesn't stop the import halfway.
                    c.appScope.launch {
                        if (!c.settings.update { SettingsBackups.apply(b, it) }) return@launch
                        withContext(Dispatchers.Main) {
                            b.wallpaperColour?.let { PulseAccent.set(it) }
                            b.reduceTransparency?.let { PulseAccent.changeReduceTransparency(it) }
                        }
                        withContext(Dispatchers.Main) { Toast.makeText(app, R.string.backup_restored, Toast.LENGTH_LONG).show() }
                    }
                }) { Text(stringResource(R.string.backup_restore_confirm)) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
        )
    }
}

private fun readSmall(context: Context, uri: Uri): String? =
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > SettingsBackups.MAX_BYTES) return@use null
        }
        out.toString(Charsets.UTF_8.name())
    }
