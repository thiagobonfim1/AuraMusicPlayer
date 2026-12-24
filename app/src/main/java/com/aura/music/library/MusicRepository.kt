package com.aura.music.library

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.aura.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MusicRepository(private val context: Context) {
    suspend fun scan(): List<Track> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Audio.Media._ID); add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST); add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION); add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DATA)
            if (android.os.Build.VERSION.SDK_INT >= 29) add(MediaStore.Audio.Media.YEAR)
        }.toTypedArray()
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val result = mutableListOf<Track>()
        context.contentResolver.query(
            collection, projection, selection, null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val pathCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val yearCol = if (android.os.Build.VERSION.SDK_INT >= 29) cursor.getColumnIndex(MediaStore.Audio.Media.YEAR) else -1
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                result += Track(
                    id = id,
                    title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Faixa sem título",
                    artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() } ?: "Artista desconhecido",
                    album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() } ?: "Álbum desconhecido",
                    durationMs = cursor.getLong(durationCol),
                    uri = ContentUris.withAppendedId(collection, id),
                    albumArtUri = android.net.Uri.parse("content://media/external/audio/albumart/${cursor.getLong(albumIdCol)}"),
                    year = if (yearCol >= 0 && !cursor.isNull(yearCol)) cursor.getInt(yearCol) else 0,
                    filePath = if (pathCol >= 0 && !cursor.isNull(pathCol)) cursor.getString(pathCol) else null
                )
            }
        }
        saveCache(result)
        result
    }

    fun loadCache(): List<Track> {
        val prefs = context.getSharedPreferences("aura_library", Context.MODE_PRIVATE)
        val raw = prefs.getString("tracks", null) ?: return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val f = line.split("\t")
            if (f.size !in 7..9) return@mapNotNull null
            runCatching {
                Track(f[0].toLong(), decode(f[1]), decode(f[2]), decode(f[3]), f[4].toLong(), android.net.Uri.parse(decode(f[5])), f[6].takeIf { it.isNotEmpty() }?.let { android.net.Uri.parse(decode(it)) }, f.getOrNull(7)?.toIntOrNull() ?: 0, f.getOrNull(8)?.takeIf { it.isNotBlank() }?.let(::decode))
            }.getOrNull()
        }.toList()
    }

    private fun saveCache(tracks: List<Track>) {
        val raw = tracks.joinToString("\n") { t -> listOf(t.id.toString(), encode(t.title), encode(t.artist), encode(t.album), t.durationMs.toString(), encode(t.uri.toString()), encode(t.albumArtUri?.toString().orEmpty()), t.year.toString(), encode(t.filePath.orEmpty())).joinToString("\t") }
        context.getSharedPreferences("aura_library", Context.MODE_PRIVATE).edit().putString("tracks", raw).apply()
    }
    private fun encode(value: String) = android.util.Base64.encodeToString(value.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
    private fun decode(value: String) = String(android.util.Base64.decode(value, android.util.Base64.NO_WRAP), Charsets.UTF_8)
}
