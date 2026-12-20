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
        assertEquals(10, BuiltInThemes.ALL.size)
        assertEquals(10, BuiltInThemes.ALL.map { it.id }.toSet().size)
    }
}
