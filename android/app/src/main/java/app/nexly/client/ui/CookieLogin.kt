package app.nexly.client.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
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

/**
 * The only WebView in Nexly. It loads the real x.com login so the password goes to X, then reads
 * the auth_token and ct0 cookies with CookieManager, hands them to [onCookies], and wipes the
 * WebView's cookie jar so nothing else from the page stays on the phone.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CookieLoginScreen(palette: NexlyPalette, onCookies: (String) -> Unit, onClose: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var done by remember { mutableStateOf(false) }
    val cookies = remember { CookieManager.getInstance() }
    DisposableEffect(Unit) {
        onDispose {
            cookies.removeAllCookies(null)
            cookies.flush()
        }
    }
    Column(Modifier.fillMaxSize().background(palette.ink).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("Cancel", color = palette.accent) }
            Column(Modifier.weight(1f)) {
                Text("Sign in to X", color = palette.text, fontWeight = FontWeight.SemiBold)
                Text("Your password goes to x.com. Nexly keeps only the session cookies, encrypted.", color = palette.muted, fontSize = 11.sp)
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.accent, trackColor = palette.raised)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    cookies.removeAllCookies(null)
                    cookies.setAcceptCookie(true)
                    WebView(context).apply {
                        cookies.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                        settings.userAgentString = settings.userAgentString.replace("; wv", "")
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val host = request.url.host.orEmpty()
                                // Keep the flow on X's own hosts.
                                return !(host.endsWith("x.com") || host.endsWith("twitter.com") || host.endsWith("twimg.com") || host.endsWith("google.com") || host.endsWith("apple.com"))
                            }

                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                loading = true
                                check()
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                check()
                            }

                            private fun check() {
                                if (done) return
                                val jar = cookies.getCookie("https://x.com").orEmpty()
                                if (jar.contains("auth_token=") && jar.contains("ct0=") && jar.contains("twid=")) {
                                    done = true
                                    onCookies(jar)
                                }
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
