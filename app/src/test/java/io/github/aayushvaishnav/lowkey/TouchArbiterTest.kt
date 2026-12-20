package io.github.aayushvaishnav.lowkey

import io.github.aayushvaishnav.lowkey.core.gesture.GestureAction
import io.github.aayushvaishnav.lowkey.core.gesture.GestureConfig
import io.github.aayushvaishnav.lowkey.core.gesture.GestureDirection
import io.github.aayushvaishnav.lowkey.ime.ArbiterEvent
import io.github.aayushvaishnav.lowkey.ime.TouchArbiter
import io.github.aayushvaishnav.lowkey.ime.TouchArbiterConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchArbiterTest {

    private val arbiterConfig = TouchArbiterConfig(
        multiDownWindowMs = 80L,
        confirmTimeoutMs = 400L,
        minTravelPx = 72f,
        maxAngleSpreadDeg = 30f,
    )

    @Test
    fun twoFingerSwipeLeftConfirmsAndCancelsKeyCommits() {
        val arbiter = TouchArbiter(arbiterConfig)
        val allEvents = mutableListOf<ArbiterEvent>()

        allEvents += arbiter.onPointerDown(1L, "k_j", 500f, 200f, 100L, true)
        allEvents += arbiter.onPointerDown(2L, "k_k", 620f, 205f, 120L, true)

        // Move both left by 90px
        allEvents += arbiter.onPointerMove(1L, 410f, 202f, 180L)
        allEvents += arbiter.onPointerMove(2L, 530f, 206f, 190L)

        allEvents += arbiter.onPointerUp(1L, 410f, 202f, 210L)
        allEvents += arbiter.onPointerUp(2L, 530f, 206f, 215L)

        val gestures = allEvents.filterIsInstance<ArbiterEvent.GestureConfirmed>()
        val taps = allEvents.filterIsInstance<ArbiterEvent.KeyTapCommit>()

        assertEquals(1, gestures.size)
        assertEquals(2, gestures[0].fingerCount)
        assertEquals(GestureDirection.LEFT, gestures[0].direction)
        assertTrue("Confirmed gesture must produce zero key taps", taps.isEmpty())
    }

    @Test
    fun threeFingerSwipeUpConfirms() {
        val arbiter = TouchArbiter(arbiterConfig)
        val events = mutableListOf<ArbiterEvent>()

        events += arbiter.onPointerDown(1L, "k_f", 200f, 300f, 1000L, true)
        events += arbiter.onPointerDown(2L, "k_g", 320f, 300f, 1020L, true)
        events += arbiter.onPointerDown(3L, "k_h", 440f, 300f, 1050L, true)

        events += arbiter.onPointerMove(1L, 202f, 210f, 1120L)
        events += arbiter.onPointerMove(2L, 318f, 205f, 1125L)
        events += arbiter.onPointerMove(3L, 441f, 208f, 1130L)

        events += arbiter.onPointerUp(1L, 202f, 210f, 1160L)
        events += arbiter.onPointerUp(2L, 318f, 205f, 1165L)
        events += arbiter.onPointerUp(3L, 441f, 208f, 1170L)

        val gestures = events.filterIsInstance<ArbiterEvent.GestureConfirmed>()
        assertEquals(1, gestures.size)
        assertEquals(3, gestures[0].fingerCount)
        assertEquals(GestureDirection.UP, gestures[0].direction)
    }

    @Test
    fun fastRollingTwoThumbTypingProducesZeroGestures() {
        val arbiter = TouchArbiter(arbiterConfig)
        val committedKeys = mutableListOf<String>()
        var gestureCount = 0

        // Simulate rapid alternating left/right thumb typing with heavy overlap (even <80ms!)
        val word = listOf("k_t", "k_h", "k_e", "k_q", "k_u", "k_i", "k_c", "k_k", "k_b", "k_r", "k_o", "k_w", "k_n")
        var t = 0L
        for (i in word.indices) {
            val pid = i.toLong() + 1L
            val x = if (i % 2 == 0) 150f + (i * 15f) else 750f - (i * 10f)
            val y = 220f
            val downEvs = arbiter.onPointerDown(pid, word[i], x, y, t, true)
            gestureCount += downEvs.count { it is ArbiterEvent.GestureConfirmed }

            // Slight natural thumb drift (10px — well under 24dp)
            val moveEvs = arbiter.onPointerMove(pid, x + 8f, y + 4f, t + 25L)
            gestureCount += moveEvs.count { it is ArbiterEvent.GestureConfirmed }

            // Next thumb starts 45ms after previous (rolling overlap), then previous lifts at 65ms
            if (i > 0) {
                val prevPid = i.toLong()
                val prevX = if ((i - 1) % 2 == 0) 150f + ((i - 1) * 15f) else 750f - ((i - 1) * 10f)
                val upEvs = arbiter.onPointerUp(prevPid, prevX + 8f, y + 4f, t + 20L)
                gestureCount += upEvs.count { it is ArbiterEvent.GestureConfirmed }
                committedKeys += upEvs.filterIsInstance<ArbiterEvent.KeyTapCommit>().map { it.keyId }
            }
            t += 45L
        }
        // Lift last thumb
        val lastUp = arbiter.onPointerUp(word.size.toLong(), 300f, 220f, t + 30L)
        committedKeys += lastUp.filterIsInstance<ArbiterEvent.KeyTapCommit>().map { it.keyId }

        assertEquals("Rolling typing must trigger ZERO gestures", 0, gestureCount)
        assertEquals(word, committedKeys)
    }

    @Test
    fun failedCandidateDivergentDirectionsFallBackToKeyTaps() {
        val arbiter = TouchArbiter(arbiterConfig)
        val events = mutableListOf<ArbiterEvent>()

        // Two fingers down simultaneously, moving in OPPOSITE directions (pinch/spread)
        events += arbiter.onPointerDown(1L, "k_a", 200f, 200f, 100L, true)
        events += arbiter.onPointerDown(2L, "k_l", 700f, 200f, 110L, true)
        events += arbiter.onPointerMove(1L, 100f, 200f, 180L) // left
        events += arbiter.onPointerMove(2L, 800f, 200f, 185L) // right -> 180 deg spread!
        events += arbiter.onPointerUp(1L, 100f, 200f, 220L)
        events += arbiter.onPointerUp(2L, 800f, 200f, 225L)

        assertTrue(events.filterIsInstance<ArbiterEvent.GestureConfirmed>().isEmpty())
        val taps = events.filterIsInstance<ArbiterEvent.KeyTapCommit>().map { it.keyId }
        assertEquals(listOf("k_a", "k_l"), taps)
    }

    @Test
    fun gestureConfigDispatchesMappedActions() {
        val cfg = GestureConfig()
        assertEquals(GestureAction.UNDO, cfg.resolveAction(2, GestureDirection.LEFT))
        assertEquals(GestureAction.REDO, cfg.resolveAction(2, GestureDirection.RIGHT))
        // Three finger disabled by default
        assertEquals(GestureAction.NONE, cfg.resolveAction(3, GestureDirection.UP))
        val enabled3 = cfg.copy(threeFingerEnabled = true)
        assertEquals(GestureAction.START_VOICE, enabled3.resolveAction(3, GestureDirection.UP))
    }
}
