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

class PlayerConnection(context: Context) {
    private val appContext = context.applicationContext
    @Volatile private var controller: MediaController? = null

    suspend fun connect(): MediaController = withContext(Dispatchers.Main) {
        controller ?: run {
            val token = SessionToken(appContext, ComponentName(appContext, AuraPlaybackService::class.java))
            val future = MediaController.Builder(appContext, token).buildAsync()
            future.await().also { controller = it }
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
                        .build()
                ).build()
        }
        c.setMediaItems(items, startIndex, 0L)
        c.prepare()
        c.play()
    }

    suspend fun toggle() { connect().let { if (it.isPlaying) it.pause() else it.play() } }
    suspend fun next() { connect().seekToNextMediaItem() }
    suspend fun previous() { connect().seekToPreviousMediaItem() }
    fun current(): MediaController? = controller
}
