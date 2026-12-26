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

    private fun httpGet(path: String, cookies: String): String {
        val url = if (path.startsWith("http")) path else "https://www.reddit.com$path"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Cookie", cookies)
            .header("Accept", "application/json")
            .build()
        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw IllegalStateException("Reddit ${res.code}: ${body.take(160)}")
            return body
        }
    }

    private fun get(path: String, cookies: String): JSONObject = JSONObject(httpGet(path, cookies))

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

    fun listing(cookies: String, path: String, after: String?): Page {
        val q = buildString {
            append(path)
            append(if (path.contains('?')) '&' else '?')
            append("raw_json=1")
            if (!after.isNullOrBlank()) append("&after=").append(after)
        }
        val root = get(q, cookies)
        val data = root.optJSONObject("data") ?: return Page()
        val children = data.optJSONArray("children") ?: return Page()
        val posts = (0 until children.length()).mapNotNull { i ->
            val child = children.optJSONObject(i) ?: return@mapNotNull null
            if (child.optString("kind") != "t3") return@mapNotNull null
            postFrom(child.optJSONObject("data") ?: return@mapNotNull null)
        }
        return Page(posts, data.optString("after").ifBlank { null })
    }

    fun search(cookies: String, query: String, after: String?): Page =
        listing(cookies, "/search.json?q=${enc(query)}&sort=new", after)

    fun comments(cookies: String, id: String): List<Post> {
        val clean = id.removePrefix("t3_")
        val raw = httpGet("/comments/$clean.json?raw_json=1", cookies)
        val arr = runCatching { org.json.JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<Post>()
        val listing = arr.optJSONObject(1)?.optJSONObject("data")?.optJSONArray("children") ?: return out
        fun walk(node: JSONObject) {
            val data = node.optJSONObject("data") ?: return
            if (node.optString("kind") == "t1") out.add(commentFrom(data))
            val replies = data.opt("replies")
            if (replies is JSONObject) {
                val kids = replies.optJSONObject("data")?.optJSONArray("children") ?: return
                for (i in 0 until kids.length()) walk(kids.optJSONObject(i) ?: continue)
            }
        }
        for (i in 0 until listing.length()) walk(listing.optJSONObject(i) ?: continue)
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
        val icon = data.optString("icon_img").ifBlank { data.optString("snoovatar_img") }.ifBlank { null }
        return Account(
            id = data.optString("id").ifBlank { name },
            name = data.optString("subreddit_title").ifBlank { name },
            handle = name,
            portrait = icon,
            banner = data.optString("banner_img").ifBlank { null },
            bio = data.optString("subreddit_public_description").ifBlank { data.optString("public_description") },
            followers = data.optInt("subscribers", data.optInt("total_karma")),
            following = 0,
            verified = data.optBoolean("is_gold") || data.optBoolean("verified"),
        )
    }

    private fun postFrom(data: JSONObject): Post {
        val title = data.optString("title")
        val body = data.optString("selftext")
        val text = if (body.isBlank()) title else "$title\n\n$body"
        val media = mutableListOf<MediaItem>()
        val url = data.optString("url")
        if (url.endsWith(".jpg", true) || url.endsWith(".png", true) || url.endsWith(".gif", true) || url.endsWith(".webp", true)) {
            media.add(MediaItem("photo", url, data.optString("thumbnail").takeIf { it.startsWith("http") }))
        } else if (data.optBoolean("is_video")) {
            val fallback = data.optJSONObject("media")?.optJSONObject("reddit_video")?.optString("fallback_url")
            if (!fallback.isNullOrBlank()) media.add(MediaItem("video", fallback, data.optString("thumbnail").takeIf { it.startsWith("http") }))
        }
        return Post(
            id = data.optString("name").ifBlank { "t3_${data.optString("id")}" },
            authorId = data.optString("author"),
            authorName = data.optString("author"),
            authorHandle = data.optString("author"),
            text = text,
            createdAt = java.time.Instant.ofEpochSecond(data.optLong("created_utc")).toString(),
            media = media,
            likes = data.optInt("score"),
            replies = data.optInt("num_comments"),
            liked = data.optBoolean("likes"),
            saved = data.optBoolean("saved"),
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

    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

    companion object {
        private const val UA = "Nexly/1.0 (Android; personal Reddit client)"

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
}
