package app.sonora.music.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.sonora.music.media.LocalMusicRepository
import app.sonora.music.media.MediaStoreAudioTrackSource
import app.sonora.model.PlaybackSnapshot
import app.sonora.model.Track
import app.sonora.music.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

class SonoraPlaybackService : MediaSessionService() {
    @UnstableApi
    private class RoutingDataSourceFactory(
        context: Context,
    ) : DataSource.Factory {
        private val delegateFactory = ResolvingDataSource.createFactory(context)

        override fun createDataSource(): DataSource = delegateFactory.createDataSource()
    }

    private lateinit var repository: LocalMusicRepository
    private lateinit var snapshotStore: PlaybackSnapshotStore
    private lateinit var snapshotWriter: SnapshotWriter
    private lateinit var recentStore: RecentTracksStore
    private lateinit var downloadStore: DownloadStore
    private val errorPolicy = ErrorSkipPolicy()
    private var lastRecordedId: String? = null
    private var idleJob: Job? = null
    private var hasPlayed = false

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var saveJob: Job? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                hasPlayed = true
                idleJob?.cancel()
                idleJob = null
                val currentPlayer = player ?: return
                val track = currentPlayer.currentMediaItem?.toTrack(currentPlayer.duration)
                if (track != null && track.id != lastRecordedId) {
                    lastRecordedId = track.id
                    scope.launch { recentStore.record(track) }
                }
                return
            }
            scope.launch { saveSnapshot() }
            scheduleIdleStop()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            scope.launch { saveSnapshot() }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) errorPolicy.onPlaybackStarted()
            if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                scope.launch { saveSnapshot() }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            val currentPlayer = player ?: return
            if (errorPolicy.onError() && currentPlayer.hasNextMediaItem()) {
                currentPlayer.seekToNextMediaItem()
            }
        }
    }

    @UnstableApi
    override fun onCreate() {
        super.onCreate()
        val appContext = applicationContext
        repository = LocalMusicRepository(MediaStoreAudioTrackSource(appContext))
        snapshotStore = PlaybackSnapshotStore.create(appContext)
        snapshotWriter = SnapshotWriter(
            writeQueue = { snapshot -> snapshotStore.saveQueue(snapshot) },
            writePosition = { index, position -> snapshotStore.savePosition(index, position) },
        )
        recentStore = RecentTracksStore(appContext)
        downloadStore = DownloadStore(appContext)

        val exoPlayer = ExoPlayer.Builder(this)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setMediaSourceFactory(DefaultMediaSourceFactory(RoutingDataSourceFactory(this)))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .build()
        exoPlayer.setHandleAudioBecomingNoisy(true)
        exoPlayer.addListener(playerListener)
        player = exoPlayer

        val session = MediaSession.Builder(this, exoPlayer).build()
        mediaSession = session
        session.setSessionActivity(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )

        saveJob = scope.launch {
            while (isActive) {
                delay(5_000L)
                saveSnapshot()
            }
        }

        scope.launch { restorePlayback() }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = player
        if (currentPlayer == null || !currentPlayer.playWhenReady) {
            stopSelf()
        }
    }

    private fun scheduleIdleStop() {
        if (!hasPlayed || idleJob?.isActive == true) return
        idleJob = scope.launch {
            delay(10 * 60 * 1000L)
            val currentPlayer = player ?: return@launch
            if (!currentPlayer.isPlaying &&
                currentPlayer.playbackState != Player.STATE_BUFFERING
            ) {
                saveSnapshot()
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        idleJob?.cancel()
        saveJob?.cancel()
        val snapshot = captureSnapshot()
        val sessionToRelease = mediaSession
        val playerToRelease = player
        mediaSession = null
        player = null
        sessionToRelease?.release()
        playerToRelease?.release()
        scope.cancel()
        if (snapshot != null) {
            // Bounded, best-effort final write: the writer skips unchanged
            // parts. Periodic saves remain the primary process-death safety net.
            runBlocking {
                withContext(Dispatchers.IO) {
                    runCatching {
                        snapshotWriter.saveQueue(snapshot)
                        snapshotWriter.savePosition(snapshot.currentIndex, snapshot.positionMs)
                    }
                }
            }
        }
        super.onDestroy()
    }

    private suspend fun restorePlayback() {
        val currentPlayer = player ?: return
        val snapshot = snapshotStore.snapshot.first() ?: return
        if (snapshot.mediaIds.isEmpty()) return

        val tracks = snapshot.tracks.takeIf { it.isNotEmpty() }
            ?: repository.load(snapshot.mediaIds)
        if (tracks.isEmpty()) return

        val currentId = snapshot.mediaIds.getOrNull(snapshot.currentIndex)
        val index = tracks.indexOfFirst { track -> track.id == currentId }
            .takeIf { it >= 0 }
            ?: snapshot.currentIndex.coerceIn(0, tracks.lastIndex)
        val duration = tracks[index].durationMs
        val position = if (duration > 0L) {
            snapshot.positionMs.coerceAtMost(duration).coerceAtLeast(0L)
        } else {
            snapshot.positionMs.coerceAtLeast(0L)
        }

        if (currentPlayer.mediaItemCount > 0) return
        currentPlayer.shuffleModeEnabled = snapshot.shuffleModeEnabled
        currentPlayer.repeatMode = snapshot.repeatMode
        val downloadedUris = downloadStore.downloads.first().associate { entry ->
            entry.track.id to android.net.Uri.fromFile(downloadStore.fileFor(entry)).toString()
        }
        currentPlayer.setMediaItems(
            tracks.map { track -> track.toQueueMediaItem(downloadedUris[track.id]) },
            index,
            position,
        )
        // Skip prepare for remote tracks so launching the app makes no network
        // calls until the user presses play (togglePlayback prepares then).
        if (!tracks[index].id.startsWith("yt:")) {
            currentPlayer.prepare()
        }
    }

    private suspend fun saveSnapshot() {
        val snapshot = captureSnapshot() ?: return
        snapshotWriter.saveQueue(snapshot)
        snapshotWriter.savePosition(snapshot.currentIndex, snapshot.positionMs)
    }

    private var cachedQueueIds: List<String> = emptyList()
    private var cachedQueueTracks: List<Track> = emptyList()

    private fun captureQueueTracks(
        player: ExoPlayer,
        currentIndex: Int,
        currentDuration: Long,
    ): List<Track> {
        val ids = (0 until player.mediaItemCount).map { index ->
            player.getMediaItemAt(index).mediaId
        }
        if (ids == cachedQueueIds) return cachedQueueTracks
        val tracks = ids.indices.map { index ->
            player.getMediaItemAt(index).toTrack(
                if (index == currentIndex) currentDuration else 0L,
            )
        }
        cachedQueueIds = ids
        cachedQueueTracks = tracks
        return tracks
    }

    private fun captureSnapshot(): PlaybackSnapshot? {
        val currentPlayer = player ?: return null
        if (currentPlayer.mediaItemCount == 0) return null
        val currentIndex = currentPlayer.currentMediaItemIndex.coerceAtLeast(0)
        val currentDuration = currentPlayer.duration
            .takeIf { duration -> duration != C.TIME_UNSET }
            ?.coerceAtLeast(0L)
            ?: 0L
        val tracks = captureQueueTracks(currentPlayer, currentIndex, currentDuration)
        return PlaybackSnapshot(
            mediaIds = tracks.map { track -> track.id },
            currentIndex = currentIndex,
            positionMs = currentPlayer.currentPosition.coerceAtLeast(0L),
            tracks = tracks,
            shuffleModeEnabled = currentPlayer.shuffleModeEnabled,
            repeatMode = currentPlayer.repeatMode,
        )
    }
}