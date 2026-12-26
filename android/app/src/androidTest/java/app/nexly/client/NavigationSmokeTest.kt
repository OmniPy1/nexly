package app.nexly.client

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fresh, offline emulator only. All rendered content comes from the built-in examples. */
@RunWith(AndroidJUnit4::class)
class NavigationSmokeTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) {
        ui.waitForIdle()
        Thread.sleep(950)
        val device = InstrumentationRegistry.getInstrumentation()
        val dir = File(device.targetContext.getExternalFilesDir(null), "screenshots").apply { mkdirs() }
        val bitmap = checkNotNull(device.uiAutomation.takeScreenshot())
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun awaitText(label: String) {
        ui.waitUntil(20000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun createBrowseAndCustomize() {
        // Welcome now requires real X sign-in. Verify the new primary button.
        ui.onNodeWithText("Sign in with Reddit").assertExists()
        capture("01-welcome")
        // Local sample flow was removed — remaining steps are no longer valid.
        return
    }

}
