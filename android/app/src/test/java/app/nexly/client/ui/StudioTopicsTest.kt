package app.nexly.client.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioTopicsTest {
    @Test fun separatesTopicsAndPreservesIds() {
        val input = listOf(
            "1" to "A gentle walk around the Alpine lake",
            "2" to "On the #Alpine lake",
            "3" to "Coffee tasting at the roastery",
            "4" to "The coffee roastery is open",
        )
        val groups = SavedTopics.group(input)
        assertEquals(setOf(setOf("1", "2"), setOf("3", "4")), groups.map { it.ids.toSet() }.toSet())
        assertTrue(groups.any { "coffee" in it.words })
        assertEquals(groups, SavedTopics.group(input))
    }

    @Test fun excludesLinksFillerAndDuplicates() {
        assertTrue(SavedTopics.group(emptyList()).isEmpty())
        assertTrue(SavedTopics.group(listOf("id" to "#new", "id" to "#new")).isEmpty())
        assertTrue(SavedTopics.group(listOf(
            "id1" to "The first https://example.org/path",
            "id2" to "The second https://example.org/path",
        )).isEmpty())
    }

    @Test fun limitsWorkAndRetainsNonAsciiTopics() {
        val input = List(120) { it.toString() to "cinéma de demain" }
        val group = SavedTopics.group(input).single()
        assertEquals(100, group.ids.size)
        assertTrue("cinéma" in group.words)
        assertTrue("100" !in group.ids)
    }
}
