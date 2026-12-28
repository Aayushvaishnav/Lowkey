package io.github.aayushvaishnav.lowkey.app.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.LowkeyApp
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyColors
import io.github.aayushvaishnav.lowkey.app.ui.OneUiCard
import io.github.aayushvaishnav.lowkey.app.ui.OneUiDivider
import io.github.aayushvaishnav.lowkey.app.ui.OneUiNavRow
import io.github.aayushvaishnav.lowkey.app.ui.OneUiSectionHeader
import io.github.aayushvaishnav.lowkey.app.ui.OneUiSliderRow
import io.github.aayushvaishnav.lowkey.app.ui.OneUiToggleRow
import io.github.aayushvaishnav.lowkey.core.prefs.KeyboardMode
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import io.github.aayushvaishnav.lowkey.core.theme.BuiltInThemes
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Samsung One UI dark-card settings hierarchy.
 * Notice: Theme selection is ALWAYS enabled regardless of system Dark Mode!
 */
@Composable
fun SettingsScreen(
    app: LowkeyApp,
    onOpenStudio: () -> Unit,
    onOpenVoiceHub: () -> Unit,
    onOpenShortcuts: () -> Unit,
    onOpenHistoryManager: () -> Unit,
    onOpenPrivacyAudit: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val prefs by app.preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences.DEFAULT)
    val userThemes by app.userThemeRepository.userThemes.collectAsState()
    val activeThemeName = (userThemes + BuiltInThemes.ALL).firstOrNull { it.id == prefs.activeThemeId }?.name ?: "OLED Dark"

    var showModeDialog by remember { mutableStateOf(false) }
    var showLocaleDialog by remember { mutableStateOf(false) }
    var showClipLimitDialog by remember { mutableStateOf(false) }
    var showLongPressDialog by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LowkeyColors.OledBlack),
    ) {
        // Pinned header so scrolling content never clips into the status bar / camera cutout
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(LowkeyColors.OledBlack)
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                text = "Settings",
                color = LowkeyColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Lowkey Keyboard · $activeThemeName",
                color = LowkeyColors.TextSecondary,
                fontSize = 12.sp,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {

        // Languages and types
        OneUiCard {
            OneUiNavRow(
                title = "Languages and types",
                subtitle = prefs.activeLocaleLabel,
                onClick = { showLocaleDialog = true },
            )
        }

        // Smart typing (suggestion-only, zero autocorrect)
        OneUiSectionHeader("Smart typing")
        OneUiCard {
            OneUiToggleRow(
                title = "Predictive text",
                subtitle = "Suggestion-only offline lexicon & personal words (no autocorrect)",
                checked = prefs.predictiveText,
                onCheckedChange = { scope.launch { app.preferencesRepository.setPredictiveText(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Suggest emojis",
                subtitle = "Offline Unicode keyword matches in suggestion bar",
                checked = prefs.emojiSuggestions,
                onCheckedChange = { scope.launch { app.preferencesRepository.setEmojiSuggestions(it) } },
            )
            OneUiDivider()
            OneUiNavRow(
                title = "Text shortcuts",
                subtitle = "Expand custom triggers while typing",
                subtitleColor = LowkeyColors.TextSecondary,
                onClick = onOpenShortcuts,
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Auto-capitalize sentences",
                checked = prefs.autoCapitalize,
                onCheckedChange = { scope.launch { app.preferencesRepository.setAutoCapitalize(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Double-space adds period",
                checked = prefs.doubleSpacePeriod,
                onCheckedChange = { scope.launch { app.preferencesRepository.setDoubleSpacePeriod(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Auto-spacing after suggestions",
                checked = prefs.autoSpacing,
                onCheckedChange = { scope.launch { app.preferencesRepository.setAutoSpacing(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Spacebar cursor swipe",
                subtitle = "Slide across spacebar to move cursor smoothly",
                checked = prefs.spacebarCursorSwipe,
                onCheckedChange = { scope.launch { app.preferencesRepository.setSpacebarCursorSwipe(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Backspace swipe word-delete",
                subtitle = "Swipe left from backspace to erase whole words",
                checked = prefs.backspaceSwipeWordDelete,
                onCheckedChange = { scope.launch { app.preferencesRepository.setBackspaceSwipeWordDelete(it) } },
            )
        }

        // Style and layout
        OneUiSectionHeader("Style and layout")
        OneUiCard {
            OneUiToggleRow(
                title = "Keyboard toolbar",
                checked = prefs.showToolbar,
                onCheckedChange = { scope.launch { app.preferencesRepository.setShowToolbar(it) } },
            )
            OneUiDivider()
            OneUiNavRow(
                title = "Theme",
                subtitle = "$activeThemeName · Works in Dark Mode",
                onClick = onOpenStudio,
            )
            OneUiDivider()
            OneUiNavRow(
                title = "Mode",
                subtitle = prefs.keyboardMode.displayName,
                onClick = { showModeDialog = true },
            )
            OneUiDivider()
            OneUiSliderRow(
                title = "Keyboard height",
                valueLabel = "${prefs.keyboardHeightPercent}%",
                value = prefs.keyboardHeightPercent.toFloat(),
                valueRange = 75f..130f,
                onValueChange = { scope.launch { app.preferencesRepository.setHeightPercent(it.roundToInt()) } },
            )
            OneUiDivider()
            OneUiSliderRow(
                title = "Bottom margin",
                valueLabel = "${prefs.bottomMarginDp} dp",
                value = prefs.bottomMarginDp.toFloat(),
                valueRange = 0f..48f,
                onValueChange = { scope.launch { app.preferencesRepository.setBottomMarginDp(it.roundToInt()) } },
            )
            OneUiDivider()
            OneUiSliderRow(
                title = "Opacity",
                valueLabel = "${prefs.transparencyPercent}%",
                value = prefs.transparencyPercent.toFloat(),
                valueRange = 50f..100f,
                onValueChange = { scope.launch { app.preferencesRepository.setTransparencyPercent(it.roundToInt()) } },
            )
            OneUiDivider()
            OneUiSliderRow(
                title = "Font size",
                valueLabel = "${(prefs.fontScale * 100).roundToInt()}%",
                value = prefs.fontScale,
                valueRange = 0.8f..1.35f,
                onValueChange = { scope.launch { app.preferencesRepository.setFontScale(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Number row",
                checked = prefs.showNumberRow,
                onCheckedChange = { scope.launch { app.preferencesRepository.setShowNumberRow(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Long-press symbol hints",
                checked = prefs.showLongPressHints,
                onCheckedChange = { scope.launch { app.preferencesRepository.setShowLongPressHints(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Key borders",
                checked = prefs.showKeyBorders,
                onCheckedChange = { scope.launch { app.preferencesRepository.setShowKeyBorders(it) } },
            )
        }

        // Swipe, touch, and feedback
        OneUiSectionHeader("Swipe, touch, and feedback")
        OneUiCard {
            OneUiToggleRow(
                title = "Key tap vibration",
                checked = prefs.vibrateOnKeypress,
                onCheckedChange = { scope.launch { app.preferencesRepository.setVibrateOnKeypress(it) } },
            )
            AnimatedVisibility(
                visible = prefs.vibrateOnKeypress,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    OneUiDivider()
                    OneUiSliderRow(
                        title = "Vibration strength",
                        valueLabel = "${prefs.vibrationStrength}%",
                        value = prefs.vibrationStrength.toFloat(),
                        valueRange = 5f..100f,
                        onValueChange = { scope.launch { app.preferencesRepository.setVibrationStrength(it.roundToInt()) } },
                    )
                }
            }
            OneUiDivider()
            OneUiToggleRow(
                title = "Key tap sound",
                checked = prefs.soundOnKeypress,
                onCheckedChange = { scope.launch { app.preferencesRepository.setSoundOnKeypress(it) } },
            )
            OneUiDivider()
            OneUiNavRow(
                title = "Touch and hold delay",
                subtitle = "${prefs.longPressDelayMs} ms",
                onClick = { showLongPressDialog = true },
            )
            OneUiDivider()
            OneUiNavRow(
                title = "Animations, Gestures & FX",
                subtitle = "${prefs.fxConfig.pressEffect.displayName} · Configure in Studio",
                onClick = onOpenStudio,
            )
        }

        // Voice input
        OneUiSectionHeader("Voice input")
        OneUiCard {
            OneUiNavRow(
                title = "Local AI Voice Hub & Silero VAD",
                subtitle = "10 offline English models · Manage downloads",
                onClick = onOpenVoiceHub,
            )
        }

        // Local History & Privacy
        OneUiSectionHeader("Local History & Privacy")
        OneUiCard {
            OneUiToggleRow(
                title = "Incognito mode",
                subtitle = "Temporarily pauses all local history & word learning",
                checked = prefs.incognitoMode,
                onCheckedChange = { scope.launch { app.preferencesRepository.setIncognitoMode(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Clipboard history",
                subtitle = "Sensitive clips from password managers are automatically skipped",
                checked = prefs.clipboardHistoryEnabled,
                onCheckedChange = { scope.launch { app.preferencesRepository.setClipboardHistoryEnabled(it) } },
            )
            OneUiDivider()
            OneUiNavRow(
                title = "Clipboard retention",
                subtitle = "Keep up to ${prefs.clipboardMaxItems} unpinned items",
                onClick = { showClipLimitDialog = true },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Voice transcription history",
                checked = prefs.voiceHistoryEnabled,
                onCheckedChange = { scope.launch { app.preferencesRepository.setVoiceHistoryEnabled(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Typing history (Opt-in)",
                subtitle = "OFF by default. Passwords & no-learning fields are hard-blocked; OTP/card fields are not exposed by Android — use Incognito when needed.",
                checked = prefs.typingHistoryEnabled,
                onCheckedChange = { scope.launch { app.preferencesRepository.setTypingHistoryEnabled(it) } },
            )
            OneUiDivider()
            OneUiNavRow(
                title = "Manage, Export & Wipe Local Data",
                subtitle = "Browse Clipboard, Voice & Typing history",
                onClick = onOpenHistoryManager,
            )
            OneUiDivider()
            OneUiNavRow(
                title = "Privacy & Permissions Audit",
                subtitle = "Zero telemetry · Backup disabled · View details",
                onClick = onOpenPrivacyAudit,
            )
        }

        Spacer(Modifier.height(24.dp))
        }
    }

    if (showModeDialog) {
        OptionPickerDialog(
            title = "Keyboard Mode",
            options = KeyboardMode.entries.map { it.displayName to it },
            selected = prefs.keyboardMode,
            onSelect = { mode ->
                scope.launch { app.preferencesRepository.setKeyboardMode(mode) }
                showModeDialog = false
            },
            onDismiss = { showModeDialog = false },
        )
    }

    if (showLocaleDialog) {
        OptionPickerDialog(
            title = "English Subtype",
            options = listOf("English (India)" to "English (India)", "English (US)" to "English (US)"),
            selected = prefs.activeLocaleLabel,
            onSelect = { label ->
                scope.launch { app.preferencesRepository.setActiveLocaleLabel(label) }
                showLocaleDialog = false
            },
            onDismiss = { showLocaleDialog = false },
        )
    }

    if (showClipLimitDialog) {
        OptionPickerDialog(
            title = "Max Unpinned Clipboard Items",
            options = listOf(20, 50, 100, 200).map { "$it items" to it },
            selected = prefs.clipboardMaxItems,
            onSelect = { limit ->
                scope.launch { app.preferencesRepository.setClipboardMaxItems(limit) }
                showClipLimitDialog = false
            },
            onDismiss = { showClipLimitDialog = false },
        )
    }

    if (showLongPressDialog) {
        OptionPickerDialog(
            title = "Touch & Hold Delay",
            options = listOf("Short (200 ms)" to 200, "Medium (300 ms)" to 300, "Long (500 ms)" to 500),
            selected = prefs.longPressDelayMs,
            onSelect = { ms ->
                scope.launch { app.preferencesRepository.setLongPressDelayMs(ms) }
                showLongPressDialog = false
            },
            onDismiss = { showLongPressDialog = false },
        )
    }
}

@Composable
private fun <T> OptionPickerDialog(
    title: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { (label, value) ->
                    val active = value == selected
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) LowkeyColors.AccentPurple.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { onSelect(value) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (active) LowkeyColors.AccentLavender else LowkeyColors.TextPrimary,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
