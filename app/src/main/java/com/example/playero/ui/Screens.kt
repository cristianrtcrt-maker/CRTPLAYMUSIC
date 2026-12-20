@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.playero.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Size
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.example.playero.COVER_EFFECTS
import com.example.playero.StoreState
import com.example.playero.inFolder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import com.example.playero.AppSettings
import com.example.playero.ICON_DRAWABLES
import com.example.playero.applyIcon
import kotlin.math.roundToInt
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.example.playero.EqController
import com.example.playero.LyricsReader
import com.example.playero.PlayerUi
import com.example.playero.PlayerViewModel
import com.example.playero.Store
import com.example.playero.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

fun formatTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun PlayeroApp(vm: PlayerViewModel, hasPermission: Boolean, onRequestPermission: () -> Unit) {
    val ui by vm.ui.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var showNow by remember { mutableStateOf(false) }
    BackHandler(enabled = showNow) { showNow = false }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                Column {
                    if (ui.current != null) MiniPlayer(ui, vm) { showNow = true }
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            icon = { Icon(Icons.Rounded.LibraryMusic, null) },
                            label = { Text("Biblioteca") },
                        )
                        NavigationBarItem(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            icon = { Icon(Icons.Rounded.Equalizer, null) },
                            label = { Text("Ecualizador") },
                        )
                        NavigationBarItem(
                            selected = tab == 2,
                            onClick = { tab = 2 },
                            icon = { Icon(Icons.Rounded.Settings, null) },
                            label = { Text("Ajustes") },
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad)) {
                when {
                    !hasPermission -> PermissionPrompt(onRequestPermission)
                    tab == 0 -> LibraryScreen(ui, vm, active = !showNow)
                    tab == 1 -> EqualizerScreen()
                    else -> SettingsScreen(ui)
                }
            }
        }

        AnimatedVisibility(
            visible = showNow && ui.current != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            NowPlayingScreen(ui, vm) { showNow = false }
        }
    }
}

@Composable
fun PermissionPrompt(onRequest: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.MusicNote, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(
            "CRTPLAY necesita acceso a tu música para mostrar y reproducir tus canciones.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRequest) { Text("Conceder permiso") }
    }
}

/** Caché de carátulas (≈32 MB): al cambiar de canción la carátula aparece sin parpadeo. */
private val artCache = object : android.util.LruCache<String, ImageBitmap>(32 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

@Composable
fun rememberArt(track: Track?, sizePx: Int): ImageBitmap? {
    val ctx = LocalContext.current
    val key = "${track?.id}:$sizePx"
    val bmp by produceState<ImageBitmap?>(artCache.get(key), track?.id, sizePx) {
        value = if (track == null) null else artCache.get(key) ?: withContext(Dispatchers.IO) {
            try {
                ctx.contentResolver.loadThumbnail(track.uri, Size(sizePx, sizePx), null).asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }?.also { artCache.put(key, it) }
    }
    return bmp
}

@Composable
fun Artwork(track: Track?, modifier: Modifier, sizePx: Int = 512) {
    val b = rememberArt(track, sizePx)
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF26262B)),
        contentAlignment = Alignment.Center,
    ) {
        if (b != null) {
            Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.MusicNote, null, tint = Color(0xFF6B6B75))
        }
    }
}

@Composable
fun NameDialog(title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Nombre") },
            )
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onConfirm(name.trim()) }) { Text("Crear") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun AddToPlaylistDialog(track: Track, onDismiss: () -> Unit) {
    val store by Store.state.collectAsState()
    val ctx = LocalContext.current
    var creating by remember { mutableStateOf(false) }
    // Atrás dentro de Carpetas sube un nivel (no mientras está abierta la pantalla Reproduciendo).
    BackHandler(enabled = active && section == 5 && folderPath.isNotEmpty() && query.isBlank()) {
        folderPath = folderPath.substringBeforeLast('/', "")
    }

    if (creating) {
        NameDialog("Nueva lista", onDismiss = { creating = false }) { name ->
            val p = Store.createPlaylist(name)
            Store.addToPlaylist(p.id, track.id)
            Toast.makeText(ctx, "Añadida a ${p.name}", Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Añadir a lista") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton(onClick = { creating = true }) { Text("+ Nueva lista") }
                    store.playlists.forEach { p ->
                        TextButton(onClick = {
                            Store.addToPlaylist(p.id, track.id)
                            Toast.makeText(ctx, "Añadida a ${p.name}", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }) { Text("${p.name} (${p.trackIds.size})") }
                    }
                }
            },
        )
    }
}

private val Sections = listOf(
    0 to "Todas", 5 to "Carpetas", 1 to "Favoritos",
    2 to "Mejor puntuadas", 3 to "Recientes", 4 to "Listas",
)

@Composable
fun LibraryScreen(ui: PlayerUi, vm: PlayerViewModel, active: Boolean = true) {
    val store by Store.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var section by remember { mutableIntStateOf(0) }
    var openId by remember { mutableStateOf<String?>(null) }
    var folderPath by remember { mutableStateOf("") } // "" = carpeta principal
    var creating by remember { mutableStateOf(false) }
    val openPl = store.playlists.firstOrNull { it.id == openId }

    val base = remember(ui.tracks, store, section, openPl, folderPath) {
        when (section) {
            1 -> ui.tracks.filter { it.id in store.favorites }
            2 -> ui.tracks
                .filter { (store.ratings[it.id] ?: 0) > 0 }
                .sortedByDescending { store.ratings[it.id] ?: 0 }
            3 -> ui.tracks.sortedByDescending { it.dateAdded }.take(100)
            5 -> ui.tracks.filter { inFolder(it.folder, folderPath) } // solo se usa al buscar
            4 -> {
                val byId = ui.tracks.associateBy { it.id }
                openPl?.trackIds?.mapNotNull { byId[it] } ?: emptyList()
            }
            else -> ui.tracks
        }
    }
    val list = remember(base, query) {
        if (query.isBlank()) base
        else base.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }
    }

    if (creating) {
        NameDialog("Nueva lista", onDismiss = { creating = false }) { name ->
            Store.createPlaylist(name)
            creating = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Buscar canciones, artistas, álbumes") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Sections.forEach { (id, label) ->
                FilterChip(
                    selected = section == id,
                    onClick = { section = id; openId = null; folderPath = "" },
                    label = { Text(label) },
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        if (section == 5 && query.isBlank()) {
            FolderBrowser(ui, vm, store, folderPath) { folderPath = it }
        } else if (section == 4 && openPl == null) {
            // Lista de listas de reproducción
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${store.playlists.size} listas",
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { creating = true }) { Text("+ Nueva lista") }
            }
            if (store.playlists.isEmpty()) {
                EmptyText("Aún no tienes listas. Crea una o añade canciones desde la pantalla de reproducción.")
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(store.playlists, key = { it.id }) { p ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { openId = p.id }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.LibraryMusic, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                                Text(p.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${p.trackIds.size} canciones",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { Store.deletePlaylist(p.id) }) {
                                Icon(Icons.Rounded.Delete, "Eliminar lista")
                            }
                        }
                    }
                }
            }
        } else {
            if (openPl != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { openId = null }) { Text("← Listas") }
                    Text(openPl.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (list.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${list.size} canciones",
                        Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { vm.play(list, Random.nextInt(list.size), shuffle = true) }) {
                        Icon(Icons.Rounded.Shuffle, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Aleatorio")
                    }
                }
            }
            if (list.isEmpty()) {
                EmptyText(
                    when (section) {
                        1 -> "Aún no tienes favoritos. Toca el corazón en la pantalla de reproducción."
                        2 -> "Aún no has valorado canciones. Usa las estrellas en la pantalla de reproducción."
                        4 -> "Esta lista está vacía."
                        else -> "No se encontraron canciones"
                    }
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(list, key = { _, t -> t.id }) { i, t ->
                        TrackRow(
                            t = t,
                            selected = t.id == ui.current?.id,
                            favorite = t.id in store.favorites,
                            rating = store.ratings[t.id] ?: 0,
                            onClick = { vm.play(list, i) },
                            trailing = if (openPl != null) {
                                {
                                    IconButton(onClick = { Store.removeFromPlaylist(openPl.id, t.id) }) {
                                        Icon(Icons.Rounded.Close, "Quitar de la lista")
                                    }
                                }
                            } else null,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyText(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun TrackRow(
    t: Track,
    selected: Boolean,
    favorite: Boolean,
    rating: Int,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(t, Modifier.size(52.dp), 128)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                t.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                t.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (favorite) {
            Icon(Icons.Rounded.Favorite, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(6.dp))
        }
        if (rating > 0) {
            Text("★$rating", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(6.dp))
        }
        Text(
            formatTime(t.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        trailing?.invoke()
    }
}

@Composable
fun MiniPlayer(ui: PlayerUi, vm: PlayerViewModel, onClick: () -> Unit) {
    val t = ui.current ?: return
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column {
            LinearProgressIndicator(
                progress = { if (ui.durationMs > 0) (ui.positionMs.toFloat() / ui.durationMs).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(t, Modifier.size(44.dp), 128)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(
                        t.artist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = vm::togglePlay) {
                    Icon(if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Reproducir o pausar")
                }
                IconButton(onClick = vm::next) { Icon(Icons.Rounded.SkipNext, "Siguiente") }
            }
        }
    }
}

@Composable
fun NowPlayingScreen(ui: PlayerUi, vm: PlayerViewModel, onClose: () -> Unit) {
    val t = ui.current ?: return
    val store by Store.state.collectAsState()
    val ctx = LocalContext.current
    var drag by remember { mutableStateOf<Float?>(null) }
    var menu by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showPlaylists by remember { mutableStateOf(false) }
    val settings by AppSettings.state.collectAsState()
    val frac = if (ui.durationMs > 0) (ui.positionMs.toFloat() / ui.durationMs).coerceIn(0f, 1f) else 0f
    val primary = MaterialTheme.colorScheme.primary
    val rating = store.ratings[t.id] ?: 0
    val isFav = t.id in store.favorites
    val bg = rememberArt(t, 256)

    // null = cargando, "" = sin letra
    val lyrics by produceState<String?>(null, t.id, showLyrics) {
        value = null
        if (showLyrics) {
            value = withContext(Dispatchers.IO) { LyricsReader.read(ctx, t.uri) } ?: ""
        }
    }

    if (showPlaylists) AddToPlaylistDialog(t) { showPlaylists = false }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        // Fondo: la carátula desenfocada
        if (bg != null) {
            Image(
                bitmap = bg,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = 1.3f; scaleY = 1.3f }
                    .blur(40.dp),
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0x80000000), Color(0xD90E0E10)))
            )
        )

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Cerrar", Modifier.size(32.dp)) }
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(
                            Icons.Rounded.Bedtime,
                            "Temporizador",
                            tint = if (ui.sleepMinutes > 0) primary else LocalContentColor.current,
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        listOf(0, 15, 30, 60).forEach { m ->
                            DropdownMenuItem(
                                text = { Text(if (m == 0) "Sin temporizador" else "Apagar en $m min") },
                                onClick = { vm.setSleepTimer(m); menu = false },
                            )
                        }
                    }
                }
            }

            // Valoración
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 1..5) {
                    Icon(
                        if (i <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Valorar con $i",
                        tint = if (i <= rating) primary else LocalContentColor.current,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { Store.setRating(t.id, if (rating == i) 0 else i) }
                            .padding(6.dp),
                    )
                }
            }

            // Carátula o letra
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (showLyrics) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x66000000))
                            .padding(16.dp),
                    ) {
                        val l = lyrics
                        val text = if (l == null) "Cargando letra…"
                        else if (l.isEmpty()) "Esta canción no tiene letra incrustada en el archivo.\nPuedes buscarla en el navegador."
                        else l
                        Text(
                            text,
                            Modifier.weight(1f).verticalScroll(rememberScrollState()).fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge,
                            lineHeight = 26.sp,
                        )
                        TextButton(
                            onClick = { searchLyricsOnWeb(ctx, t) },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(
                                "Buscar letra en el navegador",
                                color = if (l != null && l.isEmpty()) primary else LocalContentColor.current,
                            )
                        }
                    }
                } else {
                    CoverSwiper(
                        cur = t,
                        prev = ui.prev,
                        next = ui.next,
                        effect = settings.effect,
                        onNext = vm::skipNext,
                        onPrev = vm::skipPrevious,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Text(
                t.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(t.artist, t.album).filter { it.isNotBlank() }.joinToString(" · "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Favorito, lista de reproducción, letra
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { Store.toggleFavorite(t.id) }) {
                    Icon(
                        if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "Favorito",
                        tint = if (isFav) primary else LocalContentColor.current,
                    )
                }
                IconButton(onClick = { showPlaylists = true }) {
                    Icon(Icons.Rounded.PlaylistAdd, "Añadir a lista")
                }
                TextButton(onClick = { showLyrics = !showLyrics }) {
                    Text(
                        if (showLyrics) "Carátula" else "Letra",
                        color = if (showLyrics) primary else LocalContentColor.current,
                    )
                }
            }

            Slider(
                value = drag ?: frac,
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    drag?.let { vm.seekTo((it * ui.durationMs).toLong()) }
                    drag = null
                },
            )
            Row(Modifier.fillMaxWidth()) {
                Text(
                    formatTime(((drag ?: frac) * ui.durationMs).toLong()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    formatTime(ui.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::toggleShuffle) {
                    Icon(Icons.Rounded.Shuffle, "Aleatorio", tint = if (ui.shuffle) primary else LocalContentColor.current)
                }
                IconButton(onClick = vm::previous, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Anterior", Modifier.size(36.dp))
                }
                FilledIconButton(onClick = vm::togglePlay, modifier = Modifier.size(72.dp)) {
                    Icon(
                        if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Reproducir o pausar",
                        Modifier.size(40.dp),
                    )
                }
                IconButton(onClick = vm::next, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Siguiente", Modifier.size(36.dp))
                }
                IconButton(onClick = vm::cycleRepeat) {
                    Icon(
                        if (ui.repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "Repetir",
                        tint = if (ui.repeat != Player.REPEAT_MODE_OFF) primary else LocalContentColor.current,
                    )
                }
            }
        }
    }
}

/** Abre el navegador buscando la letra de la canción. */
fun searchLyricsOnWeb(ctx: Context, t: Track) {
    val q = listOfNotNull(
        t.artist.takeIf { it.isNotBlank() && it != "Artista desconocido" },
        t.title,
        "letra",
    ).joinToString(" ")
    try {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        Toast.makeText(ctx, "No se encontró un navegador", Toast.LENGTH_SHORT).show()
    }
}

private class SwipeFlags {
    var swiped = false
    var first = true
}

/**
 * Carátula arrastrable. Muestra la anterior, la actual y la siguiente según el dedo, con el efecto elegido
 * en Ajustes (COVER_EFFECTS). Al soltar, termina el movimiento con un resorte y salta a la canción.
 */
@Composable
fun CoverSwiper(
    cur: Track,
    prev: Track?,
    next: Track?,
    effect: Int,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val enter = remember { Animatable(1f) }
    val flags = remember { SwipeFlags() }
    var widthPx by remember { mutableFloatStateOf(1f) }
    var busy by remember { mutableStateOf(false) }
    var owner by remember { mutableLongStateOf(-1L) } // canción a la que pertenece el desplazamiento actual
    val curId by rememberUpdatedState(cur.id)
    val hasPrev by rememberUpdatedState(prev != null)
    val hasNext by rememberUpdatedState(next != null)
    val density = LocalDensity.current.density

    // Cambio de canción sin gesto (botones, fin de pista): entrada suave de la nueva carátula.
    LaunchedEffect(cur.id) {
        if (flags.first) flags.first = false
        else if (flags.swiped) flags.swiped = false
        else {
            enter.snapTo(0f)
            enter.animateTo(1f, tween(320))
        }
    }

    // Progreso del gesto en [-1, 1]; se ignora si ya cambió la canción (así no hay parpadeos).
    val progress = { if (owner == curId) (offset.value / widthPx).coerceIn(-1f, 1f) else 0f }

    fun settle(velocity: Float) {
        if (busy) return
        val w = widthPx
        val o = offset.value
        var dir = if (o < -w * 0.22f || velocity < -900f) -1 else if (o > w * 0.22f || velocity > 900f) 1 else 0
        if ((dir == -1 && !hasNext) || (dir == 1 && !hasPrev)) dir = 0
        scope.launch {
            busy = true
            try {
                if (dir == 0) {
                    offset.animateTo(
                        0f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                        initialVelocity = velocity,
                    )
                } else {
                    val startId = curId
                    offset.animateTo(
                        dir * w,
                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f),
                        initialVelocity = velocity,
                    )
                    flags.swiped = true
                    if (dir < 0) onNext() else onPrev()
                    val changed = withTimeoutOrNull(800) { snapshotFlow { curId }.first { it != startId } }
                    if (changed == null) {
                        flags.swiped = false
                        offset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                    } else {
                        offset.snapTo(0f)
                    }
                }
            } finally {
                busy = false
            }
        }
    }

    Box(
        modifier
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { dx ->
                    if (!busy) scope.launch {
                        if (owner != curId) {
                            owner = curId
                            offset.snapTo(0f)
                        }
                        val w = widthPx
                        // Con resistencia si no hay canción en ese lado.
                        val lo = if (hasNext) -w else -w * 0.12f
                        val hi = if (hasPrev) w else w * 0.12f
                        offset.snapTo((offset.value + dx).coerceIn(lo, hi))
                    }
                },
                onDragStarted = { owner = curId },
                onDragStopped = { v -> settle(v) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val size = Modifier.fillMaxHeight().aspectRatio(1f)
        // Orden de dibujo: entrantes debajo, la actual arriba.
        if (next != null) {
            Artwork(next, size.coverLayer(effect, 1, density, progress, { widthPx }, { 1f }), 1024)
        }
        if (prev != null) {
            Artwork(prev, size.coverLayer(effect, 2, density, progress, { widthPx }, { 1f }), 1024)
        }
        Artwork(cur, size.coverLayer(effect, 0, density, progress, { widthPx }, { enter.value }), 1024)
    }
}

/**
 * Transformación de una carátula según el efecto. `role`: 0 actual, 1 siguiente, 2 anterior.
 * q = posición de esa carátula: 0 centrada, -1 fuera por la izquierda, 1 fuera por la derecha.
 */
private fun Modifier.coverLayer(
    effect: Int,
    role: Int,
    density: Float,
    progress: () -> Float,
    width: () -> Float,
    enter: () -> Float,
): Modifier = graphicsLayer {
    val p = progress()
    val q = when (role) {
        0 -> p
        1 -> p + 1f
        else -> p - 1f
    }
    val a = abs(q)
    val w = width()
    if (a >= 1f) {
        alpha = 0f
        return@graphicsLayer
    }
    val entering = role != 0
    when (effect) {
        1 -> { // Zoom: la actual crece y se desvanece, la nueva aparece desde pequeña
            val sc = if (entering) 0.65f + 0.35f * (1f - a) else 1f + 0.45f * a
            scaleX = sc
            scaleY = sc
            alpha = 1f - a
        }
        2 -> { // Desvanecer, con un leve desplazamiento
            translationX = q * w * 0.15f
            alpha = 1f - a
        }
        3 -> { // Cubo 3D
            translationX = q * w
            transformOrigin = TransformOrigin(if (q < 0f) 1f else 0f, 0.5f)
            rotationY = 90f * q
            cameraDistance = 14f * density
        }
        4 -> { // Voltear como una tarjeta
            rotationY = 180f * q
            cameraDistance = 16f * density
            alpha = if (a < 0.5f) 1f else 0f
        }
        else -> { // Deslizar, con un poco de escala
            translationX = q * w
            val sc = 1f - 0.08f * a
            scaleX = sc
            scaleY = sc
            alpha = 1f - 0.25f * a
        }
    }
    if (role == 0) {
        val e = enter()
        if (e < 1f) {
            alpha *= e
            val es = 0.9f + 0.1f * e
            scaleX *= es
            scaleY *= es
        }
    }
}

@Composable
fun EqualizerScreen() {
    val s by EqController.state.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Ecualizador", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        if (!s.available) {
            Text("Reproduce una canción para activar el ecualizador.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Activado", Modifier.weight(1f))
            Switch(checked = s.enabled, onCheckedChange = EqController::setEnabled)
        }
        Spacer(Modifier.height(8.dp))
        s.bands.forEach { b ->
            val label = if (b.freqHz >= 1000) "${b.freqHz / 1000} kHz" else "${b.freqHz} Hz"
            Row {
                Text(label, Modifier.weight(1f))
                Text("%.1f dB".format(b.level / 100f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(
                value = b.level.toFloat(),
                onValueChange = { EqController.setBandLevel(b.index, it.toInt()) },
                valueRange = s.minLevel.toFloat()..s.maxLevel.toFloat(),
                enabled = s.enabled,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("Refuerzo de graves")
        Slider(
            value = s.bass.toFloat(),
            onValueChange = { EqController.setBass(it.toInt()) },
            valueRange = 0f..1000f,
            enabled = s.enabled,
        )
        TextButton(onClick = EqController::reset) { Text("Restablecer") }
    }
}

fun folderName(path: String): String {
    val p = path.trimEnd('/')
    return if (p.isEmpty()) "Raíz" else p.substringAfterLast('/')
}

/** Carpetas en árbol: arriba la principal; al abrir una se muestran sus subcarpetas y canciones. */
@Composable
fun FolderBrowser(ui: PlayerUi, vm: PlayerViewModel, store: StoreState, path: String, onPath: (String) -> Unit) {
    val s by AppSettings.state.collectAsState()
    val ctx = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.onSurfaceVariant

    fun related(p: String) = s.priority.any { it == p || it.startsWith("$p/") || p.startsWith("$it/") }

    class Sub(val name: String, val path: String, val count: Int)

    val data = remember(ui.tracks, path, s.priority) {
        val prefix = if (path.isEmpty()) "" else "$path/"
        val counts = LinkedHashMap<String, Int>()
        val direct = ArrayList<Track>()
        val all = ArrayList<Track>()
        for (t in ui.tracks) {
            if (!inFolder(t.folder, path)) continue
            all += t
            if (t.folder == path) direct += t
            else {
                val child = t.folder.removePrefix(prefix).substringBefore('/')
                counts[child] = (counts[child] ?: 0) + 1
            }
        }
        val subs = counts.map { (n, c) -> Sub(n, prefix + n, c) }
            .sortedWith(compareBy({ if (related(it.path)) 0 else 1 }, { it.name.lowercase() }))
        Triple(subs, direct, all)
    }
    val (subs, direct, all) = data

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (path.isNotEmpty()) {
                TextButton(onClick = { onPath(path.substringBeforeLast('/', "")) }) { Text("← Atrás") }
                Text(path, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            } else {
                Text(
                    "  Carpetas principales",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                )
            }
            if (all.isNotEmpty()) {
                TextButton(onClick = { vm.play(all, Random.nextInt(all.size), shuffle = true) }) {
                    Icon(Icons.Rounded.Shuffle, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Aleatorio (${all.size})")
                }
            }
        }
        if (subs.isEmpty() && direct.isEmpty()) {
            EmptyText("No se encontraron carpetas")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(subs, key = { it.path }) { f ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPath(f.path) }.padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Folder, null, tint = primary)
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                        Text(f.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${f.count} canciones",
                            style = MaterialTheme.typography.bodySmall,
                            color = dim,
                        )
                    }
                    IconButton(onClick = { AppSettings.togglePriority(f.path) }) {
                        Icon(
                            Icons.Rounded.PushPin,
                            "Priorizar carpeta",
                            tint = if (f.path in s.priority) primary else dim,
                        )
                    }
                    IconButton(onClick = {
                        AppSettings.toggleExcluded(f.path)
                        Toast.makeText(ctx, "Carpeta excluida. Puedes restaurarla en Ajustes.", Toast.LENGTH_SHORT).show()
                    }) { Icon(Icons.Rounded.VisibilityOff, "Excluir carpeta", tint = dim) }
                }
            }
            itemsIndexed(direct, key = { _, t -> t.id }) { i, t ->
                TrackRow(
                    t = t,
                    selected = t.id == ui.current?.id,
                    favorite = t.id in store.favorites,
                    rating = store.ratings[t.id] ?: 0,
                    onClick = { vm.play(direct, i) },
                )
            }
        }
    }
}

private val ColorPresets = listOf(
    0xFFFF6A3D, 0xFFFF3B6B, 0xFFFFB000, 0xFFFFE14D, 0xFF39FF88,
    0xFF2DD4BF, 0xFF4DA3FF, 0xFFB07CFF, 0xFFFFFFFF, 0xFFECECEF,
)

@Composable
fun ColorPicker(color: Int, onChange: (Int) -> Unit) {
    val r = (color shr 16) and 0xFF
    val g = (color shr 8) and 0xFF
    val b = color and 0xFF
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColorPresets.forEach { p ->
            val argb = p.toInt()
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(p))
                    .border(if (argb == color) 3.dp else 1.dp, if (argb == color) Color.White else Color(0xFF55555C), CircleShape)
                    .clickable { onChange(argb) },
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(Color(color)))
        Spacer(Modifier.size(8.dp))
        Text("#%06X".format(color and 0xFFFFFF), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    listOf(Triple("R", r, Color(0xFFFF5555)), Triple("G", g, Color(0xFF55DD66)), Triple("B", b, Color(0xFF5599FF)))
        .forEachIndexed { idx, (label, value, tint) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.size(20.dp))
                Slider(
                    value = value.toFloat(),
                    onValueChange = {
                        val v = it.toInt()
                        val nr = if (idx == 0) v else r
                        val ng = if (idx == 1) v else g
                        val nb = if (idx == 2) v else b
                        onChange(android.graphics.Color.rgb(nr, ng, nb))
                    },
                    valueRange = 0f..255f,
                    colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint),
                )
            }
        }
}

@Composable
fun SettingsScreen(ui: PlayerUi) {
    val s by AppSettings.state.collectAsState()
    val ctx = LocalContext.current
    var showFolders by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Ajustes", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text("Color de botones y barra de reproducción", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ColorPicker(s.accent) { AppSettings.setAccent(it) }
        Spacer(Modifier.height(20.dp))
        Text("Color del texto y la letra", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        ColorPicker(s.text) { AppSettings.setText(it) }
        TextButton(onClick = AppSettings::resetColors) { Text("Restablecer colores") }
        Spacer(Modifier.height(20.dp))
        Text("Icono de la app", fontWeight = FontWeight.SemiBold)
        Text(
            "Puede tardar unos segundos en cambiar en la pantalla de inicio.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ICON_DRAWABLES.forEachIndexed { i, res ->
                Image(
                    painterResource(res),
                    contentDescription = "Icono ${i + 1}",
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(if (s.icon == i) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .clickable {
                            AppSettings.setIcon(i)
                            applyIcon(ctx, i)
                        },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Efecto al cambiar de canción", fontWeight = FontWeight.SemiBold)
        Text(
            "Se ve al deslizar la carátula en la pantalla Reproduciendo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            COVER_EFFECTS.forEachIndexed { i, name ->
                FilterChip(
                    selected = s.effect == i,
                    onClick = { AppSettings.setEffect(i) },
                    label = { Text(name) },
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Text("Carpetas", fontWeight = FontWeight.SemiBold)
        Text(
            "Excluir oculta la carpeta (y sus subcarpetas) de la biblioteca. Priorizar la muestra primero.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${s.excluded.size} excluidas · ${s.priority.size} prioritarias",
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
            )
            if (s.excluded.isNotEmpty() || s.priority.isNotEmpty()) {
                TextButton(onClick = AppSettings::clearFolders) { Text("Quitar todo") }
            }
            TextButton(onClick = { showFolders = !showFolders }) {
                Text(if (showFolders) "Ocultar lista" else "Administrar")
            }
        }
        if (showFolders) {
            if (ui.allFolders.isEmpty()) {
                Text("No hay carpetas con música.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ui.allFolders.forEach { f ->
                val direct = f.path in s.excluded
                val inherited = !direct && s.excluded.any { f.path.startsWith("$it/") }
                val off = direct || inherited
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text(
                            f.path.ifEmpty { "Raíz" },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = if (off) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "${f.count} canciones" + if (inherited) " · excluida por una carpeta superior" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { AppSettings.togglePriority(f.path) }) {
                        Icon(
                            Icons.Rounded.PushPin,
                            "Priorizar",
                            tint = if (f.path in s.priority) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { AppSettings.toggleExcluded(f.path) }) {
                        Icon(
                            if (direct) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            if (direct) "Volver a incluir" else "Excluir",
                            tint = if (direct) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        val version = remember {
            try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (_: Exception) { null }
        }
        Text(
            "CRTPLAY ${version ?: ""}".trim(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
