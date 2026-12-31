package com.vknxworks.reelctrl.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.reelctrl.ui.common.KeptAside
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.ui.components.screenBottom
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.data.media.Times
import com.vknxworks.reelctrl.data.store.ProgressLogic
import com.vknxworks.reelctrl.data.store.Record
import com.vknxworks.reelctrl.ui.Open
import com.vknxworks.reelctrl.ui.components.ConfirmDialog
import com.vknxworks.reelctrl.ui.components.CtrlBottomSheet
import com.vknxworks.reelctrl.ui.components.CtrlSquareButton
import com.vknxworks.reelctrl.ui.components.MessageView
import com.vknxworks.reelctrl.ui.components.ScreenTopBar
import com.vknxworks.reelctrl.ui.library.MediaRowFrame
import com.vknxworks.reelctrl.ui.library.Progress
import com.vknxworks.reelctrl.ui.library.SheetAction
import com.vknxworks.reelctrl.ui.library.SheetTitle
import com.vknxworks.reelctrl.ui.library.Thumb
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import java.text.DateFormat
import java.util.Date

/** What you played, newest first, with where you left off; play again, remove one, clear it. */
@Composable
fun HistoryScreen() {
    val context = LocalContext.current
    val c = context.container
    val records by c.progress.all.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val history = remember(records) { ProgressLogic.history(records) }
    val aside by c.progress.aside.collectAsStateWithLifecycle()
    var menuFor by remember { mutableStateOf<Record?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.history), actions = {
            if (history.isNotEmpty() || aside) CtrlSquareButton(Icons.Outlined.DeleteSweep, stringResource(R.string.clear_history), onClick = { confirm = true })
        })
        KeptAside(c.progress.shut, c.progress.aside, c.progress::retry)
        if (history.isEmpty()) {
            MessageView(Icons.Outlined.History, stringResource(R.string.nothing_played), stringResource(if (s.history) R.string.nothing_played_body else R.string.history_off))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize().screenBottom(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(history, key = { it.uri }) { r ->
                val local = r.uri.startsWith("content:") || r.uri.startsWith("file:")
                val where = when {
                    r.played -> stringResource(R.string.played)
                    r.positionMs > 0 && r.durationMs > 0 -> Times.duration(r.positionMs) + " / " + Times.duration(r.durationMs)
                    else -> null
                }
                MediaRowFrame(
                    onClick = { Open.play(context, listOf(Open.fromUri(context, r.uri, r.title, r.artist, r.video, r.durationMs))) },
                    onMore = { menuFor = r },
                    thumb = {
                        Box(if (r.video) Modifier.width(96.dp).aspectRatio(16f / 9f) else Modifier.size(52.dp)) {
                            if (local) Thumb(r.uri, r.video, Modifier.fillMaxSize(), cover = c.library.byUri(r.uri)?.cover, edge = 200, shape = RoundedCornerShape(10.dp))
                            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.History, null, tint = CtrlColors.Muted) }
                            Progress(r)
                        }
                    },
                    title = com.vknxworks.reelctrl.data.media.shownTitle(r.title, r.uri),
                    subtitle = listOfNotNull(r.artist, where, fmt.format(Date(r.lastMs))).joinToString(" · "),
                )
            }
        }
    }
    menuFor?.let { r ->
        CtrlBottomSheet(onDismissRequest = { menuFor = null }) {
            SheetTitle(com.vknxworks.reelctrl.data.media.shownTitle(r.title, r.uri))
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                SheetAction(Icons.Outlined.PlayArrow, stringResource(R.string.play)) {
                    menuFor = null
                    Open.play(context, listOf(Open.fromUri(context, r.uri, r.title, r.artist, r.video, r.durationMs)))
                }
                SheetAction(Icons.Outlined.RemoveCircleOutline, stringResource(R.string.remove_from_history), color = CtrlColors.Error) {
                    c.progress.forget(r.uri)
                    menuFor = null
                }
            }
        }
    }
    if (confirm) {
        ConfirmDialog(stringResource(R.string.clear_history_title), stringResource(R.string.clear_history_dialog) + (if (aside) " " + stringResource(R.string.clear_history_aside) else ""), stringResource(R.string.clear), onDismiss = { confirm = false }) {
            c.progress.clearHistory()
            confirm = false
            Toast.makeText(context, R.string.history_cleared, Toast.LENGTH_SHORT).show()
        }
    }
}
