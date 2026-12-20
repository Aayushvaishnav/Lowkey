package io.github.aayushvaishnav.lowkey

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.aayushvaishnav.lowkey.ime.LockSnapshot
import io.github.aayushvaishnav.lowkey.ime.PrivacyContext
import io.github.aayushvaishnav.lowkey.ime.PrivacyGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyGuardTest {

    @Test
    fun passwordMaskingDetectsAllTextAndNumberPasswordVariations() {
        val passwordTypes = listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
            // Combined with flags
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
        )
        for (t in passwordTypes) {
            assertTrue("Expected password for inputType=0x${t.toString(16)}", PrivacyGuard.isPassword(t))
        }

        // Overlapping bit patterns in OTHER classes must NOT false-positive!
        val nonPasswordTypes = listOf(
            InputType.TYPE_CLASS_TEXT,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_CLASS_NUMBER,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_NORMAL,
            InputType.TYPE_CLASS_PHONE,
            InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_DATE,
            // Variation value 0x10 in TYPE_CLASS_TEXT is URI (same variation nibble as NUMBER_VARIATION_PASSWORD!)
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
        )
        for (t in nonPasswordTypes) {
            assertFalse("Must NOT treat inputType=0x${t.toString(16)} as password", PrivacyGuard.isPassword(t))
        }
    }

    @Test
    fun noPersonalizedLearningIncognitoAndLockStateBlockRecording() {
        val unlocked = LockSnapshot(isUserUnlocked = true, isKeyguardLocked = false)
        val locked = LockSnapshot(isUserUnlocked = true, isKeyguardLocked = true)
        val directBoot = LockSnapshot(isUserUnlocked = false, isKeyguardLocked = true)

        assertTrue(PrivacyGuard.canRecordTyping(PrivacyContext(lockSnapshot = unlocked), typingHistoryEnabled = true))
        assertFalse(PrivacyGuard.canRecordTyping(PrivacyContext(lockSnapshot = unlocked), typingHistoryEnabled = false))
        assertFalse(
            PrivacyGuard.canRecordTyping(
                PrivacyContext(imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING, lockSnapshot = unlocked),
                typingHistoryEnabled = true,
            )
        )
        assertFalse(PrivacyGuard.canRecordTyping(PrivacyContext(incognitoMode = true, lockSnapshot = unlocked), true))
        assertFalse(PrivacyGuard.canRecordTyping(PrivacyContext(lockSnapshot = locked), true))
        assertFalse(PrivacyGuard.canRecordTyping(PrivacyContext(lockSnapshot = directBoot), true))

        assertTrue(PrivacyGuard.canShowHistoryUi(unlocked))
        assertFalse(PrivacyGuard.canShowHistoryUi(locked))
        assertFalse(PrivacyGuard.canShowHistoryUi(directBoot))
    }

    @Test
    fun sensitiveClipboardAndLockedStateBlockClipboardAndVoiceRecording() {
        val unlocked = LockSnapshot(isUserUnlocked = true, isKeyguardLocked = false)
        val locked = LockSnapshot(isUserUnlocked = true, isKeyguardLocked = true)

        assertTrue(PrivacyGuard.isSensitiveClipFlags(extraIsSensitive = true, legacyExtraIsSensitive = false))
        assertTrue(PrivacyGuard.isSensitiveClipFlags(extraIsSensitive = false, legacyExtraIsSensitive = true))
        assertFalse(PrivacyGuard.isSensitiveClipFlags(extraIsSensitive = false, legacyExtraIsSensitive = false))

        assertFalse(PrivacyGuard.canRecordClipboard(isSensitiveClip = true, incognitoMode = false, unlocked, true))
        assertFalse(PrivacyGuard.canRecordClipboard(isSensitiveClip = false, incognitoMode = true, unlocked, true))
        assertFalse(PrivacyGuard.canRecordClipboard(isSensitiveClip = false, incognitoMode = false, locked, true))
        assertTrue(PrivacyGuard.canRecordClipboard(isSensitiveClip = false, incognitoMode = false, unlocked, true))

        assertFalse(PrivacyGuard.canRecordVoice(PrivacyContext(incognitoMode = true, lockSnapshot = unlocked), true))
        assertFalse(PrivacyGuard.canRecordVoice(PrivacyContext(incognitoMode = false, lockSnapshot = locked), true))
        assertFalse(
            PrivacyGuard.canRecordVoice(
                PrivacyContext(
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
                    incognitoMode = false,
                    lockSnapshot = unlocked,
                ),
                true,
            )
        )
        assertFalse(
            PrivacyGuard.canRecordVoice(
                PrivacyContext(
                    imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING,
                    incognitoMode = false,
                    lockSnapshot = unlocked,
                ),
                true,
            )
        )
        assertTrue(PrivacyGuard.canRecordVoice(PrivacyContext(incognitoMode = false, lockSnapshot = unlocked), true))
    }
}
