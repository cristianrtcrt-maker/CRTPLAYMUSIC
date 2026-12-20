package com.example.playero

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

const val DEFAULT_ACCENT: Int = 0xFFFF6A3D.toInt()
const val DEFAULT_TEXT: Int = 0xFFECECEF.toInt()

data class SettingsState(
    val accent: Int = DEFAULT_ACCENT,
    val text: Int = DEFAULT_TEXT,
    val icon: Int = 0,
    /** Efecto al cambiar de canción deslizando la carátula (índice en COVER_EFFECTS). */
    val effect: Int = 0,
    /** Carpetas (y sus subcarpetas) que se ocultan de la biblioteca. */
    val excluded: Set<String> = emptySet(),
    /** Carpetas (y sus subcarpetas) que aparecen primero. */
    val priority: Set<String> = emptySet(),
)

val COVER_EFFECTS = listOf("Deslizar", "Zoom", "Desvanecer", "Cubo 3D", "Voltear")

/** `folder` pertenece a `path` (o es `path`). Las rutas van sin barras al inicio/final; "" = raíz. */
fun inFolder(folder: String, path: String) =
    path.isEmpty() || folder == path || folder.startsWith("$path/")


/** Nombres de los alias de actividad declarados en el manifest (uno por icono). */
val ICON_ALIASES = listOf("IconCrt", "IconGreen", "IconAmber", "IconBlue")
/** Vistas previas (PNG) para Ajustes; los iconos reales son adaptativos en mipmap-anydpi. */
val ICON_DRAWABLES = listOf(
    R.drawable.ic_preview_crt,
    R.drawable.ic_preview_green,
    R.drawable.ic_preview_amber,
    R.drawable.ic_preview_blue,
)

fun applyIcon(context: Context, index: Int) {
    try {
        val pm = context.packageManager
        fun component(i: Int) = ComponentName(context.packageName, "com.example.playero.${ICON_ALIASES[i]}")
        // Primero activa el nuevo, luego desactiva los demás.
        pm.setComponentEnabledSetting(
            component(index),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        ICON_ALIASES.indices.filter { it != index }.forEach { i ->
            pm.setComponentEnabledSetting(
                component(i),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    } catch (_: Throwable) {
    }
}

object AppSettings {
    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("playero_settings", Context.MODE_PRIVATE)
        prefs = p
        _state.value = SettingsState(
            accent = p.getInt("accent", DEFAULT_ACCENT),
            text = p.getInt("text", DEFAULT_TEXT),
            icon = p.getInt("icon", 0),
            effect = p.getInt("effect", 0).coerceIn(0, COVER_EFFECTS.size - 1),
            excluded = p.getStringSet("excluded", emptySet())?.toSet() ?: emptySet(),
            priority = p.getStringSet("priority", emptySet())?.toSet() ?: emptySet(),
        )
    }

    private fun change(f: (SettingsState) -> SettingsState) {
        _state.update(f)
        val s = _state.value
        prefs?.edit()
            ?.putInt("accent", s.accent)
            ?.putInt("text", s.text)
            ?.putInt("icon", s.icon)
            ?.putInt("effect", s.effect)
            ?.putStringSet("excluded", HashSet(s.excluded))
            ?.putStringSet("priority", HashSet(s.priority))
            ?.apply()
    }

    fun setAccent(c: Int) = change { it.copy(accent = c) }
    fun setText(c: Int) = change { it.copy(text = c) }
    fun setIcon(i: Int) = change { it.copy(icon = i) }
    fun setEffect(i: Int) = change { it.copy(effect = i) }
    fun toggleExcluded(path: String) = change {
        it.copy(excluded = if (path in it.excluded) it.excluded - path else it.excluded + path)
    }
    fun togglePriority(path: String) = change {
        it.copy(priority = if (path in it.priority) it.priority - path else it.priority + path)
    }
    fun clearFolders() = change { it.copy(excluded = emptySet(), priority = emptySet()) }
    fun resetColors() = change { it.copy(accent = DEFAULT_ACCENT, text = DEFAULT_TEXT) }
}
