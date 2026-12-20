package io.github.aayushvaishnav.lowkey.ime.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import io.github.aayushvaishnav.lowkey.asr.AsrModelDescriptor
import io.github.aayushvaishnav.lowkey.asr.VoiceSessionState
import io.github.aayushvaishnav.lowkey.asr.VoiceSessionStatus
import io.github.aayushvaishnav.lowkey.core.animation.KeyPressEffect
import io.github.aayushvaishnav.lowkey.core.animation.PanelTransitionStyle
import io.github.aayushvaishnav.lowkey.core.db.ClipboardItemEntity
import io.github.aayushvaishnav.lowkey.core.db.TypingHistoryEntity
import io.github.aayushvaishnav.lowkey.core.db.VoiceHistoryEntity
import io.github.aayushvaishnav.lowkey.core.emoji.EmojiCatalogRepository
import io.github.aayushvaishnav.lowkey.core.gesture.GestureDirection
import io.github.aayushvaishnav.lowkey.core.layout.KeySpec
import io.github.aayushvaishnav.lowkey.core.layout.KeyboardLayoutSpec
import io.github.aayushvaishnav.lowkey.core.prefs.KeyboardMode
import io.github.aayushvaishnav.lowkey.core.prefs.ToolbarSlot
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import io.github.aayushvaishnav.lowkey.core.prefs.VoiceTriggerMode
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec
import io.github.aayushvaishnav.lowkey.ime.ActivePanel
import io.github.aayushvaishnav.lowkey.ime.KeyboardUiState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeyboardRoot(
    uiState: KeyboardUiState,
    prefs: UserPreferences,
    theme: KeyboardThemeSpec,
    allThemes: List<KeyboardThemeSpec>,
    languageLayout: KeyboardLayoutSpec,
    symbolLayout: KeyboardLayoutSpec,
    canShowHistoryUi: Boolean,
    hasMicPermission: Boolean,
    downloadedModels: List<AsrModelDescriptor>,
    activeModel: AsrModelDescriptor?,
    voiceState: VoiceSessionState,
    clipboardItems: List<ClipboardItemEntity>,
    voiceItems: List<VoiceHistoryEntity>,
    typingItems: List<TypingHistoryEntity>,
    recentEmojis: List<String>,
    emojiCatalog: EmojiCatalogRepository,
    onKeyTap: (KeySpec) -> Unit,
    onLongPressChar: (String) -> Unit,
    onBackspaceRepeat: () -> Unit,
    onBackspaceWordDelete: () -> Unit,
    onSpacebarCursorMove: (Int) -> Unit,
    onMultiFingerGesture: (Int, GestureDirection) -> Unit,
    onSlotClick: (ToolbarSlot) -> Unit,
    onSuggestionClick: (String) -> Unit,
    onToggleForceToolbar: () -> Unit,
    onSelectPanel: (ActivePanel) -> Unit,
    onSelectMode: (KeyboardMode) -> Unit,
    onSelectTheme: (String) -> Unit,
    onChangeHeightPercent: (Int) -> Unit,
    onSelectPressEffect: (KeyPressEffect) -> Unit,
    onToggleIncognito: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenModelHub: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onSelectVoiceModel: (String) -> Unit,
    onToggleVad: () -> Unit,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onCancelVoice: () -> Unit,
    onClearVoice: () -> Unit,
    onInsertText: (String) -> Unit,
    onInsertEmoji: (String) -> Unit,
    onTogglePinClipboard: (Long, Boolean) -> Unit,
    onDeleteClipboard: (Long) -> Unit,
    onClearClipboard: () -> Unit,
    onDeleteVoiceHistory: (Long) -> Unit,
    onClearVoiceHistory: () -> Unit,
    onDeleteTypingHistory: (Long) -> Unit,
    onClearTypingHistory: () -> Unit,
    onMoveCursorLeft: (Boolean) -> Unit,
    onMoveCursorRight: (Boolean) -> Unit,
    onMoveCursorUp: () -> Unit,
    onMoveCursorDown: () -> Unit,
    onCursorStart: () -> Unit,
    onCursorEnd: () -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPaste: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onDismissKeyboard: () -> Unit,
) {
    val effectivePanel = if (uiState.activePanel == ActivePanel.HISTORY && !canShowHistoryUi) {
        ActivePanel.KEYBOARD
    } else {
        uiState.activePanel
    }

    val bgColor = Color(theme.backgroundColor)
    val fgColor = Color(theme.keyTextColor)
    val accentColor = Color(theme.accentColor)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor),
    ) {
        // Top Toolbar (visible on main keyboard)
        if (prefs.showToolbar && effectivePanel == ActivePanel.KEYBOARD) {
            KeyboardToolbar(
                slots = prefs.toolbarSlots,
                suggestions = if (prefs.predictiveText) uiState.suggestions else emptyList(),
                currentWord = uiState.currentWord,
                forceToolbarVisible = uiState.forceToolbarVisible,
                canShowHistoryUi = canShowHistoryUi,
                incognitoMode = prefs.incognitoMode,
                theme = theme,
                onSlotClick = onSlotClick,
                onSuggestionClick = onSuggestionClick,
                onToggleForceToolbar = onToggleForceToolbar,
            )
        }

        // Animated Active Panel Container
        AnimatedContent(
            targetState = effectivePanel,
            transitionSpec = {
                when (prefs.fxConfig.panelTransition) {
                    PanelTransitionStyle.INSTANT -> EnterTransition.None togetherWith ExitTransition.None
                    PanelTransitionStyle.CROSSFADE -> fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                    PanelTransitionStyle.SPRING_SCALE ->
                        (fadeIn(tween(160)) + scaleIn(initialScale = 0.94f, animationSpec = tween(160))) togetherWith
                            (fadeOut(tween(120)) + scaleOut(targetScale = 0.96f, animationSpec = tween(120)))
                    PanelTransitionStyle.SLIDE_UP ->
                        (slideInVertically(tween(170)) { it / 4 } + fadeIn(tween(140))) togetherWith
                            fadeOut(tween(110))
                }
            },
            label = "panel_transition",
        ) { panel ->
            when (panel) {
                ActivePanel.KEYBOARD -> {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        KeyboardSurface(
                            layout = languageLayout,
                            symbolLayout = symbolLayout,
                            theme = theme,
                            fxConfig = prefs.fxConfig,
                            shiftState = uiState.shiftState,
                            layerMode = uiState.layerMode,
                            keyboardMode = prefs.keyboardMode,
                            showNumberRow = prefs.showNumberRow,
                            showLongPressHints = prefs.showLongPressHints,
                            showKeyBordersOverride = prefs.showKeyBorders,
                            fontScale = prefs.fontScale,
                            heightPercent = prefs.keyboardHeightPercent,
                            transparencyPercent = prefs.transparencyPercent,
                            localeLabel = prefs.activeLocaleLabel,
                            imeActionLabel = uiState.imeActionLabel,
                            longPressDelayMs = prefs.longPressDelayMs,
                            multiFingerGesturesEnabled = prefs.gestureConfig.twoFingerEnabled || prefs.gestureConfig.threeFingerEnabled,
                            spacebarCursorSwipeEnabled = prefs.spacebarCursorSwipe,
                            backspaceSwipeWordDeleteEnabled = prefs.backspaceSwipeWordDelete,
                            onKeyTap = onKeyTap,
                            onLongPressChar = onLongPressChar,
                            onBackspaceRepeat = onBackspaceRepeat,
                            onBackspaceWordDelete = onBackspaceWordDelete,
                            onSpacebarCursorMove = onSpacebarCursorMove,
                            onMultiFingerGesture = onMultiFingerGesture,
                            onModeSwitchRequest = onSelectMode,
                        )
                    }
                }

                ActivePanel.VOICE -> {
                    VoiceOverlayPanel(
                        theme = theme,
                        visualizerStyle = prefs.fxConfig.voiceVisualizer,
                        voiceState = voiceState,
                        hasMicPermission = hasMicPermission,
                        downloadedModels = downloadedModels,
                        activeModel = activeModel,
                        vadAutoStop = prefs.vadAutoStop,
                        previewBeforeInsert = prefs.voicePreviewBeforeInsert,
                        onBackToKeyboard = {
                            onCancelVoice()
                            onSelectPanel(ActivePanel.KEYBOARD)
                        },
                        onRequestMicPermission = onRequestMicPermission,
                        onOpenModelHub = onOpenModelHub,
                        onSelectModel = onSelectVoiceModel,
                        onToggleVad = onToggleVad,
                        onStartListening = onStartVoice,
                        onStopAndTranscribe = onStopVoice,
                        onCancel = onCancelVoice,
                        onClear = onClearVoice,
                        onInsertPreview = { text ->
                            onInsertText(text)
                            onClearVoice()
                            onSelectPanel(ActivePanel.KEYBOARD)
                        },
                    )
                }

                ActivePanel.HISTORY -> {
                    HistoryPanel(
                        theme = theme,
                        clipboardItems = clipboardItems,
                        voiceItems = voiceItems,
                        typingItems = typingItems,
                        typingHistoryEnabled = prefs.typingHistoryEnabled,
                        incognitoMode = prefs.incognitoMode,
                        onBackToKeyboard = { onSelectPanel(ActivePanel.KEYBOARD) },
                        onInsertText = onInsertText,
                        onTogglePinClipboard = onTogglePinClipboard,
                        onDeleteClipboard = onDeleteClipboard,
                        onClearClipboard = onClearClipboard,
                        onDeleteVoice = onDeleteVoiceHistory,
                        onClearVoice = onClearVoiceHistory,
                        onDeleteTyping = onDeleteTypingHistory,
                        onClearTyping = onClearTypingHistory,
                        onToggleIncognito = onToggleIncognito,
                        languageLayout = languageLayout,
                        symbolLayout = symbolLayout,
                        fxConfig = prefs.fxConfig,
                    )
                }

                ActivePanel.EMOJI -> {
                    EmojiPanel(
                        theme = theme,
                        catalog = emojiCatalog,
                        recentEmojis = recentEmojis,
                        onBackToKeyboard = { onSelectPanel(ActivePanel.KEYBOARD) },
                        onInsertEmoji = onInsertEmoji,
                        onBackspace = onBackspaceRepeat,
                        languageLayout = languageLayout,
                        symbolLayout = symbolLayout,
                        fxConfig = prefs.fxConfig,
                    )
                }

                ActivePanel.TEXT_EDIT -> {
                    TextEditPanel(
                        theme = theme,
                        onBackToKeyboard = { onSelectPanel(ActivePanel.KEYBOARD) },
                        onMoveLeft = onMoveCursorLeft,
                        onMoveRight = onMoveCursorRight,
                        onMoveUp = onMoveCursorUp,
                        onMoveDown = onMoveCursorDown,
                        onCursorStart = onCursorStart,
                        onCursorEnd = onCursorEnd,
                        onSelectAll = onSelectAll,
                        onCopy = onCopy,
                        onCut = onCut,
                        onPaste = onPaste,
                        onUndo = onUndo,
                        onRedo = onRedo,
                        onBackspace = onBackspaceRepeat,
                    )
                }

                ActivePanel.OVERFLOW -> {
                    OverflowDrawerPanel(
                        theme = theme,
                        currentMode = prefs.keyboardMode,
                        currentHeightPercent = prefs.keyboardHeightPercent,
                        currentPressEffect = prefs.fxConfig.pressEffect,
                        incognitoMode = prefs.incognitoMode,
                        allThemes = allThemes,
                        onBackToKeyboard = { onSelectPanel(ActivePanel.KEYBOARD) },
                        onSelectMode = {
                            onSelectMode(it)
                            onSelectPanel(ActivePanel.KEYBOARD)
                        },
                        onOpenTextEdit = { onSelectPanel(ActivePanel.TEXT_EDIT) },
                        onSelectTheme = onSelectTheme,
                        onOpenVoicePanel = { onSelectPanel(ActivePanel.VOICE) },
                        onChangeHeightPercent = onChangeHeightPercent,
                        onSelectPressEffect = onSelectPressEffect,
                        onToggleIncognito = onToggleIncognito,
                        onOpenSettings = onOpenSettings,
                    )
                }
            }
        }

        // Samsung-style Bottom Utility Strip (Dedicated Local Mic Left, Dismiss Chevron Right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(bgColor)
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val micActive = effectivePanel == ActivePanel.VOICE || voiceState.status == VoiceSessionStatus.LISTENING
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .pointerInput(prefs.voiceTriggerMode, effectivePanel, voiceState.status) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val downMs = System.nanoTime() / 1_000_000L
                            val wasListening = voiceState.status == VoiceSessionStatus.LISTENING
                            val wasVoicePanel = effectivePanel == ActivePanel.VOICE
                            when (prefs.voiceTriggerMode) {
                                VoiceTriggerMode.HOLD -> {
                                    onSelectPanel(ActivePanel.VOICE)
                                    onStartVoice()
                                    waitForUpOrCancellation()
                                    onStopVoice()
                                }
                                VoiceTriggerMode.TAP -> {
                                    val up = waitForUpOrCancellation()
                                    if (up != null) {
                                        if (wasVoicePanel) {
                                            if (wasListening) onStopVoice()
                                            else onSelectPanel(ActivePanel.KEYBOARD)
                                        } else {
                                            onSelectPanel(ActivePanel.VOICE)
                                            onStartVoice()
                                        }
                                    }
                                }
                                VoiceTriggerMode.BOTH -> {
                                    if (!wasListening) {
                                        onSelectPanel(ActivePanel.VOICE)
                                        onStartVoice()
                                    }
                                    waitForUpOrCancellation()
                                    val heldMs = (System.nanoTime() / 1_000_000L) - downMs
                                    if (wasListening || heldMs >= 350L) {
                                        onStopVoice()
                                    }
                                }
                            }
                        }
                    },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Local Voice Input",
                    tint = if (micActive) accentColor else fgColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp),
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismissKeyboard),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Dismiss keyboard",
                    tint = fgColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        if (prefs.bottomMarginDp > 0) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(prefs.bottomMarginDp.dp)
                    .background(bgColor)
            )
        }
    }
}
