package com.vknxworks.reelctrl.player

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.IBinder
import android.os.Process
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.vknxworks.reelctrl.MainActivity
import com.vknxworks.reelctrl.container
import java.util.concurrent.Executors

/**
 * Background playback: the media notification, the lock screen's media controls, headset and Bluetooth
 * buttons. The player itself is the app's own ([Playback]); this puts it in a media session.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val c = container
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_NOW_PLAYING).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, c.playback.player)
            .setSessionActivity(open)
            // Art comes from the files on the phone, read here; nothing goes online for it.
            .setBitmapLoader(ArtBitmapLoader())
            .setCallback(QueueGuard)
            .build()
    }

    /**
     * Only this app and the system's own media surfaces (notification, lock screen, Bluetooth and car controls
     * built into the phone) may control playback.
     */
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        val s = session ?: return null
        val pkg = controllerInfo.packageName
        val uid = controllerInfo.uid
        val pkgVerified = uid >= 0 && packageManager.getPackagesForUid(uid)?.contains(pkg) == true
        val allowed = uid == Process.myUid() ||
            controllerInfo.isTrusted ||
            (pkgVerified && isSystemApp(pkg)) ||
            (uid < 0 && pkg == MediaSession.ControllerInfo.LEGACY_CONTROLLER_PACKAGE_NAME &&
                controllerInfo.controllerVersion == MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION) ||
            (pkgVerified && (s.isMediaNotificationController(controllerInfo) || s.isAutomotiveController(controllerInfo) || s.isAutoCompanionController(controllerInfo)))
        return if (allowed) s else null
    }

    private fun isSystemApp(pkg: String): Boolean = runCatching {
        val ai = packageManager.getApplicationInfo(pkg, 0)
        ai.flags and (android.content.pm.ApplicationInfo.FLAG_SYSTEM or android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    }.getOrDefault(false)

    /** Only the app itself puts things in the queue; other controllers can play, pause, seek and skip. */
    private object QueueGuard : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            if (controller.uid != Process.myUid() || mediaItems.any { it.localConfiguration == null }) {
                Futures.immediateFailedFuture(UnsupportedOperationException("Not allowed"))
            } else {
                Futures.immediateFuture(mediaItems)
            }
    }

    /** Album art and video thumbnails from the phone's own files, never from the network. */
    private inner class ArtBitmapLoader : BitmapLoader {
        private val pool = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

        override fun supportsMimeType(mimeType: String) = mimeType.startsWith("image/")

        override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = pool.submit<Bitmap> {
            android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size) ?: error("Not a picture")
        }

        override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> = pool.submit<Bitmap> {
            if (uri.scheme != "content" && uri.scheme != "file") error("Not a local file")
            val q = container.playback.state.value.item
            val video = q?.video ?: false
            container.art.load(uri.toString(), 512, video, q?.cover?.takeIf { q.uri == uri.toString() }) ?: error("No picture")
        }

        override fun loadBitmapFromMetadata(metadata: MediaMetadata): ListenableFuture<Bitmap>? =
            metadata.artworkUri?.let { loadBitmap(it) }
    }

    override fun onBind(intent: Intent?): IBinder? {
        // The legacy MediaBrowserService interface isn't offered.
        if (intent?.action == "android.media.browse.MediaBrowserService") return null
        return super.onBind(intent)
    }

    /** ReelCtrl swiped away from Recents: what's playing carries on; otherwise the service stops. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        val keep = player != null && player.playWhenReady && player.mediaItemCount > 0 &&
            player.playbackState != Player.STATE_IDLE && player.playbackState != Player.STATE_ENDED && isPlaybackOngoing()
        if (keep) return
        container.playback.saveNow()
        runCatching { pauseAllPlayersAndStopSelf() }.onFailure { stopSelf() }
    }

    override fun onDestroy() {
        session?.release()
        session = null
        container.playback.serviceStopped()
        super.onDestroy()
    }
}
