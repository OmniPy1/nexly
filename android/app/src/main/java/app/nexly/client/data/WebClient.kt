package app.nexly.client.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Thrown when X answers 429. [resetAt] is epoch seconds when the window reopens, or 0. */
class RateLimitedException(val resetAt: Long) : IllegalStateException(
    if (resetAt > 0) {
        val minutes = ((resetAt - System.currentTimeMillis() / 1000) / 60).coerceAtLeast(1)
        "X is rate limiting this account. Try again in about $minutes min."
    } else "X is rate limiting this account. Try again in a few minutes.",
)

/** Thrown when the web cookies no longer work (logged out on x.com, or locked). */
class WebSessionExpiredException(detail: String) : IllegalStateException("Web sign-in expired. Sign in again with X. ($detail)")

/**
 * The free x.com web GraphQL path, the same one QuaX and other open-source clients use.
 * Auth is the user's own auth_token + ct0 cookies plus the public web bearer token.
 * Query IDs and feature flags live in [GraphQL].
 */
class WebClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json".toMediaType()
    private val agent = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    // ---- reads ----

    fun home(cookies: String, cursor: String?, forYou: Boolean = false): Page {
        val variables = JSONObject()
            .put("count", 20)
            .put("includePromotedContent", false)
            .put("requestContext", "launch")
            .put("withCommunity", true)
        if (!forYou) variables.put("enableRanking", false)
        cursor?.takeIf { it.isNotBlank() }?.let { variables.put("cursor", it) }
        return timeline(cookies, if (forYou) GraphQL.HOME else GraphQL.HOME_LATEST, variables)
    }

    fun userTweets(cookies: String, userId: String, cursor: String?): Page {
        val variables = JSONObject()
            .put("userId", userId)
            .put("count", 20)
            .put("includePromotedContent", false)
            .put("withQuickPromoteEligibilityTweetFields", true)
            .put("withVoice", true)
        cursor?.takeIf { it.isNotBlank() }?.let { variables.put("cursor", it) }
        return timeline(cookies, GraphQL.USER_TWEETS, variables)
    }

    fun search(cookies: String, query: String, cursor: String?, product: String = "Latest"): Page {
        val variables = JSONObject()
            .put("rawQuery", query)
            .put("count", 20)
            .put("querySource", "typed_query")
            .put("product", product)
        cursor?.takeIf { it.isNotBlank() }?.let { variables.put("cursor", it) }
        return timeline(cookies, GraphQL.SEARCH, variables)
    }

    fun bookmarks(cookies: String, cursor: String?): Page {
        val variables = JSONObject().put("count", 20).put("includePromotedContent", false)
        cursor?.takeIf { it.isNotBlank() }?.let { variables.put("cursor", it) }
        return timeline(cookies, GraphQL.BOOKMARKS, variables)
    }

    fun listPosts(cookies: String, listId: String, cursor: String?): Page {
        val variables = JSONObject().put("listId", listId).put("count", 20)
        cursor?.takeIf { it.isNotBlank() }?.let { variables.put("cursor", it) }
        return timeline(cookies, GraphQL.LIST_TWEETS, variables)
    }

    fun thread(cookies: String, id: String): List<Post> {
        val variables = JSONObject()
            .put("focalTweetId", id)
            .put("referrer", "tweet")
            .put("with_rux_injections", false)
            .put("rankingMode", "Relevance")
            .put("includePromotedContent", false)
            .put("withCommunity", true)
            .put("withQuickPromoteEligibilityTweetFields", true)
            .put("withBirdwatchNotes", true)
            .put("withVoice", true)
        return timeline(cookies, GraphQL.TWEET_DETAIL, variables).posts
    }

    fun user(cookies: String, userId: String): Account {
        val variables = JSONObject().put("userId", userId).put("withSafetyModeUserFields", true)
        val json = call(cookies, GraphQL.USER_BY_ID, variables)
        val result = json.optJSONObject("data")?.optJSONObject("user")?.optJSONObject("result")
            ?: throw IllegalStateException("X did not return that profile.")
        return accountOf(result) ?: throw IllegalStateException("X did not return that profile.")
    }

    fun people(cookies: String, userId: String, kind: String, cursor: String? = null): Pair<List<Account>, String?> {
        val variables = JSONObject().put("userId", userId).put("count", 40).put("includePromotedContent", false)
        cursor?.takeIf { it.isNotBlank() }?.let { variables.put("cursor", it) }
        val json = call(cookies, if (kind == "followers") GraphQL.FOLLOWERS else GraphQL.FOLLOWING, variables)
        val people = mutableListOf<Account>()
        var next: String? = null
        walkEntries(json) { entryId, content ->
            if (entryId.startsWith("cursor-bottom")) next = content.optString("value").ifBlank { null }
            content.optJSONObject("itemContent")?.optJSONObject("user_results")?.optJSONObject("result")
                ?.let { accountOf(it) }?.let { people.add(it) }
        }
        return people.distinctBy { it.id } to next
    }

    /** Trending topics from the web Explore "Trending" timeline. Empty when X changes its shape. */
    fun trends(cookies: String): List<Trend> {
        val variables = JSONObject().put("timelineId", GraphQL.TRENDING_TIMELINE).put("count", 30)
            .put("withQuickPromoteEligibilityTweetFields", true)
        val json = call(cookies, GraphQL.GENERIC_TIMELINE, variables)
        val found = mutableListOf<Trend>()
        collectTrends(json, found)
        return found.distinctBy { it.name }
    }

    // ---- writes ----

    fun like(cookies: String, postId: String) = mutate(cookies, GraphQL.FAVORITE, JSONObject().put("tweet_id", postId))
    fun unlike(cookies: String, postId: String) = mutate(cookies, GraphQL.UNFAVORITE, JSONObject().put("tweet_id", postId))
    fun repost(cookies: String, postId: String) = mutate(cookies, GraphQL.RETWEET, JSONObject().put("tweet_id", postId).put("dark_request", false))
    fun unrepost(cookies: String, postId: String) = mutate(cookies, GraphQL.UNRETWEET, JSONObject().put("source_tweet_id", postId).put("dark_request", false))
    fun bookmark(cookies: String, postId: String) = mutate(cookies, GraphQL.BOOKMARK, JSONObject().put("tweet_id", postId))
    fun unbookmark(cookies: String, postId: String) = mutate(cookies, GraphQL.UNBOOKMARK, JSONObject().put("tweet_id", postId))
    fun remove(cookies: String, postId: String) = mutate(cookies, GraphQL.DELETE_TWEET, JSONObject().put("tweet_id", postId).put("dark_request", false))

    fun post(cookies: String, text: String, replyTo: String?, quoteOf: String?) {
        val variables = JSONObject()
            .put("tweet_text", text)
            .put("dark_request", false)
            .put("media", JSONObject().put("media_entities", JSONArray()).put("possibly_sensitive", false))
            .put("semantic_annotation_ids", JSONArray())
        if (!replyTo.isNullOrBlank()) {
            variables.put("reply", JSONObject().put("in_reply_to_tweet_id", replyTo).put("exclude_reply_user_ids", JSONArray()))
        }
        if (!quoteOf.isNullOrBlank()) variables.put("attachment_url", "https://x.com/i/status/$quoteOf")
        val json = call(cookies, GraphQL.CREATE_TWEET, variables)
        val errors = json.optJSONArray("errors")
        if (errors != null && errors.length() > 0) {
            throw IllegalStateException(errors.optJSONObject(0)?.optString("message") ?: "X did not accept the post.")
        }
    }

    fun follow(cookies: String, userId: String, on: Boolean) {
        val path = if (on) "create" else "destroy"
        rest(cookies, "https://x.com/i/api/1.1/friendships/$path.json", "user_id=$userId")
    }

    fun block(cookies: String, userId: String, on: Boolean) {
        val path = if (on) "create" else "destroy"
        rest(cookies, "https://x.com/i/api/1.1/blocks/$path.json", "user_id=$userId")
    }

    fun uploadImage(cookies: String, bytes: ByteArray, mime: String): String {
        val jpeg = jpegForUpload(bytes)
        val init = rest(
            cookies,
            "https://upload.twitter.com/i/media/upload.json",
            "command=INIT&total_bytes=${jpeg.size}&media_type=image%2Fjpeg&media_category=tweet_image",
        )
        val id = init.optString("media_id_string").ifBlank { throw IllegalStateException("X did not accept the image.") }
        val part = jpeg.toRequestBody("image/jpeg".toMediaType())
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("command", "APPEND")
            .addFormDataPart("media_id", id)
            .addFormDataPart("segment_index", "0")
            .addFormDataPart("media", "image.jpg", part)
            .build()
        restRaw(cookies, "https://upload.twitter.com/i/media/upload.json", body)
        rest(cookies, "https://upload.twitter.com/i/media/upload.json", "command=FINALIZE&media_id=$id")
        return id
    }

    fun postWithMedia(cookies: String, text: String, replyTo: String?, quoteOf: String?, mediaIds: List<String>) {
        val entities = JSONArray()
        mediaIds.forEach { entities.put(JSONObject().put("media_id", it).put("tagged_users", JSONArray())) }
        val variables = JSONObject()
            .put("tweet_text", text)
            .put("dark_request", false)
            .put("media", JSONObject().put("media_entities", entities).put("possibly_sensitive", false))
            .put("semantic_annotation_ids", JSONArray())
        if (!replyTo.isNullOrBlank()) variables.put("reply", JSONObject().put("in_reply_to_tweet_id", replyTo).put("exclude_reply_user_ids", JSONArray()))
        if (!quoteOf.isNullOrBlank()) variables.put("attachment_url", "https://x.com/i/status/$quoteOf")
        val json = call(cookies, GraphQL.CREATE_TWEET, variables)
        val errors = json.optJSONArray("errors")
        if (errors != null && errors.length() > 0) throw IllegalStateException(errors.optJSONObject(0)?.optString("message") ?: "X did not accept the post.")
    }

    private fun rest(cookies: String, url: String, form: String): JSONObject {
        val body = form.toRequestBody("application/x-www-form-urlencoded".toMediaType())
        return restRaw(cookies, url, body)
    }

    private fun restRaw(cookies: String, url: String, body: okhttp3.RequestBody): JSONObject {
        val ct0 = cookieValue(cookies, "ct0") ?: throw WebSessionExpiredException("missing ct0")
        val request = Request.Builder().url(url).post(body)
            .header("authorization", GraphQL.BEARER)
            .header("cookie", cookies)
            .header("x-csrf-token", ct0)
            .header("x-twitter-active-user", "yes")
            .header("x-twitter-auth-type", "OAuth2Session")
            .header("user-agent", agent)
            .header("origin", "https://x.com")
            .header("referer", "https://x.com/")
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching {
                    JSONObject(text).optJSONArray("errors")?.optJSONObject(0)?.optString("message")
                }.getOrNull().orEmpty()
                throw IllegalStateException(message.ifBlank { "X refused that (${response.code})." })
            }
            return if (text.isBlank()) JSONObject() else try { JSONObject(text) } catch (_: Exception) { JSONObject() }
        }
    }

    private fun jpegForUpload(bytes: ByteArray): ByteArray {
        val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IllegalStateException("That file is not a photo Nexly can post.")
        val longest = maxOf(source.width, source.height).coerceAtLeast(1)
        val factor = if (longest > 2048) 2048f / longest else 1f
        val scaled = if (factor == 1f) source else Bitmap.createScaledBitmap(
            source,
            (source.width * factor).toInt().coerceAtLeast(1),
            (source.height * factor).toInt().coerceAtLeast(1),
            true,
        )
        if (scaled != source) source.recycle()
        var quality = 90
        var out: ByteArray
        do {
            val stream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            out = stream.toByteArray()
            quality -= 10
        } while (out.size > 4_500_000 && quality >= 40)
        scaled.recycle()
        return out
    }

    private fun mutate(cookies: String, op: GqlOp, variables: JSONObject) {
        val json = call(cookies, op, variables)
        val errors = json.optJSONArray("errors")
        if (errors != null && errors.length() > 0) {
            val message = errors.optJSONObject(0)?.optString("message").orEmpty()
            // Already liked / already bookmarked are fine.
            if (!message.contains("already", ignoreCase = true)) throw IllegalStateException(message.ifBlank { "X refused that action." })
        }
    }

    // ---- transport ----

    private fun timeline(cookies: String, op: GqlOp, variables: JSONObject): Page {
        val json = call(cookies, op, variables)
        val posts = mutableListOf<Post>()
        var next: String? = null
        walkEntries(json) { entryId, content ->
            if (entryId.startsWith("cursor-bottom") || content.optString("cursorType") == "Bottom") {
                next = content.optString("value").ifBlank { next }
                return@walkEntries
            }
            if (entryId.startsWith("promoted")) return@walkEntries
            val result = content.optJSONObject("itemContent")?.optJSONObject("tweet_results")?.optJSONObject("result")
            if (result != null) {
                if (content.optJSONObject("itemContent")?.has("promotedMetadata") == true) return@walkEntries
                postFrom(result)?.let { posts.add(it) }
            }
        }
        return Page(posts.distinctBy { it.id }, next)
    }

    fun call(cookies: String, op: GqlOp, variables: JSONObject): JSONObject {
        val url = StringBuilder(GraphQL.BASE).append(op.path)
        val request = Request.Builder()
        if (op.method == "POST") {
            val body = JSONObject().put("variables", variables).put("queryId", op.queryId)
            op.features?.let { body.put("features", JSONObject(it)) }
            op.fieldToggles?.let { body.put("fieldToggles", JSONObject(it)) }
            request.url(url.toString()).post(body.toString().toRequestBody(jsonType))
        } else {
            url.append("?variables=").append(enc(variables.toString()))
            op.features?.let { url.append("&features=").append(enc(it)) }
            op.fieldToggles?.let { url.append("&fieldToggles=").append(enc(it)) }
            request.url(url.toString()).get()
        }
        val ct0 = cookieValue(cookies, "ct0") ?: throw WebSessionExpiredException("missing ct0")
        request
            .header("authorization", GraphQL.BEARER)
            .header("cookie", cookies)
            .header("x-csrf-token", ct0)
            .header("x-twitter-active-user", "yes")
            .header("x-twitter-auth-type", "OAuth2Session")
            .header("x-twitter-client-language", Locale.getDefault().language.ifBlank { "en" })
            .header("user-agent", agent)
            .header("accept", "*/*")
            .header("origin", "https://x.com")
            .header("referer", "https://x.com/")
        http.newCall(request.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            when (response.code) {
                429 -> throw RateLimitedException(response.header("x-rate-limit-reset")?.toLongOrNull() ?: 0)
                401, 403 -> throw WebSessionExpiredException("HTTP ${response.code}")
            }
            if (!response.isSuccessful) throw IllegalStateException("X web ${op.name} failed (${response.code}). If this keeps happening, the query id may need updating.")
            return try { JSONObject(text) } catch (_: Exception) { throw IllegalStateException("X sent an unreadable answer for ${op.name}.") }
        }
    }

    // ---- parsing ----

    private fun walkEntries(json: JSONObject, visit: (String, JSONObject) -> Unit) {
        val instructions = findInstructions(json) ?: return
        for (i in 0 until instructions.length()) {
            val inst = instructions.optJSONObject(i) ?: continue
            val entries = when (inst.optString("type")) {
                "TimelineAddEntries" -> inst.optJSONArray("entries")
                "TimelinePinEntry", "TimelineReplaceEntry" -> JSONArray().put(inst.optJSONObject("entry"))
                else -> null
            } ?: continue
            for (j in 0 until entries.length()) {
                val entry = entries.optJSONObject(j) ?: continue
                val entryId = entry.optString("entryId")
                val content = entry.optJSONObject("content") ?: continue
                visit(entryId, content)
                val items = content.optJSONArray("items") ?: continue
                for (k in 0 until items.length()) {
                    val item = items.optJSONObject(k)?.optJSONObject("item") ?: continue
                    visit(items.optJSONObject(k)?.optString("entryId").orEmpty(), item)
                }
            }
        }
    }

    private fun findInstructions(node: Any?, depth: Int = 0): JSONArray? {
        if (depth > 8) return null
        when (node) {
            is JSONObject -> {
                node.optJSONArray("instructions")?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) findInstructions(node.opt(keys.next()), depth + 1)?.let { return it }
            }
        }
        return null
    }

    private fun collectTrends(node: Any?, out: MutableList<Trend>, depth: Int = 0) {
        if (depth > 14) return
        when (node) {
            is JSONObject -> {
                if (node.optString("itemType") == "TimelineTrend" || node.optString("__typename") == "TimelineTrend") {
                    val name = node.optString("name")
                    if (name.isNotBlank()) {
                        val meta = node.optJSONObject("trend_metadata")
                        out.add(
                            Trend(
                                name = name,
                                context = meta?.optString("domain_context").orEmpty(),
                                postCount = meta?.optString("meta_description").orEmpty(),
                                query = trendQuery(node) ?: name,
                            ),
                        )
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) collectTrends(node.opt(keys.next()), out, depth + 1)
            }
            is JSONArray -> for (i in 0 until node.length()) collectTrends(node.opt(i), out, depth + 1)
        }
    }

    private fun trendQuery(node: JSONObject): String? {
        val url = node.optJSONObject("trend_url")?.optString("url") ?: return null
        val q = Regex("[?&]query=([^&]+)").find(url)?.groupValues?.get(1) ?: return null
        return runCatching { URLDecoder.decode(q, "UTF-8") }.getOrNull()
    }

    private fun unwrap(result: JSONObject): JSONObject =
        if (result.optString("__typename") == "TweetWithVisibilityResults") result.optJSONObject("tweet") ?: result else result

    private fun postFrom(raw: JSONObject): Post? {
        val result = unwrap(raw)
        val legacy = result.optJSONObject("legacy") ?: return null
        val retweeted = legacy.optJSONObject("retweeted_status_result")?.optJSONObject("result")
        if (retweeted != null) {
            val inner = postFrom(retweeted) ?: return null
            val by = authorOf(result)
            return inner.copy(repostedBy = by?.name ?: "")
        }
        val author = authorOf(result)
        val id = legacy.optString("id_str").ifBlank { result.optString("rest_id") }
        if (id.isBlank()) return null
        val note = result.optJSONObject("note_tweet")?.optJSONObject("note_tweet_results")?.optJSONObject("result")?.optString("text")
        val quoted = result.optJSONObject("quoted_status_result")?.optJSONObject("result")?.let { unwrap(it) }
        val quotedLegacy = quoted?.optJSONObject("legacy")
        return Post(
            id = id,
            authorId = author?.id ?: legacy.optString("user_id_str"),
            authorName = author?.name.orEmpty(),
            authorHandle = author?.handle.orEmpty(),
            authorPortrait = author?.portrait,
            text = cleanText(note?.takeIf { it.isNotBlank() } ?: legacy.optString("full_text", legacy.optString("text")), legacy),
            createdAt = isoDate(legacy.optString("created_at")),
            media = mediaOf(legacy),
            likes = legacy.optInt("favorite_count"),
            reposts = legacy.optInt("retweet_count"),
            replies = legacy.optInt("reply_count"),
            liked = legacy.optBoolean("favorited"),
            saved = legacy.optBoolean("bookmarked"),
            reposted = legacy.optBoolean("retweeted"),
            quoteText = quotedLegacy?.optString("full_text").orEmpty(),
            quoteHandle = quoted?.let { authorOf(it)?.handle }.orEmpty(),
        )
    }

    private fun cleanText(text: String, legacy: JSONObject): String {
        var out = text
        // Drop the trailing t.co link X appends for attached media; expand other links.
        legacy.optJSONObject("entities")?.optJSONArray("urls")?.let { urls ->
            for (i in 0 until urls.length()) {
                val u = urls.optJSONObject(i) ?: continue
                val short = u.optString("url")
                val long = u.optString("expanded_url")
                if (short.isNotBlank() && long.isNotBlank()) out = out.replace(short, long)
            }
        }
        legacy.optJSONObject("extended_entities")?.optJSONArray("media")?.optJSONObject(0)?.optString("url")?.let { mediaLink ->
            if (mediaLink.isNotBlank()) out = out.replace(mediaLink, "").trim()
        }
        return out.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
    }

    private fun authorOf(result: JSONObject): Account? =
        result.optJSONObject("core")?.optJSONObject("user_results")?.optJSONObject("result")?.let { accountOf(it) }

    private fun accountOf(user: JSONObject): Account? {
        val id = user.optString("rest_id").ifBlank { return null }
        val legacy = user.optJSONObject("legacy") ?: JSONObject()
        val core = user.optJSONObject("core")
        val name = core?.optString("name")?.ifBlank { null } ?: legacy.optString("name")
        val handle = core?.optString("screen_name")?.ifBlank { null } ?: legacy.optString("screen_name")
        val portrait = user.optJSONObject("avatar")?.optString("image_url")?.ifBlank { null }
            ?: legacy.optString("profile_image_url_https").ifBlank { null }
        val banner = legacy.optString("profile_banner_url").ifBlank { null }
        return Account(
            id = id,
            name = name,
            handle = handle,
            portrait = portrait?.replace("_normal.", "_bigger."),
            banner = banner?.let { "$it/1500x500" },
            bio = user.optJSONObject("profile_bio")?.optString("description")?.ifBlank { null } ?: legacy.optString("description"),
            followers = legacy.optInt("followers_count"),
            following = legacy.optInt("friends_count"),
            youFollow = user.optJSONObject("relationship_perspectives")?.optBoolean("following") ?: legacy.optBoolean("following"),
        )
    }

    private fun mediaOf(legacy: JSONObject): List<MediaItem> {
        val entities = legacy.optJSONObject("extended_entities")?.optJSONArray("media")
            ?: legacy.optJSONObject("entities")?.optJSONArray("media")
            ?: return emptyList()
        return buildList {
            for (i in 0 until entities.length()) {
                val m = entities.optJSONObject(i) ?: continue
                val type = m.optString("type", "photo")
                val still = m.optString("media_url_https").ifBlank { m.optString("media_url") }
                if (still.isBlank()) continue
                val variants = if (type == "video" || type == "animated_gif") {
                    m.optJSONObject("video_info")?.optJSONArray("variants")?.let { vars ->
                        (0 until vars.length()).mapNotNull { vars.optJSONObject(it) }
                            .filter { it.optString("content_type") == "video/mp4" && it.optString("url").isNotBlank() }
                            .map { VideoVariant(it.optString("url"), it.optInt("bitrate")) }
                            .sortedByDescending { it.bitrate }
                    } ?: emptyList()
                } else emptyList()
                add(MediaItem(type, variants.firstOrNull()?.url ?: still, still, m.optString("ext_alt_text"), variants))
            }
        }
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    companion object {
        fun cookieValue(cookies: String, name: String): String? =
            cookies.split(";").map { it.trim() }.firstOrNull { it.startsWith("$name=") }?.substringAfter("=")?.ifBlank { null }

        /** The signed-in user id from the twid cookie (u%3D123 / "u=123"). */
        fun userIdFrom(cookies: String): String? {
            val raw = cookieValue(cookies, "twid") ?: return null
            val decoded = runCatching { URLDecoder.decode(raw.trim('"'), "UTF-8") }.getOrDefault(raw)
            return decoded.substringAfter("u=", "").takeIf { it.isNotBlank() && it.all(Char::isDigit) }
        }

        /** Keeps only the cookies the GraphQL path needs, so nothing else from the login page is stored. */
        fun essential(cookies: String): String? {
            val auth = cookieValue(cookies, "auth_token") ?: return null
            val ct0 = cookieValue(cookies, "ct0") ?: return null
            val twid = cookieValue(cookies, "twid")
            return buildString {
                append("auth_token=").append(auth).append("; ct0=").append(ct0)
                if (twid != null) append("; twid=").append(twid)
            }
        }

        fun isoDate(raw: String): String {
            if (raw.isBlank()) return ""
            return try {
                val input = SimpleDateFormat("EEE MMM dd HH:mm:ss Z yyyy", Locale.US)
                val output = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                output.format(input.parse(raw)!!)
            } catch (_: Exception) {
                raw
            }
        }
    }
}
