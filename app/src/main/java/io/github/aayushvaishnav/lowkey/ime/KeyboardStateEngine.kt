package io.github.aayushvaishnav.lowkey.ime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ShiftState {
    OFF,
    SHIFTED,
    CAPS_LOCK,
}

enum class LayerMode {
    LETTERS,
    SYMBOLS_1,
    SYMBOLS_2,
}

enum class ActivePanel {
    KEYBOARD,
    VOICE,
    HISTORY,
    EMOJI,
    TEXT_EDIT,
    OVERFLOW,
}

data class EditSnapshot(
    val inserted: String,
    val deleted: String,
)

data class KeyboardUiState(
    val shiftState: ShiftState = ShiftState.OFF,
    val layerMode: LayerMode = LayerMode.LETTERS,
    val activePanel: ActivePanel = ActivePanel.KEYBOARD,
    val currentWord: String = "",
    val suggestions: List<String> = emptyList(),
    val forceToolbarVisible: Boolean = false,
    val imeActionLabel: String = "↵",
    val isPasswordField: Boolean = false,
)

/**
 * Pure-Kotlin state machine for keyboard shift/caps, layers, panels,
 * double-space period, word deletion, and local undo/redo history.
 */
class KeyboardStateEngine(
    private val maxUndoDepth: Int = 50,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val _uiState = MutableStateFlow(KeyboardUiState())
    val uiState: StateFlow<KeyboardUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<EditSnapshot>()
    private val redoStack = ArrayDeque<EditSnapshot>()

    private var lastShiftTapMs: Long = 0L
    private var lastSpaceTapMs: Long = 0L

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun onShiftTap() {
        val now = clock()
        val current = _uiState.value.shiftState
        val next = when (current) {
            ShiftState.OFF -> ShiftState.SHIFTED
            ShiftState.SHIFTED -> {
                if (now - lastShiftTapMs <= 350L) ShiftState.CAPS_LOCK else ShiftState.OFF
            }
            ShiftState.CAPS_LOCK -> ShiftState.OFF
        }
        lastShiftTapMs = now
        _uiState.value = _uiState.value.copy(shiftState = next)
    }

    fun setShiftState(state: ShiftState) {
        _uiState.value = _uiState.value.copy(shiftState = state)
    }

    fun toggleSymbolsLayer() {
        val current = _uiState.value.layerMode
        val next = if (current == LayerMode.LETTERS) LayerMode.SYMBOLS_1 else LayerMode.LETTERS
        _uiState.value = _uiState.value.copy(layerMode = next)
    }

    fun toggleSymbolSecondPage() {
        val current = _uiState.value.layerMode
        val next = if (current == LayerMode.SYMBOLS_1) LayerMode.SYMBOLS_2 else LayerMode.SYMBOLS_1
        _uiState.value = _uiState.value.copy(layerMode = next)
    }

    fun setActivePanel(panel: ActivePanel) {
        _uiState.value = _uiState.value.copy(activePanel = panel)
    }

    fun togglePanel(panel: ActivePanel) {
        val next = if (_uiState.value.activePanel == panel) ActivePanel.KEYBOARD else panel
        _uiState.value = _uiState.value.copy(activePanel = next)
    }

    fun setForceToolbarVisible(force: Boolean) {
        _uiState.value = _uiState.value.copy(forceToolbarVisible = force)
    }

    fun updateFieldMeta(imeActionLabel: String, isPasswordField: Boolean, shouldAutoShift: Boolean) {
        val currentShift = _uiState.value.shiftState
        val shift = when {
            isPasswordField -> ShiftState.OFF
            shouldAutoShift && currentShift == ShiftState.OFF -> ShiftState.SHIFTED
            !shouldAutoShift && currentShift == ShiftState.SHIFTED -> ShiftState.OFF
            else -> currentShift
        }
        _uiState.value = _uiState.value.copy(
            imeActionLabel = imeActionLabel,
            isPasswordField = isPasswordField,
            shiftState = shift,
        )
    }

    fun applyAutoShift(shouldAutoShift: Boolean) {
        val current = _uiState.value
        if (current.isPasswordField) {
            if (current.shiftState != ShiftState.OFF) {
                _uiState.value = current.copy(shiftState = ShiftState.OFF)
            }
            return
        }
        if (shouldAutoShift && current.shiftState == ShiftState.OFF) {
            _uiState.value = current.copy(shiftState = ShiftState.SHIFTED)
        }
    }

    fun updateCurrentWord(word: String) {
        _uiState.value = _uiState.value.copy(
            currentWord = word,
            forceToolbarVisible = if (word.isEmpty()) false else _uiState.value.forceToolbarVisible,
        )
    }

    fun updateSuggestions(suggestions: List<String>) {
        _uiState.value = _uiState.value.copy(suggestions = suggestions)
    }

    /** Transforms an output character according to current shift/caps state and auto-unshifts single-shift. */
    fun transformAndConsumeShift(raw: String): String {
        val shift = _uiState.value.shiftState
        val transformed = if (shift != ShiftState.OFF && raw.length == 1 && raw[0].isLetter()) {
            raw.uppercase()
        } else {
            raw
        }
        if (shift == ShiftState.SHIFTED && raw.isNotEmpty() && raw[0].isLetter()) {
            _uiState.value = _uiState.value.copy(shiftState = ShiftState.OFF)
        }
        return transformed
    }

    /**
     * Checks if tapping space right now qualifies for double-space-to-period.
     * Caller provides the last 2 characters before cursor.
     */
    fun shouldConvertDoubleSpaceToPeriod(
        enabled: Boolean,
        charsBeforeCursor: String,
    ): Boolean {
        val now = clock()
        val quickDouble = (now - lastSpaceTapMs) <= 450L
        lastSpaceTapMs = now
        if (!enabled || !quickDouble) return false
        if (charsBeforeCursor.length < 2) return false
        val last = charsBeforeCursor[charsBeforeCursor.length - 1]
        val prev = charsBeforeCursor[charsBeforeCursor.length - 2]
        return last == ' ' && prev.isLetterOrDigit()
    }

    fun recordEdit(inserted: String, deleted: String) {
        if (inserted.isEmpty() && deleted.isEmpty()) return
        undoStack.addLast(EditSnapshot(inserted = inserted, deleted = deleted))
        while (undoStack.size > maxUndoDepth) undoStack.removeFirst()
        redoStack.clear()
    }

    fun popUndo(): EditSnapshot? {
        val snap = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(snap)
        return snap
    }

    fun popRedo(): EditSnapshot? {
        val snap = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(snap)
        return snap
    }

    fun clearUndoRedo() {
        undoStack.clear()
        redoStack.clear()
    }

    companion object {
        /** Computes how many characters to delete to erase the word immediately before the cursor. */
        fun computeWordDeleteCount(textBeforeCursor: String): Int {
            if (textBeforeCursor.isEmpty()) return 0
            var i = textBeforeCursor.length - 1
            // Skip trailing spaces first
            while (i >= 0 && textBeforeCursor[i].isWhitespace()) {
                i--
            }
            if (i < 0) return textBeforeCursor.length
            // Delete the word characters (or contiguous punctuation)
            val isWordChar = textBeforeCursor[i].isLetterOrDigit() || textBeforeCursor[i] == '\''
            while (i >= 0) {
                val c = textBeforeCursor[i]
                if (c.isWhitespace()) break
                val cIsWord = c.isLetterOrDigit() || c == '\''
                if (cIsWord != isWordChar) break
                i--
            }
            return textBeforeCursor.length - 1 - i
        }

        /** Extracts the trailing alphabetic/shortcut token before the cursor. */
        fun extractCurrentWord(textBeforeCursor: String): String {
            if (textBeforeCursor.isEmpty()) return ""
            var i = textBeforeCursor.length - 1
            while (i >= 0 && !textBeforeCursor[i].isWhitespace()) {
                i--
            }
            return textBeforeCursor.substring(i + 1)
        }
    }
}
