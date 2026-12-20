package com.example.playero

import android.content.ContentUris
import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.Player
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val uri: Uri,
    val dateAdded: Long = 0,
    val folder: String = "",
)

object MusicRepository {
    fun load(context: Context): List<Track> {
        val out = ArrayList<Track>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.RELATIVE_PATH,
        )
        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 30000"
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        context.contentResolver.query(collection, projection, selection, null, sort)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val addedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val pathCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val artist = c.getString(artistCol)
                val album = c.getString(albumCol)
                out += Track(
                    id = id,
                    title = c.getString(titleCol) ?: "Sin título",
                    artist = if (artist.isNullOrBlank() || artist == "<unknown>") "Artista desconocido" else artist,
                    album = album ?: "",
                    albumId = c.getLong(albumIdCol),
                    durationMs = c.getLong(durCol),
                    uri = ContentUris.withAppendedId(collection, id),
                    dateAdded = c.getLong(addedCol),
                    folder = (c.getString(pathCol) ?: "").trim('/'),
                )
            }
        }
        return out
    }

    fun albumArtUri(albumId: Long): Uri =
        ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
}

data class EqBand(val index: Int, val freqHz: Int, val level: Int)

data class EqState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val bands: List<EqBand> = emptyList(),
    val minLevel: Int = -1500,
    val maxLevel: Int = 1500,
    val bass: Int = 0,
)

/** Ecualizador de 5 bandas + refuerzo de graves sobre la sesión de audio de ExoPlayer. */
object EqController {
    private var eq: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private val levels = mutableMapOf<Int, Int>()
    private var isOn = false
    private var bassStrength = 0

    private val _state = MutableStateFlow(EqState())
    val state: StateFlow<EqState> = _state.asStateFlow()

    fun attach(sessionId: Int) {
        release()
        if (sessionId == 0) return
        try {
            val e = Equalizer(0, sessionId)
            val b = try { BassBoost(0, sessionId) } catch (_: Throwable) { null }
            eq = e
            bassBoost = b
            levels.forEach { (i, l) ->
                if (i < e.numberOfBands) e.setBandLevel(i.toShort(), l.toShort())
            }
            e.enabled = isOn
            b?.let {
                if (it.strengthSupported) it.setStrength(bassStrength.toShort())
                it.enabled = isOn
            }
            publish()
        } catch (_: Throwable) {
            _state.value = EqState()
        }
    }

    fun release() {
        try { eq?.release() } catch (_: Throwable) {}
        try { bassBoost?.release() } catch (_: Throwable) {}
        eq = null
        bassBoost = null
        _state.value = EqState()
    }

    fun setEnabled(on: Boolean) {
        isOn = on
        eq?.enabled = on
        bassBoost?.enabled = on
        publish()
    }

    fun setBandLevel(index: Int, level: Int) {
        val e = eq ?: return
        levels[index] = level
        e.setBandLevel(index.toShort(), level.toShort())
        publish()
    }

    fun setBass(strength: Int) {
        bassStrength = strength
        bassBoost?.let { if (it.strengthSupported) it.setStrength(strength.toShort()) }
        publish()
    }

    fun reset() {
        levels.clear()
        bassStrength = 0
        eq?.let { e ->
            for (i in 0 until e.numberOfBands) e.setBandLevel(i.toShort(), 0)
        }
        bassBoost?.let { if (it.strengthSupported) it.setStrength(0) }
        publish()
    }

    private fun publish() {
        val e = eq ?: return
        val range = e.bandLevelRange
        val bands = (0 until e.numberOfBands.toInt()).map { i ->
            EqBand(
                index = i,
                freqHz = e.getCenterFreq(i.toShort()) / 1000,
                level = e.getBandLevel(i.toShort()).toInt(),
            )
        }
        _state.value = EqState(
            available = true,
            enabled = isOn,
            bands = bands,
            minLevel = range[0].toInt(),
            maxLevel = range[1].toInt(),
            bass = bassStrength,
        )
    }
}

/** Temporizador de apagado: vive en el proceso del servicio, así sigue funcionando con la app cerrada. */
object SleepTimer {
    private val handler = Handler(Looper.getMainLooper())
    private val _minutes = MutableStateFlow(0)
    val minutes: StateFlow<Int> = _minutes.asStateFlow()
    var player: Player? = null

    private val fire = Runnable {
        player?.pause()
        _minutes.value = 0
    }

    fun set(minutes: Int) {
        handler.removeCallbacks(fire)
        _minutes.value = minutes
        if (minutes > 0) handler.postDelayed(fire, minutes * 60_000L)
    }
}
