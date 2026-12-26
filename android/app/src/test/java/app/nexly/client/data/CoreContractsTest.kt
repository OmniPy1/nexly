package app.nexly.client.data

import app.nexly.client.auth.SCOPES
import app.nexly.client.auth.authorizeUrl
import app.nexly.client.auth.codeChallenge
import app.nexly.client.auth.randomToken
import app.nexly.client.auth.validState
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CoreContractsTest {
    @Test fun explicitRateSurvivesRestoringOnAFasterPanel() {
        val manual = Look(autoRefresh = false, fps = 60, smoothness = "balanced")
        val restored = LookCodec.decode(LookCodec.encode(manual)).forDevice(165, false)
        assertEquals(60, restored.fps)
        assertEquals("balanced", restored.smoothness)
        assertEquals(165, restored.copy(autoRefresh = true).forDevice(165, false).fps)
        assertEquals(60, Look().forDevice(165, true).fps)
        assertEquals(48, Look().forDevice(48, true).fps)
    }

    @Test fun pkceUsesRfc7636S256VectorAndSingleTimeBoundState() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", codeChallenge(verifier))
        assertEquals(43, randomToken().length)
        val uri = authorizeUrl("state", "challenge")
        assertTrue(uri.startsWith("https://x.com/i/oauth2/authorize?"))
        assertTrue(uri.contains("code_challenge_method=S256"))
        assertFalse(uri.contains("client_secret"))
        assertFalse(SCOPES.contains("dm."))
        assertTrue(validState("expected", "expected", 1L, 600_001L))
        assertFalse(validState("expected", "expected", 1L, 600_002L))
        assertFalse(validState("expected", "expected", 2L, 1L))
        assertFalse(validState("expected", null, 1L, 2L))
        assertFalse(validState("expected", "different", 1L, 2L))
    }

    @Test fun sessionPartitionAndLogging() {
        assertEquals("123", accountKey("123"))
        assertEquals("local-a", accountKey("local-a"))
        listOf("", "../profiles", "local-abc/def", "a", "../x", "has space").forEach {
            assertTrue(runCatching { accountKey(it) }.isFailure)
        }
        assertEquals("nova_ell", accountKey("nova_ell"))
        val local = Session("", null, Account("local-a", "A", "a"))
        val real = Session("ACCESS", "REFRESH", Account("123", "B", "b"))
        assertTrue(local.isLocal)
        assertFalse(real.isLocal)
        assertEquals("Session(redacted)", real.toString())
        assertEquals("Pending(redacted)", Pending("secret", "secret", 0).toString())
    }

    @Test fun authorizationFollowsIdentityInsteadOfMediaUrl() {
        val post = Post("100", "42", text = "text", media = listOf(
            MediaItem("photo", "https://pbs.twimg.com/media/photo.jpg"),
            MediaItem("video", "https://video.twimg.com/vid/1080/video.mp4?tag=1"),
            MediaItem("video", "https://video.twimg.com/vid/playlist.m3u8"),
            MediaItem("photo", "https://other.invalid/media/photo.jpg"),
        ))
        assertEquals(listOf(true, true, false, false), post.forViewer("42").media.map { it.canDownload })
        assertFalse(post.forViewer("21").media.any { it.canDownload })
        assertFalse(post.copy(isProtected = true).forViewer("42").media.any { it.canDownload })
        assertFalse(post.copy(repostedBy = "other").forViewer("42").media.any { it.canDownload })
        assertEquals("21", post.forViewer("42").forViewer("21").viewerId)
    }

    @Test fun parseRichUserAndOfficialFieldAliases() {
        val client = XClient()
        val user = client.account(JSONObject("""{
            "id":"12","name":"Test","username":"test","verified":true,
            "location":"Chicago","profile_banner_url":"https://pbs.twimg.com/banner",
            "connection_status":["following","blocking"],"pinned_post_id":"9",
            "profile_image_url":"file:///local.jpg","public_metrics":{"followers_count":9}
        }"""))
        assertEquals("9", user.pinnedPostId)
        assertTrue(user.verified && user.youFollow && user.blocking)
        assertEquals("Chicago", user.location)
        assertEquals(9, user.followers)
        assertNull(user.portrait)
        assertEquals("https://pbs.twimg.com/banner", user.banner)
        val post = client.posts(JSONObject("""{
            "data":[{"id":"10","author_id":"12","text":"short","note_post":{"text":"full"},
                "public_metrics":{"repost_count":5},"attachments":{"media_keys":["v"]},
                "referenced_posts":[{"type":"replied_to","id":"7"}]}],
            "includes":{"users":[{"id":"12","name":"Author","verified":true,"protected":false}],
            "media":[{"media_key":"v","type":"video","alt_text":"Description","variants":[
                {"content_type":"video/mp4","url":"https://video.twimg.com/a.mp4","bit_rate":100},
                {"content_type":"video/mp4","url":"https://video.twimg.com/b.mp4","bit_rate":800},
                {"content_type":"video/mp4","url":"file:///unsafe.mp4","bit_rate":1600}]}]}}
        """)).single()
        assertTrue(post.isReply && post.verified)
        assertFalse(post.isProtected)
        assertEquals("full", post.text)
        assertEquals(5, post.reposts)
        assertEquals(listOf(800, 100), post.media.single().variants.map { it.bitrate })
        assertEquals(post, LocalStore.postFrom(LocalStore.postJson(post)))
    }

    @Test fun protectUnexpandedOrPrivateContent() {
        val client = XClient()
        val rows = client.posts(JSONObject("""{
            "data":[{"id":"1","author_id":"12","text":"A","referenced_tweets":[{"type":"quoted","id":"3"}]},
                    {"id":"2","author_id":"unknown","text":"B"}],
            "includes":{"users":[{"id":"12","protected":false},{"id":"21","protected":true}],
                        "tweets":[{"id":"3","author_id":"21","text":"hidden"}]}}
        """))
        assertTrue(rows.first().quoteText.isBlank())
        assertTrue(rows.last().isProtected)
    }
}
