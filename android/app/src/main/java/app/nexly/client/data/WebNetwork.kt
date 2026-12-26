package app.nexly.client.data

/** Adapts WebClient (cookie GraphQL) to the Network interface used by the studio UI. */
internal class WebNetwork(private val cookies: String) : Network {
    private val web = WebClient()

    override fun me(token: String): Account {
        val id = WebClient.userIdFrom(cookies) ?: throw IllegalStateException("missing user id")
        return web.user(cookies, id)
    }
    override fun user(token: String, id: String): Account = web.user(cookies, id)
    override fun home(token: String, userId: String, page: String?): Page = web.home(cookies, page)
    override fun mentions(token: String, userId: String, page: String?): Page {
        val handle = runCatching { me(token).handle }.getOrNull()?.takeIf { it.isNotBlank() } ?: return Page()
        return web.search(cookies, "@$handle", page)
    }
    override fun bookmarks(token: String, userId: String, page: String?): Page = web.bookmarks(cookies, page)
    override fun search(token: String, query: String, page: String?, filter: String): Page {
        val product = if (filter == "Top") "Top" else "Latest"
        return web.search(cookies, query, page, product)
    }
    override fun userTweets(token: String, userId: String, page: String?): Page = web.userTweets(cookies, userId, page)
    override fun lists(token: String, userId: String): List<NList> = emptyList()
    override fun listPosts(token: String, listId: String, page: String?): Page = web.listPosts(cookies, listId, page)
    override fun thread(token: String, id: String): List<Post> = web.thread(cookies, id)
    override fun post(token: String, text: String, replyTo: String?, quoteOf: String?, image: ByteArray?, mime: String, altText: String) {
        if (image != null) {
            val id = web.uploadImage(cookies, image, mime)
            web.postWithMedia(cookies, text, replyTo, quoteOf, listOf(id))
        } else {
            web.post(cookies, text, replyTo, quoteOf)
        }
    }
    override fun remove(token: String, postId: String) { web.remove(cookies, postId) }
    override fun like(token: String, userId: String, postId: String) { web.like(cookies, postId) }
    override fun unlike(token: String, userId: String, postId: String) { web.unlike(cookies, postId) }
    override fun bookmark(token: String, userId: String, postId: String) { web.bookmark(cookies, postId) }
    override fun unbookmark(token: String, userId: String, postId: String) { web.unbookmark(cookies, postId) }
    override fun repost(token: String, userId: String, postId: String) { web.repost(cookies, postId) }
    override fun unrepost(token: String, userId: String, postId: String) { web.unrepost(cookies, postId) }
    override fun follow(token: String, userId: String, target: String) { web.follow(cookies, target, true) }
    override fun unfollow(token: String, userId: String, target: String) { web.follow(cookies, target, false) }
    override fun block(token: String, userId: String, target: String) { web.block(cookies, target, true) }
    override fun unblock(token: String, userId: String, target: String) { web.block(cookies, target, false) }
    override fun people(token: String, userId: String, kind: String): List<Account> = web.people(cookies, userId, kind).first
    override fun trends(token: String): List<Trend> = web.trends(cookies)
}
