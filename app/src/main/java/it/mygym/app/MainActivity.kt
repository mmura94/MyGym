package it.mygym.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.request.crossfade
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import it.mygym.app.data.WorkoutNotification
import it.mygym.app.ui.MyGymRoot
import it.mygym.app.ui.MyGymTheme
import it.mygym.app.ui.isDark
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // GIF animate degli esercizi (ExerciseDB): decoder nativo da Android 9, altrimenti quello di Coil.
            setSingletonImageLoaderFactory { ctx ->
                ImageLoader.Builder(ctx)
                    .components { if (Build.VERSION.SDK_INT >= 28) add(AnimatedImageDecoder.Factory()) else add(GifDecoder.Factory()) }
                    .crossfade(true)
                    .build()
            }
            val mode by vm.themeMode.collectAsStateWithLifecycle()
            val dark = mode.isDark()
            // Icone della barra di stato chiare o scure in base al tema dell'app, non solo a quello di sistema.
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            MyGymTheme(mode) { MyGymRoot(vm) }
        }
        // La notifica nella schermata di blocco serve solo durante l'allenamento: il permesso si chiede al primo avvio di una seduta.
        lifecycleScope.launch {
            vm.session.collect { s ->
                if (s == null) return@collect
                if (Build.VERSION.SDK_INT >= 33 && !askedNotifications &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    askedNotifications = true
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFICATIONS)
                }
            }
        }
    }

    private var askedNotifications = false

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_NOTIFICATIONS) WorkoutNotification.update(applicationContext, vm.session.value)
    }

    override fun onResume() {
        super.onResume()
        vm.refreshWatch()
        vm.checkUpdates()
    }

    private companion object {
        const val REQ_NOTIFICATIONS = 1
    }
}
