package io.github.aayushvaishnav.lowkey.ime

import io.github.aayushvaishnav.lowkey.core.gesture.GestureDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

data class TouchArbiterConfig(
    val multiDownWindowMs: Long = 80L,
    val confirmTimeoutMs: Long = 400L,
    val minTravelPx: Float = 72f, // 24dp at 3x density; caller passes 24f * density
    val maxAngleSpreadDeg: Float = 30f,
)

sealed interface ArbiterEvent {
    data class KeyDownVisual(val pointerId: Long, val keyId: String, val x: Float, val y: Float) : ArbiterEvent
    data class KeyTapCommit(val pointerId: Long, val keyId: String, val x: Float, val y: Float) : ArbiterEvent
    data class KeyVisualCancel(val pointerId: Long) : ArbiterEvent
    data class GestureConfirmed(
        val fingerCount: Int,
        val direction: GestureDirection,
        val candidateStartMs: Long,
    ) : ArbiterEvent
    data class GestureTrailMove(val pointerId: Long, val x: Float, val y: Float, val timeMs: Long) : ArbiterEvent
}

/**
 * Disambiguates fast rolling two-thumb typing from intentional 2-finger and 3-finger
 * directional swipes:
 * 1. Keys commit on pointer-up; rolling overlaps commit naturally without triggering gestures.
 * 2. A multi-finger gesture candidate starts ONLY when 2 or 3 pointers go down within <=80ms
 *    of the first active pointer and none has lifted yet.
 * 3. Confirmed ONLY when ALL candidate pointers travel >=24dp in the same dominant direction
 *    (angle spread <=30 deg) within <=400ms.
 * 4. On confirmation, pending key commits for those pointers are cancelled and FX suppressed.
 * 5. On candidate failure (early lift, divergence, or timeout), pending pointers replay as
 *    normal key taps in down-order.
 */
class TouchArbiter(
    private val config: TouchArbiterConfig = TouchArbiterConfig(),
) {
    private data class TrackedPointer(
        val id: Long,
        val keyId: String,
        val downX: Float,
        val downY: Float,
        var currentX: Float,
        var currentY: Float,
        val downTimeMs: Long,
        var lifted: Boolean = false,
        var upX: Float = downX,
        var upY: Float = downY,
    )

    private enum class Mode {
        IDLE,
        TYPING,
        CANDIDATE,
        GESTURE_CONFIRMED,
    }

    private val pointers = LinkedHashMap<Long, TrackedPointer>()
    private var mode: Mode = Mode.IDLE
    private var candidateStartMs: Long = 0L
    private var candidateFailed: Boolean = false

    val activePointerCount: Int
        get() = pointers.values.count { !it.lifted }

    val isSinglePointerOnly: Boolean
        get() = activePointerCount == 1 && mode != Mode.CANDIDATE && mode != Mode.GESTURE_CONFIRMED

    val isGestureActive: Boolean
        get() = mode == Mode.GESTURE_CONFIRMED

    fun onPointerDown(
        pointerId: Long,
        keyId: String,
        x: Float,
        y: Float,
        timeMs: Long,
        multiFingerEnabled: Boolean,
    ): List<ArbiterEvent> {
        val events = mutableListOf<ArbiterEvent>()

        if (mode == Mode.GESTURE_CONFIRMED) {
            // Ignore extra pointers until all gesture fingers lift
            pointers[pointerId] = TrackedPointer(pointerId, keyId, x, y, x, y, timeMs)
            return events
        }

        val active = pointers.values.filter { !it.lifted }
        val newPtr = TrackedPointer(pointerId, keyId, x, y, x, y, timeMs)
        pointers[pointerId] = newPtr

        if (active.isEmpty()) {
            mode = Mode.TYPING
            candidateFailed = false
            events += ArbiterEvent.KeyDownVisual(pointerId, keyId, x, y)
            return events
        }

        val firstDown = active.minOf { it.downTimeMs }
        val anyPreviouslyLifted = pointers.values.any { it.lifted }
        val totalDownNow = active.size + 1

        if (
            multiFingerEnabled &&
            !candidateFailed &&
            !anyPreviouslyLifted &&
            totalDownNow in 2..3 &&
            (timeMs - firstDown) <= config.multiDownWindowMs
        ) {
            if (mode != Mode.CANDIDATE) {
                mode = Mode.CANDIDATE
                candidateStartMs = firstDown
            }
            // Still show subtle visual; if gesture confirms we cancel it
            events += ArbiterEvent.KeyDownVisual(pointerId, keyId, x, y)
        } else {
            // Rolling typing or >3 pointers: if we were a candidate, fail it into normal typing
            if (mode == Mode.CANDIDATE) {
                mode = Mode.TYPING
                candidateFailed = true
            }
            events += ArbiterEvent.KeyDownVisual(pointerId, keyId, x, y)
        }
        return events
    }

    fun onPointerMove(
        pointerId: Long,
        x: Float,
        y: Float,
        timeMs: Long,
    ): List<ArbiterEvent> {
        val ptr = pointers[pointerId] ?: return emptyList()
        if (ptr.lifted) return emptyList()
        ptr.currentX = x
        ptr.currentY = y

        val events = mutableListOf<ArbiterEvent>()

        if (mode == Mode.GESTURE_CONFIRMED) {
            events += ArbiterEvent.GestureTrailMove(pointerId, x, y, timeMs)
            return events
        }

        if (mode != Mode.CANDIDATE) return events

        // Check timeout
        if (timeMs - candidateStartMs > config.confirmTimeoutMs) {
            mode = Mode.TYPING
            candidateFailed = true
            return events
        }

        val active = pointers.values.filter { !it.lifted }
        if (active.size !in 2..3) {
            mode = Mode.TYPING
            candidateFailed = true
            return events
        }

        // Check whether all active pointers have traveled >= minTravelPx
        val travels = active.map { p ->
            val dx = p.currentX - p.downX
            val dy = p.currentY - p.downY
            Triple(dx, dy, hypot(dx, dy))
        }

        // Emit trail preview once at least one pointer has moved noticeably
        if (travels.any { it.third >= config.minTravelPx * 0.4f }) {
            events += ArbiterEvent.GestureTrailMove(pointerId, x, y, timeMs)
        }

        if (travels.all { it.third >= config.minTravelPx }) {
            val angles = travels.map { (dx, dy, _) -> atan2(dy.toDouble(), dx.toDouble()) }
            val maxSpreadDeg = maxAngularSpreadDegrees(angles)
            if (maxSpreadDeg <= config.maxAngleSpreadDeg) {
                val avgDx = travels.map { it.first }.average().toFloat()
                val avgDy = travels.map { it.second }.average().toFloat()
                val dir = dominantDirection(avgDx, avgDy)
                mode = Mode.GESTURE_CONFIRMED
                active.forEach { events += ArbiterEvent.KeyVisualCancel(it.id) }
                events += ArbiterEvent.GestureConfirmed(
                    fingerCount = active.size,
                    direction = dir,
                    candidateStartMs = candidateStartMs,
                )
            } else {
                // Divergent movement (e.g., pinch or rolling opposition) -> fail candidate
                mode = Mode.TYPING
                candidateFailed = true
            }
        }
        return events
    }

    fun onPointerUp(
        pointerId: Long,
        x: Float,
        y: Float,
        timeMs: Long,
    ): List<ArbiterEvent> {
        val ptr = pointers[pointerId] ?: return emptyList()
        ptr.lifted = true
        ptr.upX = x
        ptr.upY = y
        ptr.currentX = x
        ptr.currentY = y

        val events = mutableListOf<ArbiterEvent>()

        when (mode) {
            Mode.GESTURE_CONFIRMED -> {
                events += ArbiterEvent.KeyVisualCancel(pointerId)
                if (activePointerCount == 0) {
                    reset()
                }
            }
            Mode.CANDIDATE -> {
                // A candidate pointer lifted before confirmation => fail candidate!
                // Replay this lifted pointer as a normal tap; remaining active pointers stay in TYPING
                // and will commit in down-order when they lift.
                mode = Mode.TYPING
                candidateFailed = true
                events += ArbiterEvent.KeyTapCommit(ptr.id, ptr.keyId, ptr.upX, ptr.upY)
                pointers.remove(pointerId)
                if (activePointerCount == 0) {
                    reset()
                }
            }
            Mode.TYPING, Mode.IDLE -> {
                events += ArbiterEvent.KeyTapCommit(ptr.id, ptr.keyId, ptr.upX, ptr.upY)
                pointers.remove(pointerId)
                if (activePointerCount == 0) {
                    reset()
                }
            }
        }
        return events
    }

    fun onPointerCancel(pointerId: Long): List<ArbiterEvent> {
        pointers.remove(pointerId)
        val events = listOf(ArbiterEvent.KeyVisualCancel(pointerId))
        if (activePointerCount == 0) reset()
        return events
    }

    fun reset() {
        pointers.clear()
        mode = Mode.IDLE
        candidateStartMs = 0L
        candidateFailed = false
    }

    companion object {
        fun dominantDirection(dx: Float, dy: Float): GestureDirection =
            if (abs(dx) >= abs(dy)) {
                if (dx >= 0f) GestureDirection.RIGHT else GestureDirection.LEFT
            } else {
                if (dy >= 0f) GestureDirection.DOWN else GestureDirection.UP
            }

        fun maxAngularSpreadDegrees(anglesRad: List<Double>): Double {
            if (anglesRad.size < 2) return 0.0
            var maxDiff = 0.0
            for (i in anglesRad.indices) {
                for (j in i + 1 until anglesRad.size) {
                    var diff = abs(anglesRad[i] - anglesRad[j])
                    if (diff > PI) diff = 2.0 * PI - diff
                    val deg = diff * 180.0 / PI
                    if (deg > maxDiff) maxDiff = deg
                }
            }
            return maxDiff
        }
    }
}
