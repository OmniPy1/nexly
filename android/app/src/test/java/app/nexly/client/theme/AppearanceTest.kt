package app.nexly.client.theme

import app.nexly.client.data.Look
import app.nexly.client.data.LookCodec
import org.junit.Assert.*
import org.junit.Test

class AppearanceTest {
    @Test fun everyPortableToggleSurvivesBackupAndRestore() {
        val original = Look()
        val defaults = org.json.JSONObject(LookCodec.encode(original))
        val toggles = Look::class.java.declaredFields.filter {
            !java.lang.reflect.Modifier.isStatic(it.modifiers) &&
                it.type == Boolean::class.javaPrimitiveType && it.name != "lowRam"
        }
        assertTrue(toggles.size >= 15)
        for (field in toggles) {
            val name = field.name
            assertTrue(name, defaults.has(name))
            val value = !defaults.getBoolean(name)
            val changed = LookCodec.decode(org.json.JSONObject(defaults.toString()).put(name, value).toString())
            assertNotEquals(name, original, changed)
            assertEquals(name, value, org.json.JSONObject(LookCodec.encode(changed)).getBoolean(name))
            assertEquals(name, changed, LookCodec.decode(LookCodec.encode(changed)))
        }
    }

    @Test fun allSupportedLayoutsAndGesturePairsCanBeRestored() {
        for (shortcut in listOf("messages", "saved", "trends", "labs"))
            for (icons in listOf("outline", "rounded", "filled"))
                for (position in listOf("left", "center", "right")) {
                    val look = Look(navShortcut = shortcut, navIcons = icons, navPosition = position)
                    assertEquals(look, LookCodec.decode(LookCodec.encode(look)))
                }
        val actions = listOf("save", "hide", "reply", "like", "none")
        for (left in actions) for (right in actions) {
            val look = Look(swipeLeft = left, swipeRight = right)
            val result = runCatching { LookCodec.decode(LookCodec.encode(look)) }
            if (left == right && left != "none") assertTrue(result.isFailure)
            else assertEquals(look, result.getOrThrow())
        }
    }

    @Test fun paletteAndAccessibility() {
        val looks = themeChoices.map { (theme, _) -> paletteFor(Look(theme = theme)) }
        assertTrue(looks.map { it.name }.toSet().size >= 8)
        assertEquals(5, listOf("mint","sunset","ocean","lavender","pastel").count { !namedPalette(it).dark })
        assertTrue(namedPalette("amoled").dark)
        for (p in looks) {
            assertTrue(p.name, contrast(p.ink, p.text) >= 4.5f)
            assertTrue(p.name, contrast(p.surface, p.text) >= 4.5f)
            assertTrue(p.name, contrast(p.ink, p.muted) >= 4.5f)
            assertTrue(p.name, contrast(p.accent, p.accentInk) >= 4.5f)
        }
    }

    @Test fun customColorsRemainReadable() {
        for (bg in listOf("#000000", "#ffffff", "#777777", "#FBEED0")) {
            val p = paletteFor(Look(theme = "custom", customBackground = bg, customSurface = "#010101", customAccent = bg))
            assertTrue(contrast(p.text, p.ink) >= 4.5f)
            assertTrue(contrast(p.text, p.surface) >= 4.5f)
            assertTrue(contrast(p.accent, p.accentInk) >= 4.5f)
        }
    }

    @Test fun restoreRetainsDeviceFacts() {
        val custom = Look(theme = "custom", navWidth = 75, navIcons = "rounded", navBlur = 18,
            navLift = 56, navHeight = 70, navGap = 1, swipeRight = "reply", secureScreen = true,
            experimentalFocus = true, glass = false, smartCollections = false, profileCover = "gradient")
        val backup = LookCodec.encode(custom)
        val device = Look(lowRam = true, panelHz = 144)
        assertEquals(custom.copy(lowRam = true, panelHz = 144), LookCodec.decode(backup, device))
        assertFalse("panelHz" in backup || "lowRam" in backup)
        assertEquals("ocean", LookCodec.decode("""{"theme":"ocean"}""").theme)
    }

    @Test fun rejectInvalidOrConflictingSettingsBeforeMutation() {
        listOf("""{}""", """{"theme":"amoled","navWidth":1}""", """{"theme":"mint","swipeLeft":"save"}""",
            """{"theme":"custom","customAccent":"invalid"}""", """{"theme":"amoled","schema":150}""",
            """{"theme":"ocean","navLabels":"yes"}""", """{"theme":"midnight","navBlur":-1}""").forEach {
            assertTrue(it, runCatching { LookCodec.decode(it) }.isFailure)
        }
    }
}
