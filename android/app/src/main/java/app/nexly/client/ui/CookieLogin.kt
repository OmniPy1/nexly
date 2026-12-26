package app.nexly.client.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.nexly.client.theme.NexlyPalette

private const val LOGIN_URL = "https://x.com/i/flow/login"
private const val CHROME_UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

/**
 * QuaX-style login. Opens the real x.com login, waits until the session cookies exist,
 * then hands them back so Nexly can leave the X page and use its own screens.
 * A Done button forces the handoff if auto-detect does not fire.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CookieLoginScreen(palette: NexlyPalette, onCookies: (String) -> Unit, onClose: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("Sign in on x.com. Nexly returns when the session is ready.") }
    var done by remember { mutableStateOf(false) }
    val cookies = remember { CookieManager.getInstance() }
    val handler = remember { Handler(Looper.getMainLooper()) }
    DisposableEffect(Unit) {
        onDispose {
            handler.removeCallbacksAndMessages(null)
            cookies.removeAllCookies(null)
            cookies.flush()
        }
    }
    Column(Modifier.fillMaxSize().background(palette.ink).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("Cancel", color = palette.accent) }
            Column(Modifier.weight(1f)) {
                Text("Sign in to X", color = palette.text, fontWeight = FontWeight.SemiBold)
                Text(status, color = palette.muted, fontSize = 11.sp)
            }
            TextButton(onClick = {
                val jar = cookies.getCookie("https://x.com").orEmpty()
                if (hasSession(jar)) {
                    done = true
                    onCookies(jar)
                } else {
                    status = "Not signed in yet. Finish on x.com, then tap Done."
                }
            }) { Text("Done", color = palette.accent) }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.accent, trackColor = palette.raised)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    cookies.setAcceptCookie(true)
                    WebView(context).apply {
                        cookies.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.userAgentString = CHROME_UA
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val host = request.url.host.orEmpty()
                                return !(host.endsWith("x.com") || host.endsWith("twitter.com") || host.endsWith("twimg.com") || host.endsWith("google.com") || host.endsWith("apple.com"))
                            }

                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                loading = true
                                poll(url)
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                poll(url)
                            }

                            private fun poll(url: String?) {
                                if (done) return
                                val jar = cookies.getCookie("https://x.com").orEmpty()
                                if (hasSession(jar)) {
                                    done = true
                                    status = "Session ready. Returning to Nexly…"
                                    onCookies(jar)
                                    return
                                }
                                val onHome = url?.contains("/home") == true || url?.contains("x.com/") == true && !url.contains("/login") && !url.contains("/flow")
                                status = when {
                                    onHome -> "Signed in on X. Waiting for cookies…"
                                    jar.contains("auth_token=") -> "Almost there. Waiting for full session…"
                                    else -> "Sign in with your X account on the page below."
                                }
                                handler.postDelayed({ poll(url) }, 800)
                            }
                        }
                        loadUrl(LOGIN_URL)
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}

private fun hasSession(jar: String) = jar.contains("auth_token=") && jar.contains("ct0=")
