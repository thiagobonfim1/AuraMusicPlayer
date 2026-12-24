package com.aura.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.aura.music.library.MusicRepository
import com.aura.music.data.AuraPlayerStore
import com.aura.music.model.Track
import com.aura.music.widget.AuraWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import android.os.Build
import com.aura.music.audio.EqualizerController
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.aura.music.MainActivity

@UnstableApi
class AuraPlaybackService : MediaLibraryService() {
    private var librarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private val audioEffects = EqualizerController()
    private lateinit var playerStore: AuraPlayerStore
    private var effectsReceiverRegistered = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var libraryTracks: List<Track> = emptyList()
    @Volatile private var playbackRestored = false

    private val effectsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                ACTION_EQ_BAND -> audioEffects.setMappedBand(
                    intent.getIntExtra(EXTRA_INDEX, 0), 5,
                    intent.getIntExtra(EXTRA_LEVEL, 0)
                )
                ACTION_EQ_BASS -> audioEffects.setBass(intent.getIntExtra(EXTRA_STRENGTH, 0))
                ACTION_EQ_VIRTUALIZER -> audioEffects.setVirtualizer(intent.getIntExtra(EXTRA_STRENGTH, 0))
                ACTION_EQ_ENABLE -> audioEffects.setEnabled(intent.getBooleanExtra(EXTRA_ENABLED, true))
                ACTION_EQ_PRESET -> {
                    val values = intent.getIntArrayExtra(EXTRA_LEVELS) ?: return
                    values.forEachIndexed { index, level -> audioEffects.setMappedBand(index, values.size, level) }
                }
                ACTION_LIBRARY_DATA_CHANGED -> {
                    librarySession?.notifyChildrenChanged(AuraLibraryCallback.FAVORITES_ID, playerStore.favorites().size, null)
                    librarySession?.notifyChildrenChanged(AuraLibraryCallback.HISTORY_ID, playerStore.history().size, null)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            setHandleAudioBecomingNoisy(true)
        }
        publishAudioSessionId(player.audioSessionId)
        playerStore = AuraPlayerStore(this)
        libraryTracks = runCatching { MusicRepository(this).loadCache() }.getOrDefault(emptyList())
        // Atualiza o cache em segundo plano; callbacks do MediaBrowser nunca fazem varredura de disco.
        val audioPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE
        if (ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            serviceScope.launch {
                libraryTracks = runCatching { MusicRepository(this@AuraPlaybackService).scan() }
                    .getOrDefault(libraryTracks)
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    restorePlaybackState()
                    librarySession?.notifyChildrenChanged(AuraLibraryCallback.ROOT_ID, 4, null)
                    librarySession?.notifyChildrenChanged(AuraLibraryCallback.ALL_TRACKS_ID, libraryTracks.size, null)
                    librarySession?.notifyChildrenChanged(AuraLibraryCallback.ARTISTS_ID,
                        libraryTracks.map { it.artist }.distinctBy { it.lowercase() }.size, null)
                    librarySession?.notifyChildrenChanged(AuraLibraryCallback.FAVORITES_ID, playerStore.favorites().size, null)
                    librarySession?.notifyChildrenChanged(AuraLibraryCallback.HISTORY_ID, playerStore.history().size, null)
                }
            }
        }
        attachAudioEffects(player.audioSessionId)
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateWidget()
                savePlaybackState()
            }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                mediaItem?.mediaId?.let(::trackIdFromMediaId)?.let { playerStore.recordPlayed(it) }
                librarySession?.notifyChildrenChanged(AuraLibraryCallback.HISTORY_ID, playerStore.history().size, null)
                updateWidget()
                savePlaybackState()
            }
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = savePlaybackState()
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = savePlaybackState()
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = savePlaybackState()
            override fun onRepeatModeChanged(repeatMode: Int) = savePlaybackState()
            override fun onPositionDiscontinuity(
                oldPosition: androidx.media3.common.Player.PositionInfo,
                newPosition: androidx.media3.common.Player.PositionInfo,
                reason: Int
            ) = savePlaybackState()
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                publishAudioSessionId(audioSessionId)
                attachAudioEffects(audioSessionId)
            }
        })
        val filter = IntentFilter().apply {
            addAction(ACTION_EQ_BAND); addAction(ACTION_EQ_BASS)
            addAction(ACTION_EQ_VIRTUALIZER); addAction(ACTION_EQ_ENABLE)
            addAction(ACTION_EQ_PRESET); addAction(ACTION_LIBRARY_DATA_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(effectsReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(effectsReceiver, filter)
        effectsReceiverRegistered = true

        val activityIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, activityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        librarySession = MediaLibrarySession.Builder(
            this, player, AuraLibraryCallback(
                tracksProvider = { libraryTracks },
                favoritesProvider = { playerStore.favorites() },
                historyProvider = { playerStore.history() }
            )
        ).setSessionActivity(pendingIntent).build()
        restorePlaybackState()
        serviceScope.launch {
            while (true) {
                kotlinx.coroutines.delay(5_000)
                kotlinx.coroutines.withContext(Dispatchers.Main) { savePlaybackState() }
            }
        }
        updateWidget()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        librarySession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_TOGGLE -> if (player.isPlaying) player.pause() else player.play()
            ACTION_WIDGET_NEXT -> player.seekToNextMediaItem()
            ACTION_WIDGET_PREVIOUS -> player.seekToPreviousMediaItem()
        }
        updateWidget()
        return super.onStartCommand(intent, flags, startId)
    }

    private fun trackIdFromMediaId(mediaId: String): Long? = runCatching {
        mediaId.substringAfterLast(':').toLong()
    }.getOrNull()

    private fun restorePlaybackState() {
        if (playbackRestored) return
        val snapshot = playerStore.playbackSnapshot()
        if (libraryTracks.isEmpty()) return
        if (snapshot.queueIds.isEmpty()) {
            playbackRestored = true
            return
        }
        val byId = libraryTracks.associateBy { it.id }
        val restored = snapshot.queueIds.mapNotNull { byId[it] }
        if (restored.isEmpty()) {
            playbackRestored = true
            playerStore.savePlayback(emptyList(), 0, 0L, false, snapshot.shuffleEnabled, snapshot.repeatMode)
            return
        }
        val currentId = snapshot.queueIds.getOrNull(snapshot.currentIndex)
        val restoredIndex = restored.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: 0
        val items = restored.map { track ->
            androidx.media3.common.MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(track.uri)
                .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album)
                    .setArtworkUri(track.albumArtUri).build())
                .build()
        }
        player.setMediaItems(items, restoredIndex, snapshot.positionMs)
        player.shuffleModeEnabled = snapshot.shuffleEnabled
        player.repeatMode = snapshot.repeatMode
        playbackRestored = true
        player.prepare()
        if (snapshot.playWhenReady) player.play()
        updateWidget()
    }

    private fun savePlaybackState() {
        if (!::player.isInitialized || !::playerStore.isInitialized) return
        if (player.mediaItemCount == 0 && !playbackRestored) return
        val queueIds = (0 until player.mediaItemCount).mapNotNull { index ->
            player.getMediaItemAt(index).mediaId.let(::trackIdFromMediaId)
        }
        playerStore.savePlayback(
            queueIds, player.currentMediaItemIndex, player.currentPosition, player.playWhenReady,
            player.shuffleModeEnabled, player.repeatMode
        )
    }

    private fun updateWidget() {
        if (!::player.isInitialized) return
        val metadata = player.currentMediaItem?.mediaMetadata
        AuraWidgetProvider.refresh(
            this,
            metadata?.title?.toString()?.takeIf { it.isNotBlank() } ?: "AURA Music",
            metadata?.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Nenhuma música em reprodução",
            player.isPlaying
        )
    }

    private fun publishAudioSessionId(sessionId: Int) {
        getSharedPreferences("aura_playback", Context.MODE_PRIVATE)
            .edit().putInt("audio_session_id", sessionId).apply()
    }

    private fun attachAudioEffects(sessionId: Int) {
        if (sessionId > 0) audioEffects.attach(sessionId)
    }

    override fun onDestroy() {
        if (effectsReceiverRegistered) runCatching { unregisterReceiver(effectsReceiver) }
        if (::player.isInitialized && ::playerStore.isInitialized) savePlaybackState()
        publishAudioSessionId(0)
        serviceScope.cancel()
        audioEffects.release()
        librarySession?.release()
        librarySession = null
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }
    companion object {
        const val ACTION_EQ_BAND = "com.aura.music.action.EQ_BAND"
        const val ACTION_EQ_BASS = "com.aura.music.action.EQ_BASS"
        const val ACTION_EQ_VIRTUALIZER = "com.aura.music.action.EQ_VIRTUALIZER"
        const val ACTION_EQ_ENABLE = "com.aura.music.action.EQ_ENABLE"
        const val ACTION_EQ_PRESET = "com.aura.music.action.EQ_PRESET"
        const val ACTION_LIBRARY_DATA_CHANGED = "com.aura.music.action.LIBRARY_DATA_CHANGED"
        const val EXTRA_INDEX = "index"
        const val EXTRA_LEVEL = "level"
        const val EXTRA_STRENGTH = "strength"
        const val EXTRA_ENABLED = "enabled"
        const val EXTRA_LEVELS = "levels"
        const val ACTION_WIDGET_TOGGLE = "com.aura.music.action.WIDGET_TOGGLE"
        const val ACTION_WIDGET_NEXT = "com.aura.music.action.WIDGET_NEXT"
        const val ACTION_WIDGET_PREVIOUS = "com.aura.music.action.WIDGET_PREVIOUS"
    }
}
