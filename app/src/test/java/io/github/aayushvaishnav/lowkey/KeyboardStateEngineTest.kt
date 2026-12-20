package io.github.aayushvaishnav.lowkey

import io.github.aayushvaishnav.lowkey.ime.KeyboardStateEngine
import io.github.aayushvaishnav.lowkey.ime.LayerMode
import io.github.aayushvaishnav.lowkey.ime.ShiftState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardStateEngineTest {

    @Test
    fun shiftSingleTapAndDoubleTapCapsLock() {
        var now = 1000L
        val engine = KeyboardStateEngine(clock = { now })

        assertEquals(ShiftState.OFF, engine.uiState.value.shiftState)

        engine.onShiftTap()
        assertEquals(ShiftState.SHIFTED, engine.uiState.value.shiftState)

        // Quick double-tap -> CAPS_LOCK
        now += 150L
        engine.onShiftTap()
        assertEquals(ShiftState.CAPS_LOCK, engine.uiState.value.shiftState)

        // Tap again -> OFF
        now += 100L
        engine.onShiftTap()
        assertEquals(ShiftState.OFF, engine.uiState.value.shiftState)
    }

    @Test
    fun singleShiftAutoUnshiftsAfterLetterButCapsLockStays() {
        var now = 1000L
        val engine = KeyboardStateEngine(clock = { now })

        engine.onShiftTap()
        assertEquals("A", engine.transformAndConsumeShift("a"))
        assertEquals(ShiftState.OFF, engine.uiState.value.shiftState)
        assertEquals("b", engine.transformAndConsumeShift("b"))

        engine.onShiftTap()
        now += 100L
        engine.onShiftTap()
        assertEquals(ShiftState.CAPS_LOCK, engine.uiState.value.shiftState)
        assertEquals("C", engine.transformAndConsumeShift("c"))
        assertEquals(ShiftState.CAPS_LOCK, engine.uiState.value.shiftState)
    }

    @Test
    fun symbolLayerTransitions() {
        val engine = KeyboardStateEngine()
        assertEquals(LayerMode.LETTERS, engine.uiState.value.layerMode)

        engine.toggleSymbolsLayer()
        assertEquals(LayerMode.SYMBOLS_1, engine.uiState.value.layerMode)

        engine.toggleSymbolSecondPage()
        assertEquals(LayerMode.SYMBOLS_2, engine.uiState.value.layerMode)

        engine.toggleSymbolSecondPage()
        assertEquals(LayerMode.SYMBOLS_1, engine.uiState.value.layerMode)

        engine.toggleSymbolsLayer()
        assertEquals(LayerMode.LETTERS, engine.uiState.value.layerMode)
    }

    @Test
    fun undoRedoRingBuffer() {
        val engine = KeyboardStateEngine(maxUndoDepth = 3)
        engine.recordEdit("a", "")
        engine.recordEdit("b", "")
        engine.recordEdit("c", "")
        engine.recordEdit("d", "") // drops "a"

        assertTrue(engine.canUndo)
        assertEquals("d", engine.popUndo()?.inserted)
        assertEquals("c", engine.popUndo()?.inserted)
        assertEquals("b", engine.popUndo()?.inserted)
        assertNull(engine.popUndo())

        assertTrue(engine.canRedo)
        assertEquals("b", engine.popRedo()?.inserted)
        engine.recordEdit("x", "") // clears remaining redo
        assertFalse(engine.canRedo)
    }

    @Test
    fun wordDeleteCountHandlesTrailingSpacesAndWords() {
        assertEquals(5, KeyboardStateEngine.computeWordDeleteCount("hello world"))
        assertEquals(7, KeyboardStateEngine.computeWordDeleteCount("hello world  "))
        assertEquals(5, KeyboardStateEngine.computeWordDeleteCount("don't"))
        assertEquals(0, KeyboardStateEngine.computeWordDeleteCount(""))
    }

    @Test
    fun doubleSpacePeriodDetection() {
        var now = 1000L
        val engine = KeyboardStateEngine(clock = { now })

        assertFalse(engine.shouldConvertDoubleSpaceToPeriod(true, "hi"))
        now += 200L
        assertTrue(engine.shouldConvertDoubleSpaceToPeriod(true, "hi "))
        now += 600L // too slow
        assertFalse(engine.shouldConvertDoubleSpaceToPeriod(true, "hi "))
    }
}
