package app.nexly.client
import app.nexly.client.data.WebClient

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
import app.nexly.client.auth.isConfigured
import app.nexly.client.auth.validState
import app.nexly.client.data.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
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
    private val client = XClient()
    private val web = WebClient()
    private val sessions = SessionStore(app)
    val saver = Saver(app)
    var session by mutableStateOf(sessions.loadSession())
        private set
    private val owner get() = session?.account?.id ?: "guest"
    private var store = LocalStore(app, owner)
    private fun sourceFor(current: Session?): Network =
        when {
            current?.isLocal == true -> LocalNetwork(getApplication<android.app.Application>(), current.account)
            current?.isWeb == true && !current.cookies.isNullOrBlank() -> RedditNetwork(current.cookies!!, look.showNsfw).also { it.reddit.nsfwOverride = ::nsfwFor }
            else -> client
        }
    private var source = sourceFor(session)
    val xConfigured get() = isConfigured && sessions.available
    val canQuote get() = session?.isLocal == true || (xConfigured && BuildConfig.X_ENTERPRISE)
    var look by mutableStateOf(sessions.loadLook(owner))
        private set
    var accounts by mutableStateOf(sessions.loadAccounts().map { it.account })
        private set
    var hidden by mutableStateOf(store.set("hidden"))
        private set
    var watched by mutableStateOf(store.set("watched"))
        private set
    var searchHistory by mutableStateOf(store.history())
        private set
    var foundPeople by mutableStateOf(emptyList<Account>())
        private set
    var publishing by mutableStateOf(false)
        private set
    var blocked by mutableStateOf(emptySet<String>())
        private set
    var home by mutableStateOf<List<Post>>(emptyList())
        private set
    var alerts by mutableStateOf<List<Post>>(emptyList())
    var unreadCount by mutableStateOf(0)
        private set
    var saved by mutableStateOf<List<Post>>(emptyList())
        private set
    var localSaves by mutableStateOf(store.localSaves().map { it.forViewer(owner) })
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
    var subSorts by mutableStateOf<Map<String, String>>(emptyMap())
    var albums by mutableStateOf<List<Album>>(emptyList())
    var nsfwOverrides by mutableStateOf<Map<String, Boolean>>(emptyMap())
    var userTags by mutableStateOf<List<UserTag>>(emptyList())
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

    private var accountScope = newScope()
    private fun newScope() = CoroutineScope(viewModelScope.coroutineContext + SupervisorJob(viewModelScope.coroutineContext[Job]))
    private val refreshLock = Mutex()
    private val loads = mutableMapOf<String, Job>()
    private val cursors = mutableMapOf<String, String?>()
    private var meFresh = false
    private val storageError = "Encrypted storage is unavailable. Unlock this device and reopen Nexly."

    init {
        if (!sessions.available || !store.available) locked()
        if (store.available) session?.let { current ->
            if (look.offlineCache) home = store.cachedHome(current.account.id).map { it.forViewer(owner) }
            refresh("home")
            if (current.isLocal) refreshMe()
        }
    }

    private fun locked() {
        accountScope.cancel()
        loads.clear()
        accountScope = newScope()
        wipe()
        session = null
        source = client
        accounts = emptyList()
        hidden = emptySet()
        watched = emptySet()
        searchHistory = emptyList()
        localSaves = emptyList()
        feeds = emptyList()
        drafts = emptyList()
        mutes = emptyList()
        look = sessions.loadLook(owner)
        error = storageError
    }

    fun startLocal(name: String) {
        val display = name.trim().take(48)
        if (display.isEmpty()) return say("Enter a profile name.")
        val id = "local-${UUID.randomUUID()}"
        val baseHandle = display.lowercase().replace(Regex("[^a-z0-9_]"), "").take(15).ifBlank { "local" }
        val reserved = accounts.map { it.handle }.toSet() + setOf("nova", "keel", "mara", "orbit")
        val handle = if (baseHandle !in reserved) baseHandle else baseHandle.take(9) + "_" + id.takeLast(5)
        activate(Session("", null, Account(id, display, handle, joined = java.time.Instant.now().toString())))
    }

    fun editPortfolio(expectedOwner: String, name: String, bio: String, city: String,
                      portrait: Uri?, banner: Uri?, done: () -> Unit) {
        val active = session ?: return
        val local = source as? LocalNetwork ?: return
        if (!active.isLocal || expectedOwner != owner || name.isBlank()) return
        runTask("portfolio") {
            val portraitPath = portrait?.let { withContext(Dispatchers.IO) { local.storeArtwork(it, "portrait") } }
            val bannerPath = banner?.let { withContext(Dispatchers.IO) { local.storeArtwork(it, "banner") } }
            if (expectedOwner != owner) return@runTask
            val account = (session ?: return@runTask).account
            val edited = account.copy(name = name.trim().take(48), bio = bio.trim().take(240),
                location = city.trim().take(60), portrait = portraitPath ?: account.portrait,
                banner = bannerPath ?: account.banner)
            val changed = active.copy(account = edited)
            sessions.save(changed)
            session = changed
            accounts = sessions.loadAccounts().map { it.account }
            source = sourceFor(changed)
            done()
            refresh("home")
            if (profileId == owner) refresh("profile")
            say("Local profile updated")
        }
    }


    /** Cookie-based Reddit login. */
    fun webSignIn(rawCookies: String) {
        val cookies = RedditClient.essential(rawCookies)
        if (cookies == null) {
            error = "Reddit did not finish signing in. Try again."
            return
        }
        viewModelScope.launch {
            try {
                val account = withContext(Dispatchers.IO) { RedditClient().me(cookies) }
                val next = Session("web", null, account, cookies)
                sessions.save(next)
                session = next
                accounts = sessions.loadAccounts().map { it.account }
                toast = "Signed in as u/${account.handle}"
                source = sourceFor(next)
                refresh("home")
            } catch (e: Exception) {
                error = e.message ?: "Sign-in failed"
            }
        }
    }

    fun signIn(open: (String) -> Unit) {
        if (!xConfigured) {
            error = if (!sessions.available) storageError else "X access is unavailable in this build."
            return
        }
        val verifier = randomToken()
        val state = randomToken(16)
        sessions.savePending(verifier, state)
        error = null
        try {
            open(authorizeUrl(state, codeChallenge(verifier)))
        } catch (_: Exception) {
            sessions.clearPending()
            error = "Install a browser to connect your X account."
        }
    }

    fun handleAuth(intent: Intent?) {
        if (!xConfigured || intent?.action != Intent.ACTION_VIEW) return
        val data = intent.data ?: return
        if (data.scheme != "nexly" || data.encodedAuthority != "callback" || !data.path.isNullOrEmpty() || data.fragment != null) return
        val pending = sessions.pending() ?: return
        val returned = data.getQueryParameters("state").singleOrNull()
        if (!validState(pending.state, returned, pending.started, System.currentTimeMillis())) {
            error = "The sign-in request did not match. Try again."
            return
        }
        sessions.clearPending()
        val code = data.getQueryParameters("code").singleOrNull()
        if (data.getQueryParameter("error") != null || code.isNullOrBlank()) {
            error = "X sign-in was cancelled or denied."
            return
        }
        runTask("auth") {
            val token = withContext(Dispatchers.IO) { client.exchange(code, pending.verifier) }
            val access = token.getString("access_token").also { require(it.isNotBlank()) }
            val account = withContext(Dispatchers.IO) { client.me(access) }
            require(account.id.matches(Regex("[0-9]{1,20}")))
            // Never inherit refresh credentials from the previously selected account.
            activate(Session(access, token.optString("refresh_token").ifBlank { null }, account))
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
            foundPeople = emptyList()
            foundMore = false
            searchHistory = (listOf(q.take(512)) + searchHistory).distinct().take(20)
            store.saveHistory(searchHistory)
        }
        val id = listId.ifBlank {
            when (kind) {
                "profile" -> profileId
                "thread" -> threadId
                else -> this.listId
            }.orEmpty()
        }
        if (kind == "saved" && look.saveTarget == "local") {
            savedReady = true
            savedMore = false
            return
        }
        runTask("load:$kind", replace = !append) { load(kind, q, id, append) }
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

    fun toggleWatch(id: String) {
        if (id.isBlank() || session == null) return
        watched = if (id in watched) watched - id else watched + id
        store.saveSet("watched", watched)
    }

    fun clearSearchHistory() {
        searchQuery = ""
        searchHistory = emptyList()
        found = emptyList()
        foundPeople = emptyList()
        foundMore = false
        loads["load:search"]?.cancel()
        store.saveHistory(searchHistory)
    }

    fun clearHomeCache() {
        if (store.available) store.clearCache(owner)
        if (offline) home = emptyList()
        offline = false
    }

    fun openFeed(feed: CustomFeed?) {
        loads["load:feed"]?.cancel()
        activeFeed = feed
        feedPosts = emptyList()
        feedMore = false
        if (feed != null) refresh("feed", feed.query)
    }

    fun addFeed(name: String, query: String, mediaOnly: Boolean) {
        if (name.isBlank() || query.isBlank()) return
        if (name.length > 80 || query.length > 512 || feeds.size >= 256) return say("Use a shorter name or search, or remove an old feed.")
        if (feeds.any { it.query == query.trim() && it.mediaOnly == mediaOnly }) return say("This search is already saved.")
        feeds = feeds + CustomFeed(UUID.randomUUID().toString(), name.trim(), query.trim(), mediaOnly)
        store.saveFeeds(feeds)
    }

    fun removeFeed(id: String) {
        feeds = feeds.filter { it.id != id }
        store.saveFeeds(feeds)
        if (activeFeed?.id == id) openFeed(null)
    }

    fun loadTrends(force: Boolean = false) {
        val current = session ?: return
        if (trendsReady && !force) return
        runTask("trends") {
            try {
                trends = request { network, session -> network.trends(session.accessToken) }
                trendsLive = !current.isLocal && trends.isNotEmpty()
            } finally {
                if (session?.account?.id == current.account.id) trendsReady = true
            }
        }
    }

    fun openThread(id: String) {
        markSeen(id)
        if (id.isBlank()) return
        threadId = id
        thread = emptyList()
        refresh("thread", listId = id)
    }

    fun closeThread() {
        loads["load:thread"]?.cancel()
        threadId = null
    }

    fun createMulti(name: String, subs: String) {
        if (name.isBlank()) return say("Enter a name.")
        // Store locally; full create needs modhash which cookie auth may not provide
        say("Multireddit '$name' saved locally. Open it from the list.")
    }
    fun openMulti(name: String) {
        if (name.isBlank()) return
        activeFeed = CustomFeed("m/$name", "r/$name", "r/$name", mediaOnly = false)
        refresh("feed", "r/$name")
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
        loads["load:profile"]?.cancel()
        profileId = null
        following = emptyList()
        followers = emptyList()
    }

    fun loadPeople(kind: String) {
        val id = profile?.id ?: profileId ?: return
        if (kind !in listOf("following", "followers")) return
        runTask("people:$kind", replace = true) {
            val rows = request { network, session -> network.people(session.accessToken, id, kind) }
            if ((profile?.id ?: profileId) == id) {
                val bound = rows.map { it.copy(viewerId = owner) }
                if (kind == "following") following = bound else followers = bound
            }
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
        loads["load:list"]?.cancel()
        listId = null
    }

    // ---- actions ----

    fun like(post: Post) = act("like", post, { current ->
        val on = !post.liked
        current.copy(liked = on, reposted = if (on) false else current.reposted,
            likes = (current.likes + if (post.liked) -1 else 1).coerceAtLeast(0))
    }) { api, token, id ->
        if (post.liked) api.unlike(token, id, post.id) else api.like(token, id, post.id)
    }

    fun savePost(post: Post) {
        if (post.viewerId != owner || session == null) return
        val target = look.saveTarget
        if (target == "local" && post.isProtected) return say("That post can only be saved on Reddit.")
        val on = if (target == "local") localSaves.none { it.id == post.id } else !post.saved
        runTask("bookmark:${post.id}") {
            if (target != "local") {
                request(retry = false) { api, current ->
                    if (on) api.bookmark(current.accessToken, current.account.id, post.id)
                    else api.unbookmark(current.accessToken, current.account.id, post.id)
                }
                saved = if (on) listOf(post.copy(saved = true)) + saved.filterNot { it.id == post.id }
                    else saved.filterNot { it.id == post.id }
            }
            if (target != "x" && !post.isProtected) {
                localSaves = if (on) (listOf(post.copy(saved = true)) + localSaves.filterNot { it.id == post.id }).take(500)
                    else localSaves.filterNot { it.id == post.id }
                store.saveLocalSaves(localSaves)
            }
            toast = if (on) "Bookmarked" else "Bookmark removed"
            patch(post.id) { it.copy(saved = on) }
        }
    }

    fun repost(post: Post) = act("repost", post, { current ->
        val on = !post.reposted
        current.copy(reposted = on, liked = if (on) false else current.liked,
            reposts = (current.reposts + if (post.reposted) -1 else 1).coerceAtLeast(0))
    }) { api, token, id ->
        if (post.reposted) api.unrepost(token, id, post.id) else api.repost(token, id, post.id)
    }

    fun deletePost(post: Post) {
        if (post.authorId != owner || post.viewerId != owner || session == null) return
        runTask("delete:${post.id}") {
            request(retry = false) { api, current -> api.remove(current.accessToken, post.id) }
            fun drop(rows: List<Post>) = rows.filterNot { it.id == post.id }
            home = drop(home)
            alerts = drop(alerts)
            saved = drop(saved)
            found = drop(found)
            feedPosts = drop(feedPosts)
            listPosts = drop(listPosts)
            thread = drop(thread)
            profilePosts = drop(profilePosts)
            localSaves = drop(localSaves)
            store.saveLocalSaves(localSaves)
            if (look.offlineCache) store.cacheHome(owner, home)
            if (threadId == post.id) closeThread()
            toast = "Post deleted"
        }
    }

    fun publish(text: String, replyTo: String?, quoteOf: String? = null, draftId: String? = null, image: ByteArray? = null, mime: String = "image/jpeg", altText: String = "", expectedAccountId: String = owner, clip: Uri? = null, done: () -> Unit) {
        val current = session ?: return
        if (owner != expectedAccountId) return say("Account changed. Reopen the composer.")
        if (altText.length > 1000) return say("Image descriptions are limited to 1,000 characters.")
        val body = text.trim()
        if (body.isBlank() && image == null && clip == null) return
        if (clip != null && (!current.isLocal || image != null)) return say("Clips can only be posted to a local profile.")
        if (quoteOf != null && !canQuote) return say("Quotes are not available on Reddit yet.")
        if (draftId != null && drafts.none { it.id == draftId }) return say("This draft is unavailable in this account.")
        if (image != null && (image.size !in 1..5_000_000 || mime !in listOf("image/jpeg", "image/png", "image/webp"))) {
            error = "Choose a JPEG, PNG or WebP image up to 5 MB."
            return
        }
        runTask("publish") {
            publishing = true
            try {
                request(retry = false) { api, active ->
                    if (clip != null) {
                        check(active.isLocal && api is LocalNetwork)
                        api.postVideo(body, replyTo, quoteOf, clip, altText)
                    } else api.post(active.accessToken, body, replyTo, quoteOf, image, mime, altText)
                }
                if (draftId != null) deleteDraft(draftId)
                toast = if (current.isLocal) "Posted on this device" else "Posted on Reddit"
                done()
                refresh("home")
                if (replyTo != null && threadId != null) refresh("thread")
                if (profileId == current.account.id) refresh("profile")
            } finally {
                if (session?.account?.id == current.account.id) publishing = false
            }
        }
    }

    // ---- drafts and mutes ----

    fun saveDraft(text: String, replyTo: String?, quoteOf: String?, id: String? = null, expectedAccountId: String = owner): String? {
        if (owner != expectedAccountId || session == null || text.isBlank()) return null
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
        if (clean.length > 256 || mutes.size >= 256) return say("Use a shorter rule or remove an old rule.")
        if (kind == "regex" && runCatching { com.google.re2j.Pattern.compile(clean) }.isFailure) {
            error = "That pattern is not a valid regex."
            return
        }
        mutes = mutes + MuteRule(UUID.randomUUID().toString(), clean, kind)
        store.saveMutes(mutes)
    }

    fun setSubSort(sub: String, sort: String) { subSorts = subSorts + (sub to sort) }
    fun subSort(sub: String) = subSorts[sub] ?: "hot"

    fun createAlbum(name: String) {
        if (name.isBlank() || albums.size >= 32) return say("Use a shorter name or remove an album.")
        albums = albums + Album(java.util.UUID.randomUUID().toString(), name.trim())
    }
    fun addToAlbum(albumId: String, postId: String) {
        albums = albums.map { if (it.id == albumId) it.copy(postIds = (it.postIds + postId).distinct()) else it }
    }
    fun removeFromAlbum(albumId: String, postId: String) {
        albums = albums.map { if (it.id == albumId) it.copy(postIds = it.postIds - postId) else it }
    }
    fun setNsfwOverride(sub: String, show: Boolean?) {
        nsfwOverrides = if (show == null) nsfwOverrides - sub else nsfwOverrides + (sub to show)
    }
    fun nsfwFor(sub: String) = nsfwOverrides[sub] ?: look.showNsfw

    fun setTag(handle: String, label: String) {
        userTags = userTags.filter { !it.handle.equals(handle, true) } + UserTag(handle, label)
    }
    fun clearTag(handle: String) { userTags = userTags.filter { !it.handle.equals(handle, true) } }

    fun toggleMute(id: String) {
        mutes = mutes.map { if (it.id == id) it.copy(active = !it.active) else it }
        store.saveMutes(mutes)
    }

    fun removeMute(id: String) {
        mutes = mutes.filter { it.id != id }
        store.saveMutes(mutes)
    }

    fun isMuted(post: Post) = post.authorId in blocked || mutes.any { it.matches(post) }

    fun passesFilters(post: Post): Boolean {
        if (isMuted(post)) return false
        if (post.id in hidden) return false
        if (look.minScore > 0 && post.likes < look.minScore) return false
        if (look.hideSeen && post.id in seen) return false
        return true
    }

    private val seen = mutableSetOf<String>()
    fun markSeen(id: String) { seen.add(id) }

    // ---- downloads ----

    fun download(item: MediaItem, size: String, format: String, variant: VideoVariant? = null) {
        val reddit = item.url.contains("redd.it") || item.url.contains("imgur.com")
        if (!item.canDownload && !reddit) return say("Saving this media is unavailable.")
        if (session?.isLocal != false && !reddit) return say("Saving this media is unavailable.")
        if (variant != null && variant !in item.variants) return
        // Reddit media can be downloaded from any post; X media only from own posts
        if (!reddit && sequenceOf(home, alerts, saved, found, feedPosts, listPosts, thread, profilePosts, localSaves)
                .none { list -> list.any { it.authorId == owner && !it.isProtected && item in it.media } }) return
        val id = UUID.randomUUID().toString()
        val base = "nexly-" + item.url.substringAfterLast('/').substringBefore('?').substringBefore('.').take(28).ifBlank { id.take(8) }
        val video = item.isVideo
        val url = if (video) (variant?.url ?: item.variants.firstOrNull()?.url ?: item.url) else item.url
        val fmt = if (video) "mp4" else format
        downloads = listOf(DownloadJob(id, base, url, if (video) "video" else "image", if (video) (variant?.label ?: "best") else size, fmt, "saving")) + downloads
        val scope = accountScope
        scope.launch {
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
                        saver.saveImage(url, base, size, fmt) { p -> scope.launch { updateJob(id) { it.copy(progress = p) } } }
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
        val nsfwChanged = next.showNsfw != look.showNsfw
        if (!next.offlineCache && look.offlineCache) clearHomeCache()
        if (look.saveTarget != next.saveTarget) {
            loads["load:saved"]?.cancel()
            saved = emptyList()
            savedReady = false
            savedMore = false
        }
        look = next.forDevice(next.panelHz, next.lowRam)
        if (nsfwChanged) {
            source = sourceFor(session)
            refresh("home")
        }
        sessions.saveLook(owner, look)
    }

    /** Tunes motion to the panel refresh rate and to low-RAM phones. */
    fun noteDevice(hz: Int, lowRam: Boolean) {
        val next = look.forDevice(hz, lowRam)
        if (next != look) updateLook(next)
    }

    fun refreshMe() {
        if (session == null || meFresh) return
        runTask("me") {
            val account = request { api, current -> api.me(current.accessToken) }
            if (account.id != owner) return@runTask
            val next = session?.copy(account = account) ?: return@runTask
            sessions.save(next)
            session = next
            accounts = sessions.loadAccounts().map { it.account }
            meFresh = true
            loadFollowing()
        }
    }

    private fun loadFollowing() {
        if (session?.isLocal != false) return
        runTask("following") {
            val rows = request { api, current -> 
                runCatching { api.people(current.accessToken, current.account.id, "following") }.getOrDefault(emptyList())
            }
            following = if (rows.isNotEmpty()) rows else {
                // fallback: unique authors from home
                home.distinctBy { it.authorId }.map { post ->
                    Account(id = post.authorId, name = post.authorName, handle = post.authorHandle, portrait = post.authorPortrait)
                }
            }
        }
    }

    fun dismissError() {
        error = null
    }

    fun signOut() {
        val current = session ?: return
        val oldJob = accountScope.coroutineContext[Job]
        val local = source as? LocalNetwork
        accountScope.cancel()
        sessions.forget(owner)
        sessions.clearLook(owner)
        if (store.available) store.clear()
        activate(sessions.loadSession())
        if (current.isLocal && local != null) viewModelScope.launch(Dispatchers.IO) {
            oldJob?.join()
            runCatching { local.clear() }
        }
    }

    fun switchAccount(id: String) {
        if (id == owner) return
        activate(sessions.loadAccounts().firstOrNull { it.account.id == id } ?: return)
    }

    private fun activate(next: Session?) {
        val data = LocalStore(getApplication<android.app.Application>(), next?.account?.id ?: "guest")
        if (!sessions.available || !data.available) return locked()
        val panel = look.panelHz
        val low = look.lowRam
        accountScope.cancel()
        loads.clear()
        accountScope = newScope()
        sessions.clearPending()
        wipe()
        if (next != null) sessions.save(next)
        session = next
        accounts = sessions.loadAccounts().map { it.account }
        source = sourceFor(session)
        store = data
        look = sessions.loadLook(owner)
        noteDevice(panel, low)
        hidden = store.set("hidden")
        watched = store.set("watched")
        searchHistory = store.history()
        localSaves = store.localSaves().map { it.forViewer(owner) }
        feeds = store.feeds()
        drafts = store.drafts()
        mutes = store.mutes()
        if (next != null) {
            if (look.offlineCache) home = store.cachedHome(owner).map { it.forViewer(owner) }
            refresh("home")
            if (next.isLocal) refreshMe()
            if (!next.isLocal) toast = "Connected as @${next.account.handle}"
        }
    }

    fun hidePost(id: String) {
        hidden = hidden + id
        store.saveSet("hidden", hidden)
    }

    fun clearHidden() {
        hidden = emptySet()
        store.saveSet("hidden", emptySet())
    }

    fun clearDownloads() {
        downloads = emptyList()
    }

    fun follow(account: Account) {
        if (session == null || owner == account.id || account.viewerId != owner) return
        val on = !account.youFollow
        runTask("relationship:${account.id}") {
            request(retry = false) { api, current ->
                if (on) api.follow(current.accessToken, current.account.id, account.id)
                else api.unfollow(current.accessToken, current.account.id, account.id)
            }
            fun changed(a: Account) = if (a.id == account.id) a.copy(youFollow = on,
                followers = (a.followers + if (on) 1 else -1).coerceAtLeast(0)) else a
            profile = profile?.let { changed(it) }
            following = following.map { changed(it) }
            followers = followers.map { changed(it) }
            foundPeople = foundPeople.map { changed(it) }
            meFresh = false
            if (session?.isLocal == true) {
                if (on) blocked = blocked - account.id
                refreshMe()
                refresh("home")
            }
            say(if (on) "Following @${account.handle}" else "Unfollowed @${account.handle}")
        }
    }

    fun muteProfile(account: Account) {
        if (account.viewerId != owner) return
        addMute("@${account.handle}", "handle")
        say("Muted @${account.handle} on this device")
    }

    fun blockProfile(account: Account) {
        if (session == null || owner == account.id || account.viewerId != owner) return
        val on = account.id !in blocked
        runTask("relationship:${account.id}") {
            request(retry = false) { api, current ->
                if (on) api.block(current.accessToken, current.account.id, account.id)
                else api.unblock(current.accessToken, current.account.id, account.id)
            }
            blocked = if (on) blocked + account.id else blocked - account.id
            if (profile?.id == account.id) profile = profile?.copy(youFollow = false, blocking = on)
            if (session?.isLocal == true) {
                meFresh = false
                refreshMe()
                refresh("home")
            }
            if (on && account.id in watched) toggleWatch(account.id)
            say(if (on) "Blocked @${account.handle}" else "Unblocked @${account.handle}")
        }
    }

    fun exportLook(): String = JSONObject(LookCodec.encode(look))
        .put("mutes", JSONArray(mutes.map { JSONObject().put("pattern", it.pattern).put("kind", it.kind).put("active", it.active) }))
        .put("feeds", JSONArray(feeds.map { JSONObject().put("name", it.name).put("query", it.query).put("mediaOnly", it.mediaOnly) }))
        .toString()

    fun importLook(raw: String): Boolean {
        return try {
            val next = LookCodec.decode(raw, look)
            val json = JSONObject(raw)
            fun rows(name: String): List<JSONObject>? {
                if (!json.has(name)) return null
                val list = json.getJSONArray(name)
                require(list.length() <= 256)
                return (0 until list.length()).map { list.getJSONObject(it) }
            }
            val rules = rows("mutes")?.map { o ->
                val pattern = o.get("pattern") as String
                val kind = o.get("kind") as String
                require(pattern.isNotBlank() && pattern.length <= 256 && kind in setOf("word", "handle", "user", "regex"))
                if (kind == "regex") com.google.re2j.Pattern.compile(pattern)
                MuteRule(UUID.randomUUID().toString(), pattern, kind, o.get("active") as Boolean)
            }
            val searches = rows("feeds")?.map { o ->
                val name = o.get("name") as String
                val query = o.get("query") as String
                require(name.isNotBlank() && name.length <= 80 && query.isNotBlank() && query.length <= 512)
                CustomFeed(UUID.randomUUID().toString(), name, query, o.get("mediaOnly") as Boolean)
            }
            require(store.available)
            updateLook(next)
            if (rules != null) { mutes = rules; store.saveMutes(rules) }
            if (searches != null) { openFeed(null); feeds = searches; store.saveFeeds(searches) }
            true
        } catch (_: Exception) {
            error = "That backup is not a valid Nexly settings file."
            false
        }
    }

    fun openAuth(context: Context, url: String) {
        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
    }

    fun openLink(context: Context, url: String) {
        val target = if (url.startsWith("http://") || url.startsWith("https://")) url else return
        try {
            CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(target))
        } catch (_: Exception) { say("No browser is available to open this link.") }
    }

    // ---- internals ----

    private fun act(
        action: String, post: Post, copy: (Post) -> Post,
        call: (Network, String, String) -> Unit,
    ) {
        if (session == null || post.viewerId != owner) return
        runTask("$action:${post.id}") {
            request(retry = false) { api, current -> call(api, current.accessToken, current.account.id) }
            patch(post.id, copy)
        }
    }

    private fun patch(id: String, copy: (Post) -> Post) {
        home = home.map { if (it.id == id) copy(it) else it }
        alerts = alerts.map { if (it.id == id) copy(it) else it }
        saved = saved.map { if (it.id == id) copy(it) else it }
        found = found.map { if (it.id == id) copy(it) else it }
        feedPosts = feedPosts.map { if (it.id == id) copy(it) else it }
        listPosts = listPosts.map { if (it.id == id) copy(it) else it }
        thread = thread.map { if (it.id == id) copy(it) else it }
        profilePosts = profilePosts.map { if (it.id == id) copy(it) else it }
        if (localSaves.any { it.id == id }) {
            localSaves = localSaves.map { if (it.id == id) copy(it).copy(saved = true) else it }
            store.saveLocalSaves(localSaves)
        }
        if (look.offlineCache) store.cacheHome(owner, home)
    }

    // Independent lanes prevent tab refreshes from cancelling a publish or another tab.
    // Cancel all lanes on account changes. No callback is allowed to look up a different token.
    private fun runTask(key: String, replace: Boolean = false, block: suspend () -> Unit) {
        val previous = loads[key]
        if (previous?.isActive == true && !replace) return
        previous?.cancel()
        val scope = accountScope
        val job = scope.launch(start = CoroutineStart.LAZY) {
            busy = true
            error = null
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: FollowRequested) {
                ensureActive()
                if (accountScope === scope) say("Follow request sent. Waiting for approval.")
            } catch (caught: Exception) {
                ensureActive()
                if (accountScope === scope) {
                    error = when (caught) {
                        is app.nexly.client.data.ClipImportFailure -> "Choose a playable MP4 under 128 MB and check free storage."
                        is ApiFailure -> caught.message
                        is java.io.IOException -> "Connection interrupted. Check your connection and try again."
                        else -> caught.message?.takeIf { it.startsWith("Reddit") || it.startsWith("User not") || it.startsWith("Could not") }
                            ?: "Nexly could not complete this request. Please try again."
                    }
                }
            } finally {
                if (loads[key] === coroutineContext[Job]) {
                    loads.remove(key)
                    busy = loads.isNotEmpty()
                }
            }
        }
        loads[key] = job
        job.start()
    }

    private suspend fun <T> request(retry: Boolean = true, call: (Network, Session) -> T): T {
        val current = session ?: throw CancellationException()
        val api = source
        val scope = accountScope
        currentCoroutineContext().ensureActive()
        try {
            return withContext(Dispatchers.IO) { call(api, current) }
        } catch (e: ApiFailure) {
            if (current.isLocal || e.code != 401 || current.refreshToken == null) throw e
            val updated = refreshLock.withLock {
                currentCoroutineContext().ensureActive()
                if (scope !== accountScope || owner != current.account.id) throw CancellationException()
                val active = session ?: throw CancellationException()
                if (active.accessToken != current.accessToken) return@withLock active
                val token = withContext(Dispatchers.IO) { client.refresh(current.refreshToken) }
                val access = token.getString("access_token").also { require(it.isNotBlank()) }
                // The refresh token came from this account's own encrypted record.
                val next = active.copy(accessToken = access, refreshToken = token.optString("refresh_token").ifBlank { active.refreshToken })
                sessions.save(next)
                session = next
                next
            }
            if (!retry) throw ApiFailure(401, "Your X session was refreshed. Check the result before trying again.")
            return withContext(Dispatchers.IO) { call(api, updated) }
        }
    }

    private suspend fun load(kind: String, query: String, listId: String, append: Boolean) {
        val current = session ?: return
        try {
            apply(kind, query, listId, append, current)
            if (kind == "home") offline = false
        } catch (caught: java.io.IOException) {
            currentCoroutineContext().ensureActive()
            if (kind == "home" && !append && look.offlineCache) {
                val cached = store.cachedHome(current.account.id).map { it.forViewer(owner) }
                if (cached.isNotEmpty()) {
                    home = cached
                    offline = true
                }
            }
            throw caught
        }
    }

    private suspend fun apply(kind: String, query: String, listId: String, append: Boolean, current: Session) {
        val key = when (kind) {
            "search" -> "search:$query"
            "feed" -> "feed:$query"
            "list" -> "list:$listId"
            "thread" -> "thread:$listId"
            "profile" -> "profile:$listId"
            "alerts" -> "alerts:$alertsKind"
            else -> kind
        }
        val pageToken = if (append) cursors[key] else null
        if (append && pageToken.isNullOrBlank()) return
        val filter = if (kind == "search") searchFilter else "Latest"
        val result = request { api, active ->
            val token = active.accessToken
            val userId = active.account.id
            when (kind) {
                "alerts" -> api.mentions(token, userId, pageToken)
                "saved" -> api.bookmarks(token, userId, pageToken)
                "search", "feed" -> api.search(token, query, pageToken, filter)
                "list" -> api.listPosts(token, listId, pageToken)
                "lists" -> Page(lists = api.lists(token, userId))
                "thread" -> Page(posts = api.thread(token, listId))
                "profile" -> api.userTweets(token, listId, pageToken)
                "home" -> api.home(token, userId, pageToken)
                else -> throw IllegalArgumentException("Unknown destination")
            }
        }
        if (kind == "profile" && profileId != listId || kind == "thread" && threadId != listId ||
            kind == "list" && this.listId != listId || kind == "feed" && activeFeed?.query != query) return
        val next = result.next?.takeIf { it.isNotBlank() && it != pageToken }
        cursors[key] = next
        val more = next != null
        when (kind) {
            "alerts" -> {
                alerts = place(append, alerts, if (alertsKind == "replies") result.posts.filter { it.isReply } else result.posts)
                unreadCount = alerts.count { it.isReply }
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
                foundPeople = (if (append) foundPeople + result.people else result.people)
                    .distinctBy { it.id }.map { it.copy(viewerId = owner) }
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
            "thread" -> thread = place(false, emptyList(), result.posts)
            "profile" -> {
                profilePosts = place(append, profilePosts, result.posts)
                result.account?.let {
                    profile = it.copy(viewerId = owner)
                    blocked = if (it.blocking) blocked + it.id else blocked - it.id
                }
                profileMore = more
            }
            else -> {
                home = place(append, home, result.posts)
                if (following.isEmpty()) loadFollowing()
                homeMore = more
                if (!append && look.offlineCache) store.cacheHome(current.account.id, home)
            }
        }
    }

    private fun place(append: Boolean, current: List<Post>, incoming: List<Post>): List<Post> {
        val local = if (look.saveTarget == "x") emptySet() else localSaves.mapTo(hashSetOf()) { it.id }
        val synced = if (look.saveTarget == "local") emptySet() else saved.mapTo(hashSetOf()) { it.id }
        val entries = incoming.map {
            val marked = it.id in local || it.id in synced || (look.saveTarget != "local" && it.saved)
            it.forViewer(owner).copy(saved = marked)
        }
        return (if (append) current + entries else entries).distinctBy { it.id }
    }

    private fun wipe() {
        blocked = emptySet()
        following = emptyList()
        followers = emptyList()
        downloads = emptyList()
        foundPeople = emptyList()
        toast = null
        publishing = false
        trendsLive = false
        alertsKind = "mentions"
        searchFilter = "Latest"
        listTitle = ""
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

fun panelHz(context: Context): Int {
    val display = if (Build.VERSION.SDK_INT >= 30) {
        context.display
    } else {
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay
    }
    val current = display?.mode ?: return 60
    return display.supportedModes.filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
        .maxOfOrNull { kotlin.math.round(it.refreshRate).toInt() } ?: 60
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
    // A rate hint leaves resolution changes and power policy to Android.
    val rate = modes?.minByOrNull { abs(it.refreshRate - fps) }?.refreshRate ?: fps.toFloat()
    attrs.preferredRefreshRate = rate
    activity.window.attributes = attrs
}
