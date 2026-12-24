package com.aura.music.data

import android.content.Context
import com.aura.music.model.AuraPlaylist
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class PlaylistRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("aura_playlists", Context.MODE_PRIVATE)

    @Synchronized fun all(): List<AuraPlaylist> = runCatching {
        val array = JSONArray(prefs.getString(KEY, "[]") ?: "[]")
        buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val ids = o.optJSONArray("trackIds") ?: JSONArray()
                add(AuraPlaylist(o.optString("id"), o.optString("name", "Playlist"),
                    buildList { for (j in 0 until ids.length()) add(ids.optLong(j)) }, o.optLong("createdAt")))
            }
        }
    }.getOrDefault(emptyList())

    @Synchronized fun create(name: String, trackIds: List<Long>): AuraPlaylist {
        val playlist = AuraPlaylist(UUID.randomUUID().toString(), name.trim().ifBlank { "Minha playlist" }, trackIds.distinct())
        save(all() + playlist)
        return playlist
    }

    @Synchronized fun replace(playlist: AuraPlaylist) = save(all().map { if (it.id == playlist.id) playlist else it })
    @Synchronized fun delete(id: String) = save(all().filterNot { it.id == id })
    @Synchronized fun upsertImported(name: String, ids: List<Long>) {
        val normalized = name.trim().ifBlank { "Playlist importada" }
        val existing = all().firstOrNull { it.name.equals(normalized, true) }
        if (existing == null) create(normalized, ids) else replace(existing.copy(trackIds = (existing.trackIds + ids).distinct()))
    }

    private fun save(playlists: List<AuraPlaylist>) {
        val array = JSONArray()
        playlists.forEach { p ->
            val ids = JSONArray(); p.trackIds.forEach { trackId -> ids.put(trackId) }
            array.put(JSONObject().put("id", p.id).put("name", p.name).put("createdAt", p.createdAt).put("trackIds", ids))
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }
    companion object { private const val KEY = "playlists_json" }
}
