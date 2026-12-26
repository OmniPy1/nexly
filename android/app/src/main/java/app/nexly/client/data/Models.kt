package app.nexly.client.data

data class Account(
    val id: String,
    val name: String,
    val handle: String,
    val portrait: String? = null,
    val banner: String? = null,
    val bio: String = "",
    val followers: Int = 0,
    val following: Int = 0,
    val youFollow: Boolean = false,
    val verified: Boolean = false,
    val location: String = "",
    val url: String = "",
    val joined: String = "",
    val pinnedPostId: String = "",
    val blocking: Boolean = false,
    internal val viewerId: String = "",
)

data class VideoVariant(
    val url: String,
    val bitrate: Int = 0,
) {
    /** "1280x720" from X's /vid/.../1280x720/ path, when present. */
    val size: String get() = Regex("/(\\d{2,5}x\\d{2,5})/").find(url)?.groupValues?.get(1).orEmpty()
    val label: String get() = buildString {
        append(size.ifBlank { "mp4" })
        if (bitrate > 0) append(" · ").append(bitrate / 1000).append(" kbps")
    }
}

data class MediaItem(
    val type: String,
    val url: String,
    val preview: String? = null,
    val alt: String = "",
    val variants: List<VideoVariant> = emptyList(),
    val canDownload: Boolean = false,
    val galleryCount: Int = 1,
) {
    val isVideo get() = type == "video" || type == "animated_gif"
}

data class Post(
    val id: String,
    val authorId: String,
    val authorName: String = "",
    val authorHandle: String = "",
    val authorPortrait: String? = null,
    val text: String,
    val createdAt: String = "",
    val media: List<MediaItem> = emptyList(),
    val likes: Int = 0,
    val reposts: Int = 0,
    val replies: Int = 0,
    val liked: Boolean = false,
    val saved: Boolean = false,
    val reposted: Boolean = false,
    val repostedBy: String = "",
    val quoteText: String = "",
    val quoteHandle: String = "",
    val verified: Boolean = false,
    val isReply: Boolean = false,
    val depth: Int = 0,
    val isProtected: Boolean = false,
    val spoiler: Boolean = false,
    internal val viewerId: String = "",
)

data class Page(
    val posts: List<Post> = emptyList(),
    val next: String? = null,
    val lists: List<NList> = emptyList(),
    val account: Account? = null,
    val people: List<Account> = emptyList(),
)

data class NList(
    val id: String,
    val name: String,
    val description: String = "",
)

/** A trending topic from Explore. [query] is what tapping it searches for. */
data class Trend(
    val name: String,
    val context: String = "",
    val postCount: String = "",
    val query: String = name,
)

/** A saved search that shows up as its own chip on Home. */
data class CustomFeed(
    val id: String,
    val name: String,
    val query: String,
    val mediaOnly: Boolean = false,
)

/** An unsent post kept on this phone. */
data class Draft(
    val id: String,
    val text: String,
    val replyTo: String? = null,
    val quoteOf: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** Hides posts locally. kind is "word", "user" (handle without @) or "regex". */
data class UserTag(val handle: String, val label: String, val color: String = "#674BB5")

data class Album(val id: String, val name: String, val postIds: List<String> = emptyList())

data class MuteRule(
    val id: String,
    val pattern: String,
    val kind: String = "word",
    val active: Boolean = true,
) {
    private val compiled by lazy {
        if (kind == "regex") runCatching {
            com.google.re2j.Pattern.compile(pattern, com.google.re2j.Pattern.CASE_INSENSITIVE)
        }.getOrNull() else null
    }
    fun matches(post: Post): Boolean {
        if (!active || pattern.isBlank()) return false
        return when (kind) {
            "user", "handle" -> post.authorHandle.equals(pattern.removePrefix("@"), ignoreCase = true)
            "regex" -> compiled?.matcher(post.text)?.find() == true
            else -> post.text.contains(pattern, ignoreCase = true) || post.quoteText.contains(pattern, ignoreCase = true)
        }
    }
}

data class DownloadJob(
    val id: String,
    val title: String,
    val url: String,
    val kind: String,
    val size: String,
    val format: String = "jpg",
    val status: String,
    val detail: String = "",
    val progress: Float = 0f,
)

/** Credentials never leave the encrypted session store or the official API adapter. */
data class Session(
    val accessToken: String,
    val refreshToken: String?,
    val account: Account,
    val cookies: String? = null,
) {
    val isLocal get() = account.id.startsWith("local-")
    val isWeb get() = !cookies.isNullOrBlank()
    override fun toString() = "Session(redacted)"
}

data class Look(
    val theme: String = "amoled",
    val accent: String = "auto",
    val smoothness: String = "balanced",
    val fps: Int = 60,
    val autoRefresh: Boolean = true,
    val panelHz: Int = 60,
    val glass: Boolean = true,
    val typeScale: String = "md",
    val density: String = "regular",
    val hideStories: Boolean = false,
    val dataSaver: Boolean = false,
    val mediaFirst: Boolean = false,
    val captions: Boolean = false,
    val gestures: Boolean = true,
    val imageFormat: String = "jpg",
    /** Default photo size for the download sheet: "upscale", "original", "large", "medium", "small". */
    val imageSize: String = "original",
    /** Preferred video quality: "best", "medium", "low". */
    val videoQuality: String = "best",
    /** Labs: "full", "compact" (no counts) or "minimal" (like + reply only). */
    val actionBar: String = "full",
    /** Labs: "grid", "carousel" or "stack". */
    val mediaGrid: String = "grid",
    /** Labs: where Save goes: "x" (bookmark on X), "local" (this phone only) or "both". */
    val saveTarget: String = "x",
    /** Labs: label under the active capsule tab. */
    val navLabels: Boolean = false,
    /** Labs: double-tap a post to like it. */
    val doubleTapLike: Boolean = true,
    /** Labs: keep the last Home timeline for offline reading. */
    val offlineCache: Boolean = true,
    /** Labs: vibrate on like, nav, and actions. */
    val haptics: Boolean = true,
    /** Labs: "always", "wifi", or "never". Controls whether the media viewer starts playing. */
    val autoPlay: String = "wifi",
    /** Set from the device: low-RAM phones get calmer motion. */
    val lowRam: Boolean = false,
    val customBackground: String = "#F6F3FF",
    val customSurface: String = "#FFFFFF",
    val customAccent: String = "#674BB5",
    val navHeight: Int = 64,
    val navWidth: Int = 94,
    val navLift: Int = 0,
    val navRadius: Int = 32,
    val navGap: Int = 4,
    val navIconSize: Int = 23,
    val navOpacity: Int = 89,
    val navBlur: Int = 16,
    val navIcons: String = "outline",
    val navStyle: String = "classic",
    val navColor: String = "auto",
    val navPosition: String = "center",
    val navShortcut: String = "messages",
    val swipeRight: String = "save",
    val swipeLeft: String = "hide",
    val swipeThreshold: Int = 80,
    val profileCover: String = "artwork",
    val feedStyle: String = "flat",
    val fontStyle: String = "sans",
    val smartCollections: Boolean = true,
    val reduceMotion: Boolean = false,
    val secureScreen: Boolean = false,
    val experimentalFocus: Boolean = false,
    /** Show Reddit posts marked NSFW. */
    val showNsfw: Boolean = true,
    /** View mode: "cards", "compact", "poster", "grid". */
    val viewMode: String = "cards",
    /** Hide posts below this score. */
    val minScore: Int = 0,
    val keywordFilter: String = "",
    /** Hide posts already opened. */
    val hideSeen: Boolean = false,
    /** Auto-scroll the feed. */
    val lazyScroll: Boolean = false,
    /** Video playback speed: 1.0, 1.25, 1.5, 2.0. */
    val videoSpeed: Float = 1f,
    /** Blur spoiler posts until tapped. */
    val blurSpoilers: Boolean = true,
)

/** Auto follows the active display. Leave a user's explicit rate and motion choices intact. */
internal fun Look.forDevice(hz: Int, limited: Boolean): Look {
    val panel = hz.coerceIn(30, 240)
    return copy(panelHz = panel, lowRam = limited,
        fps = if (!autoRefresh) fps else if (limited) minOf(panel, 60) else panel)
}
