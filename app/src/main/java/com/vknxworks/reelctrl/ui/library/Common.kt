package com.vknxworks.reelctrl.ui.library

import android.app.Activity
import android.net.Uri
import android.provider.MediaStore
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Queue
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.LibraryLogic
import com.vknxworks.reelctrl.data.media.Media
import com.vknxworks.reelctrl.data.media.Times
import com.vknxworks.reelctrl.data.media.Unknowns
import com.vknxworks.reelctrl.data.store.Entry
import com.vknxworks.reelctrl.data.store.Record
import com.vknxworks.reelctrl.ui.Open
import com.vknxworks.reelctrl.ui.components.CtrlBottomSheet
import com.vknxworks.reelctrl.ui.components.CtrlProgressBar
import com.vknxworks.reelctrl.ui.components.CtrlTextField
import com.vknxworks.reelctrl.ui.components.NameDialog
import com.vknxworks.reelctrl.ui.components.textLines
import com.vknxworks.reelctrl.ui.lock.AppLock
import com.vknxworks.reelctrl.ui.nav.AlbumRoute
import com.vknxworks.reelctrl.ui.nav.GroupRoute
import com.vknxworks.reelctrl.ui.nav.LocalNavigator
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import com.vknxworks.reelctrl.ui.theme.CtrlType
import com.vknxworks.reelctrl.ui.theme.PulseColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The words for missing tags in the phone's language. */
@Composable
fun unknowns() = Unknowns(stringResource(R.string.unknown_artist), stringResource(R.string.unknown_album), stringResource(R.string.unknown_genre))

/** Thumbnails load two at a time, so a quick scroll doesn't start hundreds. */
private val thumbs = Dispatchers.IO.limitedParallelism(2)

/** A video's thumbnail or a song's album art, with an icon while there's none. */
@Composable
fun Thumb(uri: String?, video: Boolean, modifier: Modifier = Modifier, cover: String? = null, edge: Int = 320, shape: RoundedCornerShape = RoundedCornerShape(14.dp)) {
    val art = LocalContext.current.container.art
    val bmp by produceState<ImageBitmap?>(art.cached(uri.orEmpty(), edge)?.asImageBitmap(), uri, edge) {
        if (uri == null || value != null) return@produceState
        value = withContext(thumbs) { art.load(uri, edge, video, cover)?.asImageBitmap() }
    }
    Box(modifier.clip(shape).background(PulseColors.Tile), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(if (video) Icons.Outlined.Movie else Icons.Outlined.MusicNote, null, Modifier.size(24.dp), tint = CtrlColors.Muted)
    }
}

/** Length badge on a thumbnail. */
@Composable
fun BoxScope.LengthBadge(ms: Long) {
    if (ms <= 0) return
    Text(
        Times.duration(ms),
        style = CtrlType.Data,
        color = Color.White,
        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** How far you got: a bar, or a mark once watched. */
@Composable
fun BoxScope.Progress(r: Record?) {
    r ?: return
    if (r.played) {
        Icon(
            Icons.Outlined.CheckCircle, stringResource(R.string.played), Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp)
                .clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.55f)),
            tint = Color.White,
        )
    } else if (r.fraction() > 0.01f) {
        // On a picture of any brightness: a dark line, with the watched part light on it.
        CtrlProgressBar(r.fraction(), Modifier.align(Alignment.BottomCenter).padding(horizontal = 6.dp, vertical = 3.dp), color = Color.White, track = Color.Black.copy(alpha = 0.6f))
    }
}

/** A video in the grid: its thumbnail with the length and progress, and its name. */
@Composable
fun VideoCard(m: Media, r: Record?, onClick: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).combinedClickable(onClick = onClick, onLongClick = onMore).padding(4.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            Thumb(m.uri, true, Modifier.fillMaxSize())
            LengthBadge(m.meta.durationMs)
            Progress(r)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.title(), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = textLines(2), overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 2.dp, top = 6.dp))
            IconButton(onClick = onMore, modifier = Modifier.size(36.dp)) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more), Modifier.size(18.dp), tint = CtrlColors.Muted) }
        }
    }
}

/** A video in the list. */
@Composable
fun VideoRow(m: Media, r: Record?, onClick: () -> Unit, onMore: () -> Unit, subtitle: String? = null) {
    MediaRowFrame(onClick, onMore, thumb = {
        Box(Modifier.width(112.dp).aspectRatio(16f / 9f)) {
            Thumb(m.uri, true, Modifier.fillMaxSize(), shape = RoundedCornerShape(10.dp))
            Progress(r)
        }
    }, title = m.title(), subtitle = subtitle ?: listOf(Times.duration(m.meta.durationMs).takeIf { m.meta.durationMs > 0 }, m.folder).filterNotNull().joinToString(" · "))
}

/** A song in a list. [number]: its track number instead of the art. */
@Composable
fun SongRow(m: Media, onClick: () -> Unit, onMore: () -> Unit, number: Int? = null, playing: Boolean = false) {
    val u = unknowns()
    MediaRowFrame(onClick, onMore, thumb = {
        if (number != null) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Text(if (number > 0) number.toString() else "–", style = CtrlType.Data, color = if (playing) CtrlColors.AccentText else CtrlColors.Muted)
            }
        } else {
            Thumb(m.uri, false, Modifier.size(48.dp), cover = m.cover, edge = 160, shape = RoundedCornerShape(10.dp))
        }
    }, title = m.title(), subtitle = listOf(m.artistName(u.artist), Times.duration(m.meta.durationMs).takeIf { m.meta.durationMs > 0 }).filterNotNull().joinToString(" · "), highlight = playing)
}

@Composable
fun MediaRowFrame(onClick: () -> Unit, onMore: (() -> Unit)?, thumb: @Composable () -> Unit, title: String, subtitle: String?, highlight: Boolean = false, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).combinedClickable(onClick = onClick, onLongClick = onMore).padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        thumb()
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = if (highlight) CtrlColors.AccentText else CtrlColors.Text, maxLines = textLines(2), overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = textLines(1), overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
        if (onMore != null) IconButton(onClick = onMore) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more), tint = CtrlColors.Muted) }
    }
}

/** The search field at the top of a list. */
@Composable
fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    CtrlTextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        placeholder = { Text(stringResource(R.string.search)) },
        leadingIcon = { Icon(Icons.Outlined.Search, null) },
        trailingIcon = if (query.isNotEmpty()) ({ IconButton(onClick = { onChange("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear)) } }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

/** One action in a menu sheet. */
@Composable
fun SheetAction(icon: ImageVector, text: String, subtitle: String? = null, color: Color = CtrlColors.Text, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = color)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        }
    }
}

/** The title of a menu sheet. */
@Composable
fun SheetTitle(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = textLines(2), overflow = TextOverflow.Ellipsis)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = textLines(1), overflow = TextOverflow.Ellipsis)
    }
}

/** Moves files to Android's wastebasket (the system asks first); for files in MediaStore. */
@Composable
fun rememberTrash(): (List<Media>) -> Unit {
    val context = LocalContext.current
    val texts = LocalResources.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            Toast.makeText(context, R.string.moved_to_wastebasket, Toast.LENGTH_SHORT).show()
            context.container.library.reload()
        }
    }
    return { list ->
        val uris = list.filter { it.mediaStore }.map { Uri.parse(it.uri) }
        if (uris.isNotEmpty()) {
            runCatching {
                val pi = MediaStore.createTrashRequest(context.contentResolver, uris, true)
                AppLock.expectReturn()
                launcher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            }.onFailure { Toast.makeText(context, texts.getString(R.string.couldnt_move, it.message ?: ""), Toast.LENGTH_LONG).show() }
        }
    }
}

/**
 * The menu of a video or song: play it (from the start, as audio), play next, add to the queue or a playlist,
 * its album and artist, information, played marks, the wastebasket. [list] and [index]: what plays with it.
 */
@Composable
fun MediaMenu(m: Media, list: List<Media>, index: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val records by c.progress.all.collectAsStateWithLifecycle()
    val r = records[m.uri]
    var addTo by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    val trash = rememberTrash()
    val u = unknowns()
    fun queue() = Open.items(context, list)
    if (addTo) {
        AddToPlaylistSheet(listOf(Open.entry(m)), onDismiss = { addTo = false; onDismiss() })
        return
    }
    if (info) {
        InfoSheet(m, onDismiss = { info = false; onDismiss() })
        return
    }
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        SheetTitle(m.title(), if (m.isVideo) m.folder else m.artistName(u.artist))
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
            SheetAction(Icons.Outlined.PlayArrow, stringResource(R.string.play)) { onDismiss(); Open.play(context, queue(), index) }
            if (m.isVideo && r?.resumeAt() != null) {
                SheetAction(Icons.Outlined.Replay, stringResource(R.string.play_from_start)) { onDismiss(); Open.play(context, queue(), index, fromMs = 0) }
            }
            if (m.isVideo) {
                SheetAction(Icons.Outlined.Headphones, stringResource(R.string.play_as_audio)) { onDismiss(); Open.play(context, queue(), index, asAudio = true) }
            }
            SheetAction(Icons.Outlined.SkipNext, stringResource(R.string.play_next)) {
                onDismiss()
                c.playback.playNext(listOf(Open.item(m, c.library.subtitlesFor(m.uri))))
                Toast.makeText(context, R.string.plays_next, Toast.LENGTH_SHORT).show()
            }
            SheetAction(Icons.Outlined.Queue, stringResource(R.string.add_to_queue)) {
                onDismiss()
                c.playback.addToQueue(listOf(Open.item(m, c.library.subtitlesFor(m.uri))))
                Toast.makeText(context, R.string.added_to_queue, Toast.LENGTH_SHORT).show()
            }
            SheetAction(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.add_to_playlist)) { addTo = true }
            if (!m.isVideo) {
                SheetAction(Icons.Outlined.Album, m.albumName(u.album), stringResource(R.string.album)) { onDismiss(); nav.navigate(AlbumRoute(LibraryLogic.albumKey(m, u))) }
                SheetAction(Icons.Outlined.Person, m.artistName(u.artist), stringResource(R.string.artist)) { onDismiss(); nav.navigate(GroupRoute(m.artistName(u.artist), false)) }
            }
            SheetAction(Icons.Outlined.Info, stringResource(R.string.information)) { info = true }
            if (m.isVideo) {
                val played = r?.played == true
                SheetAction(if (played) Icons.Outlined.RadioButtonUnchecked else Icons.Outlined.CheckCircle, stringResource(if (played) R.string.mark_unplayed else R.string.mark_played)) {
                    onDismiss()
                    c.progress.mark(m.uri, m.title(), true, !played)
                }
            }
            if (m.mediaStore) {
                SheetAction(Icons.Outlined.DeleteOutline, stringResource(R.string.move_to_wastebasket), color = CtrlColors.Error) { onDismiss(); trash(listOf(m)) }
            }
        }
    }
}

/** Adds [entries] to a playlist, or to a new one. */
@Composable
fun AddToPlaylistSheet(entries: List<Entry>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val texts = LocalResources.current
    val c = context.container
    val lists by c.playlists.all.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }
    if (naming) {
        NameDialog(stringResource(R.string.new_playlist), "", confirm = stringResource(R.string.make), onDismiss = { naming = false; onDismiss() }) { name ->
            c.playlists.create(name, entries)
            Toast.makeText(context, texts.getString(R.string.made_playlist, name), Toast.LENGTH_SHORT).show()
            naming = false
            onDismiss()
        }
        return
    }
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        SheetTitle(stringResource(R.string.add_to_playlist))
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item { SheetAction(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.new_playlist_menu)) { naming = true } }
            items(lists, key = { it.id }) { p ->
                SheetAction(Icons.AutoMirrored.Outlined.QueueMusic, p.name, texts.getQuantityString(R.plurals.n_items, p.items.size, p.items.size)) {
                    c.playlists.add(p.id, entries)
                    Toast.makeText(context, texts.getString(R.string.added_to, p.name), Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            }
        }
    }
}

/** A file's details: name, folder, size, length, picture size and tags. */
@Composable
fun InfoSheet(m: Media, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val u = unknowns()
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        SheetTitle(stringResource(R.string.information))
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoLine(stringResource(R.string.file), m.name)
            InfoLine(stringResource(R.string.folder), m.folder)
            if (m.size > 0) InfoLine(stringResource(R.string.size), Formatter.formatShortFileSize(context, m.size))
            if (m.meta.durationMs > 0) InfoLine(stringResource(R.string.length), Times.duration(m.meta.durationMs))
            if (m.meta.width > 0) InfoLine(stringResource(R.string.picture_size), "${m.meta.width} × ${m.meta.height}")
            if (!m.isVideo) {
                m.meta.title?.let { InfoLine(stringResource(R.string.title), it) }
                InfoLine(stringResource(R.string.artist), m.meta.artist ?: u.artist)
                InfoLine(stringResource(R.string.album), m.albumName(u.album))
                m.meta.genre?.let { InfoLine(stringResource(R.string.genre), it) }
                m.meta.year?.let { InfoLine(stringResource(R.string.year), it.toString()) }
                if (m.meta.track > 0) InfoLine(stringResource(R.string.track), m.meta.track.toString())
            }
            m.mime?.let { InfoLine(stringResource(R.string.codecs), it) }
        }
    }
}

@Composable
fun InfoLine(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = CtrlType.Label, color = CtrlColors.Muted)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text)
    }
}

/** A square of album art with a play badge, for album and artist grids. */
@Composable
fun ArtTile(uri: String?, cover: String?, title: String, subtitle: String?, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp? = null) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(4.dp)) {
        Thumb(uri, false, (if (size != null) Modifier.size(size) else Modifier.fillMaxWidth()).aspectRatio(1f), cover = cover, edge = 320, shape = RoundedCornerShape(16.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = textLines(1), overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp, start = 2.dp))
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = textLines(1), overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp))
    }
}
