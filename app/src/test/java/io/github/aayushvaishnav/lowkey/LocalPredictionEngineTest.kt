package io.github.aayushvaishnav.lowkey

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.aayushvaishnav.lowkey.core.db.PersonalWordEntity
import io.github.aayushvaishnav.lowkey.core.db.TextShortcutEntity
import io.github.aayushvaishnav.lowkey.ime.LocalPredictionEngine
import io.github.aayushvaishnav.lowkey.ime.PrivacyContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPredictionEngineTest {

    private val engine = LocalPredictionEngine(
        lexiconLines = sequenceOf(
            "the\t10000",
            "there\t8500",
            "their\t8200",
            "thinking\t7000",
            "fire\t6500",
            "firebase\t4000",
        ),
        emojiSuggester = { word -> if (word == "fire") listOf("🔥") else emptyList() },
    )

    @Test
    fun prefixTrieReturnsFrequencyOrderedSuggestions() {
        val ctx = PrivacyContext()
        val suggestions = engine.suggest("th", ctx, includeEmoji = false)
        assertEquals(listOf("the", "there", "their"), suggestions)
    }

    @Test
    fun textShortcutTakesFirstSlot() {
        val ctx = PrivacyContext()
        val shortcuts = listOf(TextShortcutEntity(1, "omw", "On my way!", 0L))
        val suggestions = engine.suggest("omw", ctx, shortcuts = shortcuts, includeEmoji = false)
        assertEquals(listOf("On my way!"), suggestions)
    }

    @Test
    fun personalWordsPrioritizedWhenPrivacyAllowsAndSuppressedInIncognito() {
        val personal = listOf(PersonalWordEntity("thoughtful", frequency = 99, lastUsedAt = 1L))

        val normal = engine.suggest("th", PrivacyContext(), personalWords = personal, includeEmoji = false)
        assertEquals("thoughtful", normal.first())

        val incognito = engine.suggest("th", PrivacyContext(incognitoMode = true), personalWords = personal, includeEmoji = false)
        assertFalse(incognito.contains("thoughtful"))

        val noLearn = engine.suggest(
            "th",
            PrivacyContext(imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING),
            personalWords = personal,
            includeEmoji = false,
        )
        assertFalse(noLearn.contains("thoughtful"))
    }

    @Test
    fun passwordFieldsSuppressAllSuggestions() {
        val pwdCtx = PrivacyContext(
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        )
        val res = engine.suggest("th", pwdCtx)
        assertTrue(res.isEmpty())
    }

    @Test
    fun emojiSuggestionIncludedForExactKeyword() {
        val res = engine.suggest("fire", PrivacyContext(), includeEmoji = true)
        assertTrue(res.contains("🔥"))
    }
}
