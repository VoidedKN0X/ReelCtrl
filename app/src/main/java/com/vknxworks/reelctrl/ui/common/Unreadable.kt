package com.vknxworks.reelctrl.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.ui.components.WarningCard
import com.vknxworks.reelctrl.ui.theme.Gutter
import kotlinx.coroutines.flow.StateFlow

/** Something saved earlier can't be opened: it is kept, and what you do now goes on. Nothing while everything opens. */
@Composable
fun KeptAside(shut: StateFlow<Boolean>, aside: StateFlow<Boolean>, retry: () -> Unit) {
    val closed by shut.collectAsStateWithLifecycle()
    val kept by aside.collectAsStateWithLifecycle()
    if (!closed && !kept) return
    WarningCard(
        stringResource(if (closed) R.string.earlier_unreadable else R.string.earlier_aside), Icons.Outlined.Lock,
        Modifier.padding(horizontal = Gutter, vertical = 8.dp).then(if (closed) Modifier.clickable(onClick = retry) else Modifier),
    )
}
