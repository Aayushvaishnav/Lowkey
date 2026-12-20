package io.github.aayushvaishnav.lowkey

import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.layout.KeyboardLayoutSpec
import io.github.aayushvaishnav.lowkey.core.theme.BuiltInThemes
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndLayoutSerializationTest {

    @Test
    fun themeRoundTripAndSanitization() {
        val original = BuiltInThemes.CYBER_NEON.copy(
            backgroundImagePath = "/etc/untrusted.png",
        )
        val raw = KeyboardThemeSpec.toJson(original)
        val parsed = KeyboardThemeSpec.fromJson(raw).getOrThrow()

        assertEquals(original.id, parsed.id)
        assertEquals(original.name, parsed.name)
        assertEquals(original.accentColor, parsed.accentColor)
        assertFalse("Imported theme must not be marked built-in", parsed.isBuiltIn)
        assertNull("Imported theme must strip untrusted local paths", parsed.backgroundImagePath)
    }

    @Test
    fun themeImportRejectsInvalidSchemaValues() {
        val badFont = KeyboardThemeSpec.toJson(BuiltInThemes.OLED_DARK.copy(fontFamily = "comic_sans"))
        assertTrue(KeyboardThemeSpec.fromJson(badFont).isFailure)

        val badRadius = KeyboardThemeSpec.toJson(BuiltInThemes.OLED_DARK.copy(keyCornerRadiusDp = 99f))
        assertTrue(KeyboardThemeSpec.fromJson(badRadius).isFailure)

        val blankName = KeyboardThemeSpec.toJson(BuiltInThemes.OLED_DARK.copy(name = "  "))
        assertTrue(KeyboardThemeSpec.fromJson(blankName).isFailure)
    }

    @Test
    fun layoutRoundTripAndValidation() {
        val raw = KeyboardLayoutSpec.toJson(BuiltInLayouts.EN_PROGRAMMER)
        val parsed = KeyboardLayoutSpec.fromJson(raw).getOrThrow()

        assertEquals(BuiltInLayouts.EN_PROGRAMMER.rows.size, parsed.rows.size)
        assertFalse(parsed.isBuiltIn)

        val emptyRows = KeyboardLayoutSpec.toJson(BuiltInLayouts.EN_SIMPLE.copy(rows = emptyList()))
        assertTrue(KeyboardLayoutSpec.fromJson(emptyRows).isFailure)
    }

    @Test
    fun tenBuiltInThemesExistWithUniqueIds() {
        val ids = BuiltInThemes.ALL.map { it.id }.toSet()
        assertEquals(10, BuiltInThemes.ALL.size)
        assertEquals(10, ids.size)
        assertFalse(ids.contains("super_coin"))
        assertFalse(ids.contains("high_contrast_yellow"))
        assertTrue(ids.contains("rose_pine"))
        assertTrue(ids.contains("ayu_dark"))
    }

    @Test
    fun builtInThemesMaintainReadableContrast() {
        BuiltInThemes.ALL.forEach { theme ->
            val toolbarFg = theme.contentColorOn(theme.toolbarBackgroundColor)
            val keyFg = theme.contentColorOn(theme.keyBackgroundColor)
            val modFg = theme.contentColorOn(theme.modifierKeyColor)
            val actionFg = theme.contentColorOn(theme.actionKeyColor)
            val pressedFg = theme.contentColorOn(theme.keyPressedColor)

            assertTrue("${theme.id} toolbar contrast", KeyboardThemeSpec.contrastRatio(toolbarFg, theme.toolbarBackgroundColor) >= 4.5)
            assertTrue("${theme.id} key contrast", KeyboardThemeSpec.contrastRatio(keyFg, theme.keyBackgroundColor) >= 4.5)
            assertTrue("${theme.id} modifier contrast", KeyboardThemeSpec.contrastRatio(modFg, theme.modifierKeyColor) >= 4.5)
            assertTrue("${theme.id} action contrast", KeyboardThemeSpec.contrastRatio(actionFg, theme.actionKeyColor) >= 4.5)
            assertTrue("${theme.id} pressed contrast", KeyboardThemeSpec.contrastRatio(pressedFg, theme.keyPressedColor) >= 4.5)
        }

        val lux = BuiltInThemes.LUXURY_BLACK_GOLD
        assertTrue(KeyboardThemeSpec.contrastRatio(lux.secondaryTextColor, lux.keyBackgroundColor) >= 4.5)
    }

    @Test
    fun symSimpleMatchesFiveRowLayoutWithUniqueIds() {
        val sym = BuiltInLayouts.SYM_SIMPLE
        assertEquals(5, sym.rows.size)
        assertEquals(5, sym.secondaryRows.size)

        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"), sym.rows[0].keys.map { it.label })
        assertEquals(listOf("+", "×", "÷", "=", "/", "_", "<", ">", "[", "]"), sym.rows[1].keys.map { it.label })
        assertEquals(listOf("!", "@", "#", "₹", "%", "^", "&", "*", "(", ")"), sym.rows[2].keys.map { it.label })
        assertEquals(listOf("1/2", "-", "'", "\"", ":", ";", ",", "?", "⌫"), sym.rows[3].keys.map { it.label })
        assertEquals(listOf("ABC", ",", "Space", ".", "↵"), sym.rows[4].keys.map { it.label })

        val page1Ids = sym.rows.flatMap { r -> r.keys.map { it.id } }
        assertEquals("Page 1 key IDs must be unique", page1Ids.size, page1Ids.toSet().size)

        val page2Ids = sym.secondaryRows.flatMap { r -> r.keys.map { it.id } }
        assertEquals("Page 2 key IDs must be unique", page2Ids.size, page2Ids.toSet().size)

        assertTrue(KeyboardLayoutSpec.fromJson(KeyboardLayoutSpec.toJson(sym)).isSuccess)
    }
}
