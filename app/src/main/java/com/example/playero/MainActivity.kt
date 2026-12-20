package com.example.playero

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import android.util.Log
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import java.io.File
import androidx.core.content.ContextCompat
import com.example.playero.ui.PlayeroApp
import com.example.playero.ui.PlayeroTheme

class MainActivity : ComponentActivity() {

    private val vm: PlayerViewModel by viewModels()
    private var granted by mutableStateOf(false)

    private val launcher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            granted = hasAudioPermission()
            if (granted) vm.loadLibrary()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        AppSettings.init(applicationContext)
        enableEdgeToEdge() // Obligatorio en Android 15+ al apuntar a SDK 35+
        // Guarda el error si la app se cierra, para mostrarlo al volver a abrirla.
        val crashFile = File(filesDir, "crash.txt")
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { crashFile.writeText(Log.getStackTraceString(e)) } catch (_: Throwable) {}
            previous?.uncaughtException(t, e)
        }
        val lastCrash = if (crashFile.exists()) crashFile.readText().take(3000) else null

        granted = hasAudioPermission()
        if (!granted) requestPermissions()
        setContent {
            PlayeroTheme {
                var crash by remember { mutableStateOf(lastCrash) }
                PlayeroApp(vm = vm, hasPermission = granted, onRequestPermission = ::requestPermissions)
                crash?.let { text ->
                    AlertDialog(
                        onDismissRequest = { crashFile.delete(); crash = null },
                        confirmButton = {
                            TextButton(onClick = { crashFile.delete(); crash = null }) { Text("Cerrar") }
                        },
                        title = { Text("La app se cerró por un error") },
                        text = {
                            SelectionContainer {
                                Text(text, fontSize = 10.sp, modifier = Modifier.verticalScroll(rememberScrollState()))
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        granted = hasAudioPermission()
        if (granted) vm.loadLibrary() // refresca la biblioteca al volver a la app
    }

    private fun audioPermission() =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private fun hasAudioPermission() =
        ContextCompat.checkSelfPermission(this, audioPermission()) == PackageManager.PERMISSION_GRANTED

    private fun requestPermissions() {
        val perms = mutableListOf(audioPermission())
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        launcher.launch(perms.toTypedArray())
    }
}
