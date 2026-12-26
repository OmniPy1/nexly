package app.nexly.client.data

/** One account's social operations. All network or file calls run on Dispatchers.IO. */
interface Network {
    fun me(token: String): Account
    fun user(token: String, id: String): Account
    fun home(token: String, userId: String, page: String?): Page
    fun mentions(token: String, userId: String, page: String?): Page
    fun bookmarks(token: String, userId: String, page: String?): Page
    fun search(token: String, query: String, page: String?, filter: String): Page
    fun userTweets(token: String, userId: String, page: String?): Page
    fun lists(token: String, userId: String): List<NList>
    fun listPosts(token: String, listId: String, page: String?): Page
    fun thread(token: String, id: String): List<Post>
    fun post(token: String, text: String, replyTo: String?, quoteOf: String?, image: ByteArray?, mime: String, altText: String)
    fun remove(token: String, postId: String)
    fun like(token: String, userId: String, postId: String)
    fun unlike(token: String, userId: String, postId: String)
    fun bookmark(token: String, userId: String, postId: String)
    fun unbookmark(token: String, userId: String, postId: String)
    fun repost(token: String, userId: String, postId: String)
    fun unrepost(token: String, userId: String, postId: String)
    fun follow(token: String, userId: String, target: String)
    fun unfollow(token: String, userId: String, target: String)
    fun block(token: String, userId: String, target: String)
    fun unblock(token: String, userId: String, target: String)
    fun people(token: String, userId: String, kind: String): List<Account>
    fun trends(token: String): List<Trend>
}

/** Route events through the account that loaded the item, even if an old composition is exiting. */
internal fun Post.forViewer(viewer: String): Post {
    val ownUpload = viewer == authorId && !isProtected && !viewer.startsWith("local-") && repostedBy.isEmpty()
    return copy(viewerId = viewer, media = media.map { item ->
        val direct = item.url.startsWith("https://pbs.twimg.com/media/") ||
            item.url.startsWith("https://video.twimg.com/") && item.url.substringBefore('?').endsWith(".mp4", true)
        item.copy(canDownload = ownUpload && direct)
    })
}
