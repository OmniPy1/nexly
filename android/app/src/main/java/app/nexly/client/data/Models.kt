package app.nexly.client.data

data class Account(
    val id: String,
    val name: String,
    val handle: String,
    val portrait: String? = null,
)

data class Post(
    val id: String,
    val authorId: String,
    val text: String,
    val createdAt: String = "",
)

data class Session(
    val accessToken: String,
    val refreshToken: String?,
    val account: Account,
)
