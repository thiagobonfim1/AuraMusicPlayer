package com.aura.music.library

import com.aura.music.model.AuraPlaylist
import com.aura.music.model.Track

/** M3U8 com metadados EXTINF. A importação resolve primeiro URI/caminho e depois título+artista+álbum. */
object M3uPlaylistCodec {
    data class ImportResult(val name: String, val trackIds: List<Long>, val unresolved: List<String>)

    fun export(playlist: AuraPlaylist, tracks: List<Track>): String {
        val byId = tracks.associateBy { it.id }
        return buildString {
            appendLine("#EXTM3U")
            appendLine("#PLAYLIST:${clean(playlist.name)}")
            playlist.trackIds.forEach { id ->
                val t = byId[id] ?: return@forEach
                appendLine("#EXTINF:${(t.durationMs / 1000).coerceAtLeast(0)},${clean(t.artist)} - ${clean(t.title)}")
                appendLine("#AURA-ALBUM:${clean(t.album)}")
                appendLine("#AURA-YEAR:${t.year}")
                appendLine(t.filePath?.takeIf { it.isNotBlank() } ?: t.uri.toString())
            }
        }
    }

    fun import(content: String, availableTracks: List<Track>, fallbackName: String): ImportResult {
        val byUri = availableTracks.associateBy { it.uri.toString() }
        val byMeta = availableTracks.groupBy { key(it.title, it.artist, it.album) }
        var name = fallbackName.substringAfterLast('/').substringBeforeLast('.', fallbackName)
        var pendingTitle = ""; var pendingArtist = ""; var pendingAlbum = ""
        val ids = mutableListOf<Long>(); val missing = mutableListOf<String>()
        content.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#PLAYLIST:", true) -> name = line.substringAfter(':').trim().ifBlank { name }
                line.startsWith("#EXTINF:", true) -> {
                    val info = line.substringAfter(':').substringAfter(',', "")
                    pendingArtist = info.substringBefore(" - ", "").trim()
                    pendingTitle = info.substringAfter(" - ", info).trim()
                }
                line.startsWith("#AURA-ALBUM:", true) -> pendingAlbum = line.substringAfter(':').trim()
                line.startsWith("#") || line.isBlank() -> Unit
                else -> {
                    val match = byUri[line] ?: run {
                        val path = line.substringAfterLast('/').substringAfterLast('\\').takeIf { it.isNotBlank() }
                        byMeta[key(pendingTitle, pendingArtist, pendingAlbum)]?.firstOrNull()
                            ?: availableTracks.firstOrNull { pendingTitle.isNotBlank() && it.title.equals(pendingTitle, true) && (pendingArtist.isBlank() || it.artist.equals(pendingArtist, true)) }
                            ?: availableTracks.firstOrNull { path != null && (it.uri.lastPathSegment == path || it.filePath?.substringAfterLast('/') == path) }
                    }
                    if (match != null) ids += match.id else missing += if (pendingTitle.isNotBlank()) "$pendingArtist - $pendingTitle" else line
                    pendingTitle = ""; pendingArtist = ""; pendingAlbum = ""
                }
            }
        }
        return ImportResult(name, ids.distinct(), missing)
    }

    private fun key(title: String, artist: String, album: String) = listOf(title, artist, album).joinToString("|") { it.trim().lowercase() }
    private fun clean(value: String) = value.replace('\n', ' ').replace('\r', ' ').replace(',', ' ')
}
