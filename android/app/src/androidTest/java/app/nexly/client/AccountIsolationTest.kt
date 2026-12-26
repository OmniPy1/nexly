package app.nexly.client

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.nexly.client.data.Post
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountIsolationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return checkNotNull(result).getOrThrow()
    }

    private fun idle(model: NexlyViewModel) {
        val deadline = android.os.SystemClock.elapsedRealtime() + 10_000L
        while (onMain { model.busy }) {
            assertTrue("Timed out while loading local account", android.os.SystemClock.elapsedRealtime() < deadline)
            Thread.sleep(30)
        }
        onMain { assertNull(model.error) }
    }

    @Test fun switchWhileLoadingDoesNotTransferDraftsPostsOrActions() {
        val model = onMain { NexlyViewModel(instrumentation.targetContext.applicationContext as Application) }
        val original = onMain { model.session?.account?.id }
        val temporary = mutableListOf<String>()
        fun create(label: String): String = onMain {
            model.startLocal(label)
            val id = checkNotNull(model.session).account.id
            check(id != original && id.startsWith("local-"))
            temporary.add(id)
            id
        }
        try {
            val a = create("Nexly QA A")
            idle(model)
            onMain { model.publish("seed note", null) {} }
            idle(model)
            val stale: Post = onMain {
                model.updateLook(model.look.copy(theme = "mint"))
                model.addFeed("My photos", "Light", true)
                model.saveDraft("private draft", null, null)
                model.toggleWatch("local-nova")
                model.refresh("search", "Design")
                model.home.first { it.text == "seed note" }
            }
            val b = create("Nexly QA B")
            idle(model)
            onMain {
                assertNotEquals(a, b)
                assertTrue(model.drafts.isEmpty() && model.feeds.isEmpty() && model.watched.isEmpty())
                assertTrue(model.searchHistory.isEmpty() && model.found.isEmpty())
                assertNull(model.saveDraft("stale", null, null, expectedAccountId = a))
                model.like(stale)
                model.savePost(stale)
                model.publish("stale", null, expectedAccountId = a) { fail("Cross-account publish") }
                model.refresh("home")
            }
            idle(model)
            onMain {
                assertTrue(model.home.none { it.liked || it.saved || it.text == "stale" })
                model.switchAccount(a)
            }
            idle(model)
            onMain {
                assertEquals("private draft", model.drafts.single().text)
                assertEquals("mint", model.look.theme)
                assertEquals("My photos", model.feeds.single().name)
                assertTrue("local-nova" in model.watched)
                val backup = model.exportLook()
                assertFalse(backup.contains("private draft"))
                assertFalse(model.importLook(JSONObject(backup).put("navHeight", -1).toString()))
                assertEquals(backup, model.exportLook())
                model.dismissError()
                model.updateLook(model.look.copy(theme = "sunset"))
                assertTrue(model.importLook(backup))
                assertEquals("mint", model.look.theme)
                model.publish("QA local", null, expectedAccountId = a) {}
            }
            idle(model)
            onMain {
                assertTrue(model.home.any { it.authorId == a && it.text == "QA local" })
                model.switchAccount(b)
            }
            idle(model)
            onMain { assertTrue(model.home.none { it.text == "QA local" }) }
        } finally {
            onMain {
                for (id in temporary.reversed()) {
                    model.switchAccount(id)
                    if (model.session?.account?.id == id) model.signOut()
                }
                if (original != null) model.switchAccount(original)
            }
        }
    }
}
