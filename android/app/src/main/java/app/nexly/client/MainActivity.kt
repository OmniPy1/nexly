package app.nexly.client

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.webkit.WebViewAssetLoader
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity() {
    private var web: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        val view = WebView(this)
        view.setBackgroundColor(0xFF000000.toInt())
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.addJavascriptInterface(Bridge(), "NexlyAndroid")
        view.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                return loader.shouldInterceptRequest(request.url)
            }
        }
        web = view
        setContentView(view)
        view.loadUrl("https://appassets.androidplatform.net/assets/www/apk.html")
        handleAuth(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAuth(intent)
    }

    private fun handleAuth(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "nexly") return
        val code = data.getQueryParameter("code") ?: ""
        val state = data.getQueryParameter("state") ?: ""
        val error = data.getQueryParameter("error") ?: ""
        val payload = org.json.JSONObject()
            .put("code", code)
            .put("state", state)
            .put("error", error)
            .toString()
        web?.evaluateJavascript("localStorage.setItem('nexly-oauth', ${org.json.JSONObject.quote(payload)}); window.__nexlyOauth && window.__nexlyOauth();", null)
    }

    inner class Bridge {
        @JavascriptInterface
        fun openAuth(url: String) {
            runOnUiThread {
                CustomTabsIntent.Builder().build().launchUrl(this@MainActivity, Uri.parse(url))
            }
        }

        @JavascriptInterface
        fun exchange(body: String, clientId: String, clientSecret: String): String {
            return postForm("https://api.x.com/2/oauth2/token", body, clientId, clientSecret)
        }

        @JavascriptInterface
        fun api(method: String, url: String, token: String, body: String): String {
            return request(method, url, token, body)
        }

        @JavascriptInterface
        fun device(): String {
            val display = if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay
            val hz = display?.refreshRate?.toInt() ?: 60
            val cores = Runtime.getRuntime().availableProcessors()
            val memory = (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager).memoryClass
            return org.json.JSONObject()
                .put("model", "${Build.MANUFACTURER} ${Build.MODEL}")
                .put("panelHz", hz)
                .put("cores", cores)
                .put("memoryMb", memory)
                .toString()
        }

        @JavascriptInterface
        fun setFluid(fps: Int, smooth: String) {
            runOnUiThread {
                web?.setLayerType(if (smooth == "calm") View.LAYER_TYPE_NONE else View.LAYER_TYPE_HARDWARE, null)
            }
        }
    }

    private fun postForm(url: String, body: String, clientId: String, clientSecret: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("content-type", "application/x-www-form-urlencoded")
        if (clientSecret.isNotBlank()) {
            val basic = android.util.Base64.encodeToString("$clientId:$clientSecret".toByteArray(), android.util.Base64.NO_WRAP)
            connection.setRequestProperty("authorization", "Basic $basic")
        }
        connection.outputStream.use { it.write(body.toByteArray()) }
        return read(connection)
    }

    private fun request(method: String, url: String, token: String, body: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.setRequestProperty("authorization", "Bearer $token")
        connection.setRequestProperty("content-type", "application/json")
        if (body.isNotBlank()) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toByteArray()) }
        }
        return read(connection)
    }

    private fun read(connection: HttpURLConnection): String {
        val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
        return stream?.bufferedReader()?.use { it.readText() } ?: "{}"
    }
}
