package app.nexly.client

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.nexly.client.auth.authorizeUrl
import app.nexly.client.auth.codeChallenge
import app.nexly.client.auth.randomToken
import app.nexly.client.data.DownloadJob
import app.nexly.client.data.Look
import app.nexly.client.data.NList
import app.nexly.client.data.Post
import app.nexly.client.data.Saver
import app.nexly.client.data.Session
import app.nexly.client.data.XClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

class NexlyViewModel(app: Application) : AndroidViewModel(app) {
    private val client = XClient(app)
    private val saver = Saver(app)
    var session by mutableStateOf(client.loadSession())
        private set
    var look by mutableStateOf(client.loadLook())
        private set
    var home by mutableStateOf<List<Post>>(emptyList())
        private set
    var alerts by mutableStateOf<List<Post>>(emptyList())
        private set
    var saved by mutableStateOf<List<Post>>(emptyList())
        private set
    var found by mutableStateOf<List<Post>>(emptyList())
        private set
    var lists by mutableStateOf<List<NList>>(emptyList())
        private set
    var listPosts by mutableStateOf<List<Post>>(emptyList())
        private set
    var downloads by mutableStateOf<List<DownloadJob>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var consumedCode: String? = null

    init {
        if (look.panelHz == 60) {
            val hz = panelHz()
            if (hz != 60) {
                val next = look.copy(panelHz = hz, fps = nearest(hz))
                look = next
                client.saveLook(next)
            }
        }
        if (session != null) refresh("home")
    }

    fun signIn(open: (String) -> Unit) {
        val verifier = randomToken()
        val state = randomToken(16)
        client.savePending(verifier, state)
        open(authorizeUrl(state, codeChallenge(verifier)))
    }

    fun handleAuth(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "nexly") return
        val code = data.getQueryParameter("code")
        val failure = data.getQueryParameter("error_description") ?: data.getQueryParameter("error")
        if (code.isNullOrBlank()) {
            error = failure ?: "X did not return a sign-in code."
            return
        }
        if (code == consumedCode) return
        val pending = client.pending()
        if (pending == null) {
            error = "Sign-in expired. Tap Sign in with X again."
            return
        }
        val returned = data.getQueryParameter("state")
        if (returned != null && returned != pending.second) {
            error = "Sign-in did not match this phone. Try again."
            return
        }
        consumedCode = code
        viewModelScope.launch {
            busy = true
            error = null
            try {
                val token = withContext(Dispatchers.IO) { client.exchange(code, pending.first) }
                store(token)
                client.clearPending()
                refresh("home")
            } catch (caught: Exception) {
                error = caught.message
            } finally {
                busy = false
            }
        }
    }

    fun refresh(kind: String, query: String = "", listId: String = "", retry: Boolean = true) {
        val current = session ?: return
        viewModelScope.launch {
            busy = true
            error = null
            try {
                val rows = withContext(Dispatchers.IO) {
                    when (kind) {
                        "alerts" -> client.mentions(current.accessToken, current.account.id)
                        "saved" -> client.bookmarks(current.accessToken, current.account.id)
                        "search" -> client.search(current.accessToken, query)
                        "list" -> client.listPosts(current.accessToken, listId)
                        "lists" -> emptyList()
                        else -> client.home(current.accessToken, current.account.id)
                    }
                }
                val owned = if (kind == "lists") withContext(Dispatchers.IO) { client.lists(current.accessToken, current.account.id) } else null
                when (kind) {
                    "alerts" -> alerts = rows
                    "saved" -> saved = rows
                    "search" -> found = rows
                    "list" -> listPosts = rows
                    "lists" -> lists = owned.orEmpty()
                    else -> home = rows
                }
            } catch (caught: Exception) {
                if (retry && recover(caught)) refresh(kind, query, listId, false) else error = caught.message
            } finally {
                busy = false
            }
        }
    }

    fun like(post: Post) = act(post, !post.liked, { it.copy(liked = !it.liked) }) { token, id ->
        if (post.liked) client.unlike(token, id, post.id) else client.like(token, id, post.id)
    }

    fun savePost(post: Post) = act(post, !post.saved, { it.copy(saved = !it.saved) }) { token, id ->
        if (post.saved) client.unbookmark(token, id, post.id) else client.bookmark(token, id, post.id)
    }

    fun repost(post: Post) {
        val current = session ?: return
        viewModelScope.launch {
            error = null
            try {
                withContext(Dispatchers.IO) { client.repost(current.accessToken, current.account.id, post.id) }
            } catch (caught: Exception) {
                error = caught.message
            }
        }
    }

    fun publish(text: String, replyTo: String?, done: () -> Unit) {
        val current = session ?: return
        viewModelScope.launch {
            busy = true
            error = null
            try {
                withContext(Dispatchers.IO) { client.post(current.accessToken, text, replyTo) }
                done()
                refresh("home")
            } catch (caught: Exception) {
                error = caught.message
            } finally {
                busy = false
            }
        }
    }

    fun download(title: String, url: String, kind: String, scale: Int) {
        val id = UUID.randomUUID().toString()
        val job = DownloadJob(id, title, url, kind, scale, "saving")
        downloads = listOf(job) + downloads
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { saver.save(url, fileName(title, kind), kind, scale) }
            }
            downloads = downloads.map {
                if (it.id != id) it
                else result.fold(
                    { path -> it.copy(status = "done", detail = path) },
                    { failure -> it.copy(status = "failed", detail = failure.message ?: "Download failed") },
                )
            }
        }
    }

    fun updateLook(next: Look) {
        look = next
        client.saveLook(next)
    }

    fun signOut() {
        client.clearSession()
        session = null
        home = emptyList()
        alerts = emptyList()
        saved = emptyList()
        found = emptyList()
        lists = emptyList()
        listPosts = emptyList()
    }

    fun openAuth(context: android.content.Context, url: String) {
        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
    }

    private fun act(post: Post, on: Boolean, copy: (Post) -> Post, call: (String, String) -> Unit) {
        val current = session ?: return
        patch(post.id, copy)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { call(current.accessToken, current.account.id) }
            } catch (caught: Exception) {
                patch(post.id) { post }
                error = caught.message
            }
        }
    }

    private fun patch(id: String, copy: (Post) -> Post) {
        home = home.map { if (it.id == id) copy(it) else it }
        alerts = alerts.map { if (it.id == id) copy(it) else it }
        saved = saved.map { if (it.id == id) copy(it) else it }
        found = found.map { if (it.id == id) copy(it) else it }
        listPosts = listPosts.map { if (it.id == id) copy(it) else it }
    }

    private suspend fun store(token: JSONObject) {
        val access = token.getString("access_token")
        val account = withContext(Dispatchers.IO) { client.me(access) }
        val next = Session(access, token.optString("refresh_token").ifBlank { session?.refreshToken }, account)
        client.save(next)
        session = next
    }

    private suspend fun recover(caught: Exception): Boolean {
        val current = session ?: return false
        val refresh = current.refreshToken ?: return false
        if (caught.message?.contains("Sign-in expired") != true) return false
        return try {
            val token = withContext(Dispatchers.IO) { client.refresh(refresh) }
            store(token)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun panelHz(): Int {
        val display = if (Build.VERSION.SDK_INT >= 30) {
            getApplication<Application>().display
        } else {
            @Suppress("DEPRECATION")
            (getApplication<Application>().getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay
        }
        return display?.refreshRate?.toInt() ?: 60
    }

    private fun nearest(hz: Int) = when {
        hz >= 110 -> 120
        hz >= 80 -> 90
        hz >= 45 -> 60
        else -> 30
    }

    private fun fileName(title: String, kind: String): String {
        val clean = title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "nexly" }.take(40)
        return if (kind == "video") "$clean.mp4" else "$clean.jpg"
    }
}
