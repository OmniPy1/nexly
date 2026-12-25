package app.nexly.client

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.nexly.client.auth.authorizeUrl
import app.nexly.client.auth.codeChallenge
import app.nexly.client.auth.randomToken
import app.nexly.client.data.Account
import app.nexly.client.data.CustomFeed
import app.nexly.client.data.DownloadJob
import app.nexly.client.data.Draft
import app.nexly.client.data.Look
import app.nexly.client.data.MuteRule
import app.nexly.client.data.NList
import app.nexly.client.data.Page
import app.nexly.client.data.Post
import app.nexly.client.data.Saver
import app.nexly.client.data.Session
import app.nexly.client.data.Trend
import app.nexly.client.data.WebClient
import app.nexly.client.data.XClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

class NexlyViewModel(app: android.app.Application) : AndroidViewModel(app) {
    private val client = XClient(app)
    private val web = WebClient()
    private val saver = Saver(app)
    var session by mutableStateOf(client.loadSession())
        private set
    var look by mutableStateOf(client.loadLook())
        private set
    var accounts by mutableStateOf(client.loadAccounts().map { it.account })
        private set
    var hidden by mutableStateOf(client.loadHidden())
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
    var listTitle by mutableStateOf("")
        private set
    var listId by mutableStateOf<String?>(null)
        private set
    var thread by mutableStateOf<List<Post>>(emptyList())
        private set
    var threadId by mutableStateOf<String?>(null)
        private set
    var profile by mutableStateOf<Account?>(null)
        private set
    var profilePosts by mutableStateOf<List<Post>>(emptyList())
        private set
    var profileId by mutableStateOf<String?>(null)
        private set
    var following by mutableStateOf<List<Account>>(emptyList())
        private set
    var followers by mutableStateOf<List<Account>>(emptyList())
        private set
    var downloads by mutableStateOf<List<DownloadJob>>(emptyList())
        private set
    var homeMore by mutableStateOf(false)
        private set
    var alertsMore by mutableStateOf(false)
        private set
    var savedMore by mutableStateOf(false)
        private set
    var foundMore by mutableStateOf(false)
        private set
    var listMore by mutableStateOf(false)
        private set
    var profileMore by mutableStateOf(false)
        private set
    var alertsReady by mutableStateOf(false)
        private set
    var savedReady by mutableStateOf(false)
        private set
    var listsReady by mutableStateOf(false)
        private set
    var searchQuery by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var trends by mutableStateOf<List<Trend>>(emptyList())
        private set
    var customFeeds by mutableStateOf<List<CustomFeed>>(emptyList())
        private set
    var drafts by mutableStateOf<List<Draft>>(emptyList())
        private set
    var muteRules by mutableStateOf<List<MuteRule>>(emptyList())
        private set

    private val labs = app.getSharedPreferences("nexly-labs", Context.MODE_PRIVATE)
    private var consumedCode: String? = null
    private var webGate = false
    private var flight: Job? = null
    private var meFresh = false
    private val cursors = mutableMapOf<String, String?>()

    init {
        loadLabs()
        if (session != null) refresh("home")
    }

    fun signIn(open: (String) -> Unit) {
        val verifier = randomToken()
        val state = randomToken(16)
        client.savePending(verifier, state)
        error = null
        open(authorizeUrl(state, codeChallenge(verifier)))
    }

    fun handleAuth(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "nexly" || data.host != "callback") return
        val code = data.getQueryParameter("code")
        val failure = data.getQueryParameter("error_description") ?: data.getQueryParameter("error")
        if (code.isNullOrBlank()) {
            error = failure ?: "X did not return a sign-in code."
            return
        }
        if (code == consumedCode) return
        val pending = client.pending()
        if (pending == null) {
            if (session != null) return
            error = "Sign-in expired. Tap Sign in with X again."
            return
        }
        val returned = data.getQueryParameter("state")
        if (returned != null && returned != pending.second) {
            error = "Sign-in did not match this phone. Try again."
            return
        }
        consumedCode = code
        launchLoad {
            val token = withContext(Dispatchers.IO) { client.exchange(code, pending.first) }
            store(token)
            client.clearPending()
            load("home", "", "", false)
        }
    }

    fun finishWebSignIn(cookies: String) {
        if (session != null || webGate) return
        webGate = true
        launchLoad {
            try {
                client.saveWeb(cookies)
                val account = withContext(Dispatchers.IO) { web.viewer(cookies) }
                if (account.id.isBlank() || account.handle.isBlank()) {
                    throw IllegalStateException("X did not return an account from that session.")
                }
                val next = Session(accessToken = "web", refreshToken = null, account = account)
                client.save(next)
                session = next
                accounts = client.loadAccounts().map { it.account }
                load("home", "", "", false)
            } finally {
                if (session == null) webGate = false
            }
        }
    }

    fun loadTrends() {
        val cookies = client.loadWeb()
        if (cookies.isNullOrBlank()) return
        viewModelScope.launch {
            try {
                val rows = withContext(Dispatchers.IO) { web.trends(cookies) }
                if (rows.isNotEmpty()) trends = rows
            } catch (caught: Exception) {
                if (trends.isEmpty()) error = caught.message
            }
        }
    }

    fun saveDraft(text: String) {
        val body = text.trim()
        if (body.isBlank()) return
        drafts = listOf(Draft(UUID.randomUUID().toString(), body)) + drafts
        persistLabs()
    }

    fun deleteDraft(id: String) {
        drafts = drafts.filter { it.id != id }
        persistLabs()
    }

    fun addFeed(name: String, query: String) {
        val title = name.trim().ifBlank { query.trim() }
        val q = query.trim()
        if (title.isBlank() || q.isBlank()) return
        customFeeds = customFeeds + CustomFeed(UUID.randomUUID().toString(), title, q)
        persistLabs()
    }

    fun removeFeed(id: String) {
        customFeeds = customFeeds.filter { it.id != id }
        persistLabs()
    }

    fun addMute(pattern: String, kind: String = "keyword") {
        val value = pattern.trim()
        if (value.isBlank()) return
        muteRules = muteRules + MuteRule(UUID.randomUUID().toString(), value, kind)
        persistLabs()
    }

    fun removeMute(id: String) {
        muteRules = muteRules.filter { it.id != id }
        persistLabs()
    }

    fun refresh(kind: String, query: String = "", listId: String = "", append: Boolean = false) {
        if (session == null) return
        val q = if (kind == "search") {
            val next = if (append || query.isBlank()) searchQuery else query
            if (next.isBlank()) return
            if (!append) searchQuery = next
            next
        } else query
        if (kind == "search" && !append) {
            found = emptyList()
            foundMore = false
        }
        launchLoad { load(kind, q, listId.ifBlank { this.listId.orEmpty() }, append) }
    }

    fun openThread(id: String) {
        if (id.isBlank()) return
        threadId = id
        thread = emptyList()
        refresh("thread", listId = id)
    }

    fun closeThread() {
        threadId = null
    }

    fun openProfile(id: String) {
        if (id.isBlank()) return
        profileId = id
        profile = null
        profilePosts = emptyList()
        profileMore = false
        following = emptyList()
        followers = emptyList()
        refresh("profile", listId = id)
    }

    fun closeProfile() {
        profileId = null
        following = emptyList()
        followers = emptyList()
    }

    fun loadPeople(kind: String) {
        val id = profileId ?: return
        val current = session ?: return
        launchLoad {
            val rows = withContext(Dispatchers.IO) {
                val cookies = client.loadWeb()
                if (!cookies.isNullOrBlank()) web.people(cookies, id, kind) else client.people(current.accessToken, id, kind)
            }
            if (kind == "following") following = rows else followers = rows
        }
    }

    fun openList(list: NList) {
        listId = list.id
        listTitle = list.name
        listPosts = emptyList()
        listMore = false
        refresh("list", listId = list.id)
    }

    fun closeList() {
        listId = null
    }

    fun like(post: Post) = act(post, { current ->
        val on = !current.liked
        current.copy(liked = on, likes = (current.likes + if (on) 1 else -1).coerceAtLeast(0))
    }) { token, id ->
        if (post.liked) client.unlike(token, id, post.id) else client.like(token, id, post.id)
    }

    fun savePost(post: Post) = act(post, { current ->
        current.copy(saved = !current.saved)
    }) { token, id ->
        if (post.saved) client.unbookmark(token, id, post.id) else client.bookmark(token, id, post.id)
    }

    fun repost(post: Post) = act(post, { current ->
        val on = !current.reposted
        current.copy(reposted = on, reposts = (current.reposts + if (on) 1 else -1).coerceAtLeast(0))
    }) { token, id ->
        if (post.reposted) client.unrepost(token, id, post.id) else client.repost(token, id, post.id)
    }

    fun deletePost(post: Post) {
        val current = session ?: return
        launchLoad {
            withContext(Dispatchers.IO) { client.remove(current.accessToken, post.id) }
            fun drop(rows: List<Post>) = rows.filter { it.id != post.id }
            home = drop(home)
            alerts = drop(alerts)
            saved = drop(saved)
            found = drop(found)
            listPosts = drop(listPosts)
            thread = drop(thread)
            profilePosts = drop(profilePosts)
        }
    }

    fun publish(text: String, replyTo: String?, done: () -> Unit) {
        val current = session ?: return
        val body = text.trim()
        if (body.isBlank()) return
        launchLoad {
            withContext(Dispatchers.IO) { client.post(current.accessToken, body, replyTo) }
            done()
            val active = session ?: return@launchLoad
            load("home", "", "", false)
            val open = threadId
            if (!replyTo.isNullOrBlank() && open != null) load("thread", "", open, false)
            if (active.account.id.isNotBlank() && profileId == active.account.id) load("profile", "", active.account.id, false)
        }
    }

    fun download(title: String, url: String, kind: String, scale: Int, format: String = look.imageFormat) {
        val id = UUID.randomUUID().toString()
        downloads = listOf(DownloadJob(id, title, url, kind, scale, format, "saving")) + downloads
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { saver.save(url, fileName(title, kind, format), kind, scale, format) }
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

    fun notePanel(hz: Int) {
        val detected = hz.coerceIn(30, 240)
        val fpsWasAuto = look.fps == nearest(look.panelHz)
        val next = look.copy(
            panelHz = detected,
            fps = if (fpsWasAuto) nearest(detected) else look.fps,
            smoothness = if (fpsWasAuto && look.smoothness == "balanced" && detected >= 90) "fluid" else look.smoothness,
        )
        if (next != look) updateLook(next)
    }

    fun refreshMe() {
        val current = session ?: return
        if (meFresh) return
        meFresh = true
        viewModelScope.launch {
            try {
                val account = withContext(Dispatchers.IO) { client.me(current.accessToken) }
                val next = (session ?: current).copy(account = account)
                client.save(next)
                session = next
            } catch (caught: Exception) {
                meFresh = false
                if (caught.message?.contains("Sign-in expired") == true) recover(caught)
            }
        }
    }

    fun dismissError() {
        error = null
    }

    fun signOut() {
        webGate = false
        flight?.cancel()
        val id = session?.account?.id
        if (id != null) client.forget(id)
        wipe()
        val left = client.loadAccounts()
        accounts = left.map { it.account }
        session = left.firstOrNull()
        if (session != null) refresh("home")
    }

    fun switchAccount(id: String) {
        if (id == session?.account?.id) return
        val next = client.loadAccounts().find { it.account.id == id } ?: return
        flight?.cancel()
        client.save(next)
        session = next
        accounts = client.loadAccounts().map { it.account }
        wipe()
        refresh("home")
    }

    fun hidePost(id: String) {
        hidden = hidden + id
        client.saveHidden(hidden)
    }

    fun clearHidden() {
        hidden = emptySet()
        client.saveHidden(emptySet())
    }

    fun follow(account: Account) {
        val current = session ?: return
        if (account.id == current.account.id) return
        val on = !account.youFollow
        if (profile?.id == account.id) profile = account.copy(youFollow = on)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (on) client.follow(current.accessToken, current.account.id, account.id)
                    else client.unfollow(current.accessToken, current.account.id, account.id)
                }
            } catch (caught: CancellationException) {
                throw caught
            } catch (caught: Exception) {
                if (profile?.id == account.id) profile = account
                error = caught.message
            }
        }
    }

    fun exportLook(): String = JSONObject()
        .put("theme", look.theme)
        .put("smoothness", look.smoothness)
        .put("fps", look.fps)
        .put("typeScale", look.typeScale)
        .put("density", look.density)
        .put("hideStories", look.hideStories)
        .put("dataSaver", look.dataSaver)
        .put("mediaFirst", look.mediaFirst)
        .put("captions", look.captions)
        .put("gestures", look.gestures)
        .put("imageFormat", look.imageFormat)
        .toString()

    fun importLook(raw: String) {
        try {
            val json = JSONObject(raw)
            updateLook(
                look.copy(
                    theme = json.optString("theme", look.theme),
                    smoothness = json.optString("smoothness", look.smoothness),
                    fps = json.optInt("fps", look.fps).takeIf { it in listOf(30, 60, 90, 120) } ?: look.fps,
                    typeScale = json.optString("typeScale", look.typeScale),
                    density = json.optString("density", look.density),
                    hideStories = json.optBoolean("hideStories", look.hideStories),
                    dataSaver = json.optBoolean("dataSaver", look.dataSaver),
                    mediaFirst = json.optBoolean("mediaFirst", look.mediaFirst),
                    captions = json.optBoolean("captions", look.captions),
                    gestures = json.optBoolean("gestures", look.gestures),
                    imageFormat = json.optString("imageFormat", look.imageFormat),
                ),
            )
        } catch (_: Exception) {
            error = "That backup is not a Nexly settings file."
        }
    }

    fun openAuth(context: Context, url: String) {
        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
    }

    fun openLink(context: Context, url: String) {
        val target = if (url.startsWith("http://") || url.startsWith("https://")) url else return
        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(target))
    }

    private fun act(post: Post, copy: (Post) -> Post, call: (String, String) -> Unit) {
        val current = session ?: return
        val before = find(post.id) ?: post
        patch(post.id, copy)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { call(current.accessToken, current.account.id) }
                saved = saved.filter { it.saved }
            } catch (caught: CancellationException) {
                throw caught
            } catch (caught: Exception) {
                patch(post.id) { before }
                error = caught.message
            }
        }
    }

    private fun find(id: String): Post? =
        home.find { it.id == id }
            ?: alerts.find { it.id == id }
            ?: saved.find { it.id == id }
            ?: found.find { it.id == id }
            ?: listPosts.find { it.id == id }
            ?: thread.find { it.id == id }
            ?: profilePosts.find { it.id == id }

    private fun patch(id: String, copy: (Post) -> Post) {
        home = home.map { if (it.id == id) copy(it) else it }
        alerts = alerts.map { if (it.id == id) copy(it) else it }
        saved = saved.map { if (it.id == id) copy(it) else it }
        found = found.map { if (it.id == id) copy(it) else it }
        listPosts = listPosts.map { if (it.id == id) copy(it) else it }
        thread = thread.map { if (it.id == id) copy(it) else it }
        profilePosts = profilePosts.map { if (it.id == id) copy(it) else it }
    }

    private fun launchLoad(block: suspend () -> Unit) {
        flight?.cancel()
        flight = viewModelScope.launch {
            busy = true
            error = null
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (caught: Exception) {
                error = caught.message
            } finally {
                if (flight == coroutineContext[Job]) busy = false
            }
        }
    }

    private suspend fun load(kind: String, query: String, listId: String, append: Boolean) {
        val current = session ?: return
        try {
            apply(kind, query, listId, append, current)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (caught: Exception) {
            if (!recover(caught)) throw caught
            val latest = session ?: return
            apply(kind, query, listId, append, latest)
        }
    }

    private suspend fun apply(kind: String, query: String, listId: String, append: Boolean, current: Session) {
        val key = when (kind) {
            "search" -> "search:$query"
            "list" -> "list:$listId"
            "thread" -> "thread:$listId"
            "profile" -> "profile:$listId"
            else -> kind
        }
        val pageToken = if (append) cursors[key] else null
        if (append && pageToken.isNullOrBlank()) return
        val result = withContext(Dispatchers.IO) { fetch(kind, current, query, listId, pageToken) }
        val next = result.next?.takeIf { it.isNotBlank() && it != pageToken }
        cursors[key] = next
        val more = next != null
        when (kind) {
            "alerts" -> {
                alerts = place(append, alerts, result.posts)
                alertsMore = more
                alertsReady = true
            }
            "saved" -> {
                saved = place(append, saved, result.posts)
                savedMore = more
                savedReady = true
            }
            "search" -> {
                found = place(append, found, result.posts)
                foundMore = more
            }
            "list" -> {
                listPosts = place(append, listPosts, result.posts)
                listMore = more
            }
            "lists" -> {
                lists = result.lists
                listsReady = true
            }
            "thread" -> thread = result.posts
            "profile" -> {
                profilePosts = place(append, profilePosts, result.posts)
                result.account?.let { profile = it }
                profileMore = more
            }
            else -> {
                home = place(append, home, result.posts)
                homeMore = more
            }
        }
    }

    private fun fetch(kind: String, current: Session, query: String, listId: String, page: String?): Page {
        val cookies = client.loadWeb()
        val webKind = kind == "home" || kind == "search" || kind == "profile"
        if (!cookies.isNullOrBlank() && webKind) {
            return try {
                when (kind) {
                    "search" -> web.search(cookies, query, page)
                    "profile" -> {
                        val posts = web.userTweets(cookies, listId, page)
                        val account = runCatching { web.user(cookies, listId) }.getOrNull()
                        if (account != null) posts.copy(account = account) else posts
                    }
                    else -> web.home(cookies, page)
                }
            } catch (caught: Exception) {
                if (current.accessToken == "web") throw caught
                officialFetch(kind, current, query, listId, page)
            }
        }
        if (current.accessToken == "web") {
            throw IllegalStateException("Home, search, and profiles use your X session. Mentions, bookmarks, and lists need Sign in with X.")
        }
        return officialFetch(kind, current, query, listId, page)
    }

    private fun officialFetch(kind: String, current: Session, query: String, listId: String, page: String?): Page {
        val token = current.accessToken
        val userId = current.account.id
        return when (kind) {
            "alerts" -> client.mentions(token, userId, page)
            "saved" -> client.bookmarks(token, userId, page)
            "search" -> client.search(token, query, page)
            "list" -> client.listPosts(token, listId, page)
            "lists" -> Page(lists = client.lists(token, userId))
            "thread" -> Page(posts = client.thread(token, listId))
            "profile" -> client.userTweets(token, listId, page).copy(account = client.user(token, listId))
            else -> client.home(token, userId, page)
        }
    }

    private fun place(append: Boolean, current: List<Post>, incoming: List<Post>) =
        (if (append) current + incoming else incoming).distinctBy { it.id }

    private suspend fun store(token: JSONObject) {
        val access = token.optString("access_token")
        if (access.isBlank()) throw IllegalStateException("X did not return a token.")
        val account = withContext(Dispatchers.IO) { client.me(access) }
        val refresh = token.optString("refresh_token").ifBlank { session?.refreshToken }
        val next = Session(access, refresh, account)
        client.save(next)
        session = next
        accounts = client.loadAccounts().map { it.account }
        meFresh = true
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

    private fun wipe() {
        home = emptyList()
        alerts = emptyList()
        saved = emptyList()
        found = emptyList()
        lists = emptyList()
        listPosts = emptyList()
        thread = emptyList()
        profilePosts = emptyList()
        profile = null
        threadId = null
        profileId = null
        listId = null
        homeMore = false
        alertsMore = false
        savedMore = false
        foundMore = false
        listMore = false
        profileMore = false
        alertsReady = false
        savedReady = false
        listsReady = false
        searchQuery = ""
        meFresh = false
        cursors.clear()
        busy = false
        error = null
    }

    private fun loadLabs() {
        drafts = jsonRows(labs.getString("drafts", null)).mapNotNull { item ->
            val id = item.optString("id")
            val text = item.optString("text")
            if (id.isBlank() || text.isBlank()) null else Draft(id, text, item.optLong("createdAt"))
        }
        customFeeds = jsonRows(labs.getString("feeds", null)).mapNotNull { item ->
            val id = item.optString("id")
            val query = item.optString("query")
            if (id.isBlank() || query.isBlank()) null else CustomFeed(id, item.optString("name").ifBlank { query }, query)
        }
        muteRules = jsonRows(labs.getString("mutes", null)).mapNotNull { item ->
            val id = item.optString("id")
            val pattern = item.optString("pattern")
            if (id.isBlank() || pattern.isBlank()) null else MuteRule(id, pattern, item.optString("kind").ifBlank { "keyword" })
        }
    }

    private fun persistLabs() {
        labs.edit()
            .putString("drafts", rowsToJson(drafts.map { JSONObject().put("id", it.id).put("text", it.text).put("createdAt", it.createdAt) }))
            .putString("feeds", rowsToJson(customFeeds.map { JSONObject().put("id", it.id).put("name", it.name).put("query", it.query) }))
            .putString("mutes", rowsToJson(muteRules.map { JSONObject().put("id", it.id).put("pattern", it.pattern).put("kind", it.kind) }))
            .apply()
    }

    private fun jsonRows(raw: String?): List<JSONObject> {
        val rows = runCatching { JSONArray(raw ?: "[]") }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until rows.length()) rows.optJSONObject(index)?.let { add(it) }
        }
    }

    private fun rowsToJson(rows: List<JSONObject>) = JSONArray().apply { rows.forEach { put(it) } }.toString()

    private fun fileName(title: String, kind: String, format: String): String {
        val clean = title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "nexly" }.take(40)
        val ext = when {
            kind == "video" -> "mp4"
            format == "png" -> "png"
            format == "webp" -> "webp"
            else -> "jpg"
        }
        return "$clean.$ext"
    }
}

fun panelHz(context: Context): Int {
    val display = if (Build.VERSION.SDK_INT >= 30) {
        context.display
    } else {
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
    }
    return display?.refreshRate?.toInt()?.takeIf { it > 0 } ?: 60
}

fun applyFps(activity: Activity, fps: Int) {
    val attrs = activity.window.attributes
    val modes = if (Build.VERSION.SDK_INT >= 30) {
        activity.display?.supportedModes
    } else {
        @Suppress("DEPRECATION")
        activity.windowManager.defaultDisplay.supportedModes
    }
    val mode = modes?.minByOrNull { abs(it.refreshRate - fps) }
    if (mode != null) attrs.preferredDisplayModeId = mode.modeId
    @Suppress("DEPRECATION")
    attrs.preferredRefreshRate = fps.toFloat()
    activity.window.attributes = attrs
}

private fun nearest(hz: Int) = when {
    hz >= 110 -> 120
    hz >= 80 -> 90
    hz >= 45 -> 60
    else -> 30
}
