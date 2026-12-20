package io.github.aayushvaishnav.lowkey.ime

import android.content.ClipDescription
import android.os.Build
import android.text.InputType
import android.view.inputmethod.EditorInfo

data class PrivacyContext(
    val inputType: Int = InputType.TYPE_CLASS_TEXT,
    val imeOptions: Int = 0,
    val incognitoMode: Boolean = false,
    val lockSnapshot: LockSnapshot = LockSnapshot(isUserUnlocked = true, isKeyguardLocked = false),
)

/**
 * Centralized privacy enforcement for Lowkey.
 *
 * Note: Android exposes no standardized input type for OTPs or credit cards,
 * so Lowkey intentionally does NOT claim to detect them. Users can keep Typing
 * History OFF (the default) or toggle Incognito mode whenever needed.
 */
object PrivacyGuard {

    const val LEGACY_EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"

    /**
     * Accurately checks password input types via class + variation masking.
     * Plain bit-flag tests are wrong because variation values overlap across classes.
     */
    fun isPassword(inputType: Int): Boolean {
        val cls = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return when (cls) {
            InputType.TYPE_CLASS_TEXT ->
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD

            InputType.TYPE_CLASS_NUMBER ->
                variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD

            else -> false
        }
    }

    fun isNoPersonalizedLearning(imeOptions: Int): Boolean =
        (imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0

    fun isSensitiveClip(description: ClipDescription?): Boolean {
        val extras = description?.extras ?: return false
        val legacyFlag = extras.getBoolean(LEGACY_EXTRA_IS_SENSITIVE, false)
        if (legacyFlag) return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)
        } else {
            false
        }
    }

    fun isSensitiveClipFlags(extraIsSensitive: Boolean, legacyExtraIsSensitive: Boolean): Boolean =
        extraIsSensitive || legacyExtraIsSensitive

    fun canShowHistoryUi(lockSnapshot: LockSnapshot): Boolean =
        !lockSnapshot.isRestricted

    fun canLearnWord(context: PrivacyContext): Boolean {
        if (context.lockSnapshot.isRestricted) return false
        if (context.incognitoMode) return false
        if (isPassword(context.inputType)) return false
        if (isNoPersonalizedLearning(context.imeOptions)) return false
        return true
    }

    fun canRecordTyping(context: PrivacyContext, typingHistoryEnabled: Boolean): Boolean {
        if (!typingHistoryEnabled) return false
        return canLearnWord(context)
    }

    fun canRecordClipboard(
        isSensitiveClip: Boolean,
        incognitoMode: Boolean,
        lockSnapshot: LockSnapshot,
        clipboardHistoryEnabled: Boolean,
    ): Boolean {
        if (!clipboardHistoryEnabled) return false
        if (isSensitiveClip) return false
        if (incognitoMode) return false
        if (lockSnapshot.isRestricted) return false
        return true
    }

    fun canRecordVoice(
        context: PrivacyContext,
        voiceHistoryEnabled: Boolean,
    ): Boolean {
        if (!voiceHistoryEnabled) return false
        if (context.incognitoMode) return false
        if (context.lockSnapshot.isRestricted) return false
        if (isPassword(context.inputType)) return false
        if (isNoPersonalizedLearning(context.imeOptions)) return false
        return true
    }
}
