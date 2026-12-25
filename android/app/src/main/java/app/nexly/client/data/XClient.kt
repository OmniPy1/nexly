package app.nexly.client.data

import android.content.Context
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import app.nexly.client.auth.CLIENT_ID
import app.nexly.client.auth.REDIRECT
import java.util.concurrent.TimeUnit

class XClient(context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val prefs = context.getSharedPreferences("nexly", Context.MODE_PRIVATE)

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

    fun clear() = prefs.edit().clear().apply()

    fun exchange(code: String, verifier: String): JSONObject {
        val body = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", REDIRECT)
            .add("code_verifier", verifier)
            .add("client_id", CLIENT_ID)
            .build()
        val request = Request.Builder().url("https://api.x.com/2/oauth2/token").post(body).build()
        return call(request)
    }

    fun me(token: String): Account {
        val data = get(token, "https://api.x.com/2/users/me?user.fields=profile_image_url").getJSONObject("data")
        return Account(
            id = data.getString("id"),
            name = data.optString("name"),
            handle = data.optString("username"),
            portrait = data.optString("profile_image_url").ifBlank { null },
        )
    }

    fun home(token: String, userId: String): List<Post> {
        val url = "https://api.x.com/2/users/$userId/timelines/reverse_chronological?max_results=20&tweet.fields=created_at,author_id"
        return posts(get(token, url))
    }

    fun mentions(token: String, userId: String): List<Post> {
        return posts(get(token, "https://api.x.com/2/users/$userId/mentions?max_results=20&tweet.fields=created_at,author_id"))
    }

    fun bookmarks(token: String, userId: String): List<Post> {
        return posts(get(token, "https://api.x.com/2/users/$userId/bookmarks?max_results=20&tweet.fields=created_at,author_id"))
    }

    fun search(token: String, query: String): List<Post> {
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        return posts(get(token, "https://api.x.com/2/tweets/search/recent?query=$encoded&max_results=20&tweet.fields=created_at,author_id"))
    }

    fun post(token: String, text: String) {
        val body = JSONObject().put("text", text).toString().toRequestBody()
        val request = Request.Builder()
            .url("https://api.x.com/2/tweets")
            .addHeader("authorization", "Bearer $token")
            .addHeader("content-type", "application/json")
            .post(body)
            .build()
        call(request)
    }

    private fun get(token: String, url: String): JSONObject {
        val request = Request.Builder().url(url).addHeader("authorization", "Bearer $token").build()
        return call(request)
    }

    private fun call(request: Request): JSONObject {
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = if (text.startsWith("{")) JSONObject(text) else JSONObject()
            if (!response.isSuccessful) {
                val detail = json.optString("detail").ifBlank { json.optString("title") }.ifBlank { text }
                throw IllegalStateException(if (response.code == 402) "X credits are empty. Add credit on console.x.com." else detail.ifBlank { "X returned ${response.code}" })
            }
            return json
        }
    }

    private fun posts(json: JSONObject): List<Post> {
        val data = json.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (index in 0 until data.length()) {
                val item = data.getJSONObject(index)
                add(Post(item.getString("id"), item.optString("author_id"), item.optString("text"), item.optString("created_at")))
            }
        }
    }
}
