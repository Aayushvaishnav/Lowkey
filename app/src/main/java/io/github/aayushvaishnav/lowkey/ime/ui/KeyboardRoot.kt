package io.github.aayushvaishnav.lowkey.ime.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.aayushvaishnav.lowkey.asr.AsrModelDescriptor
import io.github.aayushvaishnav.lowkey.asr.VoiceSessionState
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
) {
    val effectivePanel = if (uiState.activePanel == ActivePanel.HISTORY && !canShowHistoryUi) {
        ActivePanel.KEYBOARD
    } else {
        uiState.activePanel
    }

    val bgColor = Color(theme.backgroundColor)
    val rowCount = if (prefs.showNumberRow) 5 else 4
    val baseRowH = 46f * (prefs.keyboardHeightPercent.coerceIn(75, 130) / 100f)
    val toolbarH = if (prefs.showToolbar) 44f else 0f
    // Keep all IME panels at the exact same height as Toolbar + KeyboardSurface so switching
    // panels never snaps or resizes the Android IME window vertically.
    val unifiedPanelHeightDp = (rowCount * baseRowH + (rowCount - 1) * 5f + 10f + toolbarH).dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .navigationBarsPadding(),
    ) {
        // Animated Active Panel Container with real spring physics & steady window height
        AnimatedContent(
            targetState = effectivePanel,
            transitionSpec = {
                when (prefs.fxConfig.panelTransition) {
                    PanelTransitionStyle.INSTANT -> EnterTransition.None togetherWith ExitTransition.None
                    PanelTransitionStyle.CROSSFADE -> fadeIn(tween(150)) togetherWith fadeOut(tween(115))
                    PanelTransitionStyle.SPRING_SCALE ->
                        (fadeIn(tween(140)) + scaleIn(
                            initialScale = 0.93f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                        )) togetherWith (fadeOut(tween(100)) + scaleOut(
                            targetScale = 0.96f,
                            animationSpec = tween(100),
                        ))
                    PanelTransitionStyle.SLIDE_UP ->
                        (slideInVertically(
                            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
                        ) { it / 7 } + fadeIn(tween(140))) togetherWith
                            (slideOutVertically(tween(110)) { it / 12 } + fadeOut(tween(100)))
                }
            },
            label = "panel_transition",
        ) { panel ->
            when (panel) {
                ActivePanel.KEYBOARD -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (prefs.showToolbar) {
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
                        panelHeightDp = unifiedPanelHeightDp,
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
                        panelHeightDp = unifiedPanelHeightDp,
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
                        panelHeightDp = unifiedPanelHeightDp,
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
                        panelHeightDp = unifiedPanelHeightDp,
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
                        panelHeightDp = unifiedPanelHeightDp,
                    )
                }
            }
        }

        // Preserve bottom strip height (previously held the mic icon) so keys don't stick to the bottom edge
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(bgColor),
        )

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
