package io.github.aayushvaishnav.lowkey.ime.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.aayushvaishnav.lowkey.core.animation.GestureTrailStyle
import io.github.aayushvaishnav.lowkey.core.animation.KeyFxConfig
import io.github.aayushvaishnav.lowkey.core.animation.KeyFxEngine
import io.github.aayushvaishnav.lowkey.core.animation.KeyPressEffect
import io.github.aayushvaishnav.lowkey.core.gesture.GestureDirection
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.layout.KeyActionType
import io.github.aayushvaishnav.lowkey.core.layout.KeyRowSpec
import io.github.aayushvaishnav.lowkey.core.layout.KeySpec
import io.github.aayushvaishnav.lowkey.core.layout.KeyboardLayoutSpec
import io.github.aayushvaishnav.lowkey.core.prefs.KeyboardMode
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec
import io.github.aayushvaishnav.lowkey.ime.ArbiterEvent
import io.github.aayushvaishnav.lowkey.ime.LayerMode
import io.github.aayushvaishnav.lowkey.ime.ShiftState
import io.github.aayushvaishnav.lowkey.ime.TouchArbiter
import io.github.aayushvaishnav.lowkey.ime.TouchArbiterConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Shared interactive keyboard Composable used in BOTH the live IME and
 * the Companion App Studio live previews (Design, Theme Editor, Make, FX).
 */
@Composable
fun KeyboardSurface(
    layout: KeyboardLayoutSpec,
    symbolLayout: KeyboardLayoutSpec = BuiltInLayouts.SYM_SIMPLE,
    theme: KeyboardThemeSpec,
    fxConfig: KeyFxConfig = KeyFxConfig(),
    shiftState: ShiftState = ShiftState.OFF,
    layerMode: LayerMode = LayerMode.LETTERS,
    keyboardMode: KeyboardMode = KeyboardMode.STANDARD,
    showNumberRow: Boolean = true,
    showLongPressHints: Boolean = true,
    showKeyBordersOverride: Boolean = false,
    fontScale: Float = 1.0f,
    heightPercent: Int = 100,
    transparencyPercent: Int = 100,
    localeLabel: String = "English (India)",
    imeActionLabel: String = "↵",
    longPressDelayMs: Int = 300,
    multiFingerGesturesEnabled: Boolean = true,
    spacebarCursorSwipeEnabled: Boolean = true,
    backspaceSwipeWordDeleteEnabled: Boolean = true,
    isMiniature: Boolean = false,
    onKeyTap: (KeySpec) -> Unit = {},
    onLongPressChar: (String) -> Unit = {},
    onBackspaceRepeat: () -> Unit = {},
    onBackspaceWordDelete: () -> Unit = {},
    onSpacebarCursorMove: (deltaChars: Int) -> Unit = {},
    onMultiFingerGesture: (fingerCount: Int, direction: GestureDirection) -> Unit = { _, _ -> },
    onModeSwitchRequest: (KeyboardMode) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val fxEngine = remember { KeyFxEngine() }

    val activeRows: List<KeyRowSpec> = remember(layout, symbolLayout, layerMode, showNumberRow) {
        when (layerMode) {
            LayerMode.LETTERS -> {
                if (showNumberRow) listOf(BuiltInLayouts.NUMBER_ROW) + layout.rows else layout.rows
            }
            LayerMode.SYMBOLS_1 -> symbolLayout.rows
            LayerMode.SYMBOLS_2 -> symbolLayout.secondaryRows.ifEmpty { symbolLayout.rows }
        }
    }

    val keyById = remember(activeRows) {
        activeRows.flatMap { it.keys }.associateBy { it.id }
    }

    val keyRects = remember(activeRows) { mutableStateMapOf<String, Rect>() }
    val pressedKeyIds = remember(activeRows) { mutableStateMapOf<Long, String>() }
    var activePopupKey by remember(activeRows) { mutableStateOf<Pair<KeySpec, Rect>?>(null) }
    var longPressOptions by remember(activeRows) { mutableStateOf<Pair<KeySpec, Rect>?>(null) }
    var surfaceRootOffset by remember { mutableStateOf(Offset.Zero) }

    val arbiter = remember(density.density) {
        TouchArbiter(TouchArbiterConfig(minTravelPx = 24f * density.density))
    }

    // Floating drag offset for FLOATING mode
    var floatingOffsetX by remember { mutableFloatStateOf(0f) }

    // Drive 120Hz FX animation frames only while effects are alive (keyed on boolean, never frameTickMs)
    LaunchedEffect(fxEngine.hasActiveEffectsState.value) {
        if (!fxEngine.hasActiveEffectsState.value) return@LaunchedEffect
        while (fxEngine.hasActiveEffects()) {
            withFrameMillis { frameMs ->
                fxEngine.prune(frameMs)
            }
        }
    }

    val baseRowHeightDp = if (isMiniature) {
        22.dp
    } else {
        (46f * (heightPercent.coerceIn(75, 130) / 100f)).dp
    }
    val rowGapDp = if (isMiniature) 2.dp else 5.dp
    val keyGapDp = if (isMiniature) 2.dp else 4.dp
    val surfaceAlpha = (transparencyPercent.coerceIn(50, 100) / 100f)

    val bgBrush = remember(theme.backgroundColor, theme.backgroundGradientEnd) {
        val start = Color(theme.backgroundColor)
        val end = theme.backgroundGradientEnd?.let { Color(it) } ?: start
        Brush.verticalGradient(listOf(start, end))
    }

    val wallpaperBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = theme.backgroundImagePath,
        key2 = isMiniature,
    ) {
        val path = theme.backgroundImagePath
        value = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                decodeSampledWallpaper(path, maxDimensionPx = if (isMiniature) 320 else 1440)
            }
        }
    }

    val fontFamily = remember(theme.fontFamily) {
        when (theme.fontFamily) {
            "mono" -> FontFamily.Monospace
            "serif" -> FontFamily.Serif
            "rounded" -> FontFamily.SansSerif
            else -> FontFamily.Default
        }
    }

    val containerModifier = when {
        isMiniature -> modifier.fillMaxWidth()
        keyboardMode == KeyboardMode.ONE_HANDED_LEFT -> modifier.fillMaxWidth()
        keyboardMode == KeyboardMode.ONE_HANDED_RIGHT -> modifier.fillMaxWidth()
        keyboardMode == KeyboardMode.FLOATING -> modifier
            .fillMaxWidth(0.86f)
            .offset { IntOffset(floatingOffsetX.roundToInt(), 0) }
            .shadow(12.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
        else -> modifier.fillMaxWidth()
    }

    Box(
        modifier = containerModifier
            .alpha(surfaceAlpha)
            .background(bgBrush)
    ) {
        val loadedWallpaper = wallpaperBitmap
        if (loadedWallpaper != null) {
            Image(
                bitmap = loadedWallpaper,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        if (theme.backgroundBlurDp > 0f) Modifier.blur(theme.backgroundBlurDp.dp) else Modifier
                    ),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = theme.backgroundDimAlpha))
            )
        }

        // Mode wrapper (One-Handed side handle vs Full/Split)
        Row(modifier = Modifier.fillMaxWidth()) {
            if (!isMiniature && keyboardMode == KeyboardMode.ONE_HANDED_RIGHT) {
                OneHandedSideStrip(
                    isLeftSide = true,
                    accent = Color(theme.accentColor),
                    textColor = Color(theme.contentColorOn(theme.backgroundColor)),
                    onFlip = { onModeSwitchRequest(KeyboardMode.ONE_HANDED_LEFT) },
                    onExpand = { onModeSwitchRequest(KeyboardMode.STANDARD) },
                    modifier = Modifier.width(52.dp).align(Alignment.CenterVertically),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { coords ->
                        surfaceRootOffset = coords.positionInRoot()
                    }
                    .then(
                        if (isMiniature) Modifier else Modifier.pointerInput(
                            activeRows,
                            fxConfig,
                            theme.accentColor,
                            multiFingerGesturesEnabled,
                            spacebarCursorSwipeEnabled,
                            backspaceSwipeWordDeleteEnabled,
                            longPressDelayMs,
                        ) {
                            var longPressJob: Job? = null
                            var backspaceRepeatJob: Job? = null
                            var singlePointerStartX = 0f
                            var singlePointerStartY = 0f
                            var spacebarAccumPx = 0f
                            var singlePointerKeyId: String? = null
                            var singlePointerConsumed = false
                            val spaceStepPx = 14f * density.density
                            val wordDeletePx = 36f * density.density
                            val longPressCancelSlopPx = 18f * density.density

                            awaitEachGesture {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val nowMs = KeyFxEngine.monotonicMillis()
                                    when (event.type) {
                                        PointerEventType.Press -> {
                                            if (longPressOptions != null) {
                                                longPressOptions = null
                                                singlePointerConsumed = true
                                                continue
                                            }
                                            for (change in event.changes) {
                                                if (change.pressed && !change.previousPressed) {
                                                    val pos = change.position
                                                    val hit = hitTestKey(pos, keyRects, keyById.keys) ?: continue
                                                    val keySpec = keyById[hit.first] ?: continue
                                                    val evs = arbiter.onPointerDown(
                                                        pointerId = change.id.value,
                                                        keyId = hit.first,
                                                        x = pos.x,
                                                        y = pos.y,
                                                        timeMs = nowMs,
                                                        multiFingerEnabled = multiFingerGesturesEnabled,
                                                    )
                                                    handleArbiterEvents(
                                                        events = evs,
                                                        keyById = keyById,
                                                        keyRects = keyRects,
                                                        pressedKeyIds = pressedKeyIds,
                                                        fxEngine = fxEngine,
                                                        fxConfig = fxConfig,
                                                        themeAccentArgb = theme.accentColor,
                                                        nowMs = nowMs,
                                                        onShowPopup = { k, r -> activePopupKey = k to r },
                                                        onHidePopup = { activePopupKey = null },
                                                        onKeyTap = onKeyTap,
                                                        onMultiFingerGesture = onMultiFingerGesture,
                                                    )

                                                    if (arbiter.isSinglePointerOnly) {
                                                        singlePointerStartX = pos.x
                                                        singlePointerStartY = pos.y
                                                        spacebarAccumPx = 0f
                                                        singlePointerKeyId = hit.first
                                                        singlePointerConsumed = false
                                                        longPressJob?.cancel()
                                                        backspaceRepeatJob?.cancel()

                                                        if (keySpec.action == KeyActionType.BACKSPACE) {
                                                            backspaceRepeatJob = scope.launch {
                                                                delay(longPressDelayMs.toLong())
                                                                singlePointerConsumed = true
                                                                while (true) {
                                                                    onBackspaceRepeat()
                                                                    delay(55L)
                                                                }
                                                            }
                                                        } else if (keySpec.longPressChars.isNotEmpty()) {
                                                            longPressJob = scope.launch {
                                                                delay(longPressDelayMs.toLong())
                                                                if (arbiter.isSinglePointerOnly && singlePointerKeyId == keySpec.id) {
                                                                    singlePointerConsumed = true
                                                                    longPressOptions = keySpec to hit.second
                                                                    activePopupKey = null
                                                                }
                                                            }
                                                        }
                                                    } else {
                                                        longPressJob?.cancel()
                                                        backspaceRepeatJob?.cancel()
                                                        longPressOptions = null
                                                    }
                                                }
                                            }
                                        }

                                        PointerEventType.Move -> {
                                            for (change in event.changes) {
                                                if (!change.pressed) continue
                                                val pos = change.position
                                                if (
                                                    arbiter.isSinglePointerOnly &&
                                                    hypot(pos.x - singlePointerStartX, pos.y - singlePointerStartY) > longPressCancelSlopPx
                                                ) {
                                                    longPressJob?.cancel()
                                                }
                                                val evs = arbiter.onPointerMove(
                                                    pointerId = change.id.value,
                                                    x = pos.x,
                                                    y = pos.y,
                                                    timeMs = nowMs,
                                                )
                                                handleArbiterEvents(
                                                    events = evs,
                                                    keyById = keyById,
                                                    keyRects = keyRects,
                                                    pressedKeyIds = pressedKeyIds,
                                                    fxEngine = fxEngine,
                                                    fxConfig = fxConfig,
                                                    themeAccentArgb = theme.accentColor,
                                                    nowMs = nowMs,
                                                    onShowPopup = { k, r -> activePopupKey = k to r },
                                                    onHidePopup = { activePopupKey = null },
                                                    onKeyTap = onKeyTap,
                                                    onMultiFingerGesture = onMultiFingerGesture,
                                                )

                                                // Single-pointer spacebar cursor swipe & backspace word delete
                                                if (arbiter.isSinglePointerOnly && longPressOptions == null) {
                                                    val keySpec = singlePointerKeyId?.let { keyById[it] }
                                                    val dx = pos.x - singlePointerStartX
                                                    if (keySpec?.action == KeyActionType.SPACE && spacebarCursorSwipeEnabled) {
                                                        val deltaFromLast = pos.x - (singlePointerStartX + spacebarAccumPx)
                                                        val steps = (deltaFromLast / spaceStepPx).toInt()
                                                        if (steps != 0) {
                                                            singlePointerConsumed = true
                                                            spacebarAccumPx += steps * spaceStepPx
                                                            onSpacebarCursorMove(steps)
                                                            if (fxConfig.applyTrailToAllGestures) {
                                                                fxEngine.emitTrailPoint(
                                                                    change.id.value, pos.x, pos.y, nowMs, fxConfig, theme.accentColor
                                                                )
                                                            }
                                                        }
                                                    } else if (
                                                        keySpec?.action == KeyActionType.BACKSPACE &&
                                                        backspaceSwipeWordDeleteEnabled &&
                                                        !singlePointerConsumed &&
                                                        dx <= -wordDeletePx
                                                    ) {
                                                        singlePointerConsumed = true
                                                        backspaceRepeatJob?.cancel()
                                                        onBackspaceWordDelete()
                                                        if (fxConfig.applyTrailToAllGestures) {
                                                            fxEngine.emitTrailPoint(
                                                                change.id.value, pos.x, pos.y, nowMs, fxConfig, theme.accentColor
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        PointerEventType.Release -> {
                                            longPressJob?.cancel()
                                            backspaceRepeatJob?.cancel()
                                            for (change in event.changes) {
                                                if (!change.pressed && change.previousPressed) {
                                                    val pos = change.position
                                                    val evs = arbiter.onPointerUp(
                                                        pointerId = change.id.value,
                                                        x = pos.x,
                                                        y = pos.y,
                                                        timeMs = nowMs,
                                                    )
                                                    if (!singlePointerConsumed) {
                                                        handleArbiterEvents(
                                                            events = evs,
                                                            keyById = keyById,
                                                            keyRects = keyRects,
                                                            pressedKeyIds = pressedKeyIds,
                                                            fxEngine = fxEngine,
                                                            fxConfig = fxConfig,
                                                            themeAccentArgb = theme.accentColor,
                                                            nowMs = nowMs,
                                                            onShowPopup = { k, r -> activePopupKey = k to r },
                                                            onHidePopup = { activePopupKey = null },
                                                            onKeyTap = onKeyTap,
                                                            onMultiFingerGesture = onMultiFingerGesture,
                                                        )
                                                    } else {
                                                        pressedKeyIds.remove(change.id.value)
                                                        activePopupKey = null
                                                    }
                                                }
                                            }
                                            if (event.changes.none { it.pressed }) {
                                                singlePointerConsumed = false
                                                singlePointerKeyId = null
                                                activePopupKey = null
                                                break
                                            }
                                        }

                                        else -> Unit
                                    }
                                }
                            }
                        }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isMiniature) 3.dp else 4.dp,
                            vertical = if (isMiniature) 3.dp else 5.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(rowGapDp),
                ) {
                    activeRows.forEach { rowSpec ->
                        val insetWeight = rowSpec.horizontalInsetFraction.coerceIn(0f, 0.15f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(baseRowHeightDp),
                            horizontalArrangement = Arrangement.spacedBy(keyGapDp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (insetWeight > 0f) {
                                Spacer(modifier = Modifier.weight(insetWeight * 10f))
                            }

                            val splitMidpoint = if (!isMiniature && keyboardMode == KeyboardMode.SPLIT) {
                                rowSpec.keys.size / 2
                            } else {
                                -1
                            }

                            rowSpec.keys.forEachIndexed { idx, keySpec ->
                                if (idx == splitMidpoint && splitMidpoint > 0) {
                                    Spacer(modifier = Modifier.width(36.dp))
                                }

                                val isPressed = pressedKeyIds.values.contains(keySpec.id)
                                val displayLabel = resolveKeyDisplayLabel(
                                    keySpec = keySpec,
                                    shiftState = shiftState,
                                    localeLabel = localeLabel,
                                    imeActionLabel = imeActionLabel,
                                )

                                KeyCap(
                                    keySpec = keySpec,
                                    label = displayLabel,
                                    hint = if (showLongPressHints && !isMiniature) {
                                        keySpec.longPressChars.firstOrNull()
                                    } else null,
                                    isPressed = isPressed,
                                    isShiftCaps = keySpec.action == KeyActionType.SHIFT && shiftState == ShiftState.CAPS_LOCK,
                                    isShiftActive = keySpec.action == KeyActionType.SHIFT && shiftState != ShiftState.OFF,
                                    theme = theme,
                                    fxConfig = fxConfig,
                                    showBordersOverride = showKeyBordersOverride,
                                    fontFamily = fontFamily,
                                    fontScale = fontScale,
                                    isMiniature = isMiniature,
                                    modifier = Modifier
                                        .weight(keySpec.weight)
                                        .fillMaxHeight()
                                        .onGloballyPositioned { coords ->
                                            if (!isMiniature) {
                                                val rootPos = coords.positionInRoot()
                                                val relX = rootPos.x - surfaceRootOffset.x
                                                val relY = rootPos.y - surfaceRootOffset.y
                                                keyRects[keySpec.id] = Rect(
                                                    offset = Offset(relX, relY),
                                                    size = Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                                                )
                                            }
                                        },
                                )
                            }

                            if (insetWeight > 0f) {
                                Spacer(modifier = Modifier.weight(insetWeight * 10f))
                            }
                        }
                    }
                }

                // 120Hz Hardware-Accelerated Canvas FX & Gesture Trail Overlay
                if (!isMiniature) {
                    val tick = fxEngine.frameTickMs.longValue
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val now = if (tick > 0L) tick else KeyFxEngine.monotonicMillis()
                        val glowStrokePx = fxConfig.glowRadiusDp.coerceIn(4f, 28f)

                        // Ripples & Color Wave Cascades
                        for (r in fxEngine.ripples) {
                            val t = ((now - r.startMs).toFloat() / r.durationMs).coerceIn(0f, 1f)
                            val radius = r.maxRadiusPx * t
                            val alpha = (1f - t) * fxConfig.effectIntensity.coerceIn(0.2f, 1f) * 0.55f
                            val color = Color(r.colorArgb).copy(alpha = alpha)
                            if (r.isCascade) {
                                drawCircle(
                                    color = color,
                                    radius = radius,
                                    center = Offset(r.x, r.y),
                                    style = Stroke(width = (18f * (1f - t)).coerceAtLeast(3f)),
                                )
                            } else {
                                drawCircle(color = color, radius = radius, center = Offset(r.x, r.y))
                            }
                        }

                        // Neon Edge Glows
                        for (g in fxEngine.glows) {
                            val t = ((now - g.startMs).toFloat() / g.durationMs).coerceIn(0f, 1f)
                            val alpha = (1f - t) * fxConfig.effectIntensity.coerceIn(0.2f, 1f) * 0.85f
                            val color = Color(g.colorArgb).copy(alpha = alpha)
                            val rad = theme.keyCornerRadiusDp.dp.toPx()
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(g.cx - g.width / 2f, g.cy - g.height / 2f),
                                size = Size(g.width, g.height),
                                cornerRadius = CornerRadius(rad, rad),
                                style = Stroke(width = (glowStrokePx * 0.35f * (1f - t * 0.4f)).coerceAtLeast(2f)),
                            )
                        }

                        // Particle Bursts & Matrix Sparks
                        for (p in fxEngine.particles) {
                            val elapsedSec = ((now - p.startMs).toFloat() / 1000f).coerceAtLeast(0f)
                            val t = ((now - p.startMs).toFloat() / p.lifetimeMs).coerceIn(0f, 1f)
                            val px = p.x + p.vx * elapsedSec
                            val py = p.y + p.vy * elapsedSec
                            val alpha = (1f - t) * fxConfig.effectIntensity.coerceIn(0.2f, 1f)
                            val color = Color(p.colorArgb).copy(alpha = alpha)
                            if (p.isMatrixStreak) {
                                drawLine(
                                    color = color,
                                    start = Offset(px, py),
                                    end = Offset(px, py + p.sizePx * 4f),
                                    strokeWidth = p.sizePx * 0.7f,
                                    cap = StrokeCap.Round,
                                )
                            } else {
                                drawCircle(
                                    color = color,
                                    radius = p.sizePx * (1f - t * 0.5f),
                                    center = Offset(px, py),
                                )
                            }
                        }

                        // Multi-Finger Gesture Trails
                        if (fxEngine.trailPoints.size >= 2 && fxConfig.gestureTrail != GestureTrailStyle.NONE) {
                            val grouped = fxEngine.trailPoints.groupBy { it.pointerId }
                            for ((_, pts) in grouped) {
                                if (pts.size < 2) continue
                                for (i in 1 until pts.size) {
                                    val a = pts[i - 1]
                                    val b = pts[i]
                                    val age = ((now - b.timestampMs).toFloat() / 380f).coerceIn(0f, 1f)
                                    val widthPx = when (fxConfig.gestureTrail) {
                                        GestureTrailStyle.INK_STROKE -> (14f * (1f - age)).coerceAtLeast(2f)
                                        GestureTrailStyle.NEON_RIBBON, GestureTrailStyle.RAINBOW_GLOW -> (11f * (1f - age)).coerceAtLeast(2f)
                                        else -> (6f * (1f - age)).coerceAtLeast(1.5f)
                                    }
                                    drawLine(
                                        color = Color(b.colorArgb).copy(alpha = (1f - age) * 0.85f),
                                        start = Offset(a.x, a.y),
                                        end = Offset(b.x, b.y),
                                        strokeWidth = widthPx,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                        }
                    }

                    // Key preview popup bubble
                    if (fxConfig.showKeyPopup && activePopupKey != null && longPressOptions == null) {
                        val (keySpec, rect) = activePopupKey!!
                        if (keySpec.action == KeyActionType.CHARACTER) {
                            val label = resolveKeyDisplayLabel(keySpec, shiftState, localeLabel, imeActionLabel)
                            val scaleBoost = if (fxConfig.pressEffect == KeyPressEffect.POPUP_BUBBLE) 1.18f else 1.0f
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .zIndex(20f)
                                    .offset {
                                        IntOffset(
                                            x = (rect.center.x - 26.dp.toPx()).roundToInt().coerceAtLeast(4),
                                            y = (rect.top - 58.dp.toPx()).roundToInt().coerceAtLeast(2),
                                        )
                                    }
                                    .width(52.dp)
                                    .height(54.dp)
                                    .scale(scaleBoost)
                                    .shadow(8.dp, RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(theme.keyPressedColor))
                                    .border(1.dp, Color(theme.accentColor).copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                            ) {
                                Text(
                                    text = label,
                                    color = Color(theme.contentColorOn(theme.keyPressedColor)),
                                    fontSize = (24 * fontScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily,
                                )
                            }
                        }
                    }

                    // Long-press secondary characters popup overlay
                    longPressOptions?.let { (keySpec, rect) ->
                        Row(
                            modifier = Modifier
                                .zIndex(30f)
                                .offset {
                                    val popupW = (keySpec.longPressChars.size * 40 + 16).dp.toPx()
                                    IntOffset(
                                        x = (rect.center.x - popupW / 2f).roundToInt().coerceAtLeast(6),
                                        y = (rect.top - 52.dp.toPx()).roundToInt().coerceAtLeast(2),
                                    )
                                }
                                .shadow(10.dp, RoundedCornerShape(12.dp))
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(theme.modifierKeyColor))
                                .border(1.dp, Color(theme.accentColor), RoundedCornerShape(12.dp))
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            keySpec.longPressChars.forEach { alt ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(theme.keyBackgroundColor))
                                        .clickable {
                                            onLongPressChar(alt)
                                            longPressOptions = null
                                        },
                                ) {
                                    Text(
                                        text = alt,
                                        color = Color(theme.contentColorOn(theme.keyBackgroundColor)),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isMiniature && keyboardMode == KeyboardMode.ONE_HANDED_LEFT) {
                OneHandedSideStrip(
                    isLeftSide = false,
                    accent = Color(theme.accentColor),
                    textColor = Color(theme.contentColorOn(theme.backgroundColor)),
                    onFlip = { onModeSwitchRequest(KeyboardMode.ONE_HANDED_RIGHT) },
                    onExpand = { onModeSwitchRequest(KeyboardMode.STANDARD) },
                    modifier = Modifier.width(52.dp).align(Alignment.CenterVertically),
                )
            }
        }
    }
}

@Composable
private fun OneHandedSideStrip(
    isLeftSide: Boolean,
    accent: Color,
    textColor: Color,
    onFlip: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(40.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.2f))
                .clickable(onClick = onExpand),
        ) {
            Text("⤢", color = textColor, fontSize = 18.sp)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(40.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(textColor.copy(alpha = 0.1f))
                .clickable(onClick = onFlip),
        ) {
            Text(if (isLeftSide) "◀" else "▶", color = textColor, fontSize = 16.sp)
        }
    }
}

@Composable
private fun KeyCap(
    keySpec: KeySpec,
    label: String,
    hint: String?,
    isPressed: Boolean,
    isShiftCaps: Boolean,
    isShiftActive: Boolean,
    theme: KeyboardThemeSpec,
    fxConfig: KeyFxConfig,
    showBordersOverride: Boolean,
    fontFamily: FontFamily,
    fontScale: Float,
    isMiniature: Boolean,
    modifier: Modifier = Modifier,
) {
    val corner = (if (isMiniature) theme.keyCornerRadiusDp * 0.45f else theme.keyCornerRadiusDp).dp
    val shape = RoundedCornerShape(corner)

    val baseBgArgb = when {
        isPressed -> theme.keyPressedColor
        keySpec.action == KeyActionType.ENTER -> theme.actionKeyColor
        keySpec.isModifier -> theme.modifierKeyColor
        else -> theme.keyBackgroundColor
    }
    val baseBg = Color(baseBgArgb).copy(alpha = theme.keyOpacity.coerceIn(0.15f, 1f))

    val textColor = when {
        keySpec.action == KeyActionType.SHIFT && isShiftActive ->
            Color(theme.contentColorOn(baseBgArgb, theme.accentColor, minContrast = 3.0))
        else -> Color(theme.contentColorOn(baseBgArgb, theme.keyTextColor))
    }

    val borderWidth = when {
        theme.keyBorderWidthDp > 0f -> (if (isMiniature) 0.5f else theme.keyBorderWidthDp).dp
        showBordersOverride -> (if (isMiniature) 0.4f else 0.8f).dp
        else -> 0.dp
    }
    val borderColor = theme.keyBorderColor?.let { Color(it) }
        ?: Color(theme.contentColorOn(baseBgArgb)).copy(alpha = 0.22f)

    val scale = if (isPressed && fxConfig.pressEffect == KeyPressEffect.SCALE_BOUNCE && !isMiniature) {
        0.90f
    } else {
        1.0f
    }

    val fontSizeSp = when {
        isMiniature -> if (label.length > 2) 6f else 8f
        keySpec.action == KeyActionType.SPACE -> 13f * fontScale
        label.length > 2 -> 14f * fontScale
        else -> 21f * fontScale
    }

    Box(
        modifier = modifier
            .scale(scale)
            .then(if (theme.keyShadowEnabled && !isMiniature) Modifier.shadow(2.dp, shape) else Modifier)
            .clip(shape)
            .background(baseBg)
            .then(if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, shape) else Modifier),
    ) {
        if (hint != null) {
            Text(
                text = hint,
                color = Color(theme.contentColorOn(baseBgArgb, theme.secondaryTextColor, minContrast = 3.5)),
                fontSize = (9.5f * fontScale).sp,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 4.dp),
            )
        }

        when {
            keySpec.action == KeyActionType.EMOJI -> {
                Icon(
                    imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                    contentDescription = "Emoji",
                    tint = textColor,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size((if (isMiniature) 11f else 22f * fontScale).dp),
                )
            }
            keySpec.action == KeyActionType.ENTER && (label == "Search" || label == "🔍") -> {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = textColor,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size((if (isMiniature) 11f else 22f * fontScale).dp),
                )
            }
            keySpec.action == KeyActionType.ENTER && (label == "Send" || label == "➤") -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = textColor,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size((if (isMiniature) 11f else 20f * fontScale).dp),
                )
            }
            keySpec.action == KeyActionType.ENTER && label == "↵" -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
                    contentDescription = "Enter",
                    tint = textColor,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size((if (isMiniature) 11f else 22f * fontScale).dp),
                )
            }
            else -> {
                Text(
                    text = if (isShiftCaps) "⇪" else label,
                    color = textColor,
                    fontSize = fontSizeSp.sp,
                    fontWeight = if (theme.fontBold || keySpec.isModifier) FontWeight.SemiBold else FontWeight.Normal,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

private fun resolveKeyDisplayLabel(
    keySpec: KeySpec,
    shiftState: ShiftState,
    localeLabel: String,
    imeActionLabel: String,
): String = when (keySpec.action) {
    KeyActionType.SPACE -> localeLabel
    KeyActionType.ENTER -> imeActionLabel
    KeyActionType.CHARACTER -> {
        if (shiftState != ShiftState.OFF && keySpec.label.length == 1 && keySpec.label[0].isLetter()) {
            keySpec.label.uppercase()
        } else {
            keySpec.label
        }
    }
    else -> keySpec.label
}

private fun decodeSampledWallpaper(path: String, maxDimensionPx: Int): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sampleSize = 1
    val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
    while (maxSide / (sampleSize * 2) >= maxDimensionPx) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
}.getOrNull()

private fun hitTestKey(
    pos: Offset,
    rects: Map<String, Rect>,
    validKeys: Set<String>,
): Pair<String, Rect>? {
    // Exact hit first (strictly restricted to active layer keys)
    rects.entries.firstOrNull { (id, r) -> id in validKeys && r.contains(pos) }?.let { return it.key to it.value }
    // Nearest key within modest gap tolerance so tapping between keys still works seamlessly
    var bestKey: String? = null
    var bestRect: Rect? = null
    var bestDistSq = Float.MAX_VALUE
    for ((id, r) in rects) {
        if (id !in validKeys) continue
        val cx = pos.x.coerceIn(r.left, r.right)
        val cy = pos.y.coerceIn(r.top, r.bottom)
        val dx = pos.x - cx
        val dy = pos.y - cy
        val d2 = dx * dx + dy * dy
        if (d2 < bestDistSq) {
            bestDistSq = d2
            bestKey = id
            bestRect = r
        }
    }
    return if (bestKey != null && bestRect != null && bestDistSq <= 48f * 48f) {
        bestKey to bestRect
    } else {
        null
    }
}

private fun handleArbiterEvents(
    events: List<ArbiterEvent>,
    keyById: Map<String, KeySpec>,
    keyRects: Map<String, Rect>,
    pressedKeyIds: MutableMap<Long, String>,
    fxEngine: KeyFxEngine,
    fxConfig: KeyFxConfig,
    themeAccentArgb: Long,
    nowMs: Long,
    onShowPopup: (KeySpec, Rect) -> Unit,
    onHidePopup: () -> Unit,
    onKeyTap: (KeySpec) -> Unit,
    onMultiFingerGesture: (Int, GestureDirection) -> Unit,
) {
    for (ev in events) {
        when (ev) {
            is ArbiterEvent.KeyDownVisual -> {
                pressedKeyIds[ev.pointerId] = ev.keyId
                val keySpec = keyById[ev.keyId]
                val rect = keyRects[ev.keyId]
                if (keySpec != null && rect != null) {
                    onShowPopup(keySpec, rect)
                    fxEngine.emitKeyPress(
                        keyId = ev.keyId,
                        cx = rect.center.x,
                        cy = rect.center.y,
                        keyWidth = rect.width,
                        keyHeight = rect.height,
                        nowMs = nowMs,
                        config = fxConfig,
                        themeAccentArgb = themeAccentArgb,
                    )
                }
            }
            is ArbiterEvent.KeyTapCommit -> {
                pressedKeyIds.remove(ev.pointerId)
                onHidePopup()
                keyById[ev.keyId]?.let(onKeyTap)
            }
            is ArbiterEvent.KeyVisualCancel -> {
                pressedKeyIds.remove(ev.pointerId)
                onHidePopup()
            }
            is ArbiterEvent.GestureTrailMove -> {
                fxEngine.emitTrailPoint(ev.pointerId, ev.x, ev.y, ev.timeMs, fxConfig, themeAccentArgb)
            }
            is ArbiterEvent.GestureConfirmed -> {
                pressedKeyIds.clear()
                onHidePopup()
                fxEngine.cancelRecentSince(ev.candidateStartMs)
                onMultiFingerGesture(ev.fingerCount, ev.direction)
            }
        }
    }
}
