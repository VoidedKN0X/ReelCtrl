package com.vknxworks.reelctrl.ui.nav

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.vknxworks.reelctrl.R
import com.vknxworks.reelctrl.container
import com.vknxworks.reelctrl.ui.browse.BrowseScreen
import com.vknxworks.reelctrl.ui.browse.FolderScreen
import com.vknxworks.reelctrl.ui.browse.MediaFoldersScreen
import com.vknxworks.reelctrl.ui.browse.StreamScreen
import com.vknxworks.reelctrl.ui.browse.TreeScreen
import com.vknxworks.reelctrl.ui.components.CtrlBottomBar
import com.vknxworks.reelctrl.ui.components.LocalBottomClearance
import com.vknxworks.reelctrl.ui.components.TabItem
import com.vknxworks.reelctrl.ui.library.AlbumScreen
import com.vknxworks.reelctrl.ui.library.AudioScreen
import com.vknxworks.reelctrl.ui.library.GroupScreen
import com.vknxworks.reelctrl.ui.library.VideosScreen
import com.vknxworks.reelctrl.ui.player.EqualizerScreen
import com.vknxworks.reelctrl.ui.player.MiniPlayer
import com.vknxworks.reelctrl.ui.player.NowPlayingScreen
import com.vknxworks.reelctrl.ui.player.PlayerScreen
import com.vknxworks.reelctrl.ui.player.QueueScreen
import com.vknxworks.reelctrl.ui.playlists.PlaylistScreen
import com.vknxworks.reelctrl.ui.playlists.PlaylistsScreen
import com.vknxworks.reelctrl.ui.settings.HistoryScreen
import com.vknxworks.reelctrl.ui.settings.SettingsScreen
import com.vknxworks.reelctrl.ui.settings.YouScreen
import com.vknxworks.reelctrl.ui.theme.CtrlColors
import com.vknxworks.reelctrl.ui.theme.LocalCtrlColors
import com.vknxworks.reelctrl.ui.theme.PulseStatusBar
import com.vknxworks.reelctrl.ui.theme.islandSource
import com.vknxworks.reelctrl.ui.theme.pulseBackground
import com.vknxworks.reelctrl.ui.theme.pulseGlow

@Composable
fun AppRoot() {
    Surface(Modifier.fillMaxSize().pulseBackground(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
        MainScaffold()
    }
}

private data class TopDest(val route: Any, @StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

@Composable
private fun TopDest.item(): TabItem = TabItem(stringResource(label), icon, selectedIcon)

/** Only content tabs: Settings, History and About open from the profile picture. */
private val topDestinations = listOf(
    TopDest(VideosRoute, R.string.tab_videos, Icons.Outlined.VideoLibrary, Icons.Filled.VideoLibrary),
    TopDest(AudioRoute, R.string.tab_audio, Icons.Outlined.LibraryMusic, Icons.Filled.LibraryMusic),
    TopDest(BrowseRoute, R.string.tab_browse, Icons.Outlined.Folder, Icons.Filled.Folder),
    TopDest(PlaylistsRoute, R.string.tab_playlists, Icons.AutoMirrored.Outlined.QueueMusic, Icons.AutoMirrored.Filled.QueueMusic),
)

/** Screens that are the player themselves: no mini player over them. */
private fun NavDestination?.isPlayerScreen(): Boolean =
    this?.hierarchy?.any { it.hasRoute(PlayerRoute::class) || it.hasRoute(NowPlayingRoute::class) || it.hasRoute(QueueRoute::class) || it.hasRoute(EqualizerRoute::class) } == true

@Composable
private fun MainScaffold() {
    val navController = rememberNavController()
    val opening by OpenRequests.pending.collectAsStateWithLifecycle()
    LaunchedEffect(opening) {
        val r = opening ?: return@LaunchedEffect
        OpenRequests.pending.value = null
        navController.navigate(r) { launchSingleTop = true }
    }
    val navigator = remember(navController) { Navigator(navController) }
    val backStack by navController.currentBackStackEntryAsState()
    val dest = backStack?.destination
    val selectedIndex = topDestinations.indexOfFirst { top -> dest?.hierarchy?.any { it.hasRoute(top.route::class) } == true }
    val playing by LocalContext.current.container.playback.state.collectAsStateWithLifecycle()
    val showMini = playing.hasMedia && !dest.isPlayerScreen()
    val inPip = PipState.inPip

    fun selectTab(i: Int) {
        // The tab you're already on: back to the top of its page.
        if (i == selectedIndex) {
            TabReselect.fire(topDestinations[i].route)
            return
        }
        navController.navigate(topDestinations[i].route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalNavigator provides navigator) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pulseGlow(LocalCtrlColors.current.isDark)) {
            // One layout for phones, tablets and picture-in-picture, so the screens (and the player) stay
            // where they are when the phone turns and the side rail comes or goes.
            val wide = maxWidth >= 600.dp && !inPip
            // Sideways, the navigation buttons and the camera cutout sit at the left or right edge: the app's screens
            // keep clear of them (the video player alone goes edge to edge).
            val sides = if (dest.isPlayerScreen() || inPip) Modifier else Modifier.windowInsetsPadding(
                WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
            )
            Row(Modifier.fillMaxSize().then(sides)) {
                if (wide && !dest.isPlayerScreen()) {
                    // Tablets, unfolded foldables and landscape: a side rail.
                    NavigationRail(
                        containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.fillMaxHeight().statusBarsPadding(),
                    ) {
                        Spacer(Modifier.weight(1f))
                        topDestinations.forEachIndexed { i, d ->
                            val top = d.item()
                            val selected = i == selectedIndex
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(i) },
                                icon = { Icon(if (selected) top.selectedIcon else top.icon, contentDescription = top.label) },
                                label = { Text(top.label, Modifier.padding(horizontal = 8.dp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CtrlColors.OnAccent,
                                    selectedTextColor = CtrlColors.Text,
                                    indicatorColor = CtrlColors.Accent,
                                    unselectedIconColor = CtrlColors.Muted,
                                    unselectedTextColor = CtrlColors.Muted,
                                ),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
                PhoneLayout(
                    navController,
                    showTabs = !wide && !inPip && selectedIndex >= 0,
                    selectedIndex = selectedIndex,
                    showMini = showMini && !inPip,
                    onSelect = ::selectTab,
                    modifier = Modifier.weight(1f),
                )
            }
            if (!inPip && !dest.isPlayerScreen()) PulseStatusBar(LocalCtrlColors.current.isDark)
        }
    }
}

/**
 * Phones: content runs edge to edge and scrolls under the floating bottom bar (20dp from the sides, 12dp
 * above the navigation bar), with the mini player floating just above it while something plays.
 */
@Composable
private fun PhoneLayout(
    navController: NavHostController,
    showTabs: Boolean,
    selectedIndex: Int,
    showMini: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var overlayHeight by remember { mutableStateOf(0.dp) }
    CompositionLocalProvider(LocalBottomClearance provides if (showTabs || showMini) overlayHeight else 0.dp) {
        Box(modifier.fillMaxSize()) {
            AppNavHost(navController)
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { overlayHeight = with(density) { it.height.toDp() } },
            ) {
                AnimatedVisibility(showMini, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
                    Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = if (showTabs) 10.dp else 0.dp)) { MiniPlayer() }
                }
                AnimatedVisibility(
                    visible = showTabs,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                ) {
                    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
                        CtrlBottomBar(items = topDestinations.map { it.item() }, selectedIndex = selectedIndex, onSelect = onSelect)
                    }
                }
                if (showMini && !showTabs) Spacer(Modifier.navigationBarsPadding().height(12.dp))
            }
        }
    }
}

@Composable
private fun AppNavHost(navController: NavHostController) {
    NavHost(navController, startDestination = VideosRoute, modifier = Modifier.islandSource()) {
        composable<VideosRoute> { VideosScreen() }
        composable<AudioRoute> { AudioScreen() }
        composable<BrowseRoute> { BrowseScreen() }
        composable<PlaylistsRoute> { PlaylistsScreen() }
        composable<YouRoute> { YouScreen() }
        composable<SettingsRoute> { SettingsScreen() }
        composable<HistoryRoute> { HistoryScreen() }
        composable<PlayerRoute> { PlayerScreen() }
        composable<NowPlayingRoute> { NowPlayingScreen() }
        composable<QueueRoute> { QueueScreen() }
        composable<EqualizerRoute> { EqualizerScreen() }
        composable<AlbumRoute> { AlbumScreen(it.toRoute<AlbumRoute>().key) }
        composable<GroupRoute> { val r = it.toRoute<GroupRoute>(); GroupScreen(r.name, r.genre) }
        composable<StreamRoute> { StreamScreen() }
        composable<MediaFoldersRoute> { MediaFoldersScreen() }
        composable<FolderRoute> { val r = it.toRoute<FolderRoute>(); FolderScreen(r.key, r.name) }
        composable<TreeRoute> { val r = it.toRoute<TreeRoute>(); TreeScreen(r.tree, r.doc, r.name) }
        composable<PlaylistRoute> { PlaylistScreen(it.toRoute<PlaylistRoute>().id) }
    }
}

/** Screens other apps or the notification asked for, waiting for the navigation to show them. */
object OpenRequests {
    val pending = kotlinx.coroutines.flow.MutableStateFlow<Any?>(null)
}

/** Whether the activity is in picture-in-picture (set by MainActivity). */
object PipState {
    var inPip by mutableStateOf(false)
}
