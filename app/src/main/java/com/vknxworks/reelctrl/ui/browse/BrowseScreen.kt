package com.vknxworks.reelctrl.ui.browse

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.DocEntry
import com.vknxworks.reelctrl.data.media.LibraryLogic
import com.vknxworks.reelctrl.data.media.Media
import com.vknxworks.reelctrl.data.media.Mime
import com.vknxworks.reelctrl.data.media.shownAddress
import com.vknxworks.reelctrl.data.media.titleFromUri
import com.vknxworks.reelctrl.player.QueueItem
import com.vknxworks.reelctrl.ui.Open
import com.vknxworks.reelctrl.ui.components.CtrlButton
import com.vknxworks.reelctrl.ui.components.CtrlTextField
import com.vknxworks.reelctrl.ui.components.Group
import com.vknxworks.reelctrl.ui.components.GroupRow
import com.vknxworks.reelctrl.ui.components.LocalBottomClearance
import com.vknxworks.reelctrl.ui.components.MessageView
import com.vknxworks.reelctrl.ui.components.ScreenTopBar
import com.vknxworks.reelctrl.ui.components.TabTitle
import com.vknxworks.reelctrl.ui.components.bottomClearance
import com.vknxworks.reelctrl.ui.library.MediaMenu
import com.vknxworks.reelctrl.ui.library.MediaRowFrame
import com.vknxworks.reelctrl.ui.library.SongRow
import com.vknxworks.reelctrl.ui.library.Thumb
import com.vknxworks.reelctrl.ui.library.VideoRow
import com.vknxworks.reelctrl.ui.lock.AppLock
import com.vknxworks.reelctrl.ui.nav.BrowseRoute
import com.vknxworks.reelctrl.ui.nav.FolderRoute
import com.vknxworks.reelctrl.ui.nav.LocalNavigator
import com.vknxworks.reelctrl.ui.nav.MediaFoldersRoute
import com.vknxworks.reelctrl.ui.nav.StreamRoute
import com.vknxworks.reelctrl.ui.nav.TreeRoute
import com.vknxworks.reelctrl.ui.nav.rememberTabScrollState
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Picks a folder in the system's folder picker and adds it to the library. */
@Composable
fun rememberAddFolder(): () -> Unit {
    val context = LocalContext.current
    val c = context.container
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        c.appScope.launch {
            val added = c.settings.update { s -> s.copy(folders = (s.folders + uri.toString()).distinct()) }
            if (added) withContext(Dispatchers.Main) { Toast.makeText(context.applicationContext, R.string.added_to_library, Toast.LENGTH_SHORT).show() }
        }
    }
    return { AppLock.expectReturn(); pick.launch(null) }
}

/** Picks files (or several) to play: videos, music and playlists (M3U, PLS) from anywhere. */
@Composable
fun rememberOpenFiles(): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        uris.forEach { Open.keep(context, it) }
        scope.launch { Open.play(context, Open.files(context, uris), nowPlaying = true) }
    }
    return { AppLock.expectReturn(); pick.launch(arrayOf("video/*", "audio/*", "application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/x-scpls", "application/ogg", "application/x-matroska")) }
}

/**
 * Browse: the phone's folders with videos and music, the folders you added (also USB sticks, SD cards and
 * storage apps), a file from anywhere, and network streams.
 */
@Composable
fun BrowseScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val streams by c.streams.all.collectAsStateWithLifecycle()
    val add = rememberAddFolder()
    val open = rememberOpenFiles()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TabTitle(stringResource(R.string.tab_browse))
        Column(Modifier.fillMaxSize().verticalScroll(rememberTabScrollState(BrowseRoute)).bottomClearance()) {
            Group(stringResource(R.string.this_phone)) {
                GroupRow(stringResource(R.string.media_folders), stringResource(R.string.media_folders_sub), icon = Icons.Outlined.PhoneAndroid, showChevron = true, onClick = { nav.navigate(MediaFoldersRoute) })
                s.folders.forEach { f ->
                    val tree = Uri.parse(f)
                    val name = remember(f) { c.library.folderName(tree) }
                    GroupRow(name, stringResource(R.string.added_folder), icon = Icons.Outlined.Folder, showChevron = true, onClick = {
                        nav.navigate(TreeRoute(f, DocumentsContract.getTreeDocumentId(tree), name))
                    })
                }
                GroupRow(stringResource(R.string.add_folder), stringResource(R.string.add_folder_sub), icon = Icons.Outlined.CreateNewFolder, onClick = add)
            }
            Group(stringResource(R.string.files)) {
                GroupRow(stringResource(R.string.open_file), stringResource(R.string.open_file_sub), icon = Icons.Outlined.FolderOpen, onClick = open)
            }
            Group(stringResource(R.string.network)) {
                GroupRow(stringResource(R.string.open_stream), stringResource(R.string.open_stream_sub), icon = Icons.Outlined.Language, showChevron = true, onClick = { nav.navigate(StreamRoute) })
                streams.take(3).forEach { u ->
                    GroupRow(titleFromUri(u), shownAddress(u), subtitleLines = 3, icon = Icons.Outlined.History, onClick = {
                        c.streams.add(u)
                        Open.play(context, listOf(Open.fromUri(context, u, "", null, null)), nowPlaying = true)
                    })
                }
            }
        }
    }
}

/** Every folder on the phone with videos or music in it. */
@Composable
fun MediaFoldersScreen() {
    val c = LocalContext.current.container
    val nav = LocalNavigator.current
    val all by c.library.items.collectAsStateWithLifecycle()
    val folders = remember(all) { all.groupBy { it.folderKey }.values.map { it.first().folder to it }.sortedBy { LibraryLogic.sortKey(it.first) } }
    val bottom = LocalBottomClearance.current
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.media_folders))
        if (folders.isEmpty()) {
            MessageView(Icons.Outlined.Folder, stringResource(R.string.nothing_to_play_here))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + bottom)) {
            items(folders, key = { it.second.first().folderKey }) { (name, list) ->
                val v = list.count { it.isVideo }
                val a = list.size - v
                MediaRowFrame(
                    onClick = { nav.navigate(FolderRoute(list.first().folderKey, name)) }, onMore = null,
                    thumb = { Thumb(list.first().uri, list.first().isVideo, Modifier.size(52.dp), cover = list.first().cover, edge = 160, shape = RoundedCornerShape(12.dp)) },
                    title = name.substringAfterLast('/').ifEmpty { name },
                    subtitle = listOfNotNull(
                        if (v > 0) pluralStringResource(R.plurals.n_videos, v, v) else null,
                        if (a > 0) pluralStringResource(R.plurals.n_songs, a, a) else null,
                        name,
                    ).joinToString(" · "),
                )
            }
        }
    }
}

/** A folder of the library: its videos and music, by name; tapping one plays the folder from there. */
@Composable
fun FolderScreen(key: String, name: String) {
    val context = LocalContext.current
    val c = context.container
    val all by c.library.items.collectAsStateWithLifecycle()
    val records by c.progress.all.collectAsStateWithLifecycle()
    val st by c.playback.state.collectAsStateWithLifecycle()
    val list = remember(all, key) { all.filter { it.folderKey == key }.sortedBy { LibraryLogic.sortKey(it.name) } }
    var menuFor by remember { mutableStateOf<Media?>(null) }
    val bottom = LocalBottomClearance.current
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(name.substringAfterLast('/').ifEmpty { name })
        if (list.isEmpty()) {
            MessageView(Icons.Outlined.Folder, stringResource(R.string.empty_folder))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + bottom)) {
            itemsIndexed(list, key = { _, m -> m.uri }) { i, m ->
                if (m.isVideo) VideoRow(m, records[m.uri], onClick = { Open.play(context, Open.items(context, list), i) }, onMore = { menuFor = m })
                else SongRow(m, onClick = { Open.play(context, Open.items(context, list), i) }, onMore = { menuFor = m }, playing = st.item?.uri == m.uri)
            }
        }
    }
    menuFor?.let { m -> MediaMenu(m, list, list.indexOf(m), onDismiss = { menuFor = null }) }
}

/** A folder in a folder you added: its subfolders and the files ReelCtrl plays (playlists too). */
@Composable
fun TreeScreen(tree: String, doc: String, name: String) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val treeUri = remember(tree) { Uri.parse(tree) }
    val entries by produceState<List<DocEntry>?>(null, tree, doc) {
        value = withContext(Dispatchers.IO) { c.library.list(treeUri, doc) }
    }
    val bottom = LocalBottomClearance.current
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(name)
        val list = entries ?: return@Column
        val shown = list.filter { it.folder || Mime.ofName(it.name) != null || Mime.isPlaylist(it.name) }
        val playable = shown.filter { !it.folder && Mime.ofName(it.name) != null }
        if (shown.isEmpty()) {
            MessageView(Icons.Outlined.Folder, stringResource(R.string.empty_folder))
            return@Column
        }
        fun queue(): List<QueueItem> = playable.map { e ->
            c.library.byUri(e.uri)?.let { Open.item(it, c.library.subtitlesFor(it.uri)) }
                ?: QueueItem(e.uri, e.name.substringBeforeLast('.'), Mime.ofName(e.name)?.second != com.vknxworks.reelctrl.data.media.Kind.AUDIO, size = e.size, name = e.name, mime = e.mime)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + bottom)) {
            items(shown, key = { it.uri }) { e ->
                val kind = Mime.ofName(e.name)?.second
                MediaRowFrame(
                    onClick = {
                        when {
                            e.folder -> nav.navigate(TreeRoute(tree, DocumentsContract.getDocumentId(Uri.parse(e.uri)), e.name))
                            Mime.isPlaylist(e.name) -> scope.launch { Open.play(context, Open.files(context, listOf(Uri.parse(e.uri))), nowPlaying = true) }
                            else -> Open.play(context, queue(), playable.indexOf(e))
                        }
                    },
                    onMore = null,
                    thumb = {
                        if (e.folder || kind == null) {
                            androidx.compose.foundation.layout.Box(Modifier.size(44.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                Icon(if (e.folder) Icons.Outlined.Folder else Icons.AutoMirrored.Outlined.QueueMusic, null, tint = CtrlColors.Muted)
                            }
                        } else {
                            Thumb(e.uri, kind == com.vknxworks.reelctrl.data.media.Kind.VIDEO, Modifier.size(44.dp), edge = 160, shape = RoundedCornerShape(10.dp))
                        }
                    },
                    title = e.name,
                    subtitle = if (e.folder) null else android.text.format.Formatter.formatShortFileSize(context, e.size),
                )
            }
        }
    }
}

/** Open a network stream: http and https files, HLS, DASH, RTSP, internet radio; recent streams. */
@Composable
fun StreamScreen() {
    val context = LocalContext.current
    val c = context.container
    val streams by c.streams.all.collectAsStateWithLifecycle()
    var address by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val bad = stringResource(R.string.not_an_address)
    val unsafe = stringResource(R.string.stream_login_plain_http)
    fun go(u: String = address.trim(), typed: Boolean = true) {
        val uri = runCatching { Uri.parse(u) }.getOrNull()
        val scheme = uri?.scheme?.lowercase()
        if (uri == null || uri.host.isNullOrEmpty() || scheme !in setOf("http", "https", "rtsp")) {
            error = bad
            return
        }
        // A user name and password in the address would cross the internet readable over plain HTTP: a newly typed
        // address like that is refused (streams you opened before keep working; your own network is fine).
        if (typed && scheme == "http" && !uri.userInfo.isNullOrEmpty() && com.vknxworks.reelctrl.data.media.PrivateHosts.isPublicPlainHttp(u)) {
            error = unsafe
            return
        }
        error = null
        c.streams.add(u)
        Open.play(context, listOf(Open.fromUri(context, u, "", null, null)), nowPlaying = true)
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.open_stream))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + LocalBottomClearance.current)) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                    CtrlTextField(
                        value = address,
                        onValueChange = { address = it; error = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.network_address)) },
                        placeholder = { Text("https://…") },
                        leadingIcon = { Icon(Icons.Outlined.Link, null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { go() }),
                    )
                    Text(error ?: stringResource(R.string.stream_hint), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = if (error != null) CtrlColors.Error else CtrlColors.Muted, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                    Spacer(Modifier.height(12.dp))
                    CtrlButton(stringResource(R.string.open), onClick = { go() }, enabled = address.isNotBlank(), modifier = Modifier.fillMaxWidth())
                }
            }
            if (streams.isNotEmpty()) {
                item {
                    Group(stringResource(R.string.recent_streams)) {
                        streams.forEach { u ->
                            // A password or a key in the address isn't shown in the list.
                            GroupRow(titleFromUri(u), shownAddress(u), subtitleLines = 3, icon = Icons.Outlined.History, onClick = { go(u, typed = false) }, trailing = {
                                IconButton(onClick = { c.streams.remove(u) }) { Icon(Icons.Outlined.Close, stringResource(R.string.remove), tint = CtrlColors.Muted) }
                            })
                        }
                    }
                }
            }
        }
    }
}
