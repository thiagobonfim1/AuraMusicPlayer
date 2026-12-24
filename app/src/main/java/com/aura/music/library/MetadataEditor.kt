package com.aura.music.library

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

/** Updates indexed MediaStore metadata where the Android provider permits it. */
class MetadataEditor(private val context: Context) {
    fun updateLibraryMetadata(uri: Uri, title: String, artist: String, album: String, year: Int): Boolean {
        if (title.isBlank() || artist.isBlank() || album.isBlank()) return false
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.TITLE, title.trim())
            put(MediaStore.Audio.Media.ARTIST, artist.trim())
            put(MediaStore.Audio.Media.ALBUM, album.trim())
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Audio.Media.YEAR, year.takeIf { it > 0 })
        }
        return runCatching { context.contentResolver.update(uri, values, null, null) > 0 }.getOrDefault(false)
    }
}
