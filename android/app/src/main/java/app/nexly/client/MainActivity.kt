package app.nexly.client

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.view.WindowCompat
import android.view.WindowManager
import app.nexly.client.theme.NexlyTheme
import app.nexly.client.theme.rememberPalette
import app.nexly.client.ui.NexlyApp
import coil.ImageLoader
import coil.compose.setSingletonImageLoaderFactory
import okhttp3.OkHttpClient

class MainActivity : ComponentActivity() {
    private var authIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        authIntent = intent
        try {
            setSingletonImageLoaderFactory { context ->
                val client = OkHttpClient.Builder()
                    .addInterceptor { chain ->
                        chain.proceed(chain.request().newBuilder()
                            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                            .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                            .build())
                    }.build()
                ImageLoader.Builder(context).okHttpClient(client).build()
            }
        } catch (_: Exception) { }
        setContent {
            val model: NexlyViewModel = viewModel()
            LaunchedEffect(authIntent) { model.handleAuth(authIntent) }
            val palette = rememberPalette(model.look)
            LaunchedEffect(palette.dark) {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !palette.dark
                bars.isAppearanceLightNavigationBars = !palette.dark
            }
            LaunchedEffect(model.look.secureScreen) {
                if (model.look.secureScreen) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            NexlyTheme(model.look, palette) { NexlyApp(model, palette) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        authIntent = intent
    }
}
