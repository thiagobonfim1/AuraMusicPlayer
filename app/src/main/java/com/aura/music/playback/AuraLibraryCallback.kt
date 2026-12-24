package com.aura.music.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import androidx.media3.common.util.UnstableApi
import com.aura.music.model.Track
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.util.Locale

/** Catálogo local para Android Auto e outros MediaBrowser compatíveis. */
@UnstableApi
class AuraLibraryCallback(
    private val tracksProvider: () -> List<Track>,
    private val favoritesProvider: () -> Set<Long> = { emptySet() },
    private val historyProvider: () -> List<Long> = { emptyList() }
) : MediaLibraryService.MediaLibrarySession.Callback {

    override fun onGetLibraryRoot(
        session: MediaLibraryService.MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: MediaLibraryService.LibraryParams?
    ): ListenableFuture<LibraryResult<MediaItem>> {
        val root = folder(ROOT_ID, "AURA Music", "Biblioteca de músicas")
        return Futures.immediateFuture(LibraryResult.ofItem(root, params))
    }

    override fun onGetChildren(
        session: MediaLibraryService.MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: MediaLibraryService.LibraryParams?
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        val tracks = tracksProvider()
        val children = when {
            parentId == ROOT_ID -> listOf(
                folder(ALL_TRACKS_ID, "Todas as músicas", "Reproduzir a biblioteca"),
                folder(ARTISTS_ID, "Artistas", "Navegar por artista", MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS),
                folder(FAVORITES_ID, "Favoritas", "Suas músicas favoritas"),
                folder(HISTORY_ID, "Tocadas recentemente", "Histórico de reprodução")
            )
            parentId == ALL_TRACKS_ID -> tracks.map(::trackItem)
            parentId == FAVORITES_ID -> {
                val favoriteIds = favoritesProvider()
                tracks.filter { it.id in favoriteIds }.map(::trackItem)
            }
            parentId == HISTORY_ID -> {
                val byId = tracks.associateBy { it.id }
                historyProvider().mapNotNull { byId[it] }.map(::trackItem)
            }
            parentId == ARTISTS_ID -> tracks.groupBy { it.artist.ifBlank { "Artista desconhecido" } }
                .keys.sortedBy { it.lowercase(Locale.ROOT) }
                .map { artist -> folder(artistId(artist), artist, "Músicas de $artist", MediaMetadata.MEDIA_TYPE_ARTIST) }
            parentId.startsWith(ARTIST_PREFIX) -> {
                val artist = decode(parentId.removePrefix(ARTIST_PREFIX))
                tracks.filter { it.artist.equals(artist, ignoreCase = true) }.map(::trackItem)
            }
            else -> emptyList()
        }
        return Futures.immediateFuture(LibraryResult.ofItemList(slice(children, page, pageSize), params))
    }

    override fun onGetItem(
        session: MediaLibraryService.MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String
    ): ListenableFuture<LibraryResult<MediaItem>> {
        val item = when {
            mediaId.startsWith(TRACK_PREFIX) -> tracksProvider()
                .firstOrNull { it.id.toString() == mediaId.removePrefix(TRACK_PREFIX) }
                ?.let(::trackItem)
            mediaId == ROOT_ID -> folder(ROOT_ID, "AURA Music", "Biblioteca de músicas")
            mediaId == ALL_TRACKS_ID -> folder(ALL_TRACKS_ID, "Todas as músicas", "Reproduzir a biblioteca")
            mediaId == ARTISTS_ID -> folder(ARTISTS_ID, "Artistas", "Navegar por artista", MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS)
            mediaId == FAVORITES_ID -> folder(FAVORITES_ID, "Favoritas", "Suas músicas favoritas")
            mediaId == HISTORY_ID -> folder(HISTORY_ID, "Tocadas recentemente", "Histórico de reprodução")
            mediaId.startsWith(ARTIST_PREFIX) -> {
                val artist = decode(mediaId.removePrefix(ARTIST_PREFIX))
                folder(mediaId, artist, "Músicas de $artist", MediaMetadata.MEDIA_TYPE_ARTIST)
            }
            else -> null
        }
        return Futures.immediateFuture(item?.let { LibraryResult.ofItem(it, null) }
            ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
    }

    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: List<MediaItem>
    ): ListenableFuture<List<MediaItem>> {
        val resolved = mediaItems.mapNotNull { requested ->
            if (requested.localConfiguration != null) requested
            else if (requested.mediaId.startsWith(TRACK_PREFIX)) {
                val id = requested.mediaId.removePrefix(TRACK_PREFIX)
                tracksProvider().firstOrNull { it.id.toString() == id }?.let(::trackItem)
            } else null
        }
        return Futures.immediateFuture(resolved)
    }

    override fun onSearch(
        session: MediaLibraryService.MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        params: MediaLibraryService.LibraryParams?
    ): ListenableFuture<LibraryResult<Void>> {
        val count = tracksProvider().count {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }
        session.notifySearchResultChanged(browser, query, count, params)
        return Futures.immediateFuture(LibraryResult.ofVoid())
    }

    override fun onGetSearchResult(
        session: MediaLibraryService.MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: MediaLibraryService.LibraryParams?
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        val matches = tracksProvider().filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }.map(::trackItem)
        return Futures.immediateFuture(LibraryResult.ofItemList(slice(matches, page, pageSize), params))
    }

    private fun <T> slice(items: List<T>, page: Int, pageSize: Int): ImmutableList<T> {
        val safePage = page.coerceAtLeast(0).toLong()
        val safeSize = pageSize.coerceAtLeast(1).toLong()
        val start = (safePage * safeSize).coerceAtMost(items.size.toLong()).toInt()
        val end = (start.toLong() + safeSize).coerceAtMost(items.size.toLong()).toInt()
        return ImmutableList.copyOf(items.subList(start, end))
    }

    private fun folder(
        id: String,
        title: String,
        subtitle: String,
        mediaType: Int = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
    ) = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(MediaMetadata.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(mediaType)
            .build())
        .build()

    private fun trackItem(track: Track) = MediaItem.Builder()
        .setMediaId(TRACK_PREFIX + track.id)
        .setUri(track.uri)
        .setMediaMetadata(MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(track.albumArtUri)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .build())
        .build()

    private fun artistId(artist: String) = ARTIST_PREFIX + Uri.encode(artist)
    private fun decode(value: String) = Uri.decode(value)

    companion object {
        const val ROOT_ID = "aura_root"
        const val ALL_TRACKS_ID = "aura_all_tracks"
        const val ARTISTS_ID = "aura_artists"
        const val FAVORITES_ID = "aura_favorites"
        const val HISTORY_ID = "aura_history"
        const val ARTIST_PREFIX = "aura_artist:"
        const val TRACK_PREFIX = "aura_track:"
    }
}
