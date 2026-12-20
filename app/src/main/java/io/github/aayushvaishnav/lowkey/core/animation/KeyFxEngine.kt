package io.github.aayushvaishnav.lowkey.core.animation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class FxRipple(
    val id: Long,
    val x: Float,
    val y: Float,
    val startMs: Long,
    val durationMs: Long,
    val colorArgb: Long,
    val maxRadiusPx: Float,
    val isCascade: Boolean = false,
)

data class FxParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val sizePx: Float,
    val startMs: Long,
    val lifetimeMs: Long,
    val colorArgb: Long,
    val isMatrixStreak: Boolean = false,
)

data class FxKeyGlow(
    val keyId: String,
    val cx: Float,
    val cy: Float,
    val width: Float,
    val height: Float,
    val startMs: Long,
    val durationMs: Long,
    val colorArgb: Long,
)

data class FxTrailPoint(
    val pointerId: Long,
    val x: Float,
    val y: Float,
    val timestampMs: Long,
    val colorArgb: Long,
)

/**
 * 120Hz-friendly imperative state store for keyboard Canvas animations.
 * Keeps allocation overhead minimal and advances smoothly via Compose frame time.
 */
@Stable
class KeyFxEngine {
    private var nextId = 1L
    private var rainbowHue = 0f

    val ripples = mutableListOf<FxRipple>()
    val particles = mutableListOf<FxParticle>()
    val glows = mutableListOf<FxKeyGlow>()
    val trailPoints = mutableListOf<FxTrailPoint>()

    val frameTickMs = mutableLongStateOf(0L)
    val hasActiveEffectsState = mutableStateOf(false)

    fun hasActiveEffects(): Boolean =
        ripples.isNotEmpty() || particles.isNotEmpty() || glows.isNotEmpty() || trailPoints.isNotEmpty()

    fun emitKeyPress(
        keyId: String,
        cx: Float,
        cy: Float,
        keyWidth: Float,
        keyHeight: Float,
        nowMs: Long,
        config: KeyFxConfig,
        themeAccentArgb: Long,
    ) {
        if (config.pressEffect == KeyPressEffect.NONE) return
        val speed = config.effectSpeed.coerceIn(0.5f, 2.0f)
        val intensity = config.effectIntensity.coerceIn(0.1f, 1.0f)
        val baseColor = resolveColor(config, themeAccentArgb)

        when (config.pressEffect) {
            KeyPressEffect.RIPPLE_WAVE -> {
                ripples.add(
                    FxRipple(
                        id = nextId++,
                        x = cx,
                        y = cy,
                        startMs = nowMs,
                        durationMs = (380f / speed).toLong(),
                        colorArgb = baseColor,
                        maxRadiusPx = hypot(keyWidth, keyHeight) * (0.9f + 0.6f * intensity),
                    )
                )
            }
            KeyPressEffect.COLOR_CASCADE -> {
                ripples.add(
                    FxRipple(
                        id = nextId++,
                        x = cx,
                        y = cy,
                        startMs = nowMs,
                        durationMs = (560f / speed).toLong(),
                        colorArgb = baseColor,
                        maxRadiusPx = keyWidth * (3.2f + 2.5f * intensity),
                        isCascade = true,
                    )
                )
                glows.add(
                    FxKeyGlow(
                        keyId = keyId,
                        cx = cx,
                        cy = cy,
                        width = keyWidth,
                        height = keyHeight,
                        startMs = nowMs,
                        durationMs = (320f / speed).toLong(),
                        colorArgb = baseColor,
                    )
                )
            }
            KeyPressEffect.NEON_GLOW -> {
                glows.add(
                    FxKeyGlow(
                        keyId = keyId,
                        cx = cx,
                        cy = cy,
                        width = keyWidth,
                        height = keyHeight,
                        startMs = nowMs,
                        durationMs = (420f / speed).toLong(),
                        colorArgb = baseColor,
                    )
                )
            }
            KeyPressEffect.PARTICLE_BURST -> {
                val count = (6 + (intensity * 10).toInt()).coerceIn(6, 18)
                val life = (420f / speed).toLong()
                repeat(count) { i ->
                    val angle = (2.0 * PI * i / count) + Random.nextDouble(-0.25, 0.25)
                    val velocity = (90f + Random.nextFloat() * 140f) * intensity * speed
                    particles.add(
                        FxParticle(
                            x = cx,
                            y = cy,
                            vx = (cos(angle) * velocity).toFloat(),
                            vy = (sin(angle) * velocity).toFloat(),
                            sizePx = 4f + Random.nextFloat() * 5f,
                            startMs = nowMs,
                            lifetimeMs = life,
                            colorArgb = if (config.rainbowCycle) hueToArgb((rainbowHue + i * 28f) % 360f) else baseColor,
                        )
                    )
                }
            }
            KeyPressEffect.MATRIX_SPARK -> {
                val count = (5 + (intensity * 7).toInt()).coerceIn(5, 14)
                val life = (460f / speed).toLong()
                repeat(count) {
                    val ox = cx + (Random.nextFloat() - 0.5f) * keyWidth * 0.85f
                    val vy = -(110f + Random.nextFloat() * 160f) * speed
                    particles.add(
                        FxParticle(
                            x = ox,
                            y = cy,
                            vx = 0f,
                            vy = vy,
                            sizePx = 3f + Random.nextFloat() * 3f,
                            startMs = nowMs,
                            lifetimeMs = life,
                            colorArgb = baseColor,
                            isMatrixStreak = true,
                        )
                    )
                }
            }
            KeyPressEffect.SCALE_BOUNCE, KeyPressEffect.POPUP_BUBBLE -> {
                glows.add(
                    FxKeyGlow(
                        keyId = keyId,
                        cx = cx,
                        cy = cy,
                        width = keyWidth,
                        height = keyHeight,
                        startMs = nowMs,
                        durationMs = (240f / speed).toLong(),
                        colorArgb = baseColor,
                    )
                )
            }
            KeyPressEffect.NONE -> Unit
        }
        trimToCaps()
        hasActiveEffectsState.value = hasActiveEffects()
        frameTickMs.longValue = nowMs
    }

    fun emitTrailPoint(
        pointerId: Long,
        x: Float,
        y: Float,
        nowMs: Long,
        config: KeyFxConfig,
        themeAccentArgb: Long,
    ) {
        if (config.gestureTrail == GestureTrailStyle.NONE) return
        val color = if (config.gestureTrail == GestureTrailStyle.RAINBOW_GLOW || config.rainbowCycle) {
            rainbowHue = (rainbowHue + 9f) % 360f
            hueToArgb(rainbowHue)
        } else {
            resolveColor(config, themeAccentArgb)
        }
        trailPoints.add(FxTrailPoint(pointerId, x, y, nowMs, color))
        if (config.gestureTrail == GestureTrailStyle.SPARKLE_DUST) {
            particles.add(
                FxParticle(
                    x = x,
                    y = y,
                    vx = (Random.nextFloat() - 0.5f) * 60f,
                    vy = (Random.nextFloat() - 0.5f) * 60f,
                    sizePx = 3.5f + Random.nextFloat() * 3.5f,
                    startMs = nowMs,
                    lifetimeMs = 340L,
                    colorArgb = color,
                )
            )
        }
        if (trailPoints.size > MAX_TRAIL_POINTS) {
            trailPoints.removeAt(0)
        }
        trimToCaps()
        hasActiveEffectsState.value = hasActiveEffects()
        frameTickMs.longValue = nowMs
    }

    fun cancelRecentSince(sinceMs: Long) {
        ripples.removeAll { it.startMs >= sinceMs }
        particles.removeAll { it.startMs >= sinceMs }
        glows.removeAll { it.startMs >= sinceMs }
        hasActiveEffectsState.value = hasActiveEffects()
    }

    fun prune(nowMs: Long) {
        ripples.removeAll { nowMs - it.startMs >= it.durationMs }
        particles.removeAll { nowMs - it.startMs >= it.lifetimeMs }
        glows.removeAll { nowMs - it.startMs >= it.durationMs }
        trailPoints.removeAll { nowMs - it.timestampMs >= 380L }
        hasActiveEffectsState.value = hasActiveEffects()
        frameTickMs.longValue = nowMs
    }

    fun clearAll() {
        ripples.clear()
        particles.clear()
        glows.clear()
        trailPoints.clear()
        hasActiveEffectsState.value = false
    }

    private fun trimToCaps() {
        while (ripples.size > MAX_RIPPLES) ripples.removeAt(0)
        while (particles.size > MAX_PARTICLES) particles.removeAt(0)
        while (glows.size > MAX_GLOWS) glows.removeAt(0)
    }

    private fun resolveColor(config: KeyFxConfig, themeAccentArgb: Long): Long {
        if (config.rainbowCycle) {
            rainbowHue = (rainbowHue + 33f) % 360f
            return hueToArgb(rainbowHue)
        }
        return if (config.useThemeAccent) themeAccentArgb else config.customEffectColor
    }

    companion object {
        private const val MAX_RIPPLES = 32
        private const val MAX_PARTICLES = 120
        private const val MAX_GLOWS = 32
        private const val MAX_TRAIL_POINTS = 160

        fun monotonicMillis(): Long = System.nanoTime() / 1_000_000L

        fun hueToArgb(hue: Float): Long {
            val h = ((hue % 360f) + 360f) % 360f
            val c = 0.85f
            val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
            val m = 0.15f
            val (r, g, b) = when {
                h < 60f -> Triple(c, x, 0f)
                h < 120f -> Triple(x, c, 0f)
                h < 180f -> Triple(0f, c, x)
                h < 240f -> Triple(0f, x, c)
                h < 300f -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }
            val ri = ((r + m) * 255).toInt().coerceIn(0, 255)
            val gi = ((g + m) * 255).toInt().coerceIn(0, 255)
            val bi = ((b + m) * 255).toInt().coerceIn(0, 255)
            return (0xFFL shl 24) or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong()
        }
    }
}
