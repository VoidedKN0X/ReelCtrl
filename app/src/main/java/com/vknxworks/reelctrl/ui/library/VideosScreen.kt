package com.vknxworks.reelctrl.ui.library

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.LibraryLogic
import com.vknxworks.reelctrl.data.media.Media
import com.vknxworks.reelctrl.data.settings.Settings
import com.vknxworks.reelctrl.ui.Open
import com.vknxworks.reelctrl.ui.components.CtrlBottomSheet
import com.vknxworks.reelctrl.ui.components.CtrlSquareButton
import com.vknxworks.reelctrl.ui.components.Group
import com.vknxworks.reelctrl.ui.components.GroupChoice
import com.vknxworks.reelctrl.ui.components.GroupRow
import com.vknxworks.reelctrl.ui.components.GroupSwitch
import com.vknxworks.reelctrl.ui.components.LocalBottomClearance
import com.vknxworks.reelctrl.ui.components.MessageView
import com.vknxworks.reelctrl.ui.components.SectionLabel
import com.vknxworks.reelctrl.ui.components.TabTitle
import com.vknxworks.reelctrl.ui.lock.AppLock
import com.vknxworks.reelctrl.ui.nav.FolderRoute
import com.vknxworks.reelctrl.ui.nav.LocalNavigator
import com.vknxworks.reelctrl.ui.nav.VideosRoute
import com.vknxworks.reelctrl.ui.nav.rememberTabGridState
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import kotlinx.coroutines.launch

/**
 * Videos: Continue watching, then every video as a grid of thumbnails or a list, or grouped by folder; sorted
 * by name, date, length or size (either way round); search.
 */
@Composable
fun VideosScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val all by c.library.items.collectAsStateWithLifecycle()
    val loaded by c.library.loaded.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val records by c.progress.all.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var sortSheet by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Media?>(null) }
    var permTick by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permTick++; c.library.reload() }
    val needsPermission = remember(permTick, s.useVideosFolder) { s.useVideosFolder && !c.library.canReadVideos() }

    val videos = remember(all, s.videoSort, s.videoSortDesc) { LibraryLogic.sortVideos(all.filter { it.isVideo }, s.videoSort, s.videoSortDesc) }
    val shown = remember(videos, query) { if (query.isBlank()) videos else videos.filter { LibraryLogic.matches(it, query) } }
    val byUri = remember(videos) { videos.associateBy { it.uri } }
    val cont = remember(records, byUri) { com.vknxworks.reelctrl.data.store.ProgressLogic.continueWatching(records).mapNotNull { byUri[it.uri] }.take(12) }
    val bottom = LocalBottomClearance.current

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TabTitle(stringResource(R.string.tab_videos), label = if (videos.isNotEmpty()) pluralStringResource(R.plurals.n_videos, videos.size, videos.size) else null, trailing = {
            CtrlSquareButton(Icons.Outlined.Search, stringResource(R.string.search), onClick = { searching = !searching; if (!searching) query = "" })
            CtrlSquareButton(Icons.Outlined.Sort, stringResource(R.string.view_and_sort), onClick = { sortSheet = true })
        })
        if (searching) SearchField(query, { query = it })
        when {
            needsPermission && videos.isEmpty() -> MessageView(
                Icons.Outlined.VideoLibrary, stringResource(R.string.allow_videos), stringResource(R.string.allow_videos_body),
                actionLabel = stringResource(R.string.allow), onAction = { AppLock.expectReturn(); ask.launch(Manifest.permission.READ_MEDIA_VIDEO) },
            )
            !loaded -> MessageView(Icons.Outlined.VideoLibrary, stringResource(R.string.looking_videos))
            videos.isEmpty() -> MessageView(Icons.Outlined.VideoLibrary, stringResource(R.string.no_videos), stringResource(R.string.no_videos_body))
            shown.isEmpty() -> MessageView(Icons.Outlined.Search, stringResource(R.string.nothing_found))
            else -> LazyVerticalGrid(
                state = rememberTabGridState(VideosRoute),
                columns = if (s.videoGrid && !s.videoFolders) GridCells.Adaptive(168.dp) else GridCells.Fixed(1),
                contentPadding = PaddingValues(start = if (s.videoGrid && !s.videoFolders) 14.dp else 0.dp, end = if (s.videoGrid && !s.videoFolders) 14.dp else 0.dp, bottom = 24.dp + bottom),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (cont.isNotEmpty() && query.isBlank()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(if (s.videoGrid && !s.videoFolders) Modifier.bleed(14.dp) else Modifier) {
                            SectionLabel(stringResource(R.string.continue_watching), Modifier.padding(start = 22.dp, top = 6.dp, bottom = 8.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(cont, key = { "c" + it.uri }) { m ->
                                    VideoCard(m, records[m.uri], onClick = { Open.play(context, Open.items(context, listOf(m))) }, onMore = { menuFor = m }, modifier = Modifier.width(200.dp))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            if (!s.videoFolders) SectionLabel(stringResource(R.string.tab_videos), Modifier.padding(start = 22.dp, top = 6.dp, bottom = 4.dp))
                        }
                    }
                }
                if (s.videoFolders && query.isBlank()) {
                    val folders = LibraryLogic.videoFolders(shown)
                    items(folders, key = { "f" + it.second.first().folderKey }) { (name, list) ->
                        MediaRowFrame(
                            onClick = { nav.navigate(FolderRoute(list.first().folderKey, name)) }, onMore = null,
                            thumb = { Box(Modifier.width(112.dp).aspectRatio(16f / 9f)) { Thumb(list.first().uri, true, Modifier.fillMaxSize(), shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)) } },
                            title = name.substringAfterLast('/').ifEmpty { name }, subtitle = pluralStringResource(R.plurals.n_videos, list.size, list.size) + " · " + name,
                        )
                    }
                } else if (s.videoGrid) {
                    items(shown, key = { it.uri }) { m ->
                        VideoCard(m, records[m.uri], onClick = { Open.play(context, Open.items(context, shown), shown.indexOf(m)) }, onMore = { menuFor = m })
                    }
                } else {
                    items(shown, key = { it.uri }) { m ->
                        VideoRow(m, records[m.uri], onClick = { Open.play(context, Open.items(context, shown), shown.indexOf(m)) }, onMore = { menuFor = m })
                    }
                }
            }
        }
    }
    menuFor?.let { m -> MediaMenu(m, shown.ifEmpty { listOf(m) }, shown.indexOf(m).coerceAtLeast(0), onDismiss = { menuFor = null }) }
    if (sortSheet) VideoSortSheet(s) { sortSheet = false }
}

/** Lets a row in a grid reach the screen's edges again: [side] is the grid's own side padding. */
private fun Modifier.bleed(side: androidx.compose.ui.unit.Dp): Modifier = layout { measurable, constraints ->
    val px = side.roundToPx()
    val wide = constraints.maxWidth + 2 * px
    val p = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, p.height) { p.place(-px, 0) }
}

/** View and sort: grid or list, group by folder, the order. */
@Composable
private fun VideoSortSheet(s: Settings, onDismiss: () -> Unit) {
    val c = LocalContext.current.container
    fun set(f: (Settings) -> Settings) { c.appScope.launch { c.settings.update(f) } }
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        Text(stringResource(R.string.view_and_sort), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Group {
                GroupChoice(stringResource(R.string.show_as), listOf(true to stringResource(R.string.grid), false to stringResource(R.string.list)), s.videoGrid) { v -> set { it.copy(videoGrid = v) } }
                GroupSwitch(stringResource(R.string.group_by_folder), checked = s.videoFolders, icon = Icons.Outlined.Folder) { v -> set { it.copy(videoFolders = v) } }
                GroupChoice(
                    stringResource(R.string.sort_by),
                    listOf("name" to stringResource(R.string.name), "date" to stringResource(R.string.date_added), "length" to stringResource(R.string.length), "size" to stringResource(R.string.size)),
                    s.videoSort,
                ) { v -> set { it.copy(videoSort = v) } }
                GroupSwitch(stringResource(R.string.reverse_order), stringResource(R.string.reverse_order_sub), checked = s.videoSortDesc) { v -> set { it.copy(videoSortDesc = v) } }
            }
        }
    }
}
