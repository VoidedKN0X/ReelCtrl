package com.vknxworks.reelctrl.ui.nav

import kotlinx.serialization.Serializable

// Tabs
@Serializable data object VideosRoute
@Serializable data object AudioRoute
@Serializable data object BrowseRoute
@Serializable data object PlaylistsRoute

// Opened from the profile picture: the You page, and Settings and History from there
@Serializable data object YouRoute
@Serializable data object SettingsRoute
@Serializable data object HistoryRoute

// Playing
@Serializable data object PlayerRoute
@Serializable data object NowPlayingRoute
@Serializable data object QueueRoute
@Serializable data object EqualizerRoute

// Music
@Serializable data class AlbumRoute(val key: String)
/** An artist's or genre's songs. [genre]: a genre. */
@Serializable data class GroupRoute(val name: String, val genre: Boolean)

// Browse
@Serializable data object StreamRoute
@Serializable data object MediaFoldersRoute
/** A folder of the library (videos and music in it). */
@Serializable data class FolderRoute(val key: String, val name: String)
/** A folder in a folder tree you added: the tree's URI and the folder's document id. */
@Serializable data class TreeRoute(val tree: String, val doc: String, val name: String)

// Playlists
@Serializable data class PlaylistRoute(val id: Long)
