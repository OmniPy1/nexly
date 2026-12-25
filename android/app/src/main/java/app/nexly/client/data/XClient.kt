package app.nexly.client.data

import android.content.Context
import app.nexly.client.auth.CLIENT_ID
import app.nexly.client.auth.REDIRECT
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class XClient(context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val prefs = context.getSharedPreferences("nexly", Context.MODE_PRIVATE)
    private val lookPrefs = context.getSharedPreferences("nexly-look", Context.MODE_PRIVATE)
    private val jsonType = "application/json".toMediaType()
    private val vault = CookieVault(context)
    private val fields =
        "tweet.fields=created_at,author_id,conversation_id,public_metrics,attachments,referenced_tweets" +
            "&expansions=author_id,attachments.media_keys,referenced_tweets.id,referenced_tweets.id.author_id,referenced_tweets.id.attachments.media_keys" +
            "&user.fields=name,username,profile_image_url" +
            "&media.fields=url,preview_image_url,type,variants,alt_text"

    fun loadSession(): Session? {
        val token = prefs.getString("token", null) ?: return null
        val id = prefs.getString("id", null) ?: return null
        val web = prefs.getBoolean("web", false)
        val cookies = if (web) vault.get(id) ?: return null else null
        return Session(
            accessToken = token,
            cookies = cookies,
            refreshToken = prefs.getString("refresh", null),
            account = Account(
                id = id,
                name = prefs.getString("name", "") ?: "",
                handle = prefs.getString("handle", "") ?: "",
                portrait = prefs.getString("portrait", null),
                bio = prefs.getString("bio", "") ?: "",
                followers = prefs.getInt("followers", 0),
                following = prefs.getInt("following", 0),
            ),
        )
    }

    fun save(session: Session) {
        writeActive(session)
        val next = readAccounts().filter { it.account.id != session.account.id } + session
        writeAccounts(next)
    }

    fun loadAccounts(): List<Session> {
        val stored = readAccounts()
        if (stored.isNotEmpty()) return stored
        val active = loadSession() ?: return emptyList()
        writeAccounts(listOf(active))
        return listOf(active)
    }

    fun forget(id: String) {
        vault.remove(id)
        val left = readAccounts().filter { it.account.id != id }
        writeAccounts(left)
        if (prefs.getString("id", null) != id) return
        if (left.isEmpty()) clearSession() else writeActive(left.first())
    }

    fun clearSession() {
        prefs.edit()
            .remove("token").remove("refresh").remove("id").remove("name").remove("handle")
            .remove("portrait").remove("bio").remove("followers").remove("following")
            .remove("web_cookies").remove("is_web").remove("web")
            .apply()
    }

    fun savePending(verifier: String, state: String) {
        prefs.edit().putString("pkce_v", verifier).putString("pkce_s", state).apply()
    }

    fun pending(): Pair<String, String>? {
        val verifier = prefs.getString("pkce_v", null) ?: return null
        val state = prefs.getString("pkce_s", null) ?: return null
        return verifier to state
    }

    fun clearPending() {
        prefs.edit().remove("pkce_v").remove("pkce_s").apply()
    }

    fun loadLook(): Look = Look(
        theme = lookPrefs.getString("theme", "amoled") ?: "amoled",
        accent = lookPrefs.getString("accent", "ice") ?: "ice",
        smoothness = lookPrefs.getString("smooth", "balanced") ?: "balanced",
        fps = lookPrefs.getInt("fps", 60),
        panelHz = lookPrefs.getInt("panel", 60),
        glass = false,
        typeScale = lookPrefs.getString("type", "md") ?: "md",
        density = lookPrefs.getString("density", "regular") ?: "regular",
        hideStories = lookPrefs.getBoolean("hideStories", false),
        dataSaver = lookPrefs.getBoolean("dataSaver", false),
        mediaFirst = lookPrefs.getBoolean("mediaFirst", false),
        captions = lookPrefs.getBoolean("captions", true),
        gestures = lookPrefs.getBoolean("gestures", true),
        imageFormat = (lookPrefs.getString("format", "jpg") ?: "jpg").let { if (it == "jpeg") "jpg" else it },
        actionBar = lookPrefs.getString("actionBar", "full") ?: "full",
        mediaGrid = lookPrefs.getString("mediaGrid", "grid") ?: "grid",
        saveTarget = lookPrefs.getString("saveTarget", "x") ?: "x",
        navLabels = lookPrefs.getBoolean("navLabels", false),
        doubleTapLike = lookPrefs.getBoolean("doubleTapLike", true),
        offlineCache = lookPrefs.getBoolean("offlineCache", true),
        haptics = lookPrefs.getBoolean("haptics", true),
        autoPlay = lookPrefs.getString("autoPlay", "wifi") ?: "wifi",
    )

    fun saveLook(look: Look) {
        lookPrefs.edit()
            .putString("theme", look.theme)
            .putString("accent", look.accent)
            .putString("smooth", look.smoothness)
            .putInt("fps", look.fps)
            .putInt("panel", look.panelHz)
            .putBoolean("glass", false)
            .putString("type", look.typeScale)
            .putString("density", look.density)
            .putBoolean("hideStories", look.hideStories)
            .putBoolean("dataSaver", look.dataSaver)
            .putBoolean("mediaFirst", look.mediaFirst)
            .putBoolean("captions", look.captions)
            .putBoolean("gestures", look.gestures)
            .putString("format", look.imageFormat)
            .putString("actionBar", look.actionBar)
            .putString("mediaGrid", look.mediaGrid)
            .putString("saveTarget", look.saveTarget)
            .putBoolean("navLabels", look.navLabels)
            .putBoolean("doubleTapLike", look.doubleTapLike)
            .putBoolean("offlineCache", look.offlineCache)
            .putBoolean("haptics", look.haptics)
            .putString("autoPlay", look.autoPlay)
            .apply()
    }

    fun loadHidden(): Set<String> = lookPrefs.getStringSet("hidden", emptySet()) ?: emptySet()

    fun saveHidden(ids: Set<String>) {
        lookPrefs.edit().putStringSet("hidden", ids).apply()
    }

    fun exchange(code: String, verifier: String): JSONObject = token(
        FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", REDIRECT)
            .add("code_verifier", verifier)
            .add("client_id", CLIENT_ID)
            .build(),
    )

    fun refresh(refreshToken: String): JSONObject = token(
        FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .add("client_id", CLIENT_ID)
            .build(),
    )

    fun me(token: String): Account = user(token, "me")

    fun user(token: String, id: String): Account {
        val data = get(token, "https://api.x.com/2/users/$id?user.fields=profile_image_url,description,public_metrics,connection_status").getJSONObject("data")
        return account(data)
    }

    fun home(token: String, userId: String, page: String?) =
        read(token, "users/$userId/timelines/reverse_chronological?max_results=20", page)

    fun mentions(token: String, userId: String, page: String?) =
        read(token, "users/$userId/mentions?max_results=20", page)

    fun bookmarks(token: String, userId: String, page: String?): Page {
        val result = read(token, "users/$userId/bookmarks?max_results=20", page)
        return result.copy(posts = result.posts.map { it.copy(saved = true) })
    }

    fun search(token: String, query: String, page: String?): Page =
        read(token, "tweets/search/recent?query=${enc(query)}&max_results=20", page)

    fun userTweets(token: String, userId: String, page: String?) =
        read(token, "users/$userId/tweets?max_results=20", page)

    fun lists(token: String, userId: String): List<NList> {
        val data = get(token, "https://api.x.com/2/users/$userId/owned_lists?max_results=100").optJSONArray("data") ?: return emptyList()
        return buildList {
            for (index in 0 until data.length()) {
                val item = data.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                add(NList(id, item.optString("name").ifBlank { "List" }, item.optString("description")))
            }
        }
    }

    fun listPosts(token: String, listId: String, page: String?) =
        read(token, "lists/$listId/tweets?max_results=20", page)

    fun thread(token: String, id: String): List<Post> {
        val root = posts(asFeed(get(token, endpoint("tweets/$id", null))))
        val replies = runCatching {
            posts(get(token, endpoint("tweets/search/recent?query=${enc("conversation_id:$id")}&max_results=20", null)))
        }.getOrDefault(emptyList())
        return (root + replies).distinctBy { it.id }.sortedBy { it.createdAt }
    }

    fun post(token: String, text: String, replyTo: String?, quoteOf: String? = null) {
        val body = JSONObject().put("text", text)
        if (!quoteOf.isNullOrBlank()) body.put("quote_tweet_id", quoteOf)
        if (!replyTo.isNullOrBlank()) body.put("reply", JSONObject().put("in_reply_to_tweet_id", replyTo))
        send(token, "https://api.x.com/2/tweets", body)
    }

    fun remove(token: String, postId: String) {
        call(Request.Builder().url("https://api.x.com/2/tweets/$postId").addHeader("authorization", "Bearer $token").delete().build())
    }

    fun like(token: String, userId: String, postId: String) = send(token, "https://api.x.com/2/users/$userId/likes", JSONObject().put("tweet_id", postId))

    fun unlike(token: String, userId: String, postId: String) = delete(token, "https://api.x.com/2/users/$userId/likes/$postId")

    fun bookmark(token: String, userId: String, postId: String) = send(token, "https://api.x.com/2/users/$userId/bookmarks", JSONObject().put("tweet_id", postId))

    fun unbookmark(token: String, userId: String, postId: String) = delete(token, "https://api.x.com/2/users/$userId/bookmarks/$postId")

    fun repost(token: String, userId: String, postId: String) = send(token, "https://api.x.com/2/users/$userId/retweets", JSONObject().put("tweet_id", postId))

    fun unrepost(token: String, userId: String, postId: String) = delete(token, "https://api.x.com/2/users/$userId/retweets/$postId")

    fun follow(token: String, userId: String, target: String) =
        send(token, "https://api.x.com/2/users/$userId/following", JSONObject().put("target_user_id", target))

    fun unfollow(token: String, userId: String, target: String) =
        delete(token, "https://api.x.com/2/users/$userId/following/$target")

    fun block(token: String, userId: String, target: String) =
        send(token, "https://api.x.com/2/users/$userId/blocking", JSONObject().put("target_user_id", target))

    fun unblock(token: String, userId: String, target: String) =
        delete(token, "https://api.x.com/2/users/$userId/blocking/$target")

    fun people(token: String, userId: String, kind: String): List<Account> {
        val data = get(
            token,
            "https://api.x.com/2/users/$userId/$kind?max_results=50&user.fields=profile_image_url,description,public_metrics,connection_status",
        ).optJSONArray("data") ?: return emptyList()
        return buildList {
            for (index in 0 until data.length()) {
                val item = data.optJSONObject(index) ?: continue
                if (item.optString("id").isBlank()) continue
                add(account(item))
            }
        }
    }

    private fun read(token: String, path: String, page: String?) = readPage(get(token, endpoint(path, page)))

    private fun endpoint(path: String, page: String?): String {
        val join = if (path.contains("?")) "&" else "?"
        val more = if (page.isNullOrBlank()) "" else "&pagination_token=${enc(page)}"
        return "https://api.x.com/2/$path$join$fields$more"
    }

    private fun token(body: FormBody) = call(Request.Builder().url("https://api.x.com/2/oauth2/token").post(body).build())

    private fun get(token: String, url: String) = call(Request.Builder().url(url).addHeader("authorization", "Bearer $token").build())

    private fun send(token: String, url: String, body: JSONObject) {
        call(
            Request.Builder()
                .url(url)
                .addHeader("authorization", "Bearer $token")
                .post(body.toString().toRequestBody(jsonType))
                .build(),
        )
    }

    private fun delete(token: String, url: String) {
        call(Request.Builder().url(url).addHeader("authorization", "Bearer $token").delete().build())
    }

    private fun call(request: Request): JSONObject {
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = if (text.startsWith("{")) JSONObject(text) else JSONObject()
            if (!response.isSuccessful) {
                val errors = json.optJSONArray("errors")
                val fromErrors = if (errors != null && errors.length() > 0) errors.optJSONObject(0)?.optString("message").orEmpty() else ""
                val detail = fromErrors.ifBlank { json.optString("detail") }.ifBlank { json.optString("title") }.ifBlank { json.optString("error_description") }
                val message = when (response.code) {
                    402 -> "X credits are empty. Add credit on console.x.com."
                    401 -> "Sign-in expired. Sign in again."
                    else -> detail.ifBlank { "X returned ${response.code}" }
                }
                throw IllegalStateException(message)
            }
            return json
        }
    }

    private fun readPage(json: JSONObject) = Page(
        posts = posts(json),
        next = json.optJSONObject("meta")?.optString("next_token")?.ifBlank { null },
    )

    private fun asFeed(json: JSONObject): JSONObject {
        if (json.opt("data") !is JSONObject) return json
        val copy = JSONObject(json.toString())
        copy.put("data", JSONArray().put(json.getJSONObject("data")))
        return copy
    }

    private fun posts(json: JSONObject): List<Post> {
        val users = mutableMapOf<String, JSONObject>()
        val media = mutableMapOf<String, JSONObject>()
        val tweets = mutableMapOf<String, JSONObject>()
        val includes = json.optJSONObject("includes")
        includes?.optJSONArray("users")?.let { rows ->
            for (index in 0 until rows.length()) {
                val user = rows.optJSONObject(index) ?: continue
                val id = user.optString("id")
                if (id.isNotBlank()) users[id] = user
            }
        }
        includes?.optJSONArray("media")?.let { rows ->
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val key = item.optString("media_key")
                if (key.isNotBlank()) media[key] = item
            }
        }
        includes?.optJSONArray("tweets")?.let { rows ->
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isNotBlank()) tweets[id] = item
            }
        }
        val data = json.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (index in 0 until data.length()) {
                val item = data.optJSONObject(index) ?: continue
                val post = postOf(item, users, media, tweets) ?: continue
                add(post)
            }
        }
    }

    private fun postOf(
        item: JSONObject,
        users: Map<String, JSONObject>,
        media: Map<String, JSONObject>,
        tweets: Map<String, JSONObject>,
    ): Post? {
        var body = item
        var repostedBy = ""
        var quoteText = ""
        var quoteHandle = ""
        val refs = item.optJSONArray("referenced_tweets")
        if (refs != null) {
            for (index in 0 until refs.length()) {
                val ref = refs.optJSONObject(index) ?: continue
                val target = tweets[ref.optString("id")] ?: continue
                when (ref.optString("type")) {
                    "retweeted" -> {
                        body = target
                        repostedBy = person(users[item.optString("author_id")])
                    }
                    "quoted" -> {
                        quoteText = target.optString("text")
                        quoteHandle = users[target.optString("author_id")]?.optString("username").orEmpty()
                    }
                }
            }
        }
        val id = body.optString("id").ifBlank { item.optString("id") }
        if (id.isBlank()) return null
        val author = users[body.optString("author_id")]
        val metrics = body.optJSONObject("public_metrics")
        return Post(
            id = id,
            authorId = body.optString("author_id"),
            authorName = author?.optString("name").orEmpty(),
            authorHandle = author?.optString("username").orEmpty(),
            authorPortrait = https(author?.optString("profile_image_url")),
            text = body.optString("text"),
            createdAt = body.optString("created_at"),
            media = attachments(body, media),
            likes = metrics?.optInt("like_count") ?: 0,
            reposts = metrics?.optInt("retweet_count") ?: 0,
            replies = metrics?.optInt("reply_count") ?: 0,
            repostedBy = repostedBy,
            quoteText = quoteText,
            quoteHandle = quoteHandle,
        )
    }

    private fun attachments(item: JSONObject, media: Map<String, JSONObject>): List<MediaItem> {
        val keys = item.optJSONObject("attachments")?.optJSONArray("media_keys") ?: return emptyList()
        return buildList {
            for (index in 0 until keys.length()) {
                val file = media[keys.optString(index)] ?: continue
                val type = file.optString("type", "photo")
                val preview = https(file.optString("preview_image_url").ifBlank { null })
                val photo = https(file.optString("url").ifBlank { null })
                val video = if (type == "video" || type == "animated_gif") videoUrl(file) else null
                val url = video ?: photo ?: preview ?: continue
                add(MediaItem(type, url, preview ?: photo, file.optString("alt_text")))
            }
        }
    }

    private fun videoUrl(item: JSONObject): String? {
        val variants = item.optJSONArray("variants") ?: return null
        var best: String? = null
        var rate = -1
        for (index in 0 until variants.length()) {
            val variant = variants.optJSONObject(index) ?: continue
            if (variant.optString("content_type") != "video/mp4") continue
            val next = variant.optInt("bit_rate")
            if (next >= rate) {
                rate = next
                best = https(variant.optString("url").ifBlank { null })
            }
        }
        return best
    }

    private fun account(data: JSONObject): Account {
        val metrics = data.optJSONObject("public_metrics")
        return Account(
            id = data.getString("id"),
            name = data.optString("name"),
            handle = data.optString("username"),
            portrait = https(data.optString("profile_image_url").ifBlank { null }),
            bio = data.optString("description"),
            followers = metrics?.optInt("followers_count") ?: 0,
            following = metrics?.optInt("following_count") ?: 0,
            youFollow = follows(data),
        )
    }

    private fun follows(data: JSONObject): Boolean {
        val status = data.optJSONArray("connection_status") ?: return false
        for (index in 0 until status.length()) {
            if (status.optString(index) == "following") return true
        }
        return false
    }

    private fun person(user: JSONObject?): String = user?.optString("name").orEmpty()

    private fun https(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return if (url.startsWith("http://")) "https" + url.substring(4) else url
    }

    private fun writeActive(session: Session) {
        session.cookies?.takeIf { it.isNotBlank() }?.let { vault.put(session.account.id, it) }
        prefs.edit()
            .putString("token", session.accessToken.ifBlank { "web" })
            .putBoolean("web", session.isWeb)
            .putString("refresh", session.refreshToken)
            .putString("id", session.account.id)
            .putString("name", session.account.name)
            .putString("handle", session.account.handle)
            .putString("portrait", session.account.portrait)
            .putString("bio", session.account.bio)
            .putInt("followers", session.account.followers)
            .putInt("following", session.account.following)
            .apply()
    }

    private fun readAccounts(): List<Session> {
        val raw = prefs.getString("accounts", null) ?: return emptyList()
        val rows = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val token = item.optString("token")
                val id = item.optString("id")
                if (token.isBlank() || id.isBlank()) continue
                val web = item.optBoolean("web", false)
                val cookies = if (web) vault.get(id) ?: continue else null
                add(
                    Session(
                        accessToken = token,
                        cookies = cookies,
                        refreshToken = item.optString("refresh").ifBlank { null },
                        account = Account(
                            id = id,
                            name = item.optString("name"),
                            handle = item.optString("handle"),
                            portrait = item.optString("portrait").ifBlank { null },
                            bio = item.optString("bio"),
                            followers = item.optInt("followers"),
                            following = item.optInt("following"),
                        ),
                    ),
                )
            }
        }
    }

    private fun writeAccounts(list: List<Session>) {
        val rows = JSONArray()
        list.forEach { session ->
            session.cookies?.takeIf { it.isNotBlank() }?.let { vault.put(session.account.id, it) }
            rows.put(
                JSONObject()
                    .put("token", session.accessToken.ifBlank { "web" })
                    .put("web", session.isWeb)
                    .put("refresh", session.refreshToken ?: "")
                    .put("id", session.account.id)
                    .put("name", session.account.name)
                    .put("handle", session.account.handle)
                    .put("portrait", session.account.portrait ?: "")
                    .put("bio", session.account.bio)
                    .put("followers", session.account.followers)
                    .put("following", session.account.following),
            )
        }
        prefs.edit().putString("accounts", rows.toString()).apply()
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")
}
