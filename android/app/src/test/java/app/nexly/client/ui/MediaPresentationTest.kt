package app.nexly.client.ui

import app.nexly.client.data.Look
import app.nexly.client.data.MediaItem
import app.nexly.client.data.Post
import app.nexly.client.data.VideoVariant
import org.junit.Assert.*
import org.junit.Test

class MediaPresentationTest {
    private val photo = MediaItem("photo", "https://cdn.example.org/peak.jpg")
    private val movie = MediaItem("video", "https://cdn.example.org/main.m3u8")
    private val post = Post("1", "nova", text = "Alpenglow", media = listOf(photo))
    private val pinned = post.copy(id = "2", media = listOf(movie, photo), likes = 5, replies = 12)
    private val reply = post.copy(id = "3", isReply = true, likes = 150)
    private val other = post.copy(id = "4", authorId = "keel", likes = 500)
    private val posts = listOf(post, reply, other, pinned)

    @Test fun pinIsFirstAndAppearsOnce() {
        assertEquals(listOf(pinned, post, other), creatorRows(posts, "Posts", "nova", pinned))
        assertEquals(listOf(reply), creatorRows(posts, "Replies", "nova", pinned))
        assertEquals(listOf(pinned, post), creatorRows(posts, "Highlights", "nova", pinned))
    }

    @Test fun highlightsAreBasedOnLoadedPostsWithoutCounterOverflow() {
        val popular = post.copy(likes = Int.MAX_VALUE, reposts = 12)
        val rows = listOf(pinned, popular, other, reply)
        assertEquals(listOf(popular, pinned), creatorRows(rows, "Highlights", "nova", null))
    }

    @Test fun galleriesDeduplicateAndFilterWithoutReordering() {
        assertEquals(listOf(photo, movie), creatorGallery(posts, "All"))
        assertEquals(listOf(photo), creatorGallery(posts, "Photos"))
        assertEquals(listOf(movie), creatorGallery(posts, "Videos"))
        assertTrue(creatorGallery(emptyList(), "All").isEmpty())
    }

    @Test fun variantOrderIsIndependentOfServerOrderAndDataSaverWins() {
        val variants = listOf(VideoVariant("medium", 512), VideoVariant("best", 2000), VideoVariant("low", 96))
        val choices = movie.copy(variants = variants)
        assertEquals("medium", playbackUrl(choices, "medium", false))
        assertEquals("best", playbackUrl(choices, "best", false))
        assertEquals("low", playbackUrl(choices, "low", false))
        assertEquals("low", playbackUrl(choices, "best", true))
        assertEquals(movie.url, playbackUrl(movie, "best", false))
    }

    @Test fun downloadsNeedPermissionAndADirectFile() {
        assertTrue(photo.downloadAvailable())  // https jpg is downloadable
        assertTrue(photo.copy(canDownload = true).downloadAvailable())
        assertFalse(photo.copy(canDownload = true, url = "file:///local.jpg").downloadAvailable())
        assertTrue(movie.copy(canDownload = true).downloadAvailable())  // video is downloadable
        assertTrue(movie.copy(canDownload = true, variants = listOf(VideoVariant("https://cdn.example.org/a.mp4"))).downloadAvailable())
    }

    @Test fun playbackTimesUseClockBoundaries() {
        assertEquals("0:00", mediaTime(-1L))
        assertEquals("0:59", mediaTime(59999L))
        assertEquals("1:00", mediaTime(60000L))
        assertEquals("1:00:01", mediaTime(3601000L))
    }

    @Test fun swipeDirectionsRespectTheConfiguredThresholdAndDisabledGestures() {
        val look = Look(swipeRight = "like", swipeLeft = "reply")
        assertNull(swipeAction(look, 239f, 240f))
        assertEquals("like", swipeAction(look, 240f, 240f))
        assertEquals("reply", swipeAction(look, -252f, 240f))
        assertNull(swipeAction(look.copy(swipeRight = "none"), 260f, 240f))
        assertNull(swipeAction(look.copy(gestures = false), -260f, 240f))
    }
}
