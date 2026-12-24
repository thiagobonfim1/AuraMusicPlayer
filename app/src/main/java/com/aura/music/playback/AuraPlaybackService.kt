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
    private var effectsReceiverRegistered = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var libraryTracks: List<Track> = emptyList()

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
        libraryTracks = runCatching { MusicRepository(this).loadCache() }.getOrDefault(emptyList())
        // Atualiza o cache em segundo plano; callbacks do MediaBrowser nunca fazem varredura de disco.
        val audioPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE
        if (ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            serviceScope.launch {
                libraryTracks = runCatching { MusicRepository(this@AuraPlaybackService).scan() }
                    .getOrDefault(libraryTracks)
                librarySession?.notifyChildrenChanged(AuraLibraryCallback.ROOT_ID, 2, null)
                librarySession?.notifyChildrenChanged(AuraLibraryCallback.ALL_TRACKS_ID, libraryTracks.size, null)
                librarySession?.notifyChildrenChanged(AuraLibraryCallback.ARTISTS_ID,
                    libraryTracks.map { it.artist }.distinctBy { it.lowercase() }.size, null)
            }
        }
        attachAudioEffects(player.audioSessionId)
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = updateWidget()
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) = updateWidget()
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                publishAudioSessionId(audioSessionId)
                attachAudioEffects(audioSessionId)
            }
        })
        val filter = IntentFilter().apply {
            addAction(ACTION_EQ_BAND); addAction(ACTION_EQ_BASS)
            addAction(ACTION_EQ_VIRTUALIZER); addAction(ACTION_EQ_ENABLE)
            addAction(ACTION_EQ_PRESET)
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
            this, player, AuraLibraryCallback { libraryTracks }
        ).setSessionActivity(pendingIntent).build()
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
