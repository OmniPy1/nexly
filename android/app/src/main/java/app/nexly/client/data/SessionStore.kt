package app.nexly.client.data

import android.content.Context
import app.nexly.client.auth.CLIENT_ID
import app.nexly.client.auth.isConfigured
import org.json.JSONArray
import org.json.JSONObject

internal fun accountKey(id: String): String {
    require(id == "guest" || id.matches(Regex("[0-9]{1,20}|local-[a-zA-Z0-9-]{1,64}|[A-Za-z0-9_-]{2,40}")))
    return id
}

internal data class Pending(val verifier: String, val state: String, val started: Long) {
    override fun toString() = "Pending(redacted)"
}

/** Only authenticated users of the configured OAuth client, or isolated local profiles. */
internal class SessionStore(context: Context) {
    private val lookPrefs = context.getSharedPreferences("nexly-look", Context.MODE_PRIVATE)
    private val secure = runCatching { vault(context, "nexly-oauth-v2") }.getOrNull()
    val available get() = secure != null

    init {
        // Legacy tokens were plaintext and the old client cannot be trusted across signing changes.
        // Purge old session material without reading it. Keep cross-account drafts quarantined.
        listOf("nexly", "nexly-vault", "nexly-vault-fallback").forEach { context.deleteSharedPreferences(it) }
        val legacy = context.getSharedPreferences("nexly-local", Context.MODE_PRIVATE)
        if (secure != null && legacy.all.isNotEmpty()) {
            val archive = JSONObject(legacy.all).toString()
            if (secure.edit().putString("unassigned-v1", archive).commit()) legacy.edit().clear().apply()
        }
    }

    private fun records() = runCatching { JSONArray(secure?.getString("profiles", null) ?: "[]") }.getOrDefault(JSONArray())
    private fun clientKey(session: Session) = when {
        session.isLocal -> ""
        session.isWeb -> "web"
        else -> CLIENT_ID
    }

    fun loadAccounts(): List<Session> {
        val rows = records()
        return (0 until rows.length()).mapNotNull { i ->
            val row = rows.optJSONObject(i) ?: return@mapNotNull null
            runCatching {
                val id = accountKey(row.getString("id"))
                require(id != "guest")
                val account = Account(
                    id = id, name = row.getString("name"), handle = row.getString("handle"),
                    portrait = row.optString("portrait").ifBlank { null }, banner = row.optString("banner").ifBlank { null },
                    bio = row.optString("bio"), followers = row.optInt("followers"), following = row.optInt("following"),
                    verified = row.optBoolean("verified"), location = row.optString("location"),
                    url = row.optString("url"), joined = row.optString("joined"), pinnedPostId = row.optString("pinnedPostId"),
                )
                val cookies = row.optString("cookies").ifBlank { null }
                val session = Session(row.getString("access"), row.optString("refresh").ifBlank { null }, account, cookies)
                require(row.getString("client") == clientKey(session))
                require(when {
                    session.isLocal -> session.accessToken.isBlank()
                    session.isWeb -> session.cookies?.let { it.contains("auth_token=") || it.contains("reddit_session=") } == true
                    else -> isConfigured && session.accessToken.isNotBlank()
                })
                session
            }.getOrNull()
        }
    }

    fun loadSession(): Session? {
        val active = secure?.getString("active", null)
        val sessions = loadAccounts()
        return sessions.find { it.account.id == active } ?: sessions.firstOrNull()
    }

    private fun excluding(id: String): JSONArray {
        val rows = records()
        val next = JSONArray()
        for (i in 0 until rows.length()) {
            val entry = rows.optJSONObject(i) ?: continue
            if (entry.optString("id") != id) next.put(entry)
        }
        return next
    }

    fun save(session: Session) {
        val a = session.account
        val row = JSONObject().put("id", accountKey(a.id)).put("name", a.name).put("handle", a.handle)
            .put("portrait", a.portrait.orEmpty()).put("banner", a.banner.orEmpty()).put("bio", a.bio)
            .put("followers", a.followers).put("following", a.following).put("verified", a.verified)
            .put("location", a.location).put("url", a.url).put("joined", a.joined).put("pinnedPostId", a.pinnedPostId)
            .put("client", clientKey(session)).put("access", session.accessToken).put("refresh", session.refreshToken.orEmpty())
            .put("cookies", session.cookies.orEmpty())
        checkNotNull(secure).edit().putString("profiles", excluding(a.id).put(row).toString())
            .putString("active", a.id).apply()
    }

    fun forget(id: String) {
        secure?.edit()?.putString("profiles", excluding(id).toString())?.remove("active")?.apply()
    }

    fun savePending(verifier: String, state: String) {
        checkNotNull(secure).edit().putString("verifier", verifier).putString("state", state)
            .putLong("started", System.currentTimeMillis()).apply()
    }

    fun pending(): Pending? {
        val verifier = secure?.getString("verifier", null) ?: return null
        return Pending(verifier, secure.getString("state", null) ?: return null, secure.getLong("started", 0))
    }

    fun clearPending() {
        secure?.edit()?.remove("verifier")?.remove("state")?.remove("started")?.apply()
    }

    fun loadLook(id: String): Look {
        val base = if (lookPrefs.contains("theme")) legacyLook() else Look()
        val raw = lookPrefs.getString("look:${accountKey(id)}", null)
            ?: lookPrefs.getString("look:guest", null) ?: return base
        return runCatching { LookCodec.decode(raw, base) }.getOrDefault(base)
    }

    fun saveLook(id: String, look: Look) {
        lookPrefs.edit().putString("look:${accountKey(id)}", LookCodec.encode(look)).apply()
    }

    fun clearLook(id: String) {
        lookPrefs.edit().remove("look:${accountKey(id)}").apply()
    }

    private fun legacyLook(): Look = Look(
        theme = lookPrefs.getString("theme", "amoled") ?: "amoled",
        accent = lookPrefs.getString("accent", "ice") ?: "ice",
        smoothness = lookPrefs.getString("smooth", "balanced") ?: "balanced",
        fps = lookPrefs.getInt("fps", 60),
        autoRefresh = !lookPrefs.contains("fps"),
        panelHz = lookPrefs.getInt("panel", 60),
        glass = lookPrefs.getBoolean("glass", false),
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
}
