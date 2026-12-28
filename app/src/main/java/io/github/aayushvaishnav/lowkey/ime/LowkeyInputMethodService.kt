package io.github.aayushvaishnav.lowkey.ime

import android.content.ClipboardManager
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.aayushvaishnav.lowkey.LowkeyApp
import io.github.aayushvaishnav.lowkey.app.MainActivity
import io.github.aayushvaishnav.lowkey.asr.AsrModelCatalog
import io.github.aayushvaishnav.lowkey.asr.AsrModelDescriptor
import io.github.aayushvaishnav.lowkey.asr.VoiceSessionState
import io.github.aayushvaishnav.lowkey.core.db.ClipboardItemEntity
import io.github.aayushvaishnav.lowkey.core.db.TextShortcutEntity
import io.github.aayushvaishnav.lowkey.core.db.TypingHistoryEntity
import io.github.aayushvaishnav.lowkey.core.db.VoiceHistoryEntity
import io.github.aayushvaishnav.lowkey.core.gesture.GestureAction
import io.github.aayushvaishnav.lowkey.core.gesture.GestureDirection
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.layout.KeyActionType
import io.github.aayushvaishnav.lowkey.core.layout.KeySpec
import io.github.aayushvaishnav.lowkey.core.layout.LayoutCategory
import io.github.aayushvaishnav.lowkey.core.prefs.ToolbarSlot
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import io.github.aayushvaishnav.lowkey.core.theme.BuiltInThemes
import io.github.aayushvaishnav.lowkey.ime.ui.KeyboardRoot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 100% local, zero-telemetry Android Input Method Service for Lowkey.
 *
 * Architectural guarantees:
 * - Zero networking imports or calls inside the `ime` package.
 * - Safe before first unlock (Direct Boot): falls back to compiled-in defaults without
 *   touching credential-encrypted Room/DataStore until UserManager.isUserUnlocked() is true.
 * - Re-checks DeviceLockState in onStartInputView(); hides History/Clipboard while locked.
 * - Sensitive clips (EXTRA_IS_SENSITIVE), password fields (class+variation masked),
 *   IME_FLAG_NO_PERSONALIZED_LEARNING, and Incognito mode are strictly never logged.
 */
class LowkeyInputMethodService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val viewModelStore: ViewModelStore = ViewModelStore()
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val stateEngine = KeyboardStateEngine()
    private lateinit var inputController: InputController

    private val prefsFlow = MutableStateFlow(UserPreferences.DEFAULT)
    private val clipboardItemsFlow = MutableStateFlow<List<ClipboardItemEntity>>(emptyList())
    private val voiceItemsFlow = MutableStateFlow<List<VoiceHistoryEntity>>(emptyList())
    private val typingItemsFlow = MutableStateFlow<List<TypingHistoryEntity>>(emptyList())
    private val shortcutsFlow = MutableStateFlow<List<TextShortcutEntity>>(emptyList())
    private val recentEmojisFlow = MutableStateFlow<List<String>>(emptyList())
    private val downloadedModelsFlow = MutableStateFlow<List<AsrModelDescriptor>>(emptyList())
    private val hasMicPermissionState = mutableStateOf(false)

    private var storageCollectorJob: Job? = null
    private var clipboardListenerRegistered = false
    private var clipboardManager: ClipboardManager? = null
    private var lastEditorFieldId: Int = -1
    private var lastEditorPackage: String? = null

    private val app: LowkeyApp get() = application as LowkeyApp

    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener {
        handleSystemClipboardChanged()
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        inputController = InputController(
            stateEngine = stateEngine,
            inputConnectionProvider = { currentInputConnection },
            editorInfoProvider = { currentInputEditorInfo },
            onWordCommitted = { word -> handleWordCommitted(word) },
            onSentenceCommitted = { sentence, pkg -> handleSentenceCommitted(sentence, pkg) },
            onTextMutated = { refreshAutoShiftAfterMutation() },
        )

        clipboardManager = getSystemService(ClipboardManager::class.java)
        registerClipboardListener()

        serviceScope.launch {
            app.deviceLockState.state.collectLatest { snap ->
                if (snap.isStorageAccessible) {
                    attachUnlockedStorageCollectors()
                } else {
                    storageCollectorJob?.cancel()
                    prefsFlow.value = UserPreferences.DEFAULT
                    clipboardItemsFlow.value = emptyList()
                    voiceItemsFlow.value = emptyList()
                    typingItemsFlow.value = emptyList()
                    shortcutsFlow.value = emptyList()
                    downloadedModelsFlow.value = emptyList()
                }
                if (!PrivacyGuard.canShowHistoryUi(snap) && stateEngine.uiState.value.activePanel == ActivePanel.HISTORY) {
                    stateEngine.setActivePanel(ActivePanel.KEYBOARD)
                }
            }
        }

        // Reactive prediction updates whenever currentWord changes
        serviceScope.launch {
            stateEngine.uiState.collectLatest { ui ->
                refreshPredictions(ui.currentWord)
            }
        }
    }

    override fun onCreateInputView(): View {
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val uiState by stateEngine.uiState.collectAsState()
                val prefs by prefsFlow.collectAsState()
                val lockSnapshot by app.deviceLockState.state.collectAsState()
                val clipboardItems by clipboardItemsFlow.collectAsState()
                val voiceItems by voiceItemsFlow.collectAsState()
                val typingItems by typingItemsFlow.collectAsState()
                val recentEmojis by recentEmojisFlow.collectAsState()
                val downloadedModels by downloadedModelsFlow.collectAsState()

                val emptyVoiceFlow = remember { MutableStateFlow(VoiceSessionState()) }
                val emptyThemesFlow = remember { MutableStateFlow(emptyList<io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec>()) }
                val emptyLayoutsFlow = remember { MutableStateFlow(emptyList<io.github.aayushvaishnav.lowkey.core.layout.KeyboardLayoutSpec>()) }

                val voiceState by (app.voiceSessionControllerOrNull?.state ?: emptyVoiceFlow)
                    .collectAsState()

                val userThemes by (app.userThemeRepositoryOrNull?.userThemes ?: emptyThemesFlow)
                    .collectAsState()
                val userLayouts by (app.userLayoutRepositoryOrNull?.userLayouts ?: emptyLayoutsFlow)
                    .collectAsState()

                val allThemes = userThemes + BuiltInThemes.ALL
                val activeTheme = if (lockSnapshot.isStorageAccessible) {
                    userThemes.firstOrNull { it.id == prefs.activeThemeId }
                        ?: BuiltInThemes.byId(prefs.activeThemeId)
                } else {
                    BuiltInThemes.OLED_DARK
                }

                val languageLayout = if (lockSnapshot.isStorageAccessible) {
                    userLayouts.firstOrNull { it.id == prefs.activeLayoutId && it.category == LayoutCategory.LANGUAGE }
                        ?: BuiltInLayouts.languageById(prefs.activeLayoutId)
                } else {
                    BuiltInLayouts.EN_SIMPLE
                }

                val symbolLayout = if (lockSnapshot.isStorageAccessible) {
                    userLayouts.firstOrNull { it.id == prefs.activeSymbolLayoutId && it.category == LayoutCategory.SYMBOL }
                        ?: BuiltInLayouts.symbolById(prefs.activeSymbolLayoutId)
                } else {
                    BuiltInLayouts.SYM_SIMPLE
                }

                val activeModel = downloadedModels.firstOrNull { it.id == prefs.activeAsrModelId }
                    ?: downloadedModels.firstOrNull()

                val isLightThemeBg = io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec
                    .relativeLuminance(activeTheme.backgroundColor) > 0.5
                LaunchedEffect(isLightThemeBg) {
                    window?.window?.let { win ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            win.isNavigationBarContrastEnforced = false
                        }
                        WindowInsetsControllerCompat(win, win.decorView)
                            .isAppearanceLightNavigationBars = isLightThemeBg
                    }
                }

                KeyboardRoot(
                    uiState = uiState,
                    prefs = prefs,
                    theme = activeTheme,
                    allThemes = allThemes,
                    languageLayout = languageLayout,
                    symbolLayout = symbolLayout,
                    canShowHistoryUi = PrivacyGuard.canShowHistoryUi(lockSnapshot),
                    hasMicPermission = hasMicPermissionState.value,
                    downloadedModels = downloadedModels,
                    activeModel = activeModel,
                    voiceState = voiceState,
                    clipboardItems = clipboardItems,
                    voiceItems = voiceItems,
                    typingItems = typingItems,
                    recentEmojis = recentEmojis,
                    emojiCatalog = app.emojiCatalog,
                    onKeyTap = { key -> handleKeyTap(key) },
                    onLongPressChar = { ch ->
                        triggerKeyFeedback()
                        inputController.commitCharacter(ch, prefs.doubleSpacePeriod, prefs.autoSpacing)
                    },
                    onBackspaceRepeat = {
                        triggerKeyFeedback()
                        inputController.backspace()
                    },
                    onBackspaceWordDelete = {
                        triggerKeyFeedback()
                        inputController.deleteWordBeforeCursor()
                    },
                    onSpacebarCursorMove = { delta ->
                        inputController.moveCursorHorizontal(delta, extendSelection = false)
                    },
                    onMultiFingerGesture = { fingers, dir -> handleMultiFingerGesture(fingers, dir) },
                    onSlotClick = { slot -> handleToolbarSlot(slot) },
                    onSuggestionClick = { suggestion ->
                        triggerKeyFeedback()
                        inputController.replaceCurrentWordWithSuggestion(suggestion, addSpace = prefs.autoSpacing)
                    },
                    onToggleForceToolbar = {
                        stateEngine.setForceToolbarVisible(!uiState.forceToolbarVisible)
                    },
                    onSelectPanel = { panel ->
                        if (panel == ActivePanel.HISTORY && !PrivacyGuard.canShowHistoryUi(lockSnapshot)) return@KeyboardRoot
                        switchPanel(panel)
                    },
                    onSelectMode = { mode ->
                        serviceScope.launch { app.preferencesRepositoryOrNull?.setKeyboardMode(mode) }
                    },
                    onSelectTheme = { themeId ->
                        serviceScope.launch { app.preferencesRepositoryOrNull?.setActiveThemeId(themeId) }
                    },
                    onChangeHeightPercent = { pct ->
                        serviceScope.launch { app.preferencesRepositoryOrNull?.setHeightPercent(pct) }
                    },
                    onSelectPressEffect = { fx ->
                        serviceScope.launch {
                            app.preferencesRepositoryOrNull?.updateFxConfig { it.copy(pressEffect = fx) }
                        }
                    },
                    onToggleIncognito = {
                        serviceScope.launch { app.preferencesRepositoryOrNull?.setIncognitoMode(!prefs.incognitoMode) }
                    },
                    onOpenSettings = { openCompanionApp("settings") },
                    onOpenModelHub = { openCompanionApp("voice") },
                    onRequestMicPermission = { MicPermissionActivity.launchFromService(this@LowkeyInputMethodService) },
                    onSelectVoiceModel = { modelId ->
                        serviceScope.launch { app.preferencesRepositoryOrNull?.setActiveAsrModelId(modelId) }
                    },
                    onToggleVad = {
                        serviceScope.launch { app.preferencesRepositoryOrNull?.setVadAutoStop(!prefs.vadAutoStop) }
                    },
                    onStartVoice = { startVoiceDictation() },
                    onStopVoice = { app.voiceSessionControllerOrNull?.stopAndTranscribe() },
                    onCancelVoice = { app.voiceSessionControllerOrNull?.stopAndCancel() },
                    onClearVoice = { app.voiceSessionControllerOrNull?.clearTranscript() },
                    onInsertText = { text ->
                        triggerKeyFeedback()
                        inputController.commitTextDirect(text, appendTrailingSpace = false)
                    },
                    onInsertEmoji = { emoji ->
                        triggerKeyFeedback()
                        inputController.commitTextDirect(emoji, appendTrailingSpace = false)
                        serviceScope.launch {
                            if (PrivacyGuard.canShowHistoryUi(lockSnapshot) && !prefs.incognitoMode) {
                                app.historyRepositoryOrNull?.recordRecentEmoji(emoji)
                            }
                        }
                    },
                    onTogglePinClipboard = { id, pinned ->
                        serviceScope.launch { app.historyRepositoryOrNull?.setClipboardPinned(id, pinned) }
                    },
                    onDeleteClipboard = { id ->
                        serviceScope.launch { app.historyRepositoryOrNull?.deleteClipboardItem(id) }
                    },
                    onClearClipboard = {
                        serviceScope.launch { app.historyRepositoryOrNull?.clearUnpinnedClipboard() }
                    },
                    onDeleteVoiceHistory = { id ->
                        serviceScope.launch { app.historyRepositoryOrNull?.deleteVoiceItem(id) }
                    },
                    onClearVoiceHistory = {
                        serviceScope.launch { app.historyRepositoryOrNull?.clearVoiceHistory() }
                    },
                    onDeleteTypingHistory = { id ->
                        serviceScope.launch { app.historyRepositoryOrNull?.deleteTypingItem(id) }
                    },
                    onClearTypingHistory = {
                        serviceScope.launch { app.historyRepositoryOrNull?.clearTypingHistory() }
                    },
                    onMoveCursorLeft = { sel -> inputController.moveCursorHorizontal(-1, sel) },
                    onMoveCursorRight = { sel -> inputController.moveCursorHorizontal(1, sel) },
                    onMoveCursorUp = { inputController.moveCursorVertical(up = true) },
                    onMoveCursorDown = { inputController.moveCursorVertical(up = false) },
                    onCursorStart = { inputController.moveCursorToStart() },
                    onCursorEnd = { inputController.moveCursorToEnd() },
                    onSelectAll = { inputController.selectAll() },
                    onCopy = { inputController.copy() },
                    onCut = { inputController.cut() },
                    onPaste = { inputController.paste() },
                    onUndo = { inputController.undo() },
                    onRedo = { inputController.redo() },
                )
            }
        }

        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        return composeView
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        // Re-check device lock state and mic permission every time keyboard opens
        app.deviceLockState.refresh()
        hasMicPermissionState.value = MicPermissionActivity.hasMicPermission(this)
        if (app.deviceLockState.state.value.isStorageAccessible) {
            refreshDownloadedModelsFromDisk()
        }

        // Clear undo/redo when switching to a different field or editor
        val editorChanged = !restarting ||
            info?.fieldId != lastEditorFieldId ||
            info?.packageName != lastEditorPackage
        if (editorChanged) {
            stateEngine.clearUndoRedo()
            lastEditorFieldId = info?.fieldId ?: -1
            lastEditorPackage = info?.packageName
        }

        val inputType = info?.inputType ?: InputType.TYPE_CLASS_TEXT
        val isPassword = PrivacyGuard.isPassword(inputType)
        val actionLabel = resolveImeActionLabel(info?.imeOptions ?: 0)
        val shouldAutoShift = prefsFlow.value.autoCapitalize &&
            !isPassword &&
            shouldAutoCapitalize(info)

        stateEngine.updateFieldMeta(
            imeActionLabel = actionLabel,
            isPasswordField = isPassword,
            shouldAutoShift = shouldAutoShift,
        )
        // Always open on the main keyboard when starting a fresh input session or when locked
        if (!restarting || editorChanged || !PrivacyGuard.canShowHistoryUi(app.deviceLockState.state.value)) {
            switchPanel(ActivePanel.KEYBOARD)
        }
        inputController.refreshWordState()
    }

    override fun onWindowShown() {
        super.onWindowShown()
        app.deviceLockState.refresh()
        hasMicPermissionState.value = MicPermissionActivity.hasMicPermission(this)
        if (app.deviceLockState.state.value.isStorageAccessible) {
            refreshDownloadedModelsFromDisk()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        app.voiceSessionControllerOrNull?.stopAndCancel()
        inputController.onFinishInput()
        stateEngine.clearUndoRedo()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    override fun onDestroy() {
        unregisterClipboardListener()
        app.voiceSessionControllerOrNull?.stopAndCancel()
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
        super.onDestroy()
    }

    private fun attachUnlockedStorageCollectors() {
        storageCollectorJob?.cancel()
        val prefsRepo = app.preferencesRepositoryOrNull ?: return
        val historyRepo = app.historyRepositoryOrNull ?: return

        refreshDownloadedModelsFromDisk()

        storageCollectorJob = serviceScope.launch {
            launch { prefsRepo.preferencesFlow.collectLatest { prefsFlow.value = it } }
            launch { historyRepo.observeClipboard().collectLatest { clipboardItemsFlow.value = it } }
            launch { historyRepo.observeVoiceHistory().collectLatest { voiceItemsFlow.value = it } }
            launch { historyRepo.observeTypingHistory().collectLatest { typingItemsFlow.value = it } }
            launch { historyRepo.observeShortcuts().collectLatest { shortcutsFlow.value = it } }
            launch {
                historyRepo.observeRecentEmojis(48).collectLatest { list ->
                    recentEmojisFlow.value = list.map { it.emoji }
                }
            }
        }
    }

    private fun refreshDownloadedModelsFromDisk() {
        downloadedModelsFlow.value = AsrModelCatalog.listReadyModelsOnDisk(filesDir)
    }

    private fun handleKeyTap(key: KeySpec) {
        triggerKeyFeedback()
        val prefs = prefsFlow.value
        when (key.action) {
            KeyActionType.CHARACTER, KeyActionType.COMMA, KeyActionType.PERIOD -> {
                inputController.commitCharacter(key.output, prefs.doubleSpacePeriod, prefs.autoSpacing)
            }
            KeyActionType.SPACE -> {
                inputController.commitCharacter(" ", prefs.doubleSpacePeriod, prefs.autoSpacing)
            }
            KeyActionType.TAB -> {
                inputController.commitTextDirect("\t", appendTrailingSpace = false)
            }
            KeyActionType.SHIFT -> stateEngine.onShiftTap()
            KeyActionType.BACKSPACE -> inputController.backspace()
            KeyActionType.SYMBOLS -> stateEngine.toggleSymbolsLayer()
            KeyActionType.SYMBOLS_PAGE_2 -> stateEngine.toggleSymbolSecondPage()
            KeyActionType.ENTER -> inputController.enterOrImeAction()
            KeyActionType.VOICE -> {
                switchPanel(ActivePanel.VOICE)
                startVoiceDictation()
            }
            KeyActionType.EMOJI -> togglePanelSafe(ActivePanel.EMOJI)
            KeyActionType.CLIPBOARD -> {
                if (PrivacyGuard.canShowHistoryUi(app.deviceLockState.state.value)) {
                    togglePanelSafe(ActivePanel.HISTORY)
                }
            }
            KeyActionType.UNDO -> inputController.undo()
            KeyActionType.REDO -> inputController.redo()
            KeyActionType.ARROW_LEFT -> inputController.moveCursorHorizontal(-1)
            KeyActionType.ARROW_RIGHT -> inputController.moveCursorHorizontal(1)
            KeyActionType.ARROW_UP -> inputController.moveCursorVertical(up = true)
            KeyActionType.ARROW_DOWN -> inputController.moveCursorVertical(up = false)
            KeyActionType.DISMISS -> requestHideSelf(0)
            KeyActionType.LANGUAGE -> {
                val next = if (prefs.activeLocaleLabel.contains("India")) "English (US)" else "English (India)"
                serviceScope.launch { app.preferencesRepositoryOrNull?.setActiveLocaleLabel(next) }
            }
        }
    }

    private fun handleToolbarSlot(slot: ToolbarSlot) {
        triggerKeyFeedback()
        val lock = app.deviceLockState.state.value
        when (slot) {
            ToolbarSlot.VOICE -> {
                togglePanelSafe(ActivePanel.VOICE)
                if (stateEngine.uiState.value.activePanel == ActivePanel.VOICE) {
                    startVoiceDictation()
                }
            }
            ToolbarSlot.EMOJI -> togglePanelSafe(ActivePanel.EMOJI)
            ToolbarSlot.TOOLS -> togglePanelSafe(ActivePanel.TEXT_EDIT)
            ToolbarSlot.CLIPBOARD -> {
                if (PrivacyGuard.canShowHistoryUi(lock)) {
                    togglePanelSafe(ActivePanel.HISTORY)
                }
            }
            ToolbarSlot.SETTINGS -> openCompanionApp("settings")
            ToolbarSlot.OVERFLOW -> togglePanelSafe(ActivePanel.OVERFLOW)
            ToolbarSlot.TEXT_EDIT -> togglePanelSafe(ActivePanel.TEXT_EDIT)
            ToolbarSlot.THEMES -> openCompanionApp("studio")
            ToolbarSlot.INCOGNITO -> {
                serviceScope.launch {
                    app.preferencesRepositoryOrNull?.setIncognitoMode(!prefsFlow.value.incognitoMode)
                }
            }
        }
    }

    private fun switchPanel(panel: ActivePanel) {
        val previous = stateEngine.uiState.value.activePanel
        if (previous == ActivePanel.VOICE && panel != ActivePanel.VOICE) {
            app.voiceSessionControllerOrNull?.stopAndCancel()
        }
        stateEngine.setActivePanel(panel)
    }

    private fun togglePanelSafe(panel: ActivePanel) {
        val next = if (stateEngine.uiState.value.activePanel == panel) ActivePanel.KEYBOARD else panel
        switchPanel(next)
    }

    private fun refreshAutoShiftAfterMutation() {
        val info = currentInputEditorInfo ?: return
        val isPassword = PrivacyGuard.isPassword(info.inputType)
        val shouldAutoShift = prefsFlow.value.autoCapitalize && !isPassword && shouldAutoCapitalize(info)
        stateEngine.applyAutoShift(shouldAutoShift)
    }

    private fun handleMultiFingerGesture(fingerCount: Int, direction: GestureDirection) {
        val action = prefsFlow.value.gestureConfig.resolveAction(fingerCount, direction)
        if (action == GestureAction.NONE) return
        triggerKeyFeedback()
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.UNDO -> inputController.undo()
            GestureAction.REDO -> inputController.redo()
            GestureAction.SELECT_ALL -> inputController.selectAll()
            GestureAction.COPY -> inputController.copy()
            GestureAction.CUT -> inputController.cut()
            GestureAction.PASTE -> inputController.paste()
            GestureAction.START_VOICE -> {
                switchPanel(ActivePanel.VOICE)
                startVoiceDictation()
            }
            GestureAction.OPEN_CLIPBOARD -> {
                if (PrivacyGuard.canShowHistoryUi(app.deviceLockState.state.value)) {
                    switchPanel(ActivePanel.HISTORY)
                }
            }
            GestureAction.DELETE_WORD -> inputController.deleteWordBeforeCursor()
            GestureAction.CURSOR_START -> inputController.moveCursorToStart()
            GestureAction.CURSOR_END -> inputController.moveCursorToEnd()
            GestureAction.SWITCH_LAYOUT -> stateEngine.toggleSymbolsLayer()
            GestureAction.TOGGLE_INCOGNITO -> {
                serviceScope.launch {
                    app.preferencesRepositoryOrNull?.setIncognitoMode(!prefsFlow.value.incognitoMode)
                }
            }
        }
    }

    private fun startVoiceDictation() {
        hasMicPermissionState.value = MicPermissionActivity.hasMicPermission(this)
        if (!hasMicPermissionState.value) {
            MicPermissionActivity.launchFromService(this)
            return
        }
        val lock = app.deviceLockState.state.value
        if (!lock.isStorageAccessible) return

        refreshDownloadedModelsFromDisk()
        val prefs = prefsFlow.value
        val ready = downloadedModelsFlow.value
        val model = ready.firstOrNull { it.id == prefs.activeAsrModelId } ?: ready.firstOrNull() ?: return
        val controller = app.voiceSessionControllerOrNull ?: return
        val startPrivacyCtx = currentPrivacyContext()

        controller.startSession(
            scope = serviceScope,
            descriptor = model,
            prefs = prefs,
            onFinal = { transcript, modelId, durationMs, inferenceMs ->
                val livePrefs = prefsFlow.value
                if (!livePrefs.voicePreviewBeforeInsert) {
                    inputController.commitTextDirect(transcript, appendTrailingSpace = livePrefs.voiceAutoSpace)
                }
                val allowSave = PrivacyGuard.canRecordVoice(startPrivacyCtx, livePrefs.voiceHistoryEnabled) &&
                    PrivacyGuard.canRecordVoice(currentPrivacyContext(), livePrefs.voiceHistoryEnabled)
                if (allowSave) {
                    serviceScope.launch {
                        app.historyRepositoryOrNull?.recordVoiceTranscript(
                            transcript = transcript,
                            modelId = modelId,
                            durationMs = durationMs,
                            inferenceMs = inferenceMs,
                            allowRecording = true,
                        )
                    }
                }
            },
        )
    }

    private fun currentPrivacyContext(): PrivacyContext {
        val info = currentInputEditorInfo
        return PrivacyContext(
            inputType = info?.inputType ?: InputType.TYPE_CLASS_TEXT,
            imeOptions = info?.imeOptions ?: 0,
            incognitoMode = prefsFlow.value.incognitoMode,
            lockSnapshot = app.deviceLockState.state.value,
        )
    }

    private fun handleWordCommitted(word: String) {
        val ctx = currentPrivacyContext()
        if (!PrivacyGuard.canLearnWord(ctx)) return
        serviceScope.launch {
            app.historyRepositoryOrNull?.learnPersonalWord(word, allowLearning = true)
        }
    }

    private fun handleSentenceCommitted(sentence: String, packageName: String?) {
        val ctx = currentPrivacyContext()
        val allow = PrivacyGuard.canRecordTyping(ctx, prefsFlow.value.typingHistoryEnabled)
        if (!allow) return
        serviceScope.launch {
            app.historyRepositoryOrNull?.recordTypingEntry(sentence, packageName, allowRecording = true)
        }
    }

    private fun handleSystemClipboardChanged() {
        val cm = clipboardManager ?: return
        val clip = runCatching { cm.primaryClip }.getOrNull() ?: return
        if (clip.itemCount == 0) return

        val lock = app.deviceLockState.state.value
        val prefs = prefsFlow.value
        val isSensitive = PrivacyGuard.isSensitiveClip(clip.description)
        val allowed = PrivacyGuard.canRecordClipboard(
            isSensitiveClip = isSensitive,
            incognitoMode = prefs.incognitoMode,
            lockSnapshot = lock,
            clipboardHistoryEnabled = prefs.clipboardHistoryEnabled,
        )
        if (!allowed) return

        val item = clip.getItemAt(0)
        val text = item.coerceToText(this)?.toString()?.takeIf { it.isNotBlank() }
        val uri = item.uri?.toString()
        if (text == null && uri == null) return

        serviceScope.launch {
            app.historyRepositoryOrNull?.recordClipboard(
                text = text,
                imageUri = uri,
                allowRecording = true,
                maxItems = prefs.clipboardMaxItems,
                expireHours = prefs.clipboardExpireHours,
            )
        }
    }

    private suspend fun refreshPredictions(currentWord: String) {
        val prefs = prefsFlow.value
        if (!prefs.predictiveText || currentWord.isBlank()) {
            stateEngine.updateSuggestions(emptyList())
            return
        }
        val ctx = currentPrivacyContext()
        val personal = if (PrivacyGuard.canLearnWord(ctx)) {
            app.historyRepositoryOrNull?.queryPersonalWords(currentWord, limit = 5).orEmpty()
        } else {
            emptyList()
        }
        val suggestions = app.predictionEngine.suggest(
            currentWord = currentWord,
            privacyContext = ctx,
            shortcuts = if (PrivacyGuard.canLearnWord(ctx)) shortcutsFlow.value else emptyList(),
            personalWords = personal,
            includeEmoji = prefs.emojiSuggestions,
            limit = 3,
        )
        stateEngine.updateSuggestions(suggestions)
    }

    private fun triggerKeyFeedback() {
        val prefs = prefsFlow.value
        if (prefs.vibrateOnKeypress) {
            runCatching {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    getSystemService(Vibrator::class.java)
                }
                val durationMs = (8 + (prefs.vibrationStrength * 0.25f)).toLong().coerceIn(8L, 35L)
                val amp = (prefs.vibrationStrength * 2.55f).toInt().coerceIn(1, 255)
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, amp))
            }
        }
        if (prefs.soundOnKeypress) {
            runCatching {
                val am = getSystemService(AudioManager::class.java)
                am?.playSoundEffect(AudioManager.FX_KEY_CLICK, prefs.soundVolume)
            }
        }
    }

    private fun registerClipboardListener() {
        if (clipboardListenerRegistered) return
        runCatching {
            clipboardManager?.addPrimaryClipChangedListener(clipboardListener)
            clipboardListenerRegistered = true
        }
    }

    private fun unregisterClipboardListener() {
        if (!clipboardListenerRegistered) return
        runCatching { clipboardManager?.removePrimaryClipChangedListener(clipboardListener) }
        clipboardListenerRegistered = false
    }

    private fun openCompanionApp(startTab: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_START_TAB, startTab)
        }
        runCatching { startActivity(intent) }
    }

    private fun shouldAutoCapitalize(info: EditorInfo?): Boolean {
        if (info == null || info.inputType == InputType.TYPE_NULL) return false
        val ic = currentInputConnection ?: return false
        val capsMode = runCatching { ic.getCursorCapsMode(info.inputType) }.getOrDefault(0)
        return capsMode != 0
    }

    private fun resolveImeActionLabel(imeOptions: Int): String {
        if ((imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return "↵"
        return when (imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_PREVIOUS -> "Prev"
            EditorInfo.IME_ACTION_DONE -> "Done"
            else -> "↵"
        }
    }
}
