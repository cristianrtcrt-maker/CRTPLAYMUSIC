# CRTPLAY — reproductor de música para Android 17 (API 37)

Reproductor local en Kotlin + Jetpack Compose + Media3 (ExoPlayer).

## Funciones
- Biblioteca desde MediaStore con búsqueda y modo aleatorio
- Reproducción en segundo plano con notificación multimedia y controles de pantalla de bloqueo (MediaSession)
- Pantalla "Reproduciendo" con carátula, barra de progreso, shuffle, repetir y temporizador de apagado
- Ecualizador de bandas + refuerzo de graves (android.media.audiofx)
- Tema oscuro, edge-to-edge (obligatorio en Android 15+)
- Carpetas en árbol (carpeta principal → subcarpetas al abrir), con opción de excluir o priorizar carpetas
- Al deslizar la carátula: efecto a elegir en Ajustes (Deslizar, Zoom, Desvanecer, Cubo 3D, Voltear)
- Letra incrustada; si la canción no la tiene, botón para buscarla en el navegador
- La cola de reproducción se restaura al reabrir la app
- Icono de la app y 3 variantes de color (Ajustes)

## Compilar
**Opción A, sin PC (GitHub Actions):** sube esta carpeta a un repositorio de GitHub.
En la pestaña *Actions* → *Build APK* se compila solo; descarga `Playero-debug-apk` y extrae `app-debug.apk`.

**Opción B, Android Studio:** abre la carpeta, deja que sincronice y pulsa *Build > Build APK(s)*.
Por consola (con Gradle 8.14+ instalado): `gradle assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.
(El proyecto no incluye `gradlew`; Android Studio crea el wrapper al sincronizar.)

Requiere JDK 17 y el SDK Platform 37. Si Gradle se queja de versiones, sube AGP / Kotlin / Compose BOM / Media3
a las que sugiera Android Studio (las del proyecto: AGP 8.13.0, Kotlin 2.2.20, Media3 1.8.0).

## Instalar
Copia el APK al móvil, permite "instalar apps desconocidas" y ábrelo. Concede permiso de música y notificaciones.

## Android 17: notas
- `targetSdk 37`: sin restricciones de orientación en pantallas grandes (la UI es adaptable).
- El servicio usa `foregroundServiceType="mediaPlayback"` y se inicia desde un MediaController con la app en primer plano.
- Permiso `READ_MEDIA_AUDIO` (en Android 12 o menos, `READ_EXTERNAL_STORAGE`).

El APK debug está firmado con la clave de depuración. Para publicarlo en Play Store hay que generar uno release firmado con tu keystore.
