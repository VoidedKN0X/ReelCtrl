package com.vknxworks.reelctrl.ui.library

import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.Album
import com.vknxworks.reelctrl.data.media.LibraryLogic
import com.vknxworks.reelctrl.data.media.Media
import com.vknxworks.reelctrl.ui.Open
import com.vknxworks.reelctrl.ui.components.ChoiceSheet
import com.vknxworks.reelctrl.ui.components.CtrlButton
import com.vknxworks.reelctrl.ui.components.CtrlSecondaryButton
import com.vknxworks.reelctrl.ui.components.CtrlSquareButton
import com.vknxworks.reelctrl.ui.components.LocalBottomClearance
import com.vknxworks.reelctrl.ui.components.MessageView
import com.vknxworks.reelctrl.ui.components.ScreenTopBar
import com.vknxworks.reelctrl.ui.components.SectionLabel
import com.vknxworks.reelctrl.ui.components.TabTitle
import com.vknxworks.reelctrl.ui.components.textLines
import com.vknxworks.reelctrl.ui.lock.AppLock
import com.vknxworks.reelctrl.ui.nav.AlbumRoute
import com.vknxworks.reelctrl.ui.nav.AudioRoute
import com.vknxworks.reelctrl.ui.nav.GroupRoute
import com.vknxworks.reelctrl.ui.nav.LocalNavigator
import com.vknxworks.reelctrl.ui.nav.rememberTabGridState
import com.vknxworks.reelctrl.ui.nav.rememberTabListState
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import com.vknxworks.reelctrl.ui.theme.PulseColors
import kotlinx.coroutines.launch

/** Pills to switch between parts of a screen (artists, albums, songs, genres). */
@Composable
fun Segments(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (k, label) ->
            val sel = k == selected
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (sel) PulseColors.TabInk else CtrlColors.Text,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) PulseColors.TabFill else CtrlColors.Surface)
                    .border(1.dp, if (sel) PulseColors.TabFill else CtrlColors.ControlOutline, RoundedCornerShape(50))
                    .clickable { onSelect(k) }.heightIn(min = 36.dp).padding(horizontal = 16.dp, vertical = 9.dp),
            )
        }
    }
}

/** Play and Shuffle, side by side; one below the other where a word wouldn't fit in half the width. */
@Composable
fun PlayShuffle(onPlay: () -> Unit, onShuffle: () -> Unit, modifier: Modifier = Modifier) {
    val play = stringResource(R.string.play)
    val shuffle = stringResource(R.string.shuffle)
    val style = MaterialTheme.typography.titleMedium
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        val word = with(LocalDensity.current) { maxOf(measurer.measure(play, style).size.width, measurer.measure(shuffle, style).size.width).toDp() }
        // Beside the word: the icon, the space after it, and the button's own room at both sides.
        val beside = word + 20.dp + 10.dp + 48.dp <= (maxWidth - 12.dp) / 2
        val first: @Composable (Modifier) -> Unit = { CtrlButton(play, onClick = onPlay, icon = Icons.Outlined.PlayArrow, modifier = it) }
        val second: @Composable (Modifier) -> Unit = {
            CtrlSecondaryButton(onClick = onShuffle, modifier = it.heightIn(min = 56.dp)) {
                androidx.compose.material3.Icon(Icons.Outlined.Shuffle, null, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(shuffle, style = style)
            }
        }
        if (beside) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { first(Modifier.weight(1f)); second(Modifier.weight(1f)) }
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { first(Modifier.fillMaxWidth()); second(Modifier.fillMaxWidth()) }
    }
}

/**
 * Music: by artist, album, song or genre, with the tags and album art; search, sort songs, Shuffle all.
 */
@Composable
fun AudioScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val all by c.library.items.collectAsStateWithLifecycle()
    val loaded by c.library.loaded.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val st by c.playback.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var sortSheet by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Media?>(null) }
    var permTick by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permTick++; c.library.reload() }
    val needsPermission = remember(permTick, s.useMusicFolder) { s.useMusicFolder && !c.library.canReadAudio() }
    val u = unknowns()
    val songs = remember(all, s.songSort, u) { LibraryLogic.sortSongs(all.filter { !it.isVideo }, s.songSort, u) }
    val shown = remember(songs, query) { if (query.isBlank()) songs else songs.filter { LibraryLogic.matches(it, query) } }
    val bottom = LocalBottomClearance.current
    fun view(v: String) = c.appScope.launch { c.settings.update { it.copy(audioView = v) } }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TabTitle(stringResource(R.string.tab_audio), label = if (songs.isNotEmpty()) pluralStringResource(R.plurals.n_songs, songs.size, songs.size) else null, trailing = {
            CtrlSquareButton(Icons.Outlined.Search, stringResource(R.string.search), onClick = { searching = !searching; if (!searching) query = "" })
            CtrlSquareButton(Icons.Outlined.Shuffle, stringResource(R.string.shuffle_all), onClick = { Open.play(context, Open.items(context, songs), shuffle = true) }, enabled = songs.isNotEmpty())
        })
        if (searching) SearchField(query, { query = it })
        Segments(
            listOf("artists" to stringResource(R.string.artists), "albums" to stringResource(R.string.albums), "songs" to stringResource(R.string.songs), "genres" to stringResource(R.string.genres)),
            if (query.isNotBlank()) "songs" else s.audioView,
        ) { view(it) }
        when {
            needsPermission && songs.isEmpty() -> MessageView(
                Icons.Outlined.LibraryMusic, stringResource(R.string.allow_music), stringResource(R.string.allow_music_body),
                actionLabel = stringResource(R.string.allow), onAction = { AppLock.expectReturn(); ask.launch(Manifest.permission.READ_MEDIA_AUDIO) },
            )
            !loaded -> MessageView(Icons.Outlined.LibraryMusic, stringResource(R.string.looking_music))
            songs.isEmpty() -> MessageView(Icons.Outlined.LibraryMusic, stringResource(R.string.no_music), stringResource(R.string.no_music_body))
            shown.isEmpty() -> MessageView(Icons.Outlined.Search, stringResource(R.string.nothing_found))
            query.isNotBlank() || s.audioView == "songs" -> LazyColumn(state = rememberTabListState(AudioRoute), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + bottom)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel(pluralStringResource(R.plurals.n_songs, shown.size, shown.size), Modifier.weight(1f))
                        CtrlSquareButton(Icons.Outlined.Sort, stringResource(R.string.sort_by), onClick = { sortSheet = true }, size = 40.dp)
                    }
                }
                itemsIndexed(shown, key = { _, m -> m.uri }) { i, m ->
                    SongRow(m, onClick = { Open.play(context, Open.items(context, shown), i) }, onMore = { menuFor = m }, playing = st.item?.uri == m.uri)
                }
            }
            s.audioView == "albums" -> {
                val albums = remember(songs, u) { LibraryLogic.albums(songs, u) }
                LazyVerticalGrid(state = rememberTabGridState(AudioRoute), columns = GridCells.Adaptive(150.dp), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp + bottom)) {
                    items(albums, key = { it.key }) { a ->
                        ArtTile(a.songs.first().uri, a.songs.first().cover, a.name, a.artist, onClick = { nav.navigate(AlbumRoute(a.key)) })
                    }
                }
            }
            else -> {
                val genre = s.audioView == "genres"
                val groups = remember(songs, genre, u) { if (genre) LibraryLogic.genres(songs, u) else LibraryLogic.artists(songs, u) }
                LazyColumn(state = rememberTabListState(AudioRoute), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + bottom)) {
                    item { SectionLabel(pluralStringResource(if (genre) R.plurals.n_genres else R.plurals.n_artists, groups.size, groups.size), Modifier.padding(start = 20.dp, top = 4.dp, bottom = 6.dp)) }
                    items(groups, key = { it.name }) { g ->
                        MediaRowFrame(
                            onClick = { nav.navigate(GroupRoute(g.name, genre)) }, onMore = null,
                            thumb = { Thumb(g.songs.first().uri, false, Modifier.size(52.dp), cover = g.songs.first().cover, edge = 160, shape = RoundedCornerShape(if (genre) 12.dp else 26.dp)) },
                            title = g.name,
                            subtitle = pluralStringResource(R.plurals.n_albums, g.albums, g.albums) + " · " + pluralStringResource(R.plurals.n_songs, g.songs.size, g.songs.size),
                        )
                    }
                }
            }
        }
    }
    menuFor?.let { m -> MediaMenu(m, shown, shown.indexOf(m).coerceAtLeast(0), onDismiss = { menuFor = null }) }
    if (sortSheet) {
        ChoiceSheet(
            stringResource(R.string.sort_by),
            listOf("name" to stringResource(R.string.title), "artist" to stringResource(R.string.artist), "album" to stringResource(R.string.album), "date" to stringResource(R.string.date_added), "length" to stringResource(R.string.length)),
            s.songSort, onDismiss = { sortSheet = false },
        ) { v -> sortSheet = false; c.appScope.launch { c.settings.update { it.copy(songSort = v) } } }
    }
}

/** An album: its art, Play and Shuffle, the songs in track order. */
@Composable
fun AlbumScreen(key: String) {
    val context = LocalContext.current
    val c = context.container
    val all by c.library.items.collectAsStateWithLifecycle()
    val st by c.playback.state.collectAsStateWithLifecycle()
    val u = unknowns()
    val album = remember(all, key, u) { LibraryLogic.albums(all.filter { !it.isVideo }, u).firstOrNull { it.key == key } }
    var menuFor by remember { mutableStateOf<Media?>(null) }
    val bottom = LocalBottomClearance.current
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(album?.name ?: stringResource(R.string.album))
        if (album == null) {
            MessageView(Icons.Outlined.LibraryMusic, stringResource(R.string.album_gone))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + bottom)) {
            item { AlbumHeader(album) }
            item {
                PlayShuffle(
                    onPlay = { Open.play(context, Open.items(context, album.songs)) },
                    onShuffle = { Open.play(context, Open.items(context, album.songs), shuffle = true) },
                )
            }
            itemsIndexed(album.songs, key = { _, m -> m.uri }) { i, m ->
                SongRow(m, onClick = { Open.play(context, Open.items(context, album.songs), i) }, onMore = { menuFor = m }, number = m.meta.track, playing = st.item?.uri == m.uri)
            }
        }
    }
    menuFor?.let { m -> MediaMenu(m, album!!.songs, album.songs.indexOf(m), onDismiss = { menuFor = null }) }
}

@Composable
private fun AlbumHeader(a: Album) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Thumb(a.songs.first().uri, false, Modifier.size(128.dp), cover = a.songs.first().cover, edge = 400, shape = RoundedCornerShape(20.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = textLines(3), overflow = TextOverflow.Ellipsis)
            Text(a.artist, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, maxLines = textLines(2), overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(a.year?.toString(), pluralStringResource(R.plurals.n_songs, a.songs.size, a.songs.size)).joinToString(" · ")
            Text(meta, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        }
    }
}

/** An artist's or a genre's page: Play and Shuffle, the albums, the songs. */
@Composable
fun GroupScreen(name: String, genre: Boolean) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val all by c.library.items.collectAsStateWithLifecycle()
    val st by c.playback.state.collectAsStateWithLifecycle()
    val u = unknowns()
    val group = remember(all, name, genre, u) {
        val songs = all.filter { !it.isVideo }
        (if (genre) LibraryLogic.genres(songs, u) else LibraryLogic.artists(songs, u)).firstOrNull { it.name == name }
    }
    var menuFor by remember { mutableStateOf<Media?>(null) }
    val bottom = LocalBottomClearance.current
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(if (genre) stringResource(R.string.genre_title, name) else name)
        if (group == null) {
            MessageView(Icons.Outlined.LibraryMusic, stringResource(R.string.nothing_to_play_here))
            return@Column
        }
        val albums = remember(group, u) { LibraryLogic.albums(group.songs, u) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + bottom)) {
            item {
                PlayShuffle(
                    onPlay = { Open.play(context, Open.items(context, group.songs)) },
                    onShuffle = { Open.play(context, Open.items(context, group.songs), shuffle = true) },
                )
            }
            if (albums.size > 1 || genre) {
                item {
                    SectionLabel(pluralStringResource(R.plurals.n_albums, albums.size, albums.size), Modifier.padding(start = 20.dp, top = 8.dp, bottom = 6.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                        items(albums, key = { it.key }) { a ->
                            ArtTile(a.songs.first().uri, a.songs.first().cover, a.name, a.year?.toString() ?: a.artist, onClick = { nav.navigate(AlbumRoute(a.key)) }, modifier = Modifier.width(150.dp))
                        }
                    }
                }
            }
            item { SectionLabel(pluralStringResource(R.plurals.n_songs, group.songs.size, group.songs.size), Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp)) }
            itemsIndexed(group.songs, key = { _, m -> m.uri }) { i, m ->
                SongRow(m, onClick = { Open.play(context, Open.items(context, group.songs), i) }, onMore = { menuFor = m }, playing = st.item?.uri == m.uri)
            }
        }
    }
    menuFor?.let { m -> MediaMenu(m, group!!.songs, group.songs.indexOf(m), onDismiss = { menuFor = null }) }
}
