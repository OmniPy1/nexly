package app.nexly.client.data

data class Account(
    val id: String,
    val name: String,
    val handle: String,
    val portrait: String? = null,
    val bio: String = "",
    val followers: Int = 0,
    val following: Int = 0,
    val youFollow: Boolean = false,
)

data class MediaItem(
    val type: String,
    val url: String,
    val preview: String? = null,
    val alt: String = "",
)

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
)

data class Page(
    val posts: List<Post> = emptyList(),
    val next: String? = null,
    val lists: List<NList> = emptyList(),
    val account: Account? = null,
)

data class NList(
    val id: String,
    val name: String,
    val description: String = "",
)

data class DownloadJob(
    val id: String,
    val title: String,
    val url: String,
    val kind: String,
    val scale: Int,
    val format: String = "jpeg",
    val status: String,
    val detail: String = "",
)

data class Session(
    val accessToken: String,
    val refreshToken: String?,
    val account: Account,
)

data class Look(
    val theme: String = "amoled",
    val accent: String = "ice",
    val smoothness: String = "balanced",
    val fps: Int = 60,
    val panelHz: Int = 60,
    val glass: Boolean = false,
    val typeScale: String = "md",
    val density: String = "regular",
    val hideStories: Boolean = false,
    val dataSaver: Boolean = false,
    val mediaFirst: Boolean = false,
    val captions: Boolean = true,
    val gestures: Boolean = true,
    val imageFormat: String = "jpeg",
)

data class Trend(
    val name: String,
    val query: String,
    val volume: Int = 0,
)

data class CustomFeed(
    val id: String,
    val name: String,
    val query: String,
)

data class Draft(
    val id: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class MuteRule(
    val id: String,
    val pattern: String,
    val kind: String = "keyword",
)
