package com.aura.music.library

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

/**
 * Updates Android MediaStore metadata where the provider permits it.
 * This is not a binary ID3/Vorbis tag writer; file-level tag writing needs a
 * dedicated format-aware library and user-granted write access.
 */
class MetadataEditor(private val context: Context) {
    fun updateLibraryMetadata(uri: Uri, title: String, artist: String, album: String): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.TITLE, title.trim())
            put(MediaStore.Audio.Media.ARTIST, artist.trim())
            put(MediaStore.Audio.Media.ALBUM, album.trim())
        }
        return runCatching { context.contentResolver.update(uri, values, null, null) > 0 }.getOrDefault(false)
    }
}
