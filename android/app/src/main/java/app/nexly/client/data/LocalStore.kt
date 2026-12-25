package app.nexly.client.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import org.json.JSONArray
import org.json.JSONObject

/**
 * Web cookies (auth_token + ct0) per account, kept in EncryptedSharedPreferences backed by the
 * Android Keystore. Falls back to app-private prefs only if the keystore is broken on the device.
 */
class CookieVault(context: Context) {
    private val prefs: SharedPreferences = try {
        val key = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            "nexly-vault",
            key,
            context,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (_: Exception) {
        context.getSharedPreferences("nexly-vault-fallback", Context.MODE_PRIVATE)
    }

    fun get(accountId: String): String? = prefs.getString("cookies:$accountId", null)
    fun put(accountId: String, cookies: String) = prefs.edit().putString("cookies:$accountId", cookies).apply()
    fun remove(accountId: String) = prefs.edit().remove("cookies:$accountId").apply()
}

/** Drafts, custom feeds, mute rules, local saves and the offline Home cache. */
class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("nexly-local", Context.MODE_PRIVATE)

    fun drafts(): List<Draft> = rows("drafts").map {
        Draft(it.optString("id"), it.optString("text"), it.optString("replyTo").ifBlank { null }, it.optString("quoteOf").ifBlank { null }, it.optLong("at"))
    }

    fun saveDrafts(list: List<Draft>) = write("drafts", list.map {
        JSONObject().put("id", it.id).put("text", it.text).put("replyTo", it.replyTo ?: "").put("quoteOf", it.quoteOf ?: "").put("at", it.updatedAt)
    })

    fun feeds(): List<CustomFeed> = rows("feeds").map {
        CustomFeed(it.optString("id"), it.optString("name"), it.optString("query"), it.optBoolean("mediaOnly"))
    }

    fun saveFeeds(list: List<CustomFeed>) = write("feeds", list.map {
        JSONObject().put("id", it.id).put("name", it.name).put("query", it.query).put("mediaOnly", it.mediaOnly)
    })

    fun mutes(): List<MuteRule> = rows("mutes").map {
        MuteRule(it.optString("id"), it.optString("pattern"), it.optString("kind", "word"), it.optBoolean("active", true))
    }

    fun saveMutes(list: List<MuteRule>) = write("mutes", list.map {
        JSONObject().put("id", it.id).put("pattern", it.pattern).put("kind", it.kind).put("active", it.active)
    })

    fun localSaves(): List<Post> = rows("localSaves").map { postFrom(it) }
    fun saveLocalSaves(list: List<Post>) = write("localSaves", list.take(500).map { postJson(it) })

    fun cachedHome(accountId: String): List<Post> = rows("home:$accountId").map { postFrom(it) }
    fun cacheHome(accountId: String, list: List<Post>) = write("home:$accountId", list.take(60).map { postJson(it) })
    fun clearCache(accountId: String) = prefs.edit().remove("home:$accountId").apply()

    private fun rows(key: String): List<JSONObject> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { array.optJSONObject(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun write(key: String, list: List<JSONObject>) {
        val array = JSONArray()
        list.forEach { array.put(it) }
        prefs.edit().putString(key, array.toString()).apply()
    }

    companion object {
        fun postJson(p: Post): JSONObject {
            val media = JSONArray()
            p.media.forEach { m ->
                val variants = JSONArray()
                m.variants.forEach { variants.put(JSONObject().put("url", it.url).put("bitrate", it.bitrate)) }
                media.put(JSONObject().put("type", m.type).put("url", m.url).put("preview", m.preview ?: "").put("alt", m.alt).put("variants", variants))
            }
            return JSONObject()
                .put("id", p.id).put("authorId", p.authorId).put("authorName", p.authorName).put("authorHandle", p.authorHandle)
                .put("authorPortrait", p.authorPortrait ?: "").put("text", p.text).put("createdAt", p.createdAt).put("media", media)
                .put("likes", p.likes).put("reposts", p.reposts).put("replies", p.replies)
                .put("liked", p.liked).put("saved", p.saved).put("reposted", p.reposted)
                .put("repostedBy", p.repostedBy).put("quoteText", p.quoteText).put("quoteHandle", p.quoteHandle)
        }

        fun postFrom(o: JSONObject): Post {
            val media = o.optJSONArray("media")
            return Post(
                id = o.optString("id"),
                authorId = o.optString("authorId"),
                authorName = o.optString("authorName"),
                authorHandle = o.optString("authorHandle"),
                authorPortrait = o.optString("authorPortrait").ifBlank { null },
                text = o.optString("text"),
                createdAt = o.optString("createdAt"),
                media = if (media == null) emptyList() else (0 until media.length()).mapNotNull { media.optJSONObject(it) }.map { m ->
                    val v = m.optJSONArray("variants")
                    MediaItem(
                        m.optString("type"), m.optString("url"), m.optString("preview").ifBlank { null }, m.optString("alt"),
                        if (v == null) emptyList() else (0 until v.length()).mapNotNull { v.optJSONObject(it) }.map { VideoVariant(it.optString("url"), it.optInt("bitrate")) },
                    )
                },
                likes = o.optInt("likes"),
                reposts = o.optInt("reposts"),
                replies = o.optInt("replies"),
                liked = o.optBoolean("liked"),
                saved = o.optBoolean("saved"),
                reposted = o.optBoolean("reposted"),
                repostedBy = o.optString("repostedBy"),
                quoteText = o.optString("quoteText"),
                quoteHandle = o.optString("quoteHandle"),
            )
        }
    }
}
