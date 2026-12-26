package app.nexly.client.data

/** Adapts RedditClient to the Network interface used by the existing UI. */
internal class RedditNetwork(private val cookies: String, showNsfw: Boolean = true) : Network {
    internal val reddit = RedditClient().also { it.showNsfw = showNsfw }

    override fun me(token: String): Account = reddit.me(cookies)
    override fun user(token: String, id: String): Account = reddit.user(cookies, id.removePrefix("@").removePrefix("u/"))

    fun multi(name: String, after: String?) = reddit.listing(cookies, "/me/m/$name.json", after)
    override fun home(token: String, userId: String, page: String?): Page =
        reddit.listing(cookies, "/.json", page)

    override fun mentions(token: String, userId: String, page: String?): Page =
        reddit.listing(cookies, "/message/inbox.json?raw_json=1", page)

    override fun bookmarks(token: String, userId: String, page: String?): Page =
        reddit.listing(cookies, "/user/$userId/saved.json", page)

    override fun search(token: String, query: String, page: String?, filter: String): Page {
        val sort = when (filter) {
            "top" -> "top"
            "media" -> "new"
            else -> "new"
        }
        val type = if (filter == "people") "user" else "link"
        return if (filter == "people") {
            Page(people = reddit.people(cookies, query))
        } else {
            reddit.listing(cookies, "/search.json?q=${java.net.URLEncoder.encode(query, "UTF-8")}&sort=$sort&type=$type&include_over_18=on&restrict_sr=off", page)
        }
    }

    override fun userTweets(token: String, userId: String, page: String?): Page {
        val raw = userId.removePrefix("@")
        val isSub = raw.startsWith("r/")
        val name = raw.removePrefix("r/").removePrefix("u/")
        val path = if (isSub) "/r/$name/.json" else "/user/$name/submitted.json"
        val posts = reddit.listing(cookies, path, page)
        val account = if (isSub) {
            runCatching { 
                val data = reddit.get("/r/$name/about.json", cookies).optJSONObject("data")
                Account(id = "r/$name", name = data?.optString("display_name") ?: name, 
                    handle = "r/$name", portrait = data?.optString("icon_img")?.ifBlank { null },
                    banner = data?.optString("banner_img")?.ifBlank { null },
                    bio = data?.optString("public_description") ?: "",
                    followers = data?.optInt("subscribers") ?: 0)
            }.getOrNull()
        } else {
            runCatching { reddit.user(cookies, name) }.getOrNull()
        }
        return posts.copy(account = account)
    }

    override fun lists(token: String, userId: String): List<NList> = reddit.subscriptions(cookies)

    override fun listPosts(token: String, listId: String, page: String?): Page =
        reddit.listing(cookies, "/r/$listId/.json", page)

    override fun thread(token: String, id: String): List<Post> = reddit.comments(cookies, id)

    override fun post(token: String, text: String, replyTo: String?, quoteOf: String?, image: ByteArray?, mime: String, altText: String) {
        if (replyTo != null) {
            reddit.comment(cookies, replyTo, text)
            return
        }
        val lines = text.lineSequence().toList()
        val first = lines.firstOrNull().orEmpty().trim()
        val sub = first.removePrefix("r/").trim().takeIf { first.startsWith("r/") }
        val rest = if (sub != null) lines.drop(1) else lines
        val title = rest.firstOrNull().orEmpty().trim().ifBlank { text.trim() }.take(300)
        val body = rest.drop(1).joinToString("\n").trim()
        if (body.startsWith("http://") || body.startsWith("https://")) {
            reddit.submitLink(cookies, title, body, sub ?: "test")
        } else {
            reddit.submit(cookies, title, body, sub ?: "test")
        }
    }

    override fun remove(token: String, postId: String) { reddit.delete(cookies, postId) }

    override fun like(token: String, userId: String, postId: String) { reddit.vote(cookies, postId, 1) }
    override fun unlike(token: String, userId: String, postId: String) { reddit.vote(cookies, postId, 0) }

    override fun bookmark(token: String, userId: String, postId: String) { reddit.save(cookies, postId, true) }
    override fun unbookmark(token: String, userId: String, postId: String) { reddit.save(cookies, postId, false) }

    // repost = downvote for Reddit (the UI already has a second action button)
    override fun repost(token: String, userId: String, postId: String) { reddit.vote(cookies, postId, -1) }
    override fun unrepost(token: String, userId: String, postId: String) { reddit.vote(cookies, postId, 0) }

    override fun follow(token: String, userId: String, target: String) { reddit.subscribe(cookies, target, true) }
    override fun unfollow(token: String, userId: String, target: String) { reddit.subscribe(cookies, target, false) }

    override fun block(token: String, userId: String, target: String) { reddit.block(cookies, target) }
    override fun unblock(token: String, userId: String, target: String) { reddit.unblock(cookies, target) }

    override fun people(token: String, userId: String, kind: String): List<Account> = when (kind) {
        "search" -> reddit.people(cookies, userId)
        "following" -> reddit.followedAccounts(cookies)
        else -> emptyList()
    }

    override fun trends(token: String): List<Trend> = listOf(
        Trend("popular", "Hot", "", "r/popular"),
        Trend("all", "All", "", "r/all"),
        Trend("pics", "Images", "", "r/pics"),
        Trend("videos", "Videos", "", "r/videos"),
    )
}
