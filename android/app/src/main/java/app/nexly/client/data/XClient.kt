package app.nexly.client.data

import android.content.Context
import app.nexly.client.auth.CLIENT_ID
import app.nexly.client.auth.REDIRECT
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class XClient(context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val prefs = context.getSharedPreferences("nexly", Context.MODE_PRIVATE)
    private val lookPrefs = context.getSharedPreferences("nexly-look", Context.MODE_PRIVATE)
    private val jsonType = "application/json".toMediaType()
    private val fields =
        "tweet.fields=created_at,author_id,attachments&expansions=author_id,attachments.media_keys&user.fields=name,username,profile_image_url&media.fields=url,preview_image_url,type,variants"

    fun loadSession(): Session? {
        val token = prefs.getString("token", null) ?: return null
        val id = prefs.getString("id", null) ?: return null
        return Session(
            accessToken = token,
            refreshToken = prefs.getString("refresh", null),
            account = Account(
                id = id,
                name = prefs.getString("name", "") ?: "",
                handle = prefs.getString("handle", "") ?: "",
                portrait = prefs.getString("portrait", null),
            ),
        )
    }

    fun save(session: Session) {
        prefs.edit()
            .putString("token", session.accessToken)
            .putString("refresh", session.refreshToken)
            .putString("id", session.account.id)
            .putString("name", session.account.name)
            .putString("handle", session.account.handle)
            .putString("portrait", session.account.portrait)
            .apply()
    }

    fun clearSession() {
        prefs.edit().remove("token").remove("refresh").remove("id").remove("name").remove("handle").remove("portrait").apply()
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
        accent = lookPrefs.getString("accent", "ice") ?: "ice",
        smoothness = lookPrefs.getString("smooth", "balanced") ?: "balanced",
        fps = lookPrefs.getInt("fps", 60),
        panelHz = lookPrefs.getInt("panel", 60),
        glass = lookPrefs.getBoolean("glass", false),
    )

    fun saveLook(look: Look) {
        lookPrefs.edit()
            .putString("accent", look.accent)
            .putString("smooth", look.smoothness)
            .putInt("fps", look.fps)
            .putInt("panel", look.panelHz)
            .putBoolean("glass", look.glass)
            .apply()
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

    fun me(token: String): Account {
        val data = get(token, "https://api.x.com/2/users/me?user.fields=profile_image_url").getJSONObject("data")
        return account(data)
    }

    fun home(token: String, userId: String) = posts(get(token, "https://api.x.com/2/users/$userId/timelines/reverse_chronological?max_results=20&$fields"))

    fun mentions(token: String, userId: String) = posts(get(token, "https://api.x.com/2/users/$userId/mentions?max_results=20&$fields"))

    fun bookmarks(token: String, userId: String) = posts(get(token, "https://api.x.com/2/users/$userId/bookmarks?max_results=20&$fields")).map { it.copy(saved = true) }

    fun search(token: String, query: String): List<Post> {
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        return posts(get(token, "https://api.x.com/2/tweets/search/recent?query=$encoded&max_results=20&$fields"))
    }

    fun lists(token: String, userId: String): List<NList> {
        val data = get(token, "https://api.x.com/2/users/$userId/owned_lists").optJSONArray("data") ?: return emptyList()
        return buildList {
            for (index in 0 until data.length()) {
                val item = data.getJSONObject(index)
                add(NList(item.getString("id"), item.optString("name"), item.optString("description")))
            }
        }
    }

    fun listPosts(token: String, listId: String) = posts(get(token, "https://api.x.com/2/lists/$listId/tweets?max_results=20&$fields"))

    fun post(token: String, text: String, replyTo: String?) {
        val body = JSONObject().put("text", text)
        if (!replyTo.isNullOrBlank()) body.put("reply", JSONObject().put("in_reply_to_tweet_id", replyTo))
        send(token, "https://api.x.com/2/tweets", body)
    }

    fun like(token: String, userId: String, postId: String) = send(token, "https://api.x.com/2/users/$userId/likes", JSONObject().put("tweet_id", postId))

    fun unlike(token: String, userId: String, postId: String) = delete(token, "https://api.x.com/2/users/$userId/likes/$postId")

    fun bookmark(token: String, userId: String, postId: String) = send(token, "https://api.x.com/2/users/$userId/bookmarks", JSONObject().put("tweet_id", postId))

    fun unbookmark(token: String, userId: String, postId: String) = delete(token, "https://api.x.com/2/users/$userId/bookmarks/$postId")

    fun repost(token: String, userId: String, postId: String) = send(token, "https://api.x.com/2/users/$userId/retweets", JSONObject().put("tweet_id", postId))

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
                val fromErrors = if (errors != null && errors.length() > 0) errors.getJSONObject(0).optString("message") else ""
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

    private fun posts(json: JSONObject): List<Post> {
        val users = mutableMapOf<String, JSONObject>()
        val media = mutableMapOf<String, JSONObject>()
        val includes = json.optJSONObject("includes")
        includes?.optJSONArray("users")?.let { rows ->
            for (index in 0 until rows.length()) {
                val user = rows.getJSONObject(index)
                users[user.getString("id")] = user
            }
        }
        includes?.optJSONArray("media")?.let { rows ->
            for (index in 0 until rows.length()) {
                val item = rows.getJSONObject(index)
                media[item.getString("media_key")] = item
            }
        }
        val data = json.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (index in 0 until data.length()) {
                val item = data.getJSONObject(index)
                val author = users[item.optString("author_id")]
                val keys = item.optJSONObject("attachments")?.optJSONArray("media_keys")
                val files = buildList {
                    if (keys != null) {
                        for (keyIndex in 0 until keys.length()) {
                            val file = media[keys.getString(keyIndex)] ?: continue
                            val url = mediaUrl(file) ?: continue
                            add(MediaItem(file.optString("type", "photo"), url))
                        }
                    }
                }
                add(
                    Post(
                        id = item.getString("id"),
                        authorId = item.optString("author_id"),
                        authorName = author?.optString("name").orEmpty(),
                        authorHandle = author?.optString("username").orEmpty(),
                        text = item.optString("text"),
                        createdAt = item.optString("created_at"),
                        media = files,
                    ),
                )
            }
        }
    }

    private fun mediaUrl(item: JSONObject): String? {
        val type = item.optString("type")
        if (type == "video" || type == "animated_gif") {
            val variants = item.optJSONArray("variants")
            var best: String? = null
            var rate = -1
            if (variants != null) {
                for (index in 0 until variants.length()) {
                    val variant = variants.getJSONObject(index)
                    if (variant.optString("content_type") == "video/mp4" && variant.optInt("bit_rate") >= rate) {
                        rate = variant.optInt("bit_rate")
                        best = variant.optString("url").ifBlank { null }
                    }
                }
            }
            return best ?: item.optString("preview_image_url").ifBlank { null }
        }
        return item.optString("url").ifBlank { item.optString("preview_image_url") }.ifBlank { null }
    }

    private fun account(data: JSONObject) = Account(
        id = data.getString("id"),
        name = data.optString("name"),
        handle = data.optString("username"),
        portrait = data.optString("profile_image_url").ifBlank { null },
    )
}
