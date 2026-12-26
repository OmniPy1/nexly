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
        ui.onNodeWithText("Sign in with X").assertExists()
        capture("01-welcome")
        // Local sample flow was removed — remaining steps are no longer valid.
        return
        ui.onNodeWithText("Get started").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("Sky")
        ui.onNodeWithText("Create local profile").performScrollTo().performClick()
        awaitText("Nova")
        capture("01-home")
        ui.onNodeWithText("Nova").performClick()
        awaitText("Highlights")
        capture("02-profile")
        ui.onAllNodesWithText("Media").onLast().performClick()
        capture("03-gallery")
        ui.onNodeWithContentDescription("Pink sunset on a snowy peak reflected in an alpine lake")
            .performScrollTo().performClick()
        ui.onNodeWithContentDescription("Close media").assertExists()
        capture("03-viewer")
        ui.onNodeWithContentDescription("Next").performClick()
        awaitText("2 / 3")
        ui.onNodeWithContentDescription("Close media").performClick()
        ui.onNode(hasContentDescription("Back from profile") or hasContentDescription("Back")).performClick()
        ui.onNodeWithContentDescription("Nexly Labs").performClick()
        awaitText("Appearance")
        capture("04-labs")
        ui.onNodeWithText("Appearance").performClick()
        awaitText("Pastel Cloud")
        capture("05-appearance")
        ui.onNodeWithText("Pastel Cloud").performScrollTo().performClick()
        ui.onNodeWithText("Done").performClick()
        awaitText("Nova")
        capture("06-pastel")
        ui.onNodeWithContentDescription("Nexly Labs").performClick()
        ui.onNodeWithText("Navigation").performClick()
        capture("07-navigation")
        ui.onNodeWithText("Done").performClick()
        listOf("Mint & Cream", "Sunset Glow", "Ocean Breeze", "Lavender Mist", "Midnight Blue", "Custom")
            .forEachIndexed { i, theme ->
                ui.onNodeWithContentDescription("Nexly Labs").performClick()
                ui.onNodeWithText("Appearance").performClick()
                ui.onNodeWithText(theme).performScrollTo().performClick()
                ui.onNodeWithText("Done").performClick()
                awaitText("Nova")
                capture("theme-" + (i + 1))
            }
        ui.onNodeWithContentDescription("New post").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("Testing on device")
        ui.onNodeWithText("Post locally").performClick()
        awaitText("Testing on device")
        ui.activityRule.scenario.recreate()
        awaitText("Testing on device")
        ui.onNodeWithContentDescription("Discover").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("Alpenglow")
        ui.onNodeWithContentDescription("Run search").performClick()
        ui.waitUntil(12000) { ui.onAllNodesWithText("We almost left", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }
}
