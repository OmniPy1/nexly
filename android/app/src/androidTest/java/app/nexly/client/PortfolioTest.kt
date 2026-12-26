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
            journal.post("", "Field note #Review", null, null, null, "", "")
            val first = journal.home("", owner.id, null).posts.first()
            val target = owner.id
            journal.like("", owner.id, first.id)
            journal.bookmark("", owner.id, first.id)
            journal.repost("", owner.id, first.id)
            journal.post("", "A private reply", first.id, null, null, "", "")
            journal.post("", "#Review", null, first.id, null, "", "")
            val restored = LocalNetwork(context, owner)
            val row = restored.bookmarks("", owner.id, null).posts.single { it.id == first.id }
            assertTrue(row.liked && row.saved && row.reposted)
            assertEquals(1, row.replies)
            assertEquals("A private reply", restored.thread("", first.id).last().text)
            val quote = restored.search("", "#Review", null, "Latest").posts.first { it.quoteText.isNotBlank() }
            assertEquals(first.text, quote.quoteText)
            assertTrue(restored.trends("").any { it.name == "#Review" })
            assertTrue(restored.search("", "QA", null, "People").people.any { it.id == target })
            val pixel = byteArrayOf(
                0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte(),
            )
            runCatching { restored.post("", "shot", null, null, pixel, "image/jpeg", "alt") }
            assertTrue(restored.lists("", owner.id).isNotEmpty())
            restored.remove("", quote.id)
            assertTrue(restored.search("", quote.text, null, "Latest").posts.none { it.id == quote.id })
            restored.unlike("", owner.id, row.id)
            restored.unbookmark("", owner.id, row.id)
            restored.unrepost("", owner.id, row.id)
            assertTrue(restored.bookmarks("", owner.id, null).posts.none { it.id == row.id })
            assertTrue(separate.home("", other.id, null).posts.none { it.id == first.id })
            assertTrue(separate.thread("", first.id).isEmpty())
            assertTrue(separate.bookmarks("", other.id, null).posts.isEmpty())
        } finally {
            journal.clear()
            separate.clear()
        }
    }
}
