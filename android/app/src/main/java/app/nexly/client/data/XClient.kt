package app.nexly.client.data

import app.nexly.client.auth.isConfigured
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MultipartBody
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

internal class FollowRequested : Exception()

internal class ApiFailure(val code: Int, message: String) : IllegalStateException(message)

internal class XClient : Network {
    private val http = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json".toMediaType()
    private val userFields = "profile_image_url,profile_banner_url,description,public_metrics,connection_status,verified,location,url,created_at"
    // The v2 Fields / Expansions guides document tweet.fields. Parse both v2 wire vocabularies.
    private val fields =
        "tweet.fields=created_at,author_id,conversation_id,public_metrics,attachments,referenced_tweets,note_tweet" +
            "&expansions=author_id,attachments.media_keys,referenced_tweets.id,referenced_tweets.id.author_id" +
            "&user.fields=name,username,profile_image_url,verified,protected" +
            "&media.fields=url,preview_image_url,type,variants,alt_text"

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

    override fun me(token: String): Account = user(token, "me")

    override fun user(token: String, id: String): Account {
        val data = get(token, "https://api.x.com/2/users/$id?user.fields=$userFields&expansions=pinned_tweet_id").getJSONObject("data")
        return account(data)
    }

    override fun home(token: String, userId: String, page: String?) =
        read(token, "users/$userId/timelines/reverse_chronological?max_results=20", page)

    override fun mentions(token: String, userId: String, page: String?) =
        read(token, "users/$userId/mentions?max_results=20", page)

    override fun bookmarks(token: String, userId: String, page: String?): Page {
        val result = read(token, "users/$userId/bookmarks?max_results=20", page)
        return result.copy(posts = result.posts.map { it.copy(saved = true) })
    }

    override fun search(token: String, query: String, page: String?, filter: String): Page {
        if (filter == "People") {
            if (query.length > 50) throw ApiFailure(400, "Search for a name or handle of up to 50 characters.")
            val next = page?.let { "&next_token=${enc(it)}" }.orEmpty()
            val response = get(token, "https://api.x.com/2/users/search?query=${enc(query)}&max_results=20&user.fields=$userFields$next")
            return readPage(response).copy(posts = emptyList(), people = accounts(response))
        }
        val q = if (filter == "Media") "($query) has:media" else query
        val order = if (filter == "Top") "relevancy" else "recency"
        return read(token, "tweets/search/recent?query=${enc(q)}&max_results=20&sort_order=$order", page)
    }

    override fun trends(token: String): List<Trend> {
        val rows = get(token, "https://api.x.com/2/users/personalized_trends?personalized_trend.fields=trend_name,post_count,category")
            .optJSONArray("data") ?: return emptyList()
        return (0 until rows.length()).mapNotNull { i ->
            val row = rows.optJSONObject(i) ?: return@mapNotNull null
            val name = row.optString("trend_name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Trend(name, row.optString("category"), row.optString("post_count"))
        }
    }

    override fun userTweets(token: String, userId: String, page: String?): Page {
        val account = if (page == null) user(token, userId) else null
        val timeline = read(token, "users/$userId/tweets?max_results=20", page)
        val pin = account?.pinnedPostId.orEmpty()
        if (pin.isBlank() || timeline.posts.any { it.id == pin }) return timeline.copy(account = account)
        val pinned = try {
            posts(asFeed(get(token, endpoint("tweets/$pin", null)))).filter { it.id == pin }
        } catch (e: ApiFailure) {
            if (e.code == 403 || e.code == 404) emptyList() else throw e
        }
        return timeline.copy(account = account, posts = pinned + timeline.posts)
    }

    override fun lists(token: String, userId: String): List<NList> {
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

    override fun listPosts(token: String, listId: String, page: String?) =
        read(token, "lists/$listId/tweets?max_results=20", page)

    override fun thread(token: String, id: String): List<Post> {
        val data = get(token, endpoint("tweets/$id", null))
        val root = posts(asFeed(data))
        val conversation = data.optJSONObject("data")?.optString("conversation_id").orEmpty().ifBlank { id }
        val replies = runCatching {
            posts(get(token, endpoint("tweets/search/recent?query=${enc("conversation_id:$conversation")}&max_results=20", null)))
        }.getOrDefault(emptyList())
        return (root + replies).distinctBy { it.id }.sortedBy { it.createdAt }
    }

    override fun post(token: String, text: String, replyTo: String?, quoteOf: String?, image: ByteArray?, mime: String, altText: String) {
        val body = JSONObject()
        if (text.isNotBlank()) body.put("text", text)
        if (!quoteOf.isNullOrBlank()) body.put("quote_tweet_id", quoteOf)
        if (!replyTo.isNullOrBlank()) body.put("reply", JSONObject().put("in_reply_to_tweet_id", replyTo))
        if (image != null) {
            val id = upload(token, image, mime, altText)
            body.put("media", JSONObject().put("media_ids", JSONArray().put(id)))
        }
        val result = sendJson(token, "https://api.x.com/2/tweets", body)
        if (result.optJSONObject("data")?.optString("id").isNullOrBlank()) {
            throw ApiFailure(502, "X did not confirm this post. Check your profile before retrying.")
        }
    }

    private fun upload(token: String, image: ByteArray, mime: String, altText: String): String {
        require(image.size in 1..5_000_000 && mime in listOf("image/jpeg", "image/png", "image/webp"))
        require(altText.length <= 1000)
        val multipart = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("media_category", "tweet_image")
            .addFormDataPart("media", "upload.${mime.substringAfter('/')}", image.toRequestBody(mime.toMediaType()))
            .build()
        val result = call(Request.Builder().url("https://api.x.com/2/media/upload")
            .addHeader("authorization", "Bearer $token").post(multipart).build())
        val id = result.getJSONObject("data").getString("id")
        if (altText.isNotBlank()) {
            val meta = JSONObject().put("alt_text", JSONObject().put("text", altText))
            val confirmed = sendJson(token, "https://api.x.com/2/media/metadata", JSONObject().put("id", id).put("metadata", meta))
            if (confirmed.optJSONObject("data")?.optString("id") != id) {
                throw ApiFailure(502, "X could not confirm the image description. Nothing was posted.")
            }
        }
        return id
    }

    override fun remove(token: String, postId: String) {
        call(Request.Builder().url("https://api.x.com/2/tweets/$postId").addHeader("authorization", "Bearer $token").delete().build())
    }

    override fun like(token: String, userId: String, postId: String) = send(token, "https://api.x.com/2/users/$userId/likes", JSONObject().put("tweet_id", postId))

    override fun unlike(token: String, userId: String, postId: String) = delete(token, "https://api.x.com/2/users/$userId/likes/$postId")

    override fun bookmark(token: String, userId: String, postId: String) = send(token, "https://api.x.com/2/users/$userId/bookmarks", JSONObject().put("tweet_id", postId))

    override fun unbookmark(token: String, userId: String, postId: String) = delete(token, "https://api.x.com/2/users/$userId/bookmarks/$postId")

    override fun repost(token: String, userId: String, postId: String) = send(token, "https://api.x.com/2/users/$userId/retweets", JSONObject().put("tweet_id", postId))

    override fun unrepost(token: String, userId: String, postId: String) = delete(token, "https://api.x.com/2/users/$userId/retweets/$postId")

    override fun follow(token: String, userId: String, target: String) {
        val data = sendJson(token, "https://api.x.com/2/users/$userId/following", JSONObject().put("target_user_id", target)).getJSONObject("data")
        if (data.optBoolean("pending_follow")) throw FollowRequested()
        if (!data.optBoolean("following")) throw ApiFailure(422, "X did not confirm this follow.")
    }

    override fun unfollow(token: String, userId: String, target: String) =
        delete(token, "https://api.x.com/2/users/$userId/following/$target")

    override fun block(token: String, userId: String, target: String) =
        send(token, "https://api.x.com/2/users/$userId/blocking", JSONObject().put("target_user_id", target))

    override fun unblock(token: String, userId: String, target: String) =
        delete(token, "https://api.x.com/2/users/$userId/blocking/$target")

    override fun people(token: String, userId: String, kind: String): List<Account> {
        require(kind == "followers" || kind == "following")
        return accounts(get(token, "https://api.x.com/2/users/$userId/$kind?max_results=50&user.fields=$userFields"))
    }

    private fun accounts(response: JSONObject): List<Account> {
        val data = response.optJSONArray("data") ?: return emptyList()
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
        val cursor = if (path.startsWith("tweets/search/")) "next_token" else "pagination_token"
        val more = if (page.isNullOrBlank()) "" else "&$cursor=${enc(page)}"
        return "https://api.x.com/2/$path$join$fields$more"
    }

    private fun token(body: FormBody) = call(Request.Builder().url("https://api.x.com/2/oauth2/token").post(body).build())

    private fun get(token: String, url: String): JSONObject {
        fun read(target: String) = call(Request.Builder().url(target).addHeader("authorization", "Bearer $token").build())
        // The current endpoint schemas and the Fields guide use two vocabularies.
        // Only retry GETs on a field-compatibility 400, never a write or an auth failure.
        return try {
            read(url)
        } catch (failure: ApiFailure) {
            if (failure.code != 400) throw failure
            val alternate = url.replace("&expansions=pinned_tweet_id", "&expansions=pinned_post_id")
                .replace(fields, fields.replace("tweet.fields=", "post.fields=")
                    .replace("referenced_tweets,note_tweet", "note_post")
                    .replace("referenced_tweets.id,referenced_tweets.id.author_id", "referenced_posts"))
            if (alternate == url) throw failure
            read(alternate)
        }
    }

    private fun send(token: String, url: String, body: JSONObject) { sendJson(token, url, body) }

    private fun sendJson(token: String, url: String, body: JSONObject): JSONObject {
        return call(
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
        check(isConfigured && request.url.isHttps && request.url.host == "api.x.com")
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val message = when (response.code) {
                    400 -> "X rejected this request. Check your search or authorization settings."
                    401 -> "This X session expired. Sign in again."
                    402 -> "X requires API credits for this action."
                    403 -> "X did not permit this action. Check permissions and plan access."
                    404 -> "This content is unavailable on X."
                    429 -> {
                        val delay = response.header("retry-after")?.toLongOrNull()
                            ?: response.header("x-rate-limit-reset")?.toLongOrNull()?.minus(System.currentTimeMillis() / 1000)
                        if (delay != null) "X rate limit reached. Try again in ${delay.coerceAtLeast(1)} seconds."
                        else "X rate limit reached. Try again later."
                    }
                    else -> "X returned an error (${response.code})."
                }
                throw ApiFailure(response.code, message)
            }
            val text = response.body?.string().orEmpty()
            val json = if (text.isBlank()) JSONObject() else JSONObject(text)
            if ((json.optJSONArray("errors")?.length() ?: 0) > 0 && !json.has("data")) {
                throw ApiFailure(422, "X could not complete this request.")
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

    internal fun posts(json: JSONObject): List<Post> {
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
        (includes?.optJSONArray("tweets") ?: includes?.optJSONArray("posts"))?.let { rows ->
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
        val refs = item.optJSONArray("referenced_tweets") ?: item.optJSONArray("referenced_posts")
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
                        val quoted = users[target.optString("author_id")]
                        if (quoted != null && !quoted.optBoolean("protected", true)) {
                            quoteText = target.optString("text")
                            quoteHandle = quoted.optString("username")
                        }
                    }
                }
            }
        }
        val id = body.optString("id").ifBlank { item.optString("id") }
        if (id.isBlank()) return null
        val author = users[body.optString("author_id")]
        val metrics = body.optJSONObject("public_metrics")
        val references = body.optJSONArray("referenced_tweets") ?: body.optJSONArray("referenced_posts")
        val restricted = author?.optBoolean("protected", true) != false ||
            (body !== item && users[item.optString("author_id")]?.optBoolean("protected", true) != false)
        val isReply = references != null && (0 until references.length()).any { references.optJSONObject(it)?.optString("type") == "replied_to" }
        return Post(
            verified = author?.optBoolean("verified") == true,
            isReply = isReply,
            isProtected = restricted,
            id = id,
            authorId = body.optString("author_id"),
            authorName = author?.optString("name").orEmpty(),
            authorHandle = author?.optString("username").orEmpty(),
            authorPortrait = https(author?.optString("profile_image_url")),
            text = (body.optJSONObject("note_tweet") ?: body.optJSONObject("note_post"))?.optString("text").orEmpty().ifBlank { body.optString("text") },
            createdAt = body.optString("created_at"),
            media = attachments(body, media),
            likes = metrics?.optInt("like_count") ?: 0,
            reposts = metrics?.optInt("retweet_count", metrics.optInt("repost_count")) ?: 0,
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
                val variants = file.optJSONArray("variants")
                val mp4s = (0 until (variants?.length() ?: 0)).mapNotNull { i ->
                    val v = variants?.optJSONObject(i) ?: return@mapNotNull null
                    if (v.optString("content_type") != "video/mp4") return@mapNotNull null
                    val url = https(v.optString("url")) ?: return@mapNotNull null
                    VideoVariant(url, v.optInt("bit_rate"))
                }.distinctBy { it.url }.sortedByDescending { it.bitrate }
                val video = mp4s.firstOrNull()?.url ?: (0 until (variants?.length() ?: 0))
                    .firstNotNullOfOrNull { i ->
                        https(variants?.optJSONObject(i)?.optString("url"))?.takeIf {
                            it.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
                        }
                    }
                val url = video ?: photo ?: preview ?: continue
                add(MediaItem(if (video == null) "photo" else type, url, preview ?: photo, file.optString("alt_text"), mp4s))
            }
        }
    }

    internal fun account(data: JSONObject): Account {
        val metrics = data.optJSONObject("public_metrics")
        val status = data.optJSONArray("connection_status")
        fun connected(kind: String) = status != null && (0 until status.length()).any { status.optString(it) == kind }
        return Account(
            id = data.getString("id"),
            name = data.optString("name"),
            handle = data.optString("username"),
            portrait = https(data.optString("profile_image_url")),
            banner = https(data.optString("profile_banner_url")),
            bio = data.optString("description"),
            followers = metrics?.optInt("followers_count") ?: 0,
            following = metrics?.optInt("following_count") ?: 0,
            youFollow = connected("following"),
            blocking = connected("blocking"),
            verified = data.optBoolean("verified"),
            location = data.optString("location"),
            url = https(data.optString("url")).orEmpty(),
            joined = data.optString("created_at"),
            pinnedPostId = data.optString("pinned_tweet_id").ifBlank { data.optString("pinned_post_id") },
        )
    }

    private fun person(user: JSONObject?): String = user?.optString("name").orEmpty()

    private fun https(url: String?): String? =
        url?.toHttpUrlOrNull()?.takeIf { it.isHttps && it.username.isEmpty() && it.password.isEmpty() }?.toString()

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")
}
