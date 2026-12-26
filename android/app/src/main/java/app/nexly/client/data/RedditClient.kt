package app.nexly.client.data

import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Reddit JSON + cookie session. Public reads and authenticated actions (vote, save, subscribe). */
internal class RedditClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    var showNsfw: Boolean = true
    var nsfwOverride: ((String) -> Boolean)? = null

    private fun jar(cookies: String) = if (showNsfw && !cookies.contains("over18=")) "$cookies; over18=1" else cookies

    private fun httpGet(path: String, cookies: String): String {
        val url = if (path.startsWith("http")) path else "https://www.reddit.com$path"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Cookie", jar(cookies))
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", "https://www.reddit.com/")
            .build()
        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val msg = if (body.contains("<html") || body.contains("<body")) "Reddit blocked this request (${res.code}). Try again." else "Reddit ${res.code}: ${body.take(80)}"
                throw IllegalStateException(msg)
            }
            return body
        }
    }

    internal fun get(path: String, cookies: String): JSONObject = JSONObject(httpGet(path, cookies))

    private fun post(path: String, cookies: String, form: FormBody): JSONObject {
        val req = Request.Builder()
            .url("https://www.reddit.com$path")
            .header("User-Agent", UA)
            .header("Cookie", cookies)
            .post(form)
            .build()
        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw IllegalStateException("Reddit ${res.code}")
            return if (body.isBlank()) JSONObject() else runCatching { JSONObject(body) }.getOrDefault(JSONObject())
        }
    }

    fun me(cookies: String): Account {
        val about = runCatching { get("/user/me/about.json", cookies).optJSONObject("data") }.getOrNull()
        if (about != null && about.optString("name").isNotBlank()) return accountFrom(about)
        val me = get("/api/me.json", cookies)
        val name = me.optString("name").ifBlank { me.optJSONObject("data")?.optString("name") }
            ?: throw IllegalStateException("Could not load Reddit account")
        return user(cookies, name)
    }

    fun user(cookies: String, name: String): Account {
        val data = get("/user/$name/about.json", cookies).optJSONObject("data")
            ?: throw IllegalStateException("User not found")
        return accountFrom(data)
    }

    fun listing(cookies: String, path: String, after: String?, nsfwOverride: ((String) -> Boolean)? = null): Page {
        val q = buildString {
            append(path)
            append(if (path.contains('?')) '&' else '?')
            append("raw_json=1")
            if (showNsfw) append("&include_over_18=on")
            if (!after.isNullOrBlank()) append("&after=").append(after)
        }
        val root = get(q, cookies)
        val data = root.optJSONObject("data") ?: return Page()
        val children = data.optJSONArray("children") ?: return Page()
        val posts = (0 until children.length()).mapNotNull { i ->
            val child = children.optJSONObject(i) ?: return@mapNotNull null
            val kind = child.optString("kind")
            val data = child.optJSONObject("data") ?: return@mapNotNull null
            val sub = data.optString("subreddit_name_prefixed").ifBlank { "r/" + data.optString("subreddit") }
            val allowNsfw = this.nsfwOverride?.invoke(sub) ?: showNsfw
            if (data.optBoolean("over_18") && !allowNsfw) return@mapNotNull null
            when (kind) {
                "t3" -> postFrom(data)
                "t4" -> messageFrom(data)
                else -> null
            }
        }
        return withAvatars(cookies, Page(posts, data.optString("after").ifBlank { null }))
    }

    fun search(cookies: String, query: String, after: String?): Page =
        withAvatars(cookies, listing(cookies, "/search.json?q=${enc(query)}&sort=new&type=link", after))

    fun people(cookies: String, query: String): List<Account> {
        val root = get("/search.json?q=${enc(query)}&sort=relevance&type=user&raw_json=1", cookies)
        val children = root.optJSONObject("data")?.optJSONArray("children") ?: return emptyList()
        return (0 until children.length()).mapNotNull { i ->
            val child = children.optJSONObject(i) ?: return@mapNotNull null
            if (child.optString("kind") != "t2") return@mapNotNull null
            accountFrom(child.optJSONObject("data") ?: return@mapNotNull null)
        }.filter { it.handle.isNotBlank() }.distinctBy { it.handle }
    }

    fun comments(cookies: String, id: String): List<Post> {
        val clean = id.removePrefix("t3_")
        val raw = httpGet("/comments/$clean.json?raw_json=1", cookies)
        val arr = runCatching { org.json.JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<Post>()
        val listing = arr.optJSONObject(1)?.optJSONObject("data")?.optJSONArray("children") ?: return out
        fun walk(node: JSONObject, depth: Int) {
            val data = node.optJSONObject("data") ?: return
            if (node.optString("kind") == "t1") out.add(commentFrom(data).copy(depth = depth))
            val replies = data.opt("replies")
            if (replies is JSONObject) {
                val kids = replies.optJSONObject("data")?.optJSONArray("children") ?: return
                for (i in 0 until kids.length()) walk(kids.optJSONObject(i) ?: return, depth + 1)
            }
        }
        for (i in 0 until listing.length()) walk(listing.optJSONObject(i) ?: continue, 0)
        return out
    }

    fun vote(cookies: String, id: String, dir: Int) {
        post("/api/vote", cookies, FormBody.Builder().add("id", id).add("dir", dir.toString()).build())
    }

    fun save(cookies: String, id: String, save: Boolean) {
        post(if (save) "/api/save" else "/api/unsave", cookies, FormBody.Builder().add("id", id).build())
    }

    fun subscribe(cookies: String, name: String, sub: Boolean) {
        post("/api/subscribe", cookies, FormBody.Builder()
            .add("action", if (sub) "sub" else "unsub")
            .add("sr_name", name.removePrefix("r/"))
            .build())
    }

    fun submit(cookies: String, title: String, text: String, subreddit: String) {
        post("/api/submit", cookies, FormBody.Builder()
            .add("api_type", "json")
            .add("kind", "self")
            .add("sr", subreddit.ifBlank { "test" })
            .add("title", title)
            .add("text", text)
            .build())
    }

    private fun accountFrom(data: JSONObject): Account {
        val name = data.optString("name").ifBlank { data.optString("display_name") }
        val icon = clean(data.optString("icon_img")).ifBlank { clean(data.optString("snoovatar_img")) }.ifBlank { null }
        return Account(
            id = name,
            name = data.optString("subreddit_title").ifBlank { name },
            handle = name,
            portrait = icon,
            banner = clean(data.optString("banner_img")).ifBlank { null },
            bio = data.optString("subreddit_public_description").ifBlank { data.optString("public_description") },
            followers = data.optInt("subscribers", data.optInt("total_karma")),
            following = 0,
            verified = data.optBoolean("is_gold") || data.optBoolean("verified"),
        )
    }


    private fun messageFrom(data: JSONObject): Post = Post(
        id = data.optString("name").ifBlank { "t4_${data.optString("id")}" },
        authorId = data.optString("author"),
        authorName = data.optString("author"),
        authorHandle = data.optString("author"),
        text = data.optString("body").ifBlank { data.optString("subject") },
        createdAt = java.time.Instant.ofEpochSecond(data.optLong("created_utc")).toString(),
        isReply = true,
    )

    private fun postFrom(data: JSONObject): Post {
        val title = data.optString("title")
        val body = data.optString("selftext")
        val text = if (body.isBlank()) title else "$title\n\n$body"
        val media = mutableListOf<MediaItem>()
        val url = data.optString("url")
        val thumb = data.optString("thumbnail").takeIf { it.startsWith("http") }
        val imageObj = data.optJSONObject("preview")?.optJSONArray("images")?.optJSONObject(0)
        val sourceUrl = imageObj?.optJSONObject("source")?.optString("url")
            ?.replace("&", "&")?.takeIf { it.startsWith("http") }
        // Prefer a high-res variant from the resolutions list (closest to 1280px wide)
        val resolutions = imageObj?.optJSONArray("resolutions")
        var bestUrl: String? = null
        var bestW = 0
        if (resolutions != null) {
            for (i in 0 until resolutions.length()) {
                val r = resolutions.optJSONObject(i) ?: continue
                val w = r.optInt("width")
                val u = r.optString("url").replace("&", "&")
                if (u.startsWith("http") && w in 1000..2400 && w > bestW) {
                    bestUrl = u
                    bestW = w
                }
            }
        }
        val preview = bestUrl ?: sourceUrl
        val rv = data.optJSONObject("media")?.optJSONObject("reddit_video")
            ?: data.optJSONObject("secure_media")?.optJSONObject("reddit_video")
        // Prefer HLS (includes audio). Fall back to fallback_url.
        val hls = rv?.optString("hls_url")?.takeIf { it.startsWith("http") }
        val fb = rv?.optString("fallback_url")?.takeIf { it.startsWith("http") }
        val video = hls ?: fb
        if (!data.optBoolean("over_18") || showNsfw) {
            when {
                !video.isNullOrBlank() -> media.add(MediaItem("video", video, preview ?: thumb, canDownload = true))
                url.endsWith(".gif", true) || url.contains(".gifv") -> media.add(MediaItem("animated_gif", url, preview ?: thumb, canDownload = true))
                url.endsWith(".jpg", true) || url.endsWith(".jpeg", true) || url.endsWith(".png", true) || url.endsWith(".webp", true) ->
                    media.add(MediaItem("photo", url, preview ?: thumb, canDownload = true))
                preview != null -> media.add(MediaItem("photo", preview, thumb, canDownload = true))
            }
        }
        return Post(
            id = data.optString("name").ifBlank { "t3_${data.optString("id")}" },
            authorId = data.optString("author"),
            authorName = data.optString("author"),
            authorHandle = data.optString("author"),
            authorPortrait = clean(data.optString("author_icon")).ifBlank { null },
            text = text,
            createdAt = java.time.Instant.ofEpochSecond(data.optLong("created_utc")).toString(),
            media = media,
            likes = data.optInt("score"),
            replies = data.optInt("num_comments"),
            liked = data.optBoolean("likes"),
            saved = data.optBoolean("saved"),
            spoiler = data.optBoolean("spoiler"),
        )
    }

    private fun commentFrom(data: JSONObject): Post = Post(
        id = data.optString("name").ifBlank { "t1_${data.optString("id")}" },
        authorId = data.optString("author"),
        authorName = data.optString("author"),
        authorHandle = data.optString("author"),
        text = data.optString("body"),
        createdAt = java.time.Instant.ofEpochSecond(data.optLong("created_utc")).toString(),
        likes = data.optInt("score"),
        liked = data.optBoolean("likes"),
        isReply = true,
    )

    private val avatars = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun withAvatars(cookies: String, page: Page): Page {
        val names = page.posts.map { it.authorHandle }.filter { it.isNotBlank() && it != "[deleted]" }.distinct().take(12)
        names.filter { !avatars.containsKey(it) }.forEach { name ->
            val icon = runCatching { user(cookies, name).portrait }.getOrNull()
            if (!icon.isNullOrBlank()) avatars[name] = icon
        }
        return page.copy(posts = page.posts.map { post ->
            avatars[post.authorHandle]?.let { post.copy(authorPortrait = it) } ?: post
        })
    }

    private fun clean(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return raw.replace("&", "&").trim()
    }

    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

    companion object {
        private const val UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

        fun essential(raw: String): String? {
            val parts = raw.split(";").map { it.trim() }.filter { it.isNotBlank() }
            fun value(name: String) = parts.firstOrNull { it.startsWith("$name=") }?.substringAfter("=")?.trim('"')?.ifBlank { null }
            val session = value("reddit_session")
            val token = value("token_v2")
            if (session == null && token == null) return null
            return buildString {
                if (session != null) append("reddit_session=").append(session)
                if (token != null) {
                    if (isNotEmpty()) append("; ")
                    append("token_v2=").append(token)
                }
            }
        }
    }

    // ---- full client actions ----


    fun friends(cookies: String): List<Account> {
        val root = runCatching { get("/prefs/friends.json", cookies) }.getOrNull()
        val names = mutableListOf<String>()
        if (root != null) {
            val arr = root.optJSONArray("data")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val n = arr.optString(i)
                    if (n.isNotBlank()) names.add(n)
                }
            } else {
                // sometimes returns object with "friends" key
                root.optJSONObject("data")?.optJSONArray("friends")?.let { a ->
                    for (i in 0 until a.length()) {
                        val n = a.optString(i)
                        if (n.isNotBlank()) names.add(n)
                    }
                }
            }
        }
        return names.distinct().mapNotNull { name ->
            runCatching { user(cookies, name) }.getOrNull()
        }
    }

    fun followedAccounts(cookies: String): List<Account> {
        val people = friends(cookies)
        val subs = subscriptions(cookies).map { sub ->
            Account(id = "r/${sub.id}", name = sub.name, handle = "r/${sub.id}", portrait = null, bio = sub.description)
        }
        return (people + subs).distinctBy { it.handle }
    }

    fun subscriptions(cookies: String): List<NList> {
        val root = runCatching { get("/subreddits/mine.json?limit=100&raw_json=1", cookies) }.getOrNull()
            ?: return emptyList()
        val children = root.optJSONObject("data")?.optJSONArray("children") ?: return emptyList()
        return (0 until children.length()).mapNotNull { i ->
            val data = children.optJSONObject(i)?.optJSONObject("data") ?: return@mapNotNull null
            val name = data.optString("display_name").ifBlank { return@mapNotNull null }
            NList(id = name, name = name, description = data.optString("title"))
        }
    }

    fun comment(cookies: String, parent: String, text: String) {
        post("/api/comment", cookies, FormBody.Builder()
            .add("api_type", "json")
            .add("thing_id", parent)
            .add("text", text)
            .build())
    }

    fun delete(cookies: String, id: String) {
        post("/api/del", cookies, FormBody.Builder().add("id", id).build())
    }

    fun block(cookies: String, name: String) {
        post("/api/block_user", cookies, FormBody.Builder().add("name", name.removePrefix("@")).build())
    }

    fun unblock(cookies: String, name: String) {
        post("/api/unfriend", cookies, FormBody.Builder()
            .add("name", name.removePrefix("@"))
            .add("type", "enemy")
            .build())
    }

    fun submitLink(cookies: String, title: String, url: String, subreddit: String) {
        post("/api/submit", cookies, FormBody.Builder()
            .add("api_type", "json")
            .add("kind", "link")
            .add("sr", subreddit.ifBlank { "test" })
            .add("title", title)
            .add("url", url)
            .build())
    }

    fun crosspost(cookies: String, id: String, subreddit: String, title: String) {
        post("/api/submit", cookies, FormBody.Builder()
            .add("api_type", "json")
            .add("kind", "crosspost")
            .add("sr", subreddit)
            .add("title", title)
            .add("crosspost_fullname", id)
            .build())
    }
}
