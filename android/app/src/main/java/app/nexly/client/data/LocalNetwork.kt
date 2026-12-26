package app.nexly.client.data

import android.content.Context
import app.nexly.client.R
import java.io.File
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local portfolios are isolated by account. The only built-in contributors are
 * fictional, drawn from Nexly's own sample catalog. No X token or web calls.
 */
internal class LocalNetwork(private val context: Context, private val account: Account) : Network {
    private val owner = accountKey(account.id).also { require(it.startsWith("local-")) }
    private val prefs by lazy { vault(context.applicationContext, "portfolio-$owner") }
    private val images = File(context.filesDir, "portfolio-$owner")
    private fun asset(id: Int) = "android.resource://${context.packageName}/$id"
    private val creators = listOf(
        Account("local-nova", "Nova Ell", "nova", asset(R.drawable.nova), asset(R.drawable.alpine),
            "Chasing the last ten minutes of light. Mountain walks and field notes.", location = "Lisbon", pinnedPostId = "local-light"),
        Account("local-keel", "Keel Marin", "keel", asset(R.drawable.keel), asset(R.drawable.phone),
            "I take things apart to see how they work.", location = "Chicago", pinnedPostId = "local-film"),
        Account("local-mara", "Mara Voss", "mara", asset(R.drawable.mara), asset(R.drawable.fold),
            "A notebook for the things I almost walked past.", location = "Chicago", pinnedPostId = "local-fold"),
        Account("local-orbit", "Orbit Lab", "orbit", asset(R.drawable.glass), asset(R.drawable.glass),
            "A small design studio exploring light and texture.", pinnedPostId = "local-glass"),
    )
    private val initial = creators.map { it.id }.toSet()
    private val start by lazy {
        prefs.getLong("start", 0).takeIf { it > 0 } ?: System.currentTimeMillis().also {
            prefs.edit().putLong("start", it).apply()
        }
    }
    private fun ids(key: String): Set<String> =
        prefs.getStringSet(key, if (key == "following") initial else emptySet()).orEmpty().toSet()
    private fun set(key: String, id: String, value: Boolean) = synchronized(lock) {
        val old = ids(key)
        prefs.edit().putStringSet(key, if (value) old + id else old - id).apply()
    }
    private fun sample(id: String, who: Int, hour: Int, text: String, vararg photos: Pair<Int, String>): Post {
        val a = creators[who]
        return Post("local-$id", a.id, a.name, a.handle, a.portrait, text, Instant.ofEpochMilli(start - hour * 3600000L).toString(),
            photos.map { MediaItem("photo", asset(it.first), alt = it.second) })
    }
    private val examples by lazy { listOf(
        sample("light", 0, 2, "We almost left before the clouds cleared. Then the whole ridge turned pink. #Alpenglow", R.drawable.alpine to "Pink sunset on a snowy peak reflected in an alpine lake"),
        sample("film", 1, 4, "The camera I carry every day. #Design", R.drawable.phone to "A study of a phone in soft light"),
        sample("fold", 2, 7, "A change of angle and the shadow becomes the subject. #Light", R.drawable.fold to "Sculptural folds in soft light"),
        sample("glass", 3, 11, "A few material studies from the studio. #Design", R.drawable.glass to "Translucent glass", R.drawable.fold to "Layered folds"),
        sample("tips", 0, 16, "Two things I always pack on a long shoot. A second battery and a notebook. #Photography"),
        sample("texture", 0, 20, "Back in the studio, testing a softer light. #Photography", R.drawable.glass to "A soft reflection across glass"),
        sample("shadow", 0, 26, "The light on these folds only lasted a minute. #Light", R.drawable.fold to "Light across folded material"),
        sample("walk", 2, 32, "Leave the headphones at home once in a while. I heard three different birds on the walk to work."),
    ) }
    private fun mine(): List<JSONObject> {
        val array = JSONArray(prefs.getString("posts", "[]"))
        return List(array.length()) { array.getJSONObject(it) }
    }
    private fun save(rows: List<JSONObject>) {
        check(prefs.edit().putString("posts", JSONArray(rows).toString()).commit()) { "Could not save on this device" }
    }
    private fun all(): List<Post> {
        val blocked = ids("blocked")
        val saved = ids("saved")
        val liked = ids("liked")
        val reposted = ids("reposted")
        val rows = mine()
        val replies = rows.groupingBy { it.optString("parent") }.eachCount()
        return (rows.map { LocalStore.postFrom(it).copy(authorName = account.name, authorPortrait = account.portrait) } + examples).filterNot { it.authorId in blocked }.map { p ->
            p.copy(saved = p.id in saved, liked = p.id in liked, reposted = p.id in reposted,
                likes = if (p.id in liked) 1 else 0, reposts = if (p.id in reposted) 1 else 0, replies = replies[p.id] ?: 0)
        }
    }
    private fun slice(posts: List<Post>, page: String?): Page {
        val offset = page?.toIntOrNull()?.coerceIn(0, posts.size) ?: 0
        return Page(posts.drop(offset).take(30), (offset + 30).takeIf { it < posts.size }?.toString())
    }
    override fun me(token: String) = account.copy(
        following = ids("following").size, banner = account.banner ?: asset(R.drawable.alpine),
        bio = account.bio.ifBlank { "Private portfolio on this device" }, joined = Instant.ofEpochMilli(start).toString(),
    )
    override fun user(token: String, id: String): Account {
        if (id == owner || id == "me") return me(token)
        val a = creators.first { it.id == id || it.handle.equals(id.removePrefix("@"), true) }
        val follows = a.id in ids("following")
        return a.copy(youFollow = follows, followers = if (follows) 1 else 0, blocking = a.id in ids("blocked"))
    }
    override fun home(token: String, userId: String, page: String?): Page {
        val following = ids("following")
        return slice(all().filter { it.authorId == owner || it.authorId in following }, page)
    }
    override fun mentions(token: String, userId: String, page: String?) =
        slice(all().filter { it.text.contains("@${account.handle}", true) }, page)
    override fun bookmarks(token: String, userId: String, page: String?) = slice(all().filter { it.saved }, page)
    override fun search(token: String, query: String, page: String?, filter: String): Page {
        val term = query.trim().removeSuffix(" has:media").trim().removePrefix("@")
        if (filter == "People") return Page(people = (creators + account).filter {
            it.name.contains(term, true) || it.handle.contains(term, true)
        }.map { user(token, it.id) })
        val result = all().filter {
            (it.text.contains(term, true) || it.authorHandle.contains(term, true) || it.authorName.contains(term, true)) &&
                (filter != "Media" && !query.endsWith(" has:media") || it.media.isNotEmpty())
        }
        return slice(if (filter == "Top") result.sortedByDescending { it.likes + it.reposts + it.replies } else result, page)
    }
    override fun userTweets(token: String, userId: String, page: String?): Page {
        val a = user(token, userId)
        return slice(all().filter { it.authorId == a.id || (it.reposted && a.id == owner) }.map {
            if (it.authorId != owner && a.id == owner) it.copy(repostedBy = account.name) else it
        }, page).copy(account = a)
    }
    override fun lists(token: String, userId: String) = listOf(
        NList("local-art", "Photography", "Nova and Mara"), NList("local-design", "Design", "Keel and Orbit Lab"))
    override fun listPosts(token: String, listId: String, page: String?): Page {
        val authors = if (listId == "local-art") setOf("local-nova", "local-mara") else setOf("local-keel", "local-orbit")
        return slice(all().filter { it.authorId in authors }, page)
    }
    override fun thread(token: String, id: String): List<Post> {
        val posts = all().associateBy { it.id }
        val children = mine().groupBy { it.optString("parent") }
        val queue = java.util.ArrayDeque<String>().apply { add(id) }
        val result = mutableListOf<Post>()
        while (queue.isNotEmpty()) {
            val next = queue.removeFirst()
            posts[next]?.let { result.add(it) }
            children[next]?.asReversed()?.forEach { queue.add(it.getString("id")) }
        }
        return result
    }
    override fun post(token: String, text: String, replyTo: String?, quoteOf: String?, image: ByteArray?, mime: String, altText: String) {
        add(text, replyTo, quoteOf) { file, _ ->
            if (image == null) null else {
                file.writeBytes(image)
                MediaItem("photo", android.net.Uri.fromFile(file).toString(), alt = altText)
            }
        }
    }
    fun postVideo(text: String, replyTo: String?, quoteOf: String?, selected: android.net.Uri, description: String) {
        add(text, replyTo, quoteOf) { file, cover -> copyClip(context, selected, file, cover, description) }
    }
    private fun add(text: String, replyTo: String?, quoteOf: String?, attachment: (File, File) -> MediaItem?) {
        val id = "local-" + UUID.randomUUID()
        images.mkdirs()
        val file = File(images, id)
        val cover = File(images, "$id.jpg")
        try {
            val media = listOfNotNull(attachment(file, cover))
            synchronized(lock) {
                val quoted = quoteOf?.let { target -> all().first { it.id == target } }
                if (replyTo != null) require(all().any { it.id == replyTo })
                val p = Post(id, owner, account.name, account.handle, account.portrait, text, Instant.now().toString(),
                    media, quoteText = quoted?.text.orEmpty(), quoteHandle = quoted?.authorHandle.orEmpty(), isReply = replyTo != null)
                save(listOf(LocalStore.postJson(p).put("parent", replyTo.orEmpty())) + mine())
            }
        } catch (e: Exception) {
            file.delete()
            cover.delete()
            throw e
        }
    }
    override fun remove(token: String, postId: String) {
        synchronized(lock) {
            val rows = mine()
            require(rows.any { it.getString("id") == postId } && postId.matches(Regex("local-[0-9a-f-]{36}")))
            save(rows.filterNot { it.getString("id") == postId })
            File(images, postId).delete()
            File(images, "$postId.jpg").delete()
            listOf("saved", "liked", "reposted").forEach { set(it, postId, false) }
        }
    }
    override fun like(token: String, userId: String, postId: String) = set("liked", postId, true)
    override fun unlike(token: String, userId: String, postId: String) = set("liked", postId, false)
    override fun repost(token: String, userId: String, postId: String) = set("reposted", postId, true)
    override fun unrepost(token: String, userId: String, postId: String) = set("reposted", postId, false)
    override fun bookmark(token: String, userId: String, postId: String) = set("saved", postId, true)
    override fun unbookmark(token: String, userId: String, postId: String) = set("saved", postId, false)
    override fun follow(token: String, userId: String, target: String) {
        set("blocked", target, false)
        set("following", target, true)
    }
    override fun unfollow(token: String, userId: String, target: String) = set("following", target, false)
    override fun block(token: String, userId: String, target: String) {
        unfollow(token, userId, target)
        set("blocked", target, true)
    }
    override fun unblock(token: String, userId: String, target: String) = set("blocked", target, false)
    override fun people(token: String, userId: String, kind: String): List<Account> = when {
        userId == owner && kind == "following" -> creators.filter { it.id in ids("following") }.map { user(token, it.id) }
        kind == "followers" && userId in ids("following") -> listOf(me(token))
        else -> emptyList()
    }
    override fun trends(token: String) = all().flatMap { p ->
        Regex("#[\\p{L}\\p{N}_]+").findAll(p.text).map { it.value }.distinct().toList()
    }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map {
        Trend(it.key, "On this device", "${it.value} " + if (it.value == 1) "post" else "posts")
    }
    /** Import only images explicitly selected by this profile. Never retain a provider URI. */
    fun storeArtwork(uri: android.net.Uri, kind: String): String {
        require(uri.scheme == "content" && kind in setOf("portrait", "banner"))
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth.toLong() * bounds.outHeight <= 110_000_000)
        val limit = if (kind == "portrait") 640 else 1920
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = 1 }
        while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize > limit) options.inSampleSize *= 2
        val bitmap = checkNotNull(context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, options)
        })
        return try {
            synchronized(lock) {
                images.mkdirs()
                val dest = File(images, "$kind-${UUID.randomUUID()}.jpg")
                dest.outputStream().use { check(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it)) }
                android.net.Uri.fromFile(dest).toString()
            }
        } finally { bitmap.recycle() }
    }
    fun clear() {
        synchronized(lock) {
            prefs.edit().clear().apply()
            images.deleteRecursively()
        }
    }
    private companion object { val lock = Any() }
}
