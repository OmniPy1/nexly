package app.nexly.client.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.nexly.client.theme.NexlyPalette

private const val LOGIN_URL = "https://www.reddit.com/login"
private const val CHROME_UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

/**
 * QuaX-style login. Opens the real x.com login, waits until the session cookies exist,
 * then hands them back so Nexly can leave the X page and use its own screens.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CookieLoginScreen(palette: NexlyPalette, onCookies: (String) -> Unit, onClose: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("Loading Reddit…") }
    var done by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val cookies = remember { CookieManager.getInstance() }
    val handler = remember { Handler(Looper.getMainLooper()) }
    DisposableEffect(Unit) {
        onDispose { handler.removeCallbacksAndMessages(null) }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF111111)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("Cancel", color = Color.White) }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text("Sign in to Reddit", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(error ?: status, color = Color(0xFFAAAAAA), fontSize = 11.sp, maxLines = 2)
            }
            TextButton(onClick = {
                val jar = cookieJar()
                if (hasSession(jar)) {
                    done = true
                    onCookies(jar)
                } else {
                    status = "Not signed in yet. Finish on the page, then tap Done."
                }
            }) { Text("Done", color = Color.White) }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color.White, trackColor = Color(0xFF333333))
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.White)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    cookies.setAcceptCookie(true)
                    WebView(context).apply {
                        setBackgroundColor(android.graphics.Color.WHITE)
                        cookies.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(true)
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.userAgentString = CHROME_UA
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        webChromeClient = object : WebChromeClient() {
                            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message): Boolean {
                                val child = WebView(view.context)
                                child.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(popup: WebView, request: WebResourceRequest): Boolean {
                                        view.loadUrl(request.url.toString())
                                        return true
                                    }
                                }
                                (resultMsg.obj as WebView.WebViewTransport).webView = child
                                resultMsg.sendToTarget()
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val scheme = request.url.scheme.orEmpty()
                                return scheme != "https" && scheme != "http"
                            }

                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                loading = true
                                error = null
                                status = "Loading ${url?.substringAfter("://")?.substringBefore("/") ?: "reddit.com"}…"
                                poll(url)
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                view.evaluateJavascript(
                                    "document.querySelectorAll(\"a[href=\\\"#main-content\\\"], .skip-nav, [class*=skip]\").forEach(function(n){n.style.display=\\\"none\\\"})",
                                    null
                                )
                                poll(url)
                            }

                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                if (request.isForMainFrame) {
                                    loading = false
                                    status = "Could not load Reddit. Check your connection and try again."
                                }
                            }

                            private fun poll(url: String?) {
                                if (done) return
                                val jar = cookieJar()
                                val signedIn = hasSession(jar) && !onLoginPage(url)
                                if (signedIn) {
                                    done = true
                                    status = "Session ready. Returning to Nexly…"
                                    onCookies(jar)
                                    return
                                }
                                status = when {
                                    onLoginPage(url) -> "Sign in with your Reddit account below."
                                    hasSession(jar) -> "Almost there…"
                                    else -> "Sign in with your Reddit account below."
                                }
                                handler.postDelayed({ poll(url) }, 900)
                            }
                        }
                        cookies.removeAllCookies {
                            cookies.flush()
                            loadUrl(LOGIN_URL)
                        }
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}

private fun cookieJar(): String {
    val manager = CookieManager.getInstance()
    return listOf("https://www.reddit.com", "https://old.reddit.com")
        .mapNotNull { manager.getCookie(it) }
        .joinToString("; ")
}

private fun hasSession(jar: String) = jar.contains("reddit_session=") || jar.contains("token_v2=")
private fun onLoginPage(url: String?) = url.isNullOrBlank() || url.contains("/login") || url.contains("/register")
