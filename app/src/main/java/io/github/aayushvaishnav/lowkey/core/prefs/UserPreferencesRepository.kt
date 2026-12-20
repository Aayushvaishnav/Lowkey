package io.github.aayushvaishnav.lowkey.core.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.aayushvaishnav.lowkey.core.animation.KeyFxConfig
import io.github.aayushvaishnav.lowkey.core.gesture.GestureConfig
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.theme.BuiltInThemes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.lowkeyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lowkey_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Serializable
enum class KeyboardMode(val displayName: String) {
    STANDARD("Standard keyboard"),
    ONE_HANDED_LEFT("One-handed (Left)"),
    ONE_HANDED_RIGHT("One-handed (Right)"),
    FLOATING("Floating keyboard"),
    SPLIT("Split keyboard"),
}

@Serializable
enum class ToolbarSlot(val displayName: String) {
    VOICE("Local Voice"),
    EMOJI("Emoji & Kaomoji"),
    TOOLS("Text & Case Tools"),
    CLIPBOARD("Clipboard & History"),
    SETTINGS("Settings"),
    OVERFLOW("More Tools"),
    TEXT_EDIT("Text Editing"),
    THEMES("Themes"),
    INCOGNITO("Incognito"),
}

@Serializable
enum class VoiceTriggerMode(val displayName: String) {
    TAP("Tap to toggle"),
    HOLD("Hold to talk"),
    BOTH("Tap or Hold"),
}

data class UserPreferences(
    val activeThemeId: String = BuiltInThemes.OLED_DARK.id,
    val activeLayoutId: String = BuiltInLayouts.EN_SIMPLE.id,
    val activeSymbolLayoutId: String = BuiltInLayouts.SYM_SIMPLE.id,
    val activeAsrModelId: String = "",
    val activeLocaleLabel: String = "English (India)",
    val keyboardMode: KeyboardMode = KeyboardMode.STANDARD,
    val keyboardHeightPercent: Int = 100,
    val bottomMarginDp: Int = 0,
    val transparencyPercent: Int = 100,
    val fontScale: Float = 1.0f,
    val showNumberRow: Boolean = true,
    val showKeyBorders: Boolean = false,
    val showLongPressHints: Boolean = true,
    val highContrastMode: Boolean = false,
    val showToolbar: Boolean = true,
    val toolbarSlots: List<ToolbarSlot> = DEFAULT_TOOLBAR_SLOTS,
    // Smart typing (no autocorrect by locked decision)
    val predictiveText: Boolean = true,
    val emojiSuggestions: Boolean = true,
    val autoCapitalize: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    val autoSpacing: Boolean = true,
    val spacebarCursorSwipe: Boolean = true,
    val backspaceSwipeWordDelete: Boolean = true,
    // Touch & feedback
    val vibrateOnKeypress: Boolean = true,
    val vibrationStrength: Int = 35,
    val soundOnKeypress: Boolean = false,
    val soundVolume: Float = 0.5f,
    val longPressDelayMs: Int = 300,
    // Voice input
    val voiceTriggerMode: VoiceTriggerMode = VoiceTriggerMode.BOTH,
    val vadAutoStop: Boolean = true,
    val vadSilenceTimeoutSec: Float = 2.0f,
    val voiceAutoSpace: Boolean = true,
    val voiceAutoCaps: Boolean = true,
    val voiceAudioChime: Boolean = true,
    val voicePreviewBeforeInsert: Boolean = false,
    // History & privacy (Typing History OFF by default!)
    val clipboardHistoryEnabled: Boolean = true,
    val clipboardMaxItems: Int = 100,
    val clipboardExpireHours: Int = 0,
    val voiceHistoryEnabled: Boolean = true,
    val typingHistoryEnabled: Boolean = false,
    val incognitoMode: Boolean = false,
    // FX & Gestures
    val fxConfig: KeyFxConfig = KeyFxConfig(),
    val gestureConfig: GestureConfig = GestureConfig(),
) {
    companion object {
        val DEFAULT_TOOLBAR_SLOTS = listOf(
            ToolbarSlot.VOICE,
            ToolbarSlot.EMOJI,
            ToolbarSlot.TOOLS,
            ToolbarSlot.CLIPBOARD,
            ToolbarSlot.SETTINGS,
            ToolbarSlot.OVERFLOW,
        )
        val DEFAULT = UserPreferences()
    }
}

class UserPreferencesRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id")
        val ACTIVE_LAYOUT_ID = stringPreferencesKey("active_layout_id")
        val ACTIVE_SYMBOL_LAYOUT_ID = stringPreferencesKey("active_symbol_layout_id")
        val ACTIVE_ASR_MODEL_ID = stringPreferencesKey("active_asr_model_id")
        val ACTIVE_LOCALE_LABEL = stringPreferencesKey("active_locale_label")
        val KEYBOARD_MODE = stringPreferencesKey("keyboard_mode")
        val HEIGHT_PERCENT = intPreferencesKey("height_percent")
        val BOTTOM_MARGIN_DP = intPreferencesKey("bottom_margin_dp")
        val TRANSPARENCY_PERCENT = intPreferencesKey("transparency_percent")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val SHOW_NUMBER_ROW = booleanPreferencesKey("show_number_row")
        val SHOW_KEY_BORDERS = booleanPreferencesKey("show_key_borders")
        val SHOW_LONG_PRESS_HINTS = booleanPreferencesKey("show_long_press_hints")
        val HIGH_CONTRAST_MODE = booleanPreferencesKey("high_contrast_mode")
        val SHOW_TOOLBAR = booleanPreferencesKey("show_toolbar")
        val TOOLBAR_SLOTS = stringPreferencesKey("toolbar_slots")
        val PREDICTIVE_TEXT = booleanPreferencesKey("predictive_text")
        val EMOJI_SUGGESTIONS = booleanPreferencesKey("emoji_suggestions")
        val AUTO_CAPITALIZE = booleanPreferencesKey("auto_capitalize")
        val DOUBLE_SPACE_PERIOD = booleanPreferencesKey("double_space_period")
        val AUTO_SPACING = booleanPreferencesKey("auto_spacing")
        val SPACEBAR_CURSOR_SWIPE = booleanPreferencesKey("spacebar_cursor_swipe")
        val BACKSPACE_SWIPE_WORD_DELETE = booleanPreferencesKey("backspace_swipe_word_delete")
        val VIBRATE_ON_KEYPRESS = booleanPreferencesKey("vibrate_on_keypress")
        val VIBRATION_STRENGTH = intPreferencesKey("vibration_strength")
        val SOUND_ON_KEYPRESS = booleanPreferencesKey("sound_on_keypress")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val LONG_PRESS_DELAY_MS = intPreferencesKey("long_press_delay_ms")
        val VOICE_TRIGGER_MODE = stringPreferencesKey("voice_trigger_mode")
        val VAD_AUTO_STOP = booleanPreferencesKey("vad_auto_stop")
        val VAD_SILENCE_TIMEOUT_SEC = floatPreferencesKey("vad_silence_timeout_sec")
        val VOICE_AUTO_SPACE = booleanPreferencesKey("voice_auto_space")
        val VOICE_AUTO_CAPS = booleanPreferencesKey("voice_auto_caps")
        val VOICE_AUDIO_CHIME = booleanPreferencesKey("voice_audio_chime")
        val VOICE_PREVIEW_BEFORE_INSERT = booleanPreferencesKey("voice_preview_before_insert")
        val CLIPBOARD_HISTORY_ENABLED = booleanPreferencesKey("clipboard_history_enabled")
        val CLIPBOARD_MAX_ITEMS = intPreferencesKey("clipboard_max_items")
        val CLIPBOARD_EXPIRE_HOURS = intPreferencesKey("clipboard_expire_hours")
        val VOICE_HISTORY_ENABLED = booleanPreferencesKey("voice_history_enabled")
        val TYPING_HISTORY_ENABLED = booleanPreferencesKey("typing_history_enabled")
        val INCOGNITO_MODE = booleanPreferencesKey("incognito_mode")
        val FX_CONFIG_JSON = stringPreferencesKey("fx_config_json")
        val GESTURE_CONFIG_JSON = stringPreferencesKey("gesture_config_json")
    }

    val preferencesFlow: Flow<UserPreferences> = context.lowkeyDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { p ->
            val mode = p[Keys.KEYBOARD_MODE]?.let { runCatching { KeyboardMode.valueOf(it) }.getOrNull() }
                ?: KeyboardMode.STANDARD
            val trigger = p[Keys.VOICE_TRIGGER_MODE]?.let { runCatching { VoiceTriggerMode.valueOf(it) }.getOrNull() }
                ?: VoiceTriggerMode.BOTH
            val slots = p[Keys.TOOLBAR_SLOTS]?.let {
                runCatching { json.decodeFromString<List<ToolbarSlot>>(it) }.getOrNull()
            }?.takeIf { it.isNotEmpty() } ?: UserPreferences.DEFAULT_TOOLBAR_SLOTS
            val fx = p[Keys.FX_CONFIG_JSON]?.let {
                runCatching { json.decodeFromString<KeyFxConfig>(it) }.getOrNull()
            } ?: KeyFxConfig()
            val gesture = p[Keys.GESTURE_CONFIG_JSON]?.let {
                runCatching { json.decodeFromString<GestureConfig>(it) }.getOrNull()
            } ?: GestureConfig()

            UserPreferences(
                activeThemeId = p[Keys.ACTIVE_THEME_ID] ?: BuiltInThemes.OLED_DARK.id,
                activeLayoutId = p[Keys.ACTIVE_LAYOUT_ID] ?: BuiltInLayouts.EN_SIMPLE.id,
                activeSymbolLayoutId = p[Keys.ACTIVE_SYMBOL_LAYOUT_ID] ?: BuiltInLayouts.SYM_SIMPLE.id,
                activeAsrModelId = p[Keys.ACTIVE_ASR_MODEL_ID] ?: "",
                activeLocaleLabel = p[Keys.ACTIVE_LOCALE_LABEL] ?: "English (India)",
                keyboardMode = mode,
                keyboardHeightPercent = p[Keys.HEIGHT_PERCENT] ?: 100,
                bottomMarginDp = p[Keys.BOTTOM_MARGIN_DP] ?: 0,
                transparencyPercent = p[Keys.TRANSPARENCY_PERCENT] ?: 100,
                fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
                showNumberRow = p[Keys.SHOW_NUMBER_ROW] ?: true,
                showKeyBorders = p[Keys.SHOW_KEY_BORDERS] ?: false,
                showLongPressHints = p[Keys.SHOW_LONG_PRESS_HINTS] ?: true,
                highContrastMode = p[Keys.HIGH_CONTRAST_MODE] ?: false,
                showToolbar = p[Keys.SHOW_TOOLBAR] ?: true,
                toolbarSlots = slots,
                predictiveText = p[Keys.PREDICTIVE_TEXT] ?: true,
                emojiSuggestions = p[Keys.EMOJI_SUGGESTIONS] ?: true,
                autoCapitalize = p[Keys.AUTO_CAPITALIZE] ?: true,
                doubleSpacePeriod = p[Keys.DOUBLE_SPACE_PERIOD] ?: true,
                autoSpacing = p[Keys.AUTO_SPACING] ?: true,
                spacebarCursorSwipe = p[Keys.SPACEBAR_CURSOR_SWIPE] ?: true,
                backspaceSwipeWordDelete = p[Keys.BACKSPACE_SWIPE_WORD_DELETE] ?: true,
                vibrateOnKeypress = p[Keys.VIBRATE_ON_KEYPRESS] ?: true,
                vibrationStrength = p[Keys.VIBRATION_STRENGTH] ?: 35,
                soundOnKeypress = p[Keys.SOUND_ON_KEYPRESS] ?: false,
                soundVolume = p[Keys.SOUND_VOLUME] ?: 0.5f,
                longPressDelayMs = p[Keys.LONG_PRESS_DELAY_MS] ?: 300,
                voiceTriggerMode = trigger,
                vadAutoStop = p[Keys.VAD_AUTO_STOP] ?: true,
                vadSilenceTimeoutSec = p[Keys.VAD_SILENCE_TIMEOUT_SEC] ?: 2.0f,
                voiceAutoSpace = p[Keys.VOICE_AUTO_SPACE] ?: true,
                voiceAutoCaps = p[Keys.VOICE_AUTO_CAPS] ?: true,
                voiceAudioChime = p[Keys.VOICE_AUDIO_CHIME] ?: true,
                voicePreviewBeforeInsert = p[Keys.VOICE_PREVIEW_BEFORE_INSERT] ?: false,
                clipboardHistoryEnabled = p[Keys.CLIPBOARD_HISTORY_ENABLED] ?: true,
                clipboardMaxItems = p[Keys.CLIPBOARD_MAX_ITEMS] ?: 100,
                clipboardExpireHours = p[Keys.CLIPBOARD_EXPIRE_HOURS] ?: 0,
                voiceHistoryEnabled = p[Keys.VOICE_HISTORY_ENABLED] ?: true,
                typingHistoryEnabled = p[Keys.TYPING_HISTORY_ENABLED] ?: false,
                incognitoMode = p[Keys.INCOGNITO_MODE] ?: false,
                fxConfig = fx,
                gestureConfig = gesture,
            )
        }

    suspend fun setActiveThemeId(id: String) = edit { it[Keys.ACTIVE_THEME_ID] = id }
    suspend fun setActiveLayoutId(id: String) = edit { it[Keys.ACTIVE_LAYOUT_ID] = id }
    suspend fun setActiveSymbolLayoutId(id: String) = edit { it[Keys.ACTIVE_SYMBOL_LAYOUT_ID] = id }
    suspend fun setActiveAsrModelId(id: String) = edit { it[Keys.ACTIVE_ASR_MODEL_ID] = id }
    suspend fun setActiveLocaleLabel(label: String) = edit { it[Keys.ACTIVE_LOCALE_LABEL] = label }
    suspend fun setKeyboardMode(mode: KeyboardMode) = edit { it[Keys.KEYBOARD_MODE] = mode.name }
    suspend fun setHeightPercent(value: Int) = edit { it[Keys.HEIGHT_PERCENT] = value.coerceIn(75, 130) }
    suspend fun setBottomMarginDp(value: Int) = edit { it[Keys.BOTTOM_MARGIN_DP] = value.coerceIn(0, 48) }
    suspend fun setTransparencyPercent(value: Int) = edit { it[Keys.TRANSPARENCY_PERCENT] = value.coerceIn(50, 100) }
    suspend fun setFontScale(value: Float) = edit { it[Keys.FONT_SCALE] = value.coerceIn(0.8f, 1.35f) }
    suspend fun setShowNumberRow(enabled: Boolean) = edit { it[Keys.SHOW_NUMBER_ROW] = enabled }
    suspend fun setShowKeyBorders(enabled: Boolean) = edit { it[Keys.SHOW_KEY_BORDERS] = enabled }
    suspend fun setShowLongPressHints(enabled: Boolean) = edit { it[Keys.SHOW_LONG_PRESS_HINTS] = enabled }
    suspend fun setHighContrastMode(enabled: Boolean) = edit { it[Keys.HIGH_CONTRAST_MODE] = enabled }
    suspend fun setShowToolbar(enabled: Boolean) = edit { it[Keys.SHOW_TOOLBAR] = enabled }
    suspend fun setToolbarSlots(slots: List<ToolbarSlot>) = edit { it[Keys.TOOLBAR_SLOTS] = json.encodeToString(slots) }
    suspend fun setPredictiveText(enabled: Boolean) = edit { it[Keys.PREDICTIVE_TEXT] = enabled }
    suspend fun setEmojiSuggestions(enabled: Boolean) = edit { it[Keys.EMOJI_SUGGESTIONS] = enabled }
    suspend fun setAutoCapitalize(enabled: Boolean) = edit { it[Keys.AUTO_CAPITALIZE] = enabled }
    suspend fun setDoubleSpacePeriod(enabled: Boolean) = edit { it[Keys.DOUBLE_SPACE_PERIOD] = enabled }
    suspend fun setAutoSpacing(enabled: Boolean) = edit { it[Keys.AUTO_SPACING] = enabled }
    suspend fun setSpacebarCursorSwipe(enabled: Boolean) = edit { it[Keys.SPACEBAR_CURSOR_SWIPE] = enabled }
    suspend fun setBackspaceSwipeWordDelete(enabled: Boolean) = edit { it[Keys.BACKSPACE_SWIPE_WORD_DELETE] = enabled }
    suspend fun setVibrateOnKeypress(enabled: Boolean) = edit { it[Keys.VIBRATE_ON_KEYPRESS] = enabled }
    suspend fun setVibrationStrength(value: Int) = edit { it[Keys.VIBRATION_STRENGTH] = value.coerceIn(5, 100) }
    suspend fun setSoundOnKeypress(enabled: Boolean) = edit { it[Keys.SOUND_ON_KEYPRESS] = enabled }
    suspend fun setSoundVolume(value: Float) = edit { it[Keys.SOUND_VOLUME] = value.coerceIn(0f, 1f) }
    suspend fun setLongPressDelayMs(value: Int) = edit { it[Keys.LONG_PRESS_DELAY_MS] = value.coerceIn(150, 600) }
    suspend fun setVoiceTriggerMode(mode: VoiceTriggerMode) = edit { it[Keys.VOICE_TRIGGER_MODE] = mode.name }
    suspend fun setVadAutoStop(enabled: Boolean) = edit { it[Keys.VAD_AUTO_STOP] = enabled }
    suspend fun setVadSilenceTimeoutSec(value: Float) = edit { it[Keys.VAD_SILENCE_TIMEOUT_SEC] = value.coerceIn(0.8f, 5.0f) }
    suspend fun setVoiceAutoSpace(enabled: Boolean) = edit { it[Keys.VOICE_AUTO_SPACE] = enabled }
    suspend fun setVoiceAutoCaps(enabled: Boolean) = edit { it[Keys.VOICE_AUTO_CAPS] = enabled }
    suspend fun setVoiceAudioChime(enabled: Boolean) = edit { it[Keys.VOICE_AUDIO_CHIME] = enabled }
    suspend fun setVoicePreviewBeforeInsert(enabled: Boolean) = edit { it[Keys.VOICE_PREVIEW_BEFORE_INSERT] = enabled }
    suspend fun setClipboardHistoryEnabled(enabled: Boolean) = edit { it[Keys.CLIPBOARD_HISTORY_ENABLED] = enabled }
    suspend fun setClipboardMaxItems(value: Int) = edit { it[Keys.CLIPBOARD_MAX_ITEMS] = value.coerceIn(20, 500) }
    suspend fun setClipboardExpireHours(value: Int) = edit { it[Keys.CLIPBOARD_EXPIRE_HOURS] = value.coerceAtLeast(0) }
    suspend fun setVoiceHistoryEnabled(enabled: Boolean) = edit { it[Keys.VOICE_HISTORY_ENABLED] = enabled }
    suspend fun setTypingHistoryEnabled(enabled: Boolean) = edit { it[Keys.TYPING_HISTORY_ENABLED] = enabled }
    suspend fun setIncognitoMode(enabled: Boolean) = edit { it[Keys.INCOGNITO_MODE] = enabled }
    suspend fun setFxConfig(config: KeyFxConfig) = edit { it[Keys.FX_CONFIG_JSON] = json.encodeToString(config) }
    suspend fun updateFxConfig(transform: (KeyFxConfig) -> KeyFxConfig) = edit { prefs ->
        val current = prefs[Keys.FX_CONFIG_JSON]?.let {
            runCatching { json.decodeFromString<KeyFxConfig>(it) }.getOrNull()
        } ?: KeyFxConfig()
        prefs[Keys.FX_CONFIG_JSON] = json.encodeToString(transform(current))
    }
    suspend fun setGestureConfig(config: GestureConfig) = edit { it[Keys.GESTURE_CONFIG_JSON] = json.encodeToString(config) }
    suspend fun updateGestureConfig(transform: (GestureConfig) -> GestureConfig) = edit { prefs ->
        val current = prefs[Keys.GESTURE_CONFIG_JSON]?.let {
            runCatching { json.decodeFromString<GestureConfig>(it) }.getOrNull()
        } ?: GestureConfig()
        prefs[Keys.GESTURE_CONFIG_JSON] = json.encodeToString(transform(current))
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.lowkeyDataStore.edit(block)
    }
}
