package io.github.aayushvaishnav.lowkey.ime

import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection

/**
 * Wraps Android's InputConnection to provide clean editing primitives:
 * text commit, backspace, swipe-left word delete, spacebar cursor scrubbing,
 * local undo/redo, select-all/copy/cut/paste, and privacy-gated recording callbacks.
 */
class InputController(
    private val stateEngine: KeyboardStateEngine,
    private val inputConnectionProvider: () -> InputConnection?,
    private val editorInfoProvider: () -> EditorInfo?,
    private val onWordCommitted: (word: String) -> Unit = {},
    private val onSentenceCommitted: (sentence: String, packageName: String?) -> Unit = { _, _ -> },
    private val onTextMutated: () -> Unit = {},
) {
    private val sessionBuffer = StringBuilder()

    fun getTextBeforeCursor(maxChars: Int = 64): String =
        inputConnectionProvider()?.getTextBeforeCursor(maxChars, 0)?.toString().orEmpty()

    fun getSelectedText(): String =
        inputConnectionProvider()?.getSelectedText(0)?.toString().orEmpty()

    fun commitCharacter(raw: String, doubleSpacePeriodEnabled: Boolean, autoSpacing: Boolean) {
        val ic = inputConnectionProvider() ?: return
        if (raw == " ") {
            val before = getTextBeforeCursor(4)
            if (stateEngine.shouldConvertDoubleSpaceToPeriod(doubleSpacePeriodEnabled, before)) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                stateEngine.recordEdit(inserted = ". ", deleted = " ")
                if (sessionBuffer.isNotEmpty() && sessionBuffer[sessionBuffer.length - 1] == ' ') {
                    sessionBuffer.deleteCharAt(sessionBuffer.length - 1)
                }
                sessionBuffer.append(". ")
                flushSessionSentence()
                refreshWordState()
                onTextMutated()
                return
            }
            val currentWord = KeyboardStateEngine.extractCurrentWord(getTextBeforeCursor(48))
            if (currentWord.isNotEmpty()) {
                flushCurrentWord(currentWord)
            }
            ic.commitText(" ", 1)
            stateEngine.recordEdit(inserted = " ", deleted = "")
            sessionBuffer.append(' ')
            refreshWordState()
            onTextMutated()
            return
        }

        val output = stateEngine.transformAndConsumeShift(raw)
        ic.commitText(output, 1)
        stateEngine.recordEdit(inserted = output, deleted = "")
        sessionBuffer.append(output)

        if (output == "." || output == "!" || output == "?" || output == "\n") {
            flushSessionSentence()
        }
        refreshWordState()
        onTextMutated()
    }

    fun commitTextDirect(text: String, appendTrailingSpace: Boolean = false) {
        val ic = inputConnectionProvider() ?: return
        val toInsert = if (appendTrailingSpace && !text.endsWith(" ")) "$text " else text
        ic.commitText(toInsert, 1)
        stateEngine.recordEdit(inserted = toInsert, deleted = "")
        sessionBuffer.append(toInsert)
        refreshWordState()
        onTextMutated()
    }

    fun replaceCurrentWordWithSuggestion(suggestion: String, addSpace: Boolean = true) {
        val ic = inputConnectionProvider() ?: return
        val before = getTextBeforeCursor(64)
        val currentWord = KeyboardStateEngine.extractCurrentWord(before)
        if (currentWord.isNotEmpty()) {
            ic.deleteSurroundingText(currentWord.length, 0)
        }
        val inserted = if (addSpace) "$suggestion " else suggestion
        ic.commitText(inserted, 1)
        stateEngine.recordEdit(inserted = inserted, deleted = currentWord)
        onWordCommitted(suggestion)
        sessionBuffer.append(' ').append(suggestion)
        refreshWordState()
        onTextMutated()
    }

    fun backspace() {
        val ic = inputConnectionProvider() ?: return
        val selected = getSelectedText()
        if (selected.isNotEmpty()) {
            ic.commitText("", 1)
            stateEngine.recordEdit(inserted = "", deleted = selected)
        } else {
            val before = getTextBeforeCursor(2)
            if (before.isNotEmpty()) {
                val lastIdx = before.length - 1
                val deleteLen = if (
                    lastIdx > 0 &&
                    Character.isLowSurrogate(before[lastIdx]) &&
                    Character.isHighSurrogate(before[lastIdx - 1])
                ) {
                    2
                } else {
                    1
                }
                val deleted = before.substring(before.length - deleteLen)
                ic.deleteSurroundingText(deleteLen, 0)
                stateEngine.recordEdit(inserted = "", deleted = deleted)
                val bufDel = minOf(deleteLen, sessionBuffer.length)
                if (bufDel > 0) {
                    sessionBuffer.delete(sessionBuffer.length - bufDel, sessionBuffer.length)
                }
            } else {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            }
        }
        refreshWordState()
        onTextMutated()
    }

    fun deleteWordBeforeCursor() {
        val ic = inputConnectionProvider() ?: return
        val before = getTextBeforeCursor(80)
        val count = KeyboardStateEngine.computeWordDeleteCount(before)
        if (count > 0) {
            val deleted = before.takeLast(count)
            ic.deleteSurroundingText(count, 0)
            stateEngine.recordEdit(inserted = "", deleted = deleted)
            refreshWordState()
            onTextMutated()
        }
    }

    fun enterOrImeAction() {
        val ic = inputConnectionProvider() ?: return
        flushSessionSentence()
        val info = editorInfoProvider()
        val imeOptions = info?.imeOptions ?: 0
        val actionId = imeOptions and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val isMultiLine = ((info?.inputType ?: 0) and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        val hasExplicitAction = !noEnterAction &&
            actionId != EditorInfo.IME_ACTION_NONE &&
            actionId != EditorInfo.IME_ACTION_UNSPECIFIED

        when {
            hasExplicitAction -> {
                if (!ic.performEditorAction(actionId)) {
                    sendEnterKeyEvent(ic)
                }
            }
            !isMultiLine -> {
                sendEnterKeyEvent(ic)
            }
            else -> {
                ic.commitText("\n", 1)
                stateEngine.recordEdit(inserted = "\n", deleted = "")
            }
        }
        refreshWordState()
        onTextMutated()
    }

    private fun sendEnterKeyEvent(ic: InputConnection) {
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }

    fun undo(): Boolean {
        val ic = inputConnectionProvider() ?: return false
        val snap = stateEngine.popUndo() ?: return false
        if (snap.inserted.isNotEmpty()) {
            ic.deleteSurroundingText(snap.inserted.length, 0)
        }
        if (snap.deleted.isNotEmpty()) {
            ic.commitText(snap.deleted, 1)
        }
        refreshWordState()
        return true
    }

    fun redo(): Boolean {
        val ic = inputConnectionProvider() ?: return false
        val snap = stateEngine.popRedo() ?: return false
        if (snap.deleted.isNotEmpty()) {
            ic.deleteSurroundingText(snap.deleted.length, 0)
        }
        if (snap.inserted.isNotEmpty()) {
            ic.commitText(snap.inserted, 1)
        }
        refreshWordState()
        return true
    }

    fun moveCursorHorizontal(deltaChars: Int, extendSelection: Boolean = false) {
        val ic = inputConnectionProvider() ?: return
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
        val extractedText = extracted?.text
        if (extracted != null && extractedText != null && extracted.selectionEnd >= 0) {
            val offset = extracted.startOffset.coerceAtLeast(0)
            val maxPos = offset + extractedText.length
            val start = (offset + extracted.selectionStart).coerceIn(offset, maxPos)
            val end = (offset + extracted.selectionEnd).coerceIn(offset, maxPos)
            val target = (end + deltaChars).coerceIn(offset, maxPos)
            if (extendSelection) {
                ic.setSelection(start, target)
            } else {
                ic.setSelection(target, target)
            }
        } else {
            val keyCode = if (deltaChars < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
            repeat(kotlin.math.abs(deltaChars)) {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            }
        }
        refreshWordState()
    }

    fun moveCursorVertical(up: Boolean) {
        val ic = inputConnectionProvider() ?: return
        val keyCode = if (up) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        refreshWordState()
    }

    fun moveCursorToStart() {
        inputConnectionProvider()?.setSelection(0, 0)
        refreshWordState()
    }

    fun moveCursorToEnd() {
        val ic = inputConnectionProvider() ?: return
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
        val text = extracted?.text ?: return
        val endPos = extracted.startOffset.coerceAtLeast(0) + text.length
        ic.setSelection(endPos, endPos)
        refreshWordState()
    }

    fun selectAll() {
        inputConnectionProvider()?.performContextMenuAction(android.R.id.selectAll)
    }

    fun copy() {
        inputConnectionProvider()?.performContextMenuAction(android.R.id.copy)
    }

    fun cut() {
        inputConnectionProvider()?.performContextMenuAction(android.R.id.cut)
        refreshWordState()
    }

    fun paste() {
        inputConnectionProvider()?.performContextMenuAction(android.R.id.paste)
        refreshWordState()
    }

    fun transformSelectedCase(toUpper: Boolean) {
        val ic = inputConnectionProvider() ?: return
        val selected = getSelectedText()
        if (selected.isNotEmpty()) {
            val replaced = if (toUpper) selected.uppercase() else selected.lowercase()
            ic.commitText(replaced, 1)
            stateEngine.recordEdit(inserted = replaced, deleted = selected)
        }
    }

    fun onFinishInput() {
        flushSessionSentence()
        sessionBuffer.clear()
        stateEngine.updateCurrentWord("")
    }

    fun refreshWordState() {
        val before = getTextBeforeCursor(48)
        stateEngine.updateCurrentWord(KeyboardStateEngine.extractCurrentWord(before))
    }

    private fun flushCurrentWord(word: String) {
        val clean = word.trim()
        if (clean.length >= 2) {
            onWordCommitted(clean)
        }
    }

    private fun flushSessionSentence() {
        val text = sessionBuffer.toString().trim()
        if (text.length >= 2) {
            onSentenceCommitted(text, editorInfoProvider()?.packageName)
        }
        sessionBuffer.clear()
    }
}
