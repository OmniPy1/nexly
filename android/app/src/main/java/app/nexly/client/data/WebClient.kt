package app.nexly.client.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class WebClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val bearer = "Bearer AAAAAAAAAAAAAAAAAAAAANRILgAAAAAAnNwIzUejRCOuH5E6I8xnZz4puTs%3D1Zv7ttfk8LF81IUq16cHjhLTvJu4FA33AGWWjCpTnA"
    private val features = """
        {
          "rweb_video_screen_enabled": false,
          "profile_label_improvements_pcf_label_in_post_enabled": true,
          "responsive_web_profile_redirect_enabled": true,
          "rweb_tipjar_consumption_enabled": true,
          "verified_phone_label_enabled": false,
          "creator_subscriptions_tweet_preview_api_enabled": true,
          "responsive_web_graphql_timeline_navigation_enabled": true,
          "responsive_web_graphql_skip_user_profile_image_extensions_enabled": false,
          "premium_content_api_read_enabled": false,
          "communities_web_enable_tweet_community_results_fetch": true,
          "c9s_tweet_anatomy_moderator_badge_enabled": true,
          "responsive_web_grok_analyze_button_fetch_trends_enabled": false,
          "responsive_web_grok_analyze_post_followups_enabled": true,
          "responsive_web_jetfuel_frame": true,
          "responsive_web_grok_share_attachment_enabled": true,
          "articles_preview_enabled": true,
          "responsive_web_edit_tweet_api_enabled": true,
          "graphql_is_translatable_rweb_tweet_is_translatable_enabled": true,
          "view_counts_everywhere_api_enabled": true,
          "longform_notetweets_consumption_enabled": true,
          "responsive_web_twitter_article_tweet_consumption_enabled": true,
          "tweet_awards_web_tipping_enabled": false,
          "responsive_web_grok_show_grok_translated_post": false,
          "responsive_web_grok_analysis_button_from_backend": true,
          "creator_subscriptions_quote_tweet_preview_enabled": false,
          "freedom_of_speech_not_reach_fetch_enabled": true,
          "standardized_nudges_misinfo": true,
          "tweet_with_visibility_results_prefer_gql_limited_actions_policy_enabled": true,
          "longform_notetweets_rich_text_read_enabled": true,
          "longform_notetweets_inline_media_enabled": true,
          "responsive_web_grok_image_annotation_enabled": true,
          "responsive_web_grok_community_note_auto_translation_is_enabled": false,
          "responsive_web_enhance_cards_enabled": false
        }
    """.trimIndent()

    fun home(cookies: String, cursor: String?): Page {
        val variables = JSONObject()
            .put("count", 20)
            .put("includePromotedContent", true)
            .put("withQuickPromoteEligibilityTweetFields", true)
            .put("withVoice", true)
        if (!cursor.isNullOrBlank()) variables.put("cursor", cursor)
        return timeline(cookies, "x_pyAlrvLS_gpSMHQGEoLQ", "HomeTimeline", variables)
    }

    fun userTweets(cookies: String, userId: String, cursor: String?): Page {
        val variables = JSONObject()
            .put("userId", userId)
            .put("count", 20)
            .put("includePromotedContent", true)
            .put("withQuickPromoteEligibilityTweetFields", true)
            .put("withVoice", true)
            .put("withV2Timeline", true)
        if (!cursor.isNullOrBlank()) variables.put("cursor", cursor)
        return timeline(cookies, "7_KBXBpG0zBPRN6UCIV0-w", "UserTweets", variables)
    }

    fun search(cookies: String, query: String, cursor: String?): Page {
        val variables = JSONObject()
            .put("rawQuery", query)
            .put("count", 20)
            .put("querySource", "typed_query")
            .put("product", "Latest")
        if (!cursor.isNullOrBlank()) variables.put("cursor", cursor)
        return timeline(cookies, "vLHjqbDv7TPFMBkIIO1nOA", "SearchTimeline", variables)
    }

    fun viewer(cookies: String): Account = legacyAccount(get(cookies, "https://x.com/i/api/1.1/account/verify_credentials.json?skip_status=true&include_entities=false"))

    fun user(cookies: String, userId: String): Account =
        legacyAccount(get(cookies, "https://x.com/i/api/1.1/users/show.json?user_id=${enc(userId)}"))

    fun people(cookies: String, userId: String, kind: String): List<Account> {
        val path = if (kind == "following") "friends/list.json" else "followers/list.json"
        val users = get(cookies, "https://x.com/i/api/1.1/$path?user_id=${enc(userId)}&count=50&skip_status=true").optJSONArray("users")
            ?: return emptyList()
        return buildList {
            for (index in 0 until users.length()) {
                val item = users.optJSONObject(index) ?: continue
                if (item.optString("id_str").isBlank()) continue
                add(legacyAccount(item))
            }
        }
    }

    fun trends(cookies: String): List<Trend> {
        val text = getRaw(cookies, "https://x.com/i/api/1.1/trends/place.json?id=1")
        val root = JSONArray(text)
        val items = root.optJSONObject(0)?.optJSONArray("trends") ?: return emptyList()
        return buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val name = item.optString("name")
                if (name.isBlank()) continue
                add(Trend(name, item.optString("query").ifBlank { name }, item.optInt("tweet_volume")))
            }
        }
    }

    private fun legacyAccount(data: JSONObject) = Account(
        id = data.optString("id_str"),
        name = data.optString("name"),
        handle = data.optString("screen_name"),
        portrait = data.optString("profile_image_url_https").ifBlank { null },
        bio = data.optString("description"),
        followers = data.optInt("followers_count"),
        following = data.optInt("friends_count"),
        youFollow = data.optBoolean("following"),
    )

    private fun timeline(cookies: String, queryId: String, operation: String, variables: JSONObject): Page {
        val url = "https://x.com/i/api/graphql/$queryId/$operation?variables=${enc(variables.toString())}&features=${enc(features)}"
        val json = get(cookies, url)
        return parseTimeline(json)
    }

    private fun get(cookies: String, url: String): JSONObject = JSONObject(getRaw(cookies, url))

    private fun getRaw(cookies: String, url: String): String {
        val ct0 = cookies.split(";").map { it.trim() }.find { it.startsWith("ct0=") }?.substringAfter("=") ?: ""
        val request = Request.Builder()
            .url(url)
            .addHeader("authorization", bearer)
            .addHeader("cookie", cookies)
            .addHeader("x-csrf-token", ct0)
            .addHeader("x-twitter-active-user", "yes")
            .addHeader("x-twitter-auth-type", "OAuth2Session")
            .addHeader("user-agent", "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
            .addHeader("accept", "*/*")
            .addHeader("referer", "https://x.com/")
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Web session ${response.code}: ${text.take(180)}")
            }
            return text
        }
    }

    private fun parseTimeline(json: JSONObject): Page {
        val instructions = json.optJSONObject("data")
            ?.optJSONObject("home")?.optJSONObject("home_timeline_urt")
            ?.optJSONArray("instructions")
            ?: json.optJSONObject("data")
                ?.optJSONObject("user")?.optJSONObject("result")?.optJSONObject("timeline_v2")?.optJSONObject("timeline")
                ?.optJSONArray("instructions")
            ?: json.optJSONObject("data")
                ?.optJSONObject("search_by_raw_query")?.optJSONObject("search_timeline")?.optJSONObject("timeline")
                ?.optJSONArray("instructions")
            ?: return Page(emptyList(), null)

        val posts = mutableListOf<Post>()
        var next: String? = null
        for (i in 0 until instructions.length()) {
            val inst = instructions.optJSONObject(i) ?: continue
            if (inst.optString("type") != "TimelineAddEntries") continue
            val entries = inst.optJSONArray("entries") ?: continue
            for (j in 0 until entries.length()) {
                val entry = entries.optJSONObject(j) ?: continue
                val content = entry.optJSONObject("content") ?: continue
                val entryId = entry.optString("entryId")
                if (entryId.startsWith("cursor-bottom")) {
                    next = content.optString("value").ifBlank { null }
                    continue
                }
                val item = content.optJSONObject("itemContent")?.optJSONObject("tweet_results")?.optJSONObject("result") ?: continue
                postFrom(item)?.let { posts.add(it) }
            }
        }
        return Page(posts, next)
    }

    private fun postFrom(result: JSONObject): Post? {
        val legacy = result.optJSONObject("legacy") ?: return null
        val core = result.optJSONObject("core")?.optJSONObject("user_results")?.optJSONObject("result")
        val userLegacy = core?.optJSONObject("legacy")
        val id = legacy.optString("id_str").ifBlank { result.optString("rest_id") }
        if (id.isBlank()) return null
        return Post(
            id = id,
            authorId = core?.optString("rest_id") ?: "",
            authorName = userLegacy?.optString("name") ?: "",
            authorHandle = userLegacy?.optString("screen_name") ?: "",
            authorPortrait = userLegacy?.optString("profile_image_url_https"),
            text = legacy.optString("full_text") ?: legacy.optString("text"),
            createdAt = legacy.optString("created_at"),
            media = mediaOf(legacy),
            likes = legacy.optInt("favorite_count"),
            reposts = legacy.optInt("retweet_count"),
            replies = legacy.optInt("reply_count"),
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
                val url = m.optString("media_url_https").ifBlank { m.optString("media_url") }
                if (url.isBlank()) continue
                val video = if (type == "video" || type == "animated_gif") {
                    m.optJSONObject("video_info")?.optJSONArray("variants")?.let { vars ->
                        (0 until vars.length()).mapNotNull { vars.optJSONObject(it) }
                            .filter { it.optString("content_type") == "video/mp4" }
                            .maxByOrNull { it.optInt("bitrate") }?.optString("url")
                    }
                } else null
                add(MediaItem(type, video ?: url, url, m.optString("ext_alt_text")))
            }
        }
    }

    private fun enc(value: String) = java.net.URLEncoder.encode(value, "UTF-8")
}
