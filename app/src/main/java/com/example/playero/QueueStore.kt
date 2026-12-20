package com.example.playero

import android.content.Context
import android.content.SharedPreferences

/** Guarda la cola de reproducción para restaurarla si el sistema cierra la app. */
object QueueStore {
    private var prefs: SharedPreferences? = null

    data class Saved(
        val ids: List<Long>,
        val currentId: Long,
        val positionMs: Long,
        val shuffle: Boolean,
        val repeat: Int,
    )

    fun init(context: Context) {
        if (prefs == null) prefs = context.applicationContext.getSharedPreferences("playero_queue", Context.MODE_PRIVATE)
    }

    fun saveQueue(ids: List<Long>) {
        prefs?.edit()?.putString("ids", ids.joinToString(","))?.apply()
    }

    fun saveState(currentId: Long, positionMs: Long, shuffle: Boolean, repeat: Int) {
        prefs?.edit()
            ?.putLong("cur", currentId)
            ?.putLong("pos", positionMs)
            ?.putBoolean("shuffle", shuffle)
            ?.putInt("repeat", repeat)
            ?.apply()
    }

    fun load(): Saved? {
        val p = prefs ?: return null
        val ids = (p.getString("ids", "") ?: "").split(',').mapNotNull { it.toLongOrNull() }
        if (ids.isEmpty()) return null
        return Saved(ids, p.getLong("cur", -1), p.getLong("pos", 0), p.getBoolean("shuffle", false), p.getInt("repeat", 0))
    }
}
