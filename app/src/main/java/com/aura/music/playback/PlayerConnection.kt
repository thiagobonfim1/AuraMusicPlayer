package com.aura.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aura.music.model.Track
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class QueueTrackUi(val mediaId: String, val title: String, val artist: String, val artworkUri: android.net.Uri?, val isCurrent: Boolean)

data class PlayerUiState(
    val title: String = "Nenhuma música selecionada",
    val artist: String = "Escolha uma faixa da biblioteca",
    val album: String = "",
    val artworkUri: android.net.Uri? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val hasItem: Boolean = false,
    val audioSessionId: Int = 0,
    val queue: List<QueueTrackUi> = emptyList(),
    val currentIndex: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = androidx.media3.common.Player.REPEAT_MODE_OFF
)

class PlayerConnection(context: Context) {
    private val appContext = context.applicationContext
    @Volatile private var controller: MediaController? = null
    private val connectMutex = Mutex()

    suspend fun connect(): MediaController = withContext(Dispatchers.Main) {
        controller ?: connectMutex.withLock {
            controller ?: run {
                val token = SessionToken(appContext, ComponentName(appContext, AuraPlaybackService::class.java))
                val future = MediaController.Builder(appContext, token).buildAsync()
                future.await().also { controller = it }
            }
        }
    }

    suspend fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        val c = connect()
        val items = tracks.map {
            MediaItem.Builder()
                .setUri(it.uri)
                .setMediaId(it.id.toString())
                .setMediaMetadata(
                    androidx.media3.common.MediaMetadata.Builder()
                        .setTitle(it.title)
                        .setArtist(it.artist)
                        .setAlbumTitle(it.album)
                        .setArtworkUri(it.albumArtUri)
                        .build()
                ).build()
        }
        c.setMediaItems(items, startIndex, 0L)
        c.prepare()
        c.play()
    }

    suspend fun addToQueue(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val items = tracks.map { track ->
            MediaItem.Builder().setUri(track.uri).setMediaId(track.id.toString())
                .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album)
                    .setArtworkUri(track.albumArtUri).build()).build()
        }
        connect().addMediaItems(items)
    }

    suspend fun toggle() { connect().let { if (it.isPlaying) it.pause() else it.play() } }
    suspend fun next() { connect().seekToNextMediaItem() }
    suspend fun previous() { connect().seekToPreviousMediaItem() }
    suspend fun playQueueIndex(index: Int) { connect().let { c -> if (index in 0 until c.mediaItemCount) { c.seekToDefaultPosition(index); c.play() } } }
    suspend fun moveQueueItem(from: Int, to: Int) { connect().let { c -> if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount && from != to) c.moveMediaItem(from, to) } }
    suspend fun removeQueueItem(index: Int) { connect().let { c -> if (index in 0 until c.mediaItemCount) c.removeMediaItem(index) } }
    suspend fun playNext(trackIndex: Int) {
        connect().let { c ->
            val current = c.currentMediaItemIndex
            if (trackIndex in 0 until c.mediaItemCount && trackIndex != current) {
                val destination = if (current < 0) 0 else if (trackIndex < current) current else current + 1
                c.moveMediaItem(trackIndex, destination.coerceAtMost(c.mediaItemCount - 1))
            }
        }
    }
    suspend fun clearQueue() { connect().clearMediaItems() }
    suspend fun toggleShuffle() { connect().let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    suspend fun cycleRepeat() { connect().let { c -> c.repeatMode = when (c.repeatMode) { androidx.media3.common.Player.REPEAT_MODE_OFF -> androidx.media3.common.Player.REPEAT_MODE_ALL; androidx.media3.common.Player.REPEAT_MODE_ALL -> androidx.media3.common.Player.REPEAT_MODE_ONE; else -> androidx.media3.common.Player.REPEAT_MODE_OFF } } }
    suspend fun seekTo(positionMs: Long) { connect().seekTo(positionMs.coerceAtLeast(0L)) }

    suspend fun snapshot(): PlayerUiState {
        val c = connect()
        val item = c.currentMediaItem
        val metadata = item?.mediaMetadata
        val duration = c.duration.takeIf { it > 0L } ?: 0L
        return PlayerUiState(
            title = metadata?.title?.toString() ?: "Nenhuma música selecionada",
            artist = metadata?.artist?.toString() ?: "Escolha uma faixa da biblioteca",
            album = metadata?.albumTitle?.toString().orEmpty(),
            artworkUri = metadata?.artworkUri,
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            isPlaying = c.isPlaying,
            hasItem = item != null,
            audioSessionId = appContext.getSharedPreferences("aura_playback", Context.MODE_PRIVATE)
                .getInt("audio_session_id", 0),
            queue = (0 until c.mediaItemCount).map { index ->
                val queued = c.getMediaItemAt(index)
                val meta = queued.mediaMetadata
                QueueTrackUi(queued.mediaId, meta.title?.toString() ?: "Faixa sem título", meta.artist?.toString() ?: "Artista desconhecido", meta.artworkUri, index == c.currentMediaItemIndex)
            },
            currentIndex = c.currentMediaItemIndex.coerceAtLeast(0),
            shuffleEnabled = c.shuffleModeEnabled,
            repeatMode = c.repeatMode
        )
    }

    fun current(): MediaController? = controller
}
