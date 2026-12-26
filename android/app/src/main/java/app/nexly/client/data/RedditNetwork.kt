package app.nexly.client.data

/** Adapts RedditClient to the Network interface used by the existing UI. */
internal class RedditNetwork(private val cookies: String) : Network {
    private val reddit = RedditClient()

    override fun me(token: String): Account = reddit.me(cookies)
    override fun user(token: String, id: String): Account = reddit.user(cookies, id.removePrefix("@"))
    override fun home(token: String, userId: String, page: String?): Page = reddit.listing(cookies, "/.json", page)
    override fun mentions(token: String, userId: String, page: String?): Page = reddit.listing(cookies, "/message/inbox.json", page)
    override fun bookmarks(token: String, userId: String, page: String?): Page = reddit.listing(cookies, "/user/$userId/saved.json", page)
    override fun search(token: String, query: String, page: String?, filter: String): Page =
        if (query.startsWith("r/")) reddit.listing(cookies, "/${query.removePrefix("@")}.json", page)
        else reddit.search(cookies, query, page)
    override fun userTweets(token: String, userId: String, page: String?): Page =
        reddit.listing(cookies, "/user/${userId.removePrefix("@")}/submitted.json", page)
    override fun lists(token: String, userId: String): List<NList> = emptyList()
    override fun listPosts(token: String, listId: String, page: String?): Page =
        reddit.listing(cookies, "/r/$listId/.json", page)
    override fun thread(token: String, id: String): List<Post> = reddit.comments(cookies, id)
    override fun post(token: String, text: String, replyTo: String?, quoteOf: String?, image: ByteArray?, mime: String, altText: String) {
        val title = text.lineSequence().firstOrNull().orEmpty().take(300)
        val body = text.lineSequence().drop(1).joinToString("\n")
        reddit.submit(cookies, title.ifBlank { text.take(300) }, body, "test")
    }
    override fun remove(token: String, postId: String) {}
    override fun like(token: String, userId: String, postId: String) { reddit.vote(cookies, postId, 1) }
    override fun unlike(token: String, userId: String, postId: String) { reddit.vote(cookies, postId, 0) }
    override fun bookmark(token: String, userId: String, postId: String) { reddit.save(cookies, postId, true) }
    override fun unbookmark(token: String, userId: String, postId: String) { reddit.save(cookies, postId, false) }
    override fun repost(token: String, userId: String, postId: String) {}
    override fun unrepost(token: String, userId: String, postId: String) {}
    override fun follow(token: String, userId: String, target: String) { reddit.subscribe(cookies, target, true) }
    override fun unfollow(token: String, userId: String, target: String) { reddit.subscribe(cookies, target, false) }
    override fun block(token: String, userId: String, target: String) {}
    override fun unblock(token: String, userId: String, target: String) {}
    override fun people(token: String, userId: String, kind: String): List<Account> = emptyList()
    override fun trends(token: String): List<Trend> = listOf(
        Trend("popular", "Hot", "", "r/popular"),
        Trend("all", "All", "", "r/all"),
        Trend("pics", "Images", "", "r/pics"),
        Trend("videos", "Videos", "", "r/videos"),
    )
}
