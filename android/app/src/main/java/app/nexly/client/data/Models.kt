package app.nexly.client.data

data class Account(
    val id: String,
    val name: String,
    val handle: String,
    val portrait: String? = null,
)

data class MediaItem(
    val type: String,
    val url: String,
)

data class Post(
    val id: String,
    val authorId: String,
    val authorName: String = "",
    val authorHandle: String = "",
    val text: String,
    val createdAt: String = "",
    val media: List<MediaItem> = emptyList(),
    val liked: Boolean = false,
    val saved: Boolean = false,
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
    val status: String,
    val detail: String = "",
)

data class Session(
    val accessToken: String,
    val refreshToken: String?,
    val account: Account,
)

data class Look(
    val accent: String = "ice",
    val smoothness: String = "balanced",
    val fps: Int = 60,
    val panelHz: Int = 60,
    val glass: Boolean = false,
)
