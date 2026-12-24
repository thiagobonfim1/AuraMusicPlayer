package com.aura.music.data

import android.content.Context
import org.json.JSONArray

/** Persistência local simples e resiliente para favoritos, histórico e estado da fila. */
class AuraPlayerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("aura_player_store", Context.MODE_PRIVATE)

    @Synchronized fun favorites(): Set<Long> = readIds(KEY_FAVORITES).toSet()

    @Synchronized fun isFavorite(trackId: Long): Boolean = favorites().contains(trackId)

    @Synchronized fun toggleFavorite(trackId: Long): Boolean {
        val ids = favorites().toMutableSet()
        val added = if (ids.contains(trackId)) { ids.remove(trackId); false } else { ids.add(trackId); true }
        writeIds(KEY_FAVORITES, ids.toList())
        return added
    }

    @Synchronized fun history(): List<Long> = readIds(KEY_HISTORY)

    @Synchronized fun recordPlayed(trackId: Long) {
        val updated = (listOf(trackId) + history().filterNot { it == trackId }).take(MAX_HISTORY)
        writeIds(KEY_HISTORY, updated)
    }

    @Synchronized fun savePlayback(queueIds: List<Long>, currentIndex: Int, positionMs: Long, playWhenReady: Boolean, shuffleEnabled: Boolean = false, repeatMode: Int = 0) {
        val safeQueue = queueIds.filter { it > 0L }
        val safeIndex = if (safeQueue.isEmpty()) 0 else currentIndex.coerceIn(0, safeQueue.lastIndex)
        prefs.edit()
            .putString(KEY_QUEUE, JSONArray(safeQueue).toString())
            .putInt(KEY_INDEX, safeIndex)
            .putLong(KEY_POSITION, positionMs.coerceAtLeast(0L))
            .putBoolean(KEY_PLAY_WHEN_READY, playWhenReady)
            .putBoolean(KEY_SHUFFLE, shuffleEnabled)
            .putInt(KEY_REPEAT, repeatMode)
            .apply()
    }

    @Synchronized fun playbackSnapshot(): PlaybackSnapshot {
        val queue = readIds(KEY_QUEUE)
        return PlaybackSnapshot(
            queueIds = queue,
            currentIndex = prefs.getInt(KEY_INDEX, 0).coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
            positionMs = prefs.getLong(KEY_POSITION, 0L).coerceAtLeast(0L),
            playWhenReady = prefs.getBoolean(KEY_PLAY_WHEN_READY, false),
            shuffleEnabled = prefs.getBoolean(KEY_SHUFFLE, false),
            repeatMode = prefs.getInt(KEY_REPEAT, 0)
        )
    }

    private fun readIds(key: String): List<Long> = runCatching {
        val array = JSONArray(prefs.getString(key, "[]") ?: "[]")
        buildList { for (i in 0 until array.length()) add(array.getLong(i)) }
    }.getOrDefault(emptyList())

    private fun writeIds(key: String, ids: List<Long>) {
        prefs.edit().putString(key, JSONArray(ids).toString()).apply()
    }

    data class PlaybackSnapshot(
        val queueIds: List<Long>,
        val currentIndex: Int,
        val positionMs: Long,
        val playWhenReady: Boolean,
        val shuffleEnabled: Boolean,
        val repeatMode: Int
    )

    companion object {
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_HISTORY = "history"
        private const val KEY_QUEUE = "queue"
        private const val KEY_INDEX = "queue_index"
        private const val KEY_POSITION = "position_ms"
        private const val KEY_PLAY_WHEN_READY = "play_when_ready"
        private const val KEY_SHUFFLE = "shuffle_enabled"
        private const val KEY_REPEAT = "repeat_mode"
        private const val MAX_HISTORY = 100
    }
}
