package app.nexly.client.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import org.json.JSONArray
import org.json.JSONObject

/** No plaintext fallback. A locked or damaged keystore leaves account access unavailable. */
internal fun vault(context: Context, name: String): SharedPreferences {
    val key = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
    return EncryptedSharedPreferences.create(
        name, key, context,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
}

/** Drafts, custom feeds, mute rules, local saves and the offline Home cache. */
class LocalStore(context: Context, private val owner: String) {
    private val data = runCatching { vault(context, "nexly-data-${accountKey(owner)}") }.getOrNull()
    val available get() = data != null
    private val prefs get() = checkNotNull(data)

    fun clear() { prefs.edit().clear().apply() }
    fun set(key: String): Set<String> = data?.getStringSet(key, emptySet()).orEmpty().toSet()
    fun saveSet(key: String, values: Set<String>) = prefs.edit().putStringSet(key, values).apply()
    fun history(): List<String> = rows("history").map { it.optString("query") }
    fun saveHistory(values: List<String>) = write("history", values.take(20).map { JSONObject().put("query", it) })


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
    fun saveLocalSaves(list: List<Post>) = write("localSaves", list.filterNot { it.isProtected }.take(500).map { postJson(it) })

    fun cachedHome(accountId: String): List<Post> = rows("home:$accountId").map { postFrom(it) }
    fun cacheHome(accountId: String, list: List<Post>) = write("home:$accountId", list.filterNot { it.isProtected }.take(60).map { postJson(it) })
    fun clearCache(accountId: String) = prefs.edit().remove("home:$accountId").apply()

    private fun rows(key: String): List<JSONObject> {
        val raw = data?.getString(key, null) ?: return emptyList()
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
                media.put(JSONObject().put("type", m.type).put("url", m.url).put("preview", m.preview ?: "").put("alt", m.alt).put("variants", variants).put("canDownload", m.canDownload))
            }
            return JSONObject()
                .put("id", p.id).put("authorId", p.authorId).put("authorName", p.authorName).put("authorHandle", p.authorHandle)
                .put("authorPortrait", p.authorPortrait ?: "").put("text", p.text).put("createdAt", p.createdAt).put("media", media)
                .put("likes", p.likes).put("reposts", p.reposts).put("replies", p.replies)
                .put("liked", p.liked).put("saved", p.saved).put("reposted", p.reposted)
                .put("verified", p.verified).put("isReply", p.isReply).put("protected", p.isProtected)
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
                        canDownload = m.optBoolean("canDownload"),
                    )
                },
                likes = o.optInt("likes"),
                reposts = o.optInt("reposts"),
                replies = o.optInt("replies"),
                liked = o.optBoolean("liked"),
                saved = o.optBoolean("saved"),
                reposted = o.optBoolean("reposted"),
                verified = o.optBoolean("verified"), isReply = o.optBoolean("isReply"), isProtected = o.optBoolean("protected"),
                repostedBy = o.optString("repostedBy"),
                quoteText = o.optString("quoteText"),
                quoteHandle = o.optString("quoteHandle"),
            )
        }
    }
}
