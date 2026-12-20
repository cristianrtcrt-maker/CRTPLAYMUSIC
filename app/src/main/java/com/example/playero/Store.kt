package com.example.playero

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Playlist(val id: String, val name: String, val trackIds: List<Long>)

data class StoreState(
    val favorites: Set<Long> = emptySet(),
    val ratings: Map<Long, Int> = emptyMap(),
    val playlists: List<Playlist> = emptyList(),
)

/** Favoritos, valoraciones y listas de reproducción, guardados en el teléfono. */
object Store {
    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(StoreState())
    val state: StateFlow<StoreState> = _state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("playero_store", Context.MODE_PRIVATE)
        _state.value = load()
    }

    private fun load(): StoreState = try {
        val o = JSONObject(prefs?.getString("data", "{}") ?: "{}")
        val fav = o.optJSONArray("fav")?.let { a ->
            (0 until a.length()).map { a.getLong(it) }.toSet()
        } ?: emptySet()
        val rat = o.optJSONObject("rat")?.let { r ->
            r.keys().asSequence().associate { k -> k.toLong() to r.getInt(k) }
        } ?: emptyMap()
        val pls = o.optJSONArray("pl")?.let { a ->
            (0 until a.length()).map { i ->
                val p = a.getJSONObject(i)
                val t = p.getJSONArray("t")
                Playlist(p.getString("id"), p.getString("n"), (0 until t.length()).map { t.getLong(it) })
            }
        } ?: emptyList()
        StoreState(fav, rat, pls)
    } catch (_: Exception) {
        StoreState()
    }

    private fun save(s: StoreState) {
        val o = JSONObject()
        o.put("fav", JSONArray(s.favorites.toList()))
        val r = JSONObject()
        s.ratings.forEach { (k, v) -> r.put(k.toString(), v) }
        o.put("rat", r)
        val pl = JSONArray()
        s.playlists.forEach { p ->
            pl.put(
                JSONObject()
                    .put("id", p.id)
                    .put("n", p.name)
                    .put("t", JSONArray(p.trackIds))
            )
        }
        o.put("pl", pl)
        prefs?.edit()?.putString("data", o.toString())?.apply()
    }

    private fun change(f: (StoreState) -> StoreState) {
        _state.update(f)
        save(_state.value)
    }

    fun toggleFavorite(id: Long) = change { s ->
        s.copy(favorites = if (id in s.favorites) s.favorites - id else s.favorites + id)
    }

    fun setRating(id: Long, stars: Int) = change { s ->
        s.copy(ratings = if (stars <= 0) s.ratings - id else s.ratings + (id to stars))
    }

    fun createPlaylist(name: String): Playlist {
        val p = Playlist(UUID.randomUUID().toString(), name, emptyList())
        change { it.copy(playlists = it.playlists + p) }
        return p
    }

    fun addToPlaylist(playlistId: String, trackId: Long) = change { s ->
        s.copy(
            playlists = s.playlists.map {
                if (it.id == playlistId && trackId !in it.trackIds) it.copy(trackIds = it.trackIds + trackId) else it
            }
        )
    }

    fun removeFromPlaylist(playlistId: String, trackId: Long) = change { s ->
        s.copy(
            playlists = s.playlists.map {
                if (it.id == playlistId) it.copy(trackIds = it.trackIds - trackId) else it
            }
        )
    }

    fun deletePlaylist(playlistId: String) = change { s ->
        s.copy(playlists = s.playlists.filter { it.id != playlistId })
    }
}
