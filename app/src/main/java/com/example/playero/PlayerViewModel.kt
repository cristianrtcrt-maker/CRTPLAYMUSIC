package com.example.playero

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerUi(
    val tracks: List<Track> = emptyList(),
    val current: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
    val sleepMinutes: Int = 0,
    /** Canción anterior y siguiente de la cola (para la animación de la carátula). */
    val prev: Track? = null,
    val next: Track? = null,
    /** Todas las carpetas de la biblioteca, incluso las excluidas (para Ajustes). */
    val allFolders: List<FolderInfo> = emptyList(),
)

data class FolderInfo(val path: String, val count: Int)

class PlayerViewModel(private val app: Application) : AndroidViewModel(app) {

    private val _ui = MutableStateFlow(PlayerUi())
    val ui: StateFlow<PlayerUi> = _ui.asStateFlow()

    private var controller: MediaController? = null

    // Biblioteca completa (sin filtrar) y filtrada según carpetas excluidas / prioritarias.
    @Volatile private var allTracks: List<Track> = emptyList()
    @Volatile private var byId: Map<Long, Track> = emptyMap()
    private var restored = false

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
    }

    init {
        QueueStore.init(app)
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)
                sync(c)
                tryRestore()
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(app))

        // Actualiza la barra de progreso mientras suena.
        viewModelScope.launch {
            while (true) {
                delay(500)
                controller?.let { c ->
                    if (c.isPlaying) _ui.update { it.copy(positionMs = c.currentPosition.coerceAtLeast(0)) }
                }
            }
        }
        // Reaplica exclusiones / prioridades cuando cambian en Ajustes.
        viewModelScope.launch(Dispatchers.Default) {
            AppSettings.state.map { it.excluded to it.priority }.distinctUntilChanged().collect { applyFilters() }
        }
        viewModelScope.launch {
            SleepTimer.minutes.collect { m -> _ui.update { it.copy(sleepMinutes = m) } }
        }
    }

    fun loadLibrary() {
        viewModelScope.launch(Dispatchers.IO) {
            val tracks = MusicRepository.load(app)
            allTracks = tracks
            byId = tracks.associateBy { it.id }
            applyFilters()
            withContext(Dispatchers.Main) {
                controller?.let { sync(it) }
                tryRestore()
            }
        }
    }

    @Synchronized
    private fun applyFilters() {
        val s = AppSettings.state.value
        val visible = allTracks.filter { t -> s.excluded.none { inFolder(t.folder, it) } }
        val sorted = if (s.priority.isEmpty()) visible
        else visible.sortedBy { t -> if (s.priority.any { inFolder(t.folder, it) }) 0 else 1 } // orden estable
        val folders = allTracks.groupBy { it.folder }.map { FolderInfo(it.key, it.value.size) }
            .sortedBy { it.path.lowercase() }
        _ui.update { it.copy(tracks = sorted, allFolders = folders) }
    }

    /** Restaura la última cola (sin reproducir) si el servicio arrancó vacío. */
    private fun tryRestore() {
        val c = controller ?: return
        if (restored || byId.isEmpty()) return
        restored = true
        if (c.mediaItemCount > 0) return
        val saved = QueueStore.load() ?: return
        val items = saved.ids.mapNotNull { byId[it] }
        if (items.isEmpty()) return
        val idx = items.indexOfFirst { it.id == saved.currentId }
        c.setMediaItems(items.map(::toItem), idx.coerceAtLeast(0), if (idx >= 0) saved.positionMs else 0L)
        c.shuffleModeEnabled = saved.shuffle
        c.repeatMode = saved.repeat
        c.prepare()
    }

    private fun sync(p: Player) {
        val cur = p.currentMediaItem?.mediaId?.toLongOrNull()?.let { byId[it] }
        fun neighbor(i: Int) =
            if (i == C.INDEX_UNSET || i < 0 || i >= p.mediaItemCount) null
            else byId[p.getMediaItemAt(i).mediaId.toLongOrNull()]
        val prev = neighbor(p.previousMediaItemIndex)
        val next = neighbor(p.nextMediaItemIndex)
        _ui.update {
            it.copy(
                current = cur,
                prev = prev,
                next = next,
                isPlaying = p.isPlaying,
                positionMs = p.currentPosition.coerceAtLeast(0),
                durationMs = if (p.duration == C.TIME_UNSET) cur?.durationMs ?: 0 else p.duration,
                shuffle = p.shuffleModeEnabled,
                repeat = p.repeatMode,
            )
        }
    }

    private fun toItem(t: Track) = MediaItem.Builder()
        .setMediaId(t.id.toString())
        .setUri(t.uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(t.title)
                .setArtist(t.artist)
                .setAlbumTitle(t.album)
                .setArtworkUri(MusicRepository.albumArtUri(t.albumId))
                .build()
        )
        .build()

    fun play(list: List<Track>, index: Int, shuffle: Boolean = false) {
        val c = controller ?: return
        if (list.isEmpty()) return
        // Si la cola ya es esta misma lista, solo salta a la canción (sin recargar todo).
        val same = c.mediaItemCount == list.size &&
            list.indices.all { c.getMediaItemAt(it).mediaId == list[it].id.toString() }
        if (same) {
            c.shuffleModeEnabled = shuffle
            c.seekTo(index, 0L)
        } else {
            c.setMediaItems(list.map(::toItem), index, 0L)
            c.shuffleModeEnabled = shuffle
        }
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }
    /** Salto directo al siguiente / anterior de la cola (sin reiniciar la canción actual). */
    fun skipNext() { controller?.seekToNextMediaItem() }
    fun skipPrevious() { controller?.seekToPreviousMediaItem() }
    fun seekTo(ms: Long) { controller?.seekTo(ms) }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun setSleepTimer(minutes: Int) = SleepTimer.set(minutes)

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        super.onCleared()
    }
}
