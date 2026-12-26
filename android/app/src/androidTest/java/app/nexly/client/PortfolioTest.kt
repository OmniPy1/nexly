package app.nexly.client

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.nexly.client.data.*
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PortfolioTest {
    @Test fun changesAreDurableAndPrivateToTheirOwner() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        fun person() = Account("local-" + UUID.randomUUID(), "QA", "qa")
        val owner = person()
        val other = person()
        val journal = LocalNetwork(context, owner)
        val separate = LocalNetwork(context, other)
        try {
            val first = journal.home("", owner.id, null).posts.first()
            val target = first.authorId
            journal.like("", owner.id, first.id)
            journal.bookmark("", owner.id, first.id)
            journal.repost("", owner.id, first.id)
            journal.post("", "A private reply", first.id, null, null, "", "")
            journal.post("", "#Review", null, first.id, null, "", "")
            val restored = LocalNetwork(context, owner)
            val row = restored.bookmarks("", owner.id, null).posts.single()
            assertTrue(row.liked && row.saved && row.reposted)
            assertEquals(1, row.replies)
            assertEquals("A private reply", restored.thread("", first.id).last().text)
            val quote = restored.search("", "#Review", null, "Latest").posts.single()
            assertEquals(first.text, quote.quoteText)
            assertTrue(restored.trends("").any { it.name == "#Review" })
            assertTrue(restored.search("", "nova", null, "People").people.any { it.id == target })
            assertTrue(restored.userTweets("", target, null).posts.first().media.isNotEmpty())
            assertTrue(restored.lists("", owner.id).isNotEmpty())
            restored.remove("", quote.id)
            assertTrue(restored.search("", "#Review", null, "Latest").posts.isEmpty())
            restored.unlike("", owner.id, row.id)
            restored.unbookmark("", owner.id, row.id)
            restored.unrepost("", owner.id, row.id)
            assertTrue(restored.bookmarks("", owner.id, null).posts.isEmpty())
            restored.unfollow("", owner.id, target)
            assertFalse(restored.user("", target).youFollow)
            assertTrue(restored.home("", owner.id, null).posts.none { it.authorId == target })
            restored.follow("", owner.id, target)
            assertTrue(restored.user("", target).youFollow)
            restored.block("", owner.id, target)
            assertTrue(restored.user("", target).blocking)
            assertTrue(restored.userTweets("", target, null).posts.isEmpty())
            restored.unblock("", owner.id, target)
            assertFalse(restored.user("", target).blocking)
            assertTrue(separate.user("", target).youFollow)
            assertTrue(separate.thread("", first.id).size == 1)
            assertTrue(separate.bookmarks("", other.id, null).posts.isEmpty())
        } finally {
            journal.clear()
            separate.clear()
        }
    }
}
