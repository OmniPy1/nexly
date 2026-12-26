package app.nexly.client

import android.app.Activity
import android.app.ActivityManager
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
import app.nexly.client.data.LocalStore
import app.nexly.client.data.Look
import app.nexly.client.data.MediaItem
import app.nexly.client.data.MuteRule
import app.nexly.client.data.NList
import app.nexly.client.data.Page
import app.nexly.client.data.Post
import app.nexly.client.data.RateLimitedException
import app.nexly.client.data.Saver
import app.nexly.client.data.Session
import app.nexly.client.data.Trend
import app.nexly.client.data.VideoVariant
import app.nexly.client.data.WebClient
import app.nexly.client.data.WebSessionExpiredException
import app.nexly.client.data.XClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

class NexlyViewModel(app: android.app.Application) : AndroidViewModel(app) {
    private val client = XClient(app)
    private val web = WebClient()
    private val store = LocalStore(app)
    val saver = Saver(app)
    var session by mutableStateOf(client.loadSession())
        private set
    var look by mutableStateOf(client.loadLook())
        private set
    var accounts by mutableStateOf(client.loadAccounts().map { it.account })
        private set
    var hidden by mutableStateOf(client.loadHidden())
    var blocked by mutableStateOf(emptySet<String>())
        private set
    var home by mutableStateOf<List<Post>>(emptyList())
        private set
    var alerts by mutableStateOf<List<Post>>(emptyList())
        private set
    var saved by mutableStateOf<List<Post>>(emptyList())
        private set
    var localSaves by mutableStateOf(store.localSaves())
        private set
    var found by mutableStateOf<List<Post>>(emptyList())
        private set
    var feedPosts by mutableStateOf<List<Post>>(emptyList())
        private set
    var activeFeed by mutableStateOf<CustomFeed?>(null)
        private set
    var feeds by mutableStateOf(store.feeds())
        private set
    var drafts by mutableStateOf(store.drafts())
        private set
    var mutes by mutableStateOf(store.mutes())
        private set
    var trends by mutableStateOf<List<Trend>>(emptyList())
        private set
    var trendsLive by mutableStateOf(false)
        private set
    var trendsReady by mutableStateOf(false)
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
    var feedMore by mutableStateOf(false)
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
    var searchFilter by mutableStateOf("Latest")
    var alertsKind by mutableStateOf("mentions")
        private set
    var forYou by mutableStateOf(false)
        private set
    var offline by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** One-shot message for the snackbar. */
    var toast by mutableStateOf<String?>(null)
    var updateNote by mutableStateOf<String?>(null)
        private set

    private var consumedCode: String? = null
    private var flight: Job? = null
    private var meFresh = false
    private val cursors = mutableMapOf<String, String?>()

    init {
        session?.let { current ->
            if (look.offlineCache) home = store.cachedHome(current.account.id)
            refresh("home")
        }
    }

    /** True when this account signed in with web cookies (free GraphQL path). */
    val usingWeb get() = session?.isWeb == true

    // ---- sign-in ----

    fun signIn(open: (String) -> Unit) {
        val verifier = randomToken()
        val state = randomToken(16)
        client.savePending(verifier, state)
        error = null
        open(authorizeUrl(state, codeChallenge(verifier)))
    }

    /** Called by the cookie login screen once x.com has set auth_token and ct0. */
    fun webSignIn(rawCookies: String) {
        val cookies = WebClient.essential(rawCookies)
        if (cookies == null) {
            error = "X did not finish signing in. Try again."
            return
        }
        val id = WebClient.userIdFrom(rawCookies)
        if (id == null) {
            error = "X signed in but did not say which account. Try again."
            return
        }
        launchLoad {
            val account = withContext(Dispatchers.IO) { web.user(cookies, id) }
            val existing = client.loadAccounts().find { it.account.id == account.id }
            val next = Session(existing?.accessToken ?: "web", existing?.refreshToken, account, cookies)
            flight = null
            wipe()
            client.save(next)
            session = next
            accounts = client.loadAccounts().map { it.account }
            meFresh = true
            toast = "Signed in as @${account.handle}"
            load("home", "", "", false)
        }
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

    // ---- loading ----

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

    fun pickSearchFilter(filter: String) {
        if (searchFilter == filter) return
        searchFilter = filter
        if (searchQuery.isNotBlank()) refresh("search")
    }

    fun pickAlertsKind(kind: String) {
        if (alertsKind == kind) return
        alertsKind = kind
        alerts = emptyList()
        alertsReady = false
        refresh("alerts")
    }

    fun setHomeMode(forYouOn: Boolean) {
        if (forYou == forYouOn && activeFeed == null) return
        forYou = forYouOn
        activeFeed = null
        home = emptyList()
        refresh("home")
    }

    fun openFeed(feed: CustomFeed?) {
        activeFeed = feed
        feedPosts = emptyList()
        feedMore = false
        if (feed != null) refresh("feed", feed.query)
    }

    fun addFeed(name: String, query: String, mediaOnly: Boolean) {
        if (name.isBlank() || query.isBlank()) return
        feeds = feeds + CustomFeed(UUID.randomUUID().toString(), name.trim(), query.trim(), mediaOnly)
        store.saveFeeds(feeds)
    }

    fun removeFeed(id: String) {
        feeds = feeds.filter { it.id != id }
        store.saveFeeds(feeds)
        if (activeFeed?.id == id) activeFeed = null
    }

    fun loadTrends(force: Boolean = false) {
        val current = session ?: return
        if (trendsReady && !force) return
        viewModelScope.launch {
            val live = if (current.isWeb) {
                withContext(Dispatchers.IO) { runCatching { web.trends(current.cookies!!) }.getOrDefault(emptyList()) }
            } else emptyList()
            trendsLive = live.isNotEmpty()
            trends = live.ifEmpty { stubTrends }
            trendsReady = true
        }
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
                preferWeb(current, { web.people(it, id, kind).first }) { client.people(current.accessToken, id, kind) }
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

    // ---- actions ----

    fun like(post: Post) = act(post, { current ->
        val on = !current.liked
        current.copy(liked = on, likes = (current.likes + if (on) 1 else -1).coerceAtLeast(0))
    }, { cookies -> if (post.liked) web.unlike(cookies, post.id) else web.like(cookies, post.id) }) { token, id ->
        if (post.liked) client.unlike(token, id, post.id) else client.like(token, id, post.id)
    }

    fun savePost(post: Post) {
        val target = look.saveTarget
        if (target == "local" || target == "both") {
            val on = localSaves.none { it.id == post.id }
            localSaves = if (on) listOf(post.copy(saved = true)) + localSaves else localSaves.filter { it.id != post.id }
            store.saveLocalSaves(localSaves)
            toast = if (on) "Saved on this phone" else "Removed from this phone"
            if (target == "local") {
                patch(post.id) { it.copy(saved = on) }
                return
            }
        }
        act(post, { current -> current.copy(saved = !current.saved) }, { cookies ->
            if (post.saved) web.unbookmark(cookies, post.id) else web.bookmark(cookies, post.id)
        }) { token, id ->
            if (post.saved) client.unbookmark(token, id, post.id) else client.bookmark(token, id, post.id)
        }
    }

    fun repost(post: Post) = act(post, { current ->
        val on = !current.reposted
        current.copy(reposted = on, reposts = (current.reposts + if (on) 1 else -1).coerceAtLeast(0))
    }, { cookies -> if (post.reposted) web.unrepost(cookies, post.id) else web.repost(cookies, post.id) }) { token, id ->
        if (post.reposted) client.unrepost(token, id, post.id) else client.repost(token, id, post.id)
    }

    fun deletePost(post: Post) {
        val current = session ?: return
        launchLoad {
            withContext(Dispatchers.IO) {
                preferWeb(current, { web.remove(it, post.id) }) { client.remove(current.accessToken, post.id) }
            }
            fun drop(rows: List<Post>) = rows.filter { it.id != post.id }
            home = drop(home)
            alerts = drop(alerts)
            saved = drop(saved)
            found = drop(found)
            feedPosts = drop(feedPosts)
            listPosts = drop(listPosts)
            thread = drop(thread)
            profilePosts = drop(profilePosts)
        }
    }

    fun publish(text: String, replyTo: String?, quoteOf: String? = null, draftId: String? = null, image: ByteArray? = null, mime: String = "image/jpeg", done: () -> Unit) {
        val current = session ?: return
        val body = text.trim()
        if (body.isBlank() && image == null) return
        launchLoad {
            withContext(Dispatchers.IO) {
                if (image != null) {
                    if (!current.isWeb) throw IllegalStateException("Photo posts need the free web sign-in.")
                    val id = web.uploadImage(current.cookies!!, image, mime)
                    web.postWithMedia(current.cookies, body, replyTo, quoteOf, listOf(id))
                } else {
                    preferWeb(current, { web.post(it, body, replyTo, quoteOf) }) { client.post(current.accessToken, body, replyTo, quoteOf) }
                }
            }
            if (draftId != null) deleteDraft(draftId)
            toast = if (quoteOf != null) "Quote posted" else if (replyTo != null) "Reply posted" else "Posted"
            done()
            val active = session ?: return@launchLoad
            load("home", "", "", false)
            val open = threadId
            if (!replyTo.isNullOrBlank() && open != null) load("thread", "", open, false)
            if (active.account.id.isNotBlank() && profileId == active.account.id) load("profile", "", active.account.id, false)
        }
    }

    // ---- drafts and mutes ----

    fun saveDraft(text: String, replyTo: String?, quoteOf: String?, id: String? = null): String? {
        if (text.isBlank()) return null
        val draftId = id ?: UUID.randomUUID().toString()
        drafts = listOf(Draft(draftId, text, replyTo, quoteOf)) + drafts.filter { it.id != draftId }
        store.saveDrafts(drafts)
        return draftId
    }

    fun deleteDraft(id: String) {
        drafts = drafts.filter { it.id != id }
        store.saveDrafts(drafts)
    }

    fun addMute(pattern: String, kind: String) {
        val clean = pattern.trim()
        if (clean.isBlank()) return
        if (kind == "regex" && runCatching { Regex(clean) }.isFailure) {
            error = "That pattern is not a valid regex."
            return
        }
        mutes = mutes + MuteRule(UUID.randomUUID().toString(), clean, kind)
        store.saveMutes(mutes)
    }

    fun toggleMute(id: String) {
        mutes = mutes.map { if (it.id == id) it.copy(active = !it.active) else it }
        store.saveMutes(mutes)
    }

    fun removeMute(id: String) {
        mutes = mutes.filter { it.id != id }
        store.saveMutes(mutes)
    }

    fun isMuted(post: Post) = mutes.any { it.matches(post) }

    // ---- downloads ----

    fun download(item: MediaItem, size: String, format: String, variant: VideoVariant? = null) {
        val id = UUID.randomUUID().toString()
        val base = "nexly-" + item.url.substringAfterLast('/').substringBefore('?').substringBefore('.').take(28).ifBlank { id.take(8) }
        val video = item.isVideo
        val url = if (video) (variant?.url ?: item.variants.firstOrNull()?.url ?: item.url) else item.url
        val fmt = if (video) "mp4" else format
        downloads = listOf(DownloadJob(id, base, url, if (video) "video" else "image", if (video) (variant?.label ?: "best") else size, fmt, "saving")) + downloads
        viewModelScope.launch {
            try {
                if (video) {
                    val job = withContext(Dispatchers.IO) { saver.enqueueVideo(url, "$base.mp4") }
                    toast = "Downloading video…"
                    while (true) {
                        delay(600)
                        val (status, progress) = withContext(Dispatchers.IO) { saver.videoProgress(job) }
                        updateJob(id) { it.copy(status = status, progress = progress, detail = if (status == "done") "Saved to Downloads/Nexly" else it.detail) }
                        if (status != "saving") {
                            toast = if (status == "done") "Video saved to Downloads/Nexly" else "Video download failed"
                            break
                        }
                    }
                } else {
                    val path = withContext(Dispatchers.IO) {
                        saver.saveImage(url, base, size, fmt) { p -> viewModelScope.launch { updateJob(id) { it.copy(progress = p) } } }
                    }
                    updateJob(id) { it.copy(status = "done", progress = 1f, detail = path) }
                    toast = path
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (caught: Exception) {
                updateJob(id) { it.copy(status = "failed", detail = caught.message ?: "Download failed") }
                toast = caught.message ?: "Download failed"
            }
        }
    }

    private fun updateJob(id: String, change: (DownloadJob) -> DownloadJob) {
        downloads = downloads.map { if (it.id == id) change(it) else it }
    }

    fun consumeToast() {
        toast = null
    }

    fun checkUpdate() {
        viewModelScope.launch {
            try {
                val latest = withContext(Dispatchers.IO) {
                    val req = okhttp3.Request.Builder().url("https://api.github.com/repos/OmniPy1/nexly/releases/latest").header("Accept", "application/vnd.github+json").build()
                    okhttp3.OkHttpClient().newCall(req).execute().use { it.body?.string().orEmpty() }
                }
                val tag = org.json.JSONObject(latest).optString("tag_name")
                val current = "v" + app.nexly.client.BuildConfig.VERSION_NAME
                updateNote = when {
                    tag.isBlank() -> "Could not check for updates."
                    tag == current -> "You're on the latest ($current)."
                    else -> "Update $tag is ready. Install it from the GitHub release."
                }
            } catch (caught: Exception) {
                updateNote = caught.message
            }
        }
    }

    fun say(message: String) {
        toast = message
    }

    // ---- look and device ----

    fun updateLook(next: Look) {
        look = next
        client.saveLook(next)
    }

    /** Tunes motion to the panel refresh rate and to low-RAM phones. */
    fun noteDevice(hz: Int, lowRam: Boolean) {
        val detected = hz.coerceIn(30, 240)
        val fpsWasAuto = look.fps == nearest(look.panelHz)
        val autoFps = if (lowRam) minOf(nearest(detected), 60) else nearest(detected)
        val smooth = when {
            !fpsWasAuto -> look.smoothness
            lowRam -> "calm"
            look.smoothness == "balanced" && detected >= 90 -> "fluid"
            else -> look.smoothness
        }
        val next = look.copy(panelHz = detected, lowRam = lowRam, fps = if (fpsWasAuto) autoFps else look.fps, smoothness = smooth)
        if (next != look) updateLook(next)
    }

    fun refreshMe() {
        val current = session ?: return
        if (meFresh) return
        meFresh = true
        viewModelScope.launch {
            try {
                val account = withContext(Dispatchers.IO) {
                    preferWeb(current, { web.user(it, current.account.id) }) { client.me(current.accessToken) }
                }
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
        flight?.cancel()
        val id = session?.account?.id
        if (id != null) {
            client.forget(id)
            store.clearCache(id)
        }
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
        if (look.offlineCache) home = store.cachedHome(next.account.id)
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

    fun clearDownloads() {
        downloads = emptyList()
    }

    fun follow(account: Account) {
        val current = session ?: return
        if (account.id == current.account.id) return
        val on = !account.youFollow
        if (profile?.id == account.id) profile = account.copy(youFollow = on)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (current.isWeb) web.follow(current.cookies!!, account.id, on)
                    else if (on) client.follow(current.accessToken, current.account.id, account.id)
                    else client.unfollow(current.accessToken, current.account.id, account.id)
                }
                say(if (on) "Following @${account.handle}" else "Unfollowed @${account.handle}")
            } catch (caught: CancellationException) {
                throw caught
            } catch (caught: Exception) {
                if (profile?.id == account.id) profile = account
                error = caught.message
            }
        }
    }

    fun muteProfile(account: Account) {
        addMute("@${account.handle}", "handle")
        say("Muted @${account.handle}")
    }

    fun blockProfile(account: Account) {
        val current = session ?: return
        if (account.id == current.account.id) return
        val on = account.id !in blocked
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (current.isWeb) web.block(current.cookies!!, account.id, on)
                    else if (on) client.block(current.accessToken, current.account.id, account.id)
                    else client.unblock(current.accessToken, current.account.id, account.id)
                }
                blocked = if (on) blocked + account.id else blocked - account.id
                say(if (on) "Blocked @${account.handle}" else "Unblocked @${account.handle}")
            } catch (caught: CancellationException) {
                throw caught
            } catch (caught: Exception) {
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
        .put("imageSize", look.imageSize)
        .put("videoQuality", look.videoQuality)
        .put("actionBar", look.actionBar)
        .put("mediaGrid", look.mediaGrid)
        .put("saveTarget", look.saveTarget)
        .put("navLabels", look.navLabels)
        .put("doubleTapLike", look.doubleTapLike)
        .put("offlineCache", look.offlineCache)
        .put("haptics", look.haptics)
        .put("autoPlay", look.autoPlay)
        .put("mutes", org.json.JSONArray(mutes.map { org.json.JSONObject().put("pattern", it.pattern).put("kind", it.kind).put("active", it.active) }))
        .put("feeds", org.json.JSONArray(feeds.map { org.json.JSONObject().put("name", it.name).put("query", it.query).put("mediaOnly", it.mediaOnly) }))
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
                    imageSize = json.optString("imageSize", look.imageSize),
                    videoQuality = json.optString("videoQuality", look.videoQuality),
                    actionBar = json.optString("actionBar", look.actionBar),
                    mediaGrid = json.optString("mediaGrid", look.mediaGrid),
                    saveTarget = json.optString("saveTarget", look.saveTarget),
                    navLabels = json.optBoolean("navLabels", look.navLabels),
                    doubleTapLike = json.optBoolean("doubleTapLike", look.doubleTapLike),
                    offlineCache = json.optBoolean("offlineCache", look.offlineCache),
                    haptics = json.optBoolean("haptics", look.haptics),
                    autoPlay = json.optString("autoPlay", look.autoPlay).ifBlank { look.autoPlay },
                ),
            )
            val muteArr = json.optJSONArray("mutes")
            if (muteArr != null) {
                mutes = (0 until muteArr.length()).mapNotNull { muteArr.optJSONObject(it) }.map { o ->
                    MuteRule(java.util.UUID.randomUUID().toString(), o.optString("pattern"), o.optString("kind", "word"), o.optBoolean("active", true))
                }
                store.saveMutes(mutes)
            }
            val feedArr = json.optJSONArray("feeds")
            if (feedArr != null) {
                feeds = (0 until feedArr.length()).mapNotNull { feedArr.optJSONObject(it) }.map { o ->
                    CustomFeed(java.util.UUID.randomUUID().toString(), o.optString("name"), o.optString("query"), o.optBoolean("mediaOnly"))
                }.filter { it.name.isNotBlank() && it.query.isNotBlank() }
                store.saveFeeds(feeds)
            }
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

    // ---- internals ----

    private fun hasApi(current: Session) = current.accessToken.isNotBlank() && current.accessToken != "web"

    private fun alertsQuery(current: Session): String {
        val handle = current.account.handle
        return when (alertsKind) {
            "replies" -> "to:$handle -from:$handle"
            "all" -> "@$handle OR to:$handle"
            else -> "@$handle -from:$handle"
        }
    }

    private fun searchProduct(kind: String): String {
        if (kind != "search") return "Latest"
        return when (searchFilter) {
            "Top" -> "Top"
            "People" -> "People"
            else -> "Latest"
        }
    }

    private fun filteredQuery(query: String, kind: String): String {
        if (kind != "search") return query
        return if (searchFilter == "Media" && "filter:" !in query) "$query filter:media" else query
    }

    /**
     * Runs [webCall] when this account has web cookies, and falls back to the official API
     * when the web path fails and the account also has an OAuth token.
     */
    private fun <T> preferWeb(current: Session, webCall: (String) -> T, apiCall: () -> T): T {
        val cookies = current.cookies
        if (cookies.isNullOrBlank()) return apiCall()
        return try {
            webCall(cookies)
        } catch (caught: Exception) {
            if (caught is CancellationException) throw caught
            if (hasApi(current)) apiCall() else throw caught
        }
    }

    private fun act(post: Post, copy: (Post) -> Post, webCall: (String) -> Unit, call: (String, String) -> Unit) {
        val current = session ?: return
        val before = find(post.id) ?: post
        patch(post.id, copy)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    preferWeb(current, webCall) { call(current.accessToken, current.account.id) }
                }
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
            ?: feedPosts.find { it.id == id }
            ?: listPosts.find { it.id == id }
            ?: thread.find { it.id == id }
            ?: profilePosts.find { it.id == id }

    private fun patch(id: String, copy: (Post) -> Post) {
        home = home.map { if (it.id == id) copy(it) else it }
        alerts = alerts.map { if (it.id == id) copy(it) else it }
        saved = saved.map { if (it.id == id) copy(it) else it }
        found = found.map { if (it.id == id) copy(it) else it }
        feedPosts = feedPosts.map { if (it.id == id) copy(it) else it }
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
            } catch (limited: RateLimitedException) {
                error = limited.message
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
            if (kind == "home") offline = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (caught: Exception) {
            if (caught is WebSessionExpiredException || !recover(caught)) {
                if (kind == "home" && !append && look.offlineCache) {
                    val cached = store.cachedHome(current.account.id)
                    if (cached.isNotEmpty()) {
                        home = cached
                        offline = true
                    }
                }
                throw caught
            }
            val latest = session ?: return
            apply(kind, query, listId, append, latest)
        }
    }

    private suspend fun apply(kind: String, query: String, listId: String, append: Boolean, current: Session) {
        val key = when (kind) {
            "search" -> "search:$query"
            "feed" -> "feed:$query"
            "list" -> "list:$listId"
            "thread" -> "thread:$listId"
            "profile" -> "profile:$listId"
            "home" -> if (forYou) "home:foryou" else "home"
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
            "feed" -> {
                val rows = if (activeFeed?.mediaOnly == true) result.posts.filter { it.media.isNotEmpty() } else result.posts
                feedPosts = place(append, feedPosts, rows)
                feedMore = more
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
                if (!append && look.offlineCache && home.isNotEmpty()) store.cacheHome(current.account.id, home)
            }
        }
    }

    private fun fetch(kind: String, current: Session, query: String, listId: String, page: String?): Page {
        val token = current.accessToken
        val userId = current.account.id
        return preferWeb(current, { cookies ->
            when (kind) {
                "alerts" -> web.search(cookies, alertsQuery(current), page)
                "saved" -> web.bookmarks(cookies, page)
                "search", "feed" -> web.search(cookies, filteredQuery(query, kind), page, searchProduct(kind))
                "list" -> web.listPosts(cookies, listId, page)
                "lists" -> if (hasApi(current)) Page(lists = client.lists(token, userId)) else throw IllegalStateException("Lists need OAuth sign-in for now.")
                "thread" -> Page(posts = web.thread(cookies, listId))
                "profile" -> web.userTweets(cookies, listId, page).copy(account = web.user(cookies, listId))
                else -> web.home(cookies, page, forYou)
            }
        }) {
            when (kind) {
                "alerts" -> client.mentions(token, userId, page)
                "saved" -> client.bookmarks(token, userId, page)
                "search", "feed" -> client.search(token, filteredQuery(query, kind), page)
                "list" -> client.listPosts(token, listId, page)
                "lists" -> Page(lists = client.lists(token, userId))
                "thread" -> Page(posts = client.thread(token, listId))
                "profile" -> client.userTweets(token, listId, page).copy(account = client.user(token, listId))
                else -> client.home(token, userId, page)
            }
        }
    }

    private fun place(append: Boolean, current: List<Post>, incoming: List<Post>) =
        (if (append) current + incoming else incoming).distinctBy { it.id }

    private suspend fun store(token: JSONObject) {
        val access = token.optString("access_token")
        if (access.isBlank()) throw IllegalStateException("X did not return a token.")
        val account = withContext(Dispatchers.IO) { client.me(access) }
        val refresh = token.optString("refresh_token").ifBlank { session?.refreshToken }
        val cookies = client.loadAccounts().find { it.account.id == account.id }?.cookies
        val next = Session(access, refresh, account, cookies)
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
        feedPosts = emptyList()
        activeFeed = null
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
        feedMore = false
        listMore = false
        profileMore = false
        alertsReady = false
        savedReady = false
        listsReady = false
        trendsReady = false
        trends = emptyList()
        searchQuery = ""
        offline = false
        meFresh = false
        cursors.clear()
        busy = false
        error = null
    }
}

/** Shown when the live Explore call is unavailable (official API path, or X changed the shape). */
private val stubTrends = listOf(
    Trend("Android", "Technology", "Suggested"),
    Trend("Jetpack Compose", "Technology", "Suggested"),
    Trend("#Privacy", "Trending", "Suggested"),
    Trend("Open source", "Technology", "Suggested"),
    Trend("AMOLED", "Design", "Suggested"),
    Trend("#OnThisDay", "Trending", "Suggested"),
    Trend("Space", "Science", "Suggested"),
    Trend("NBA", "Sports", "Suggested"),
)

fun panelHz(context: Context): Int {
    val display = if (Build.VERSION.SDK_INT >= 30) {
        context.display
    } else {
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
    }
    return display?.refreshRate?.toInt()?.takeIf { it > 0 } ?: 60
}

/** Low-RAM or small-heap phones get calmer animations. */
fun isLowRam(context: Context): Boolean {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    return manager.isLowRamDevice || manager.memoryClass < 192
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
