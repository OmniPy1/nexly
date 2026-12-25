package app.nexly.client

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.nexly.client.auth.authorizeUrl
import app.nexly.client.auth.codeChallenge
import app.nexly.client.auth.randomToken
import app.nexly.client.data.Post
import app.nexly.client.data.Session
import app.nexly.client.data.XClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NexlyViewModel(app: Application) : AndroidViewModel(app) {
    private val client = XClient(app)
    var session by mutableStateOf(client.loadSession())
        private set
    var posts by mutableStateOf<List<Post>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var pendingVerifier: String? = null
    private var pendingState: String? = null

    fun signIn(open: (String) -> Unit) {
        val verifier = randomToken()
        val state = randomToken(16)
        pendingVerifier = verifier
        pendingState = state
        open(authorizeUrl(state, codeChallenge(verifier)))
    }

    fun handleAuth(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "nexly") return
        val code = data.getQueryParameter("code") ?: return
        val verifier = pendingVerifier ?: return
        viewModelScope.launch {
            busy = true
            error = null
            try {
                val token = withContext(Dispatchers.IO) { client.exchange(code, verifier) }
                val account = withContext(Dispatchers.IO) { client.me(token.getString("access_token")) }
                val next = Session(token.getString("access_token"), token.optString("refresh_token").ifBlank { null }, account)
                client.save(next)
                session = next
                refresh()
            } catch (caught: Exception) {
                error = caught.message
            } finally {
                busy = false
            }
        }
    }

    fun refresh() {
        val current = session ?: return
        viewModelScope.launch {
            busy = true
            error = null
            try {
                posts = withContext(Dispatchers.IO) { client.home(current.accessToken, current.account.id) }
            } catch (caught: Exception) {
                error = caught.message
            } finally {
                busy = false
            }
        }
    }

    fun load(kind: String, query: String = "") {
        val current = session ?: return
        viewModelScope.launch {
            busy = true
            error = null
            try {
                posts = withContext(Dispatchers.IO) {
                    when (kind) {
                        "mentions" -> client.mentions(current.accessToken, current.account.id)
                        "bookmarks" -> client.bookmarks(current.accessToken, current.account.id)
                        "search" -> client.search(current.accessToken, query)
                        else -> client.home(current.accessToken, current.account.id)
                    }
                }
            } catch (caught: Exception) {
                error = caught.message
            } finally {
                busy = false
            }
        }
    }

    fun publish(text: String, done: () -> Unit) {
        val current = session ?: return
        viewModelScope.launch {
            busy = true
            error = null
            try {
                withContext(Dispatchers.IO) { client.post(current.accessToken, text) }
                done()
                refresh()
            } catch (caught: Exception) {
                error = caught.message
            } finally {
                busy = false
            }
        }
    }

    fun signOut() {
        client.clear()
        session = null
        posts = emptyList()
    }

    fun openAuth(context: android.content.Context, url: String) {
        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
    }
}
