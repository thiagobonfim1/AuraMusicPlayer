package com.aura.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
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
        attachAudioEffects(player.audioSessionId)
        player.addListener(object : androidx.media3.common.Player.Listener {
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
            this, player, object : MediaLibrarySession.Callback {}
        ).setSessionActivity(pendingIntent).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        librarySession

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
        audioEffects.release()
        librarySession?.run {
            player.release()
            release()
        }
        librarySession = null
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
    }
}
