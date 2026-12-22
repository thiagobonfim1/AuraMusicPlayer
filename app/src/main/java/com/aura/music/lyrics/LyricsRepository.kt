package com.aura.music.lyrics

import android.content.Context
import android.net.Uri

class LyricsRepository(private val context: Context) {
    /** Reads a user-selected .lrc document through the Storage Access Framework. */
    fun read(uri: Uri): List<LyricLine> {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: return emptyList()
        return LrcParser.parse(text)
    }
}
