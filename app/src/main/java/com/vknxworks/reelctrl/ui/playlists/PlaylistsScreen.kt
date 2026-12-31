package com.vknxworks.reelctrl.ui.playlists

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.reelctrl.ui.common.KeptAside
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.Kind
import com.vknxworks.reelctrl.data.media.Mime
import com.vknxworks.reelctrl.data.media.Times
import com.vknxworks.reelctrl.data.store.PlaylistLogic
import com.vknxworks.reelctrl.ui.Open
import com.vknxworks.reelctrl.ui.components.ConfirmDialog
import com.vknxworks.reelctrl.ui.components.CtrlBottomSheet
import com.vknxworks.reelctrl.ui.components.CtrlSquareButton
import com.vknxworks.reelctrl.ui.components.LocalBottomClearance
import com.vknxworks.reelctrl.ui.components.MessageView
import com.vknxworks.reelctrl.ui.components.NameDialog
import com.vknxworks.reelctrl.ui.components.ScreenTopBar
import com.vknxworks.reelctrl.ui.components.TabTitle
import com.vknxworks.reelctrl.ui.library.MediaRowFrame
import com.vknxworks.reelctrl.ui.library.PlayShuffle
import com.vknxworks.reelctrl.ui.library.SheetAction
import com.vknxworks.reelctrl.ui.library.SheetTitle
import com.vknxworks.reelctrl.ui.library.Thumb
import com.vknxworks.reelctrl.ui.lock.AppLock
import com.vknxworks.reelctrl.ui.nav.LocalNavigator
import com.vknxworks.reelctrl.ui.nav.PlaylistRoute
import com.vknxworks.reelctrl.ui.nav.PlaylistsRoute
import com.vknxworks.reelctrl.ui.nav.rememberTabListState
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Playlists made here, from the queue, or imported from M3U/PLS files. */
@Composable
fun PlaylistsScreen() {
    val context = LocalContext.current
    val texts = LocalResources.current
    val c = context.container
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val lists by c.playlists.all.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val (name, items) = withContext(Dispatchers.IO) {
                val text = Open.readSmall(context, uri) ?: return@withContext null to emptyList()
                PlaylistLogic.parse(text, null)
            }
            if (items.isEmpty()) {
                Toast.makeText(context, R.string.no_items_in_file, Toast.LENGTH_SHORT).show()
                return@launch
            }
            // The addresses in it may be files only the picker gave access to: kept for later.
            items.filter { it.uri.startsWith("content:") }.forEach { runCatching { Open.keep(context, Uri.parse(it.uri)) } }
            val title = name?.takeIf { it.isNotBlank() } ?: Open.nameAndSize(context, uri).first.substringBeforeLast('.')
            c.playlists.create(title, items)
            Toast.makeText(context, texts.getString(R.string.imported, title, texts.getQuantityString(R.plurals.n_items, items.size, items.size)), Toast.LENGTH_SHORT).show()
        }
    }
    val bottom = LocalBottomClearance.current
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TabTitle(stringResource(R.string.tab_playlists), trailing = {
            CtrlSquareButton(Icons.Outlined.FileUpload, stringResource(R.string.import_playlist), onClick = {
                AppLock.expectReturn()
                import.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "application/x-mpegurl", "audio/x-scpls", "text/plain", "application/octet-stream"))
            })
            CtrlSquareButton(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.new_playlist), onClick = { naming = true })
        })
        KeptAside(c.playlists.shut, c.playlists.aside, c.playlists::retry)
        if (lists.isEmpty()) {
            MessageView(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.no_playlists), stringResource(R.string.no_playlists_body), actionLabel = stringResource(R.string.new_playlist), onAction = { naming = true })
        } else {
            LazyColumn(state = rememberTabListState(PlaylistsRoute), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + bottom)) {
                items(lists, key = { it.id }) { p ->
                    val first = p.items.firstOrNull()
                    MediaRowFrame(
                        onClick = { nav.navigate(PlaylistRoute(p.id)) }, onMore = null,
                        thumb = {
                            if (first != null && (first.uri.startsWith("content:") || first.uri.startsWith("file:"))) {
                                Thumb(first.uri, Mime.ofName(first.uri)?.second == Kind.VIDEO || c.library.byUri(first.uri)?.isVideo == true, Modifier.size(52.dp), edge = 160, shape = RoundedCornerShape(12.dp))
                            } else {
                                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.QueueMusic, null, tint = CtrlColors.Muted) }
                            }
                        },
                        title = p.name, subtitle = pluralStringResource(R.plurals.n_items, p.items.size, p.items.size),
                    )
                }
            }
        }
    }
    if (naming) {
        NameDialog(stringResource(R.string.new_playlist), "", confirm = stringResource(R.string.make), onDismiss = { naming = false }) { name ->
            val id = c.playlists.create(name, emptyList())
            naming = false
            Toast.makeText(context, texts.getString(R.string.made_playlist, name), Toast.LENGTH_SHORT).show()
            nav.navigate(PlaylistRoute(id))
        }
    }
}

/** A playlist: play or shuffle, move and remove items, rename, delete, save as an M3U file. */
@Composable
fun PlaylistScreen(id: Long) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val lists by c.playlists.all.collectAsStateWithLifecycle()
    val p = lists.firstOrNull { it.id == id }
    var menu by remember { mutableStateOf(false) }
    var itemMenu by remember { mutableStateOf<Int?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val app = context.applicationContext
        c.appScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    // Read now: Android may have ended ReelCtrl behind its file page, and the list is still being opened then.
                    val text = PlaylistLogic.toM3u(
                        c.playlists.get(id) ?: error("the playlist can't be read"),
                    ).toByteArray()
                    com.vknxworks.reelctrl.data.ChosenFile.write(app.contentResolver, uri) { it.write(text) }
                }
            }.isSuccess
            // Nothing got as far as the file: a new one is still empty then.
            if (!ok) withContext(Dispatchers.IO) { com.vknxworks.reelctrl.data.ChosenFile.deleteIfEmpty(app.contentResolver, uri) }
            withContext(Dispatchers.Main) { Toast.makeText(app, if (ok) R.string.playlist_saved else R.string.save_failed, Toast.LENGTH_SHORT).show() }
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(p?.name ?: stringResource(R.string.playlist), actions = {
            if (p != null) CtrlSquareButton(Icons.Outlined.MoreVert, stringResource(R.string.more), onClick = { menu = true })
        })
        if (p == null) return@Column
        if (p.items.isEmpty()) {
            MessageView(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.playlist_empty))
            return@Column
        }
        fun queue() = p.items.map { Open.fromUri(context, it.uri, it.title, it.artist, null, it.durationMs) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + LocalBottomClearance.current)) {
            item { PlayShuffle(onPlay = { Open.play(context, queue()) }, onShuffle = { Open.play(context, queue(), shuffle = true) }) }
            itemsIndexed(p.items) { i, e ->
                val m = c.library.byUri(e.uri)
                MediaRowFrame(
                    onClick = { Open.play(context, queue(), i) }, onMore = { itemMenu = i },
                    thumb = {
                        if (e.uri.startsWith("content:") || e.uri.startsWith("file:")) Thumb(e.uri, m?.isVideo ?: (Mime.ofName(e.uri)?.second == Kind.VIDEO), Modifier.size(48.dp), cover = m?.cover, edge = 160, shape = RoundedCornerShape(10.dp))
                        else Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.QueueMusic, null, tint = CtrlColors.Muted) }
                    },
                    title = com.vknxworks.reelctrl.data.media.shownTitle(e.title, e.uri), subtitle = listOfNotNull(e.artist, Times.duration(e.durationMs).takeIf { e.durationMs > 0 }).joinToString(" · "),
                )
            }
        }
    }
    val pl = p ?: return
    if (menu) {
        CtrlBottomSheet(onDismissRequest = { menu = false }) {
            SheetTitle(pl.name, pluralStringResource(R.plurals.n_items, pl.items.size, pl.items.size))
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
                SheetAction(Icons.Outlined.Edit, stringResource(R.string.rename)) { menu = false; renaming = true }
                SheetAction(Icons.Outlined.FileDownload, stringResource(R.string.save_as_m3u)) {
                    menu = false
                    AppLock.expectReturn()
                    save.launch(pl.name.replace(Regex("[/\\\\:*?\"<>|]"), "_") + ".m3u8")
                }
                SheetAction(Icons.Outlined.DeleteOutline, stringResource(R.string.delete_playlist), color = CtrlColors.Error) { menu = false; deleting = true }
            }
        }
    }
    itemMenu?.let { i ->
        val e = pl.items.getOrNull(i)
        if (e == null) {
            itemMenu = null
        } else {
            CtrlBottomSheet(onDismissRequest = { itemMenu = null }) {
                SheetTitle(com.vknxworks.reelctrl.data.media.shownTitle(e.title, e.uri), e.artist)
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
                    SheetAction(Icons.Outlined.PlayArrow, stringResource(R.string.play)) {
                        itemMenu = null
                        Open.play(context, pl.items.map { Open.fromUri(context, it.uri, it.title, it.artist, null, it.durationMs) }, i)
                    }
                    if (i > 0) SheetAction(Icons.Outlined.ArrowUpward, stringResource(R.string.move_up)) { c.playlists.move(id, i, i - 1); itemMenu = null }
                    if (i < pl.items.size - 1) SheetAction(Icons.Outlined.ArrowDownward, stringResource(R.string.move_down)) { c.playlists.move(id, i, i + 1); itemMenu = null }
                    SheetAction(Icons.Outlined.RemoveCircleOutline, stringResource(R.string.remove_from_playlist), color = CtrlColors.Error) { c.playlists.removeAt(id, i); itemMenu = null }
                }
            }
        }
    }
    if (renaming) {
        NameDialog(stringResource(R.string.rename), pl.name, onDismiss = { renaming = false }) { name -> c.playlists.rename(id, name); renaming = false }
    }
    if (deleting) {
        ConfirmDialog(stringResource(R.string.delete_playlist_title), stringResource(R.string.delete_playlist_body), stringResource(R.string.delete), onDismiss = { deleting = false }) {
            deleting = false
            c.playlists.delete(id)
            nav.back()
        }
    }
}
