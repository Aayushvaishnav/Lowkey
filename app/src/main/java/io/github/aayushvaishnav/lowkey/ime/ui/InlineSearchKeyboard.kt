package io.github.aayushvaishnav.lowkey.ime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.core.animation.KeyFxConfig
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.layout.KeyActionType
import io.github.aayushvaishnav.lowkey.core.layout.KeyboardLayoutSpec
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec
import io.github.aayushvaishnav.lowkey.ime.LayerMode
import io.github.aayushvaishnav.lowkey.ime.ShiftState

/**
 * In-IME query bar that displays the typed filter text without relying on
 * BasicTextField soft-keyboard focus (which cannot open inside an IME window).
 */
@Composable
fun InlineSearchBar(
    query: String,
    placeholder: String,
    theme: KeyboardThemeSpec,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardBg = Color(theme.modifierKeyColor)
    val fg = Color(theme.contentColorOn(theme.modifierKeyColor))
    val secondary = Color(theme.contentColorOn(theme.modifierKeyColor, theme.secondaryTextColor, minContrast = 3.5))
    val accent = Color(theme.accentColor)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(cardBg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = if (query.isEmpty()) placeholder else "$query|",
            color = if (query.isEmpty()) secondary else fg,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (query.isNotEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClear),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = accent,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/**
 * Compact inline keyboard that routes key taps directly into an in-IME panel's
 * search query state (Emoji / History search).
 */
@Composable
fun InlineSearchKeyboard(
    query: String,
    onQueryChange: (String) -> Unit,
    onDone: () -> Unit,
    theme: KeyboardThemeSpec,
    languageLayout: KeyboardLayoutSpec = BuiltInLayouts.EN_SIMPLE,
    symbolLayout: KeyboardLayoutSpec = BuiltInLayouts.SYM_SIMPLE,
    fxConfig: KeyFxConfig = KeyFxConfig(),
) {
    var shiftState by remember { mutableStateOf(ShiftState.OFF) }
    var layerMode by remember { mutableStateOf(LayerMode.LETTERS) }

    fun appendChar(raw: String) {
        val out = if (shiftState != ShiftState.OFF && raw.length == 1 && raw[0].isLetter()) {
            raw.uppercase()
        } else {
            raw
        }
        if (shiftState == ShiftState.SHIFTED && raw.isNotEmpty() && raw[0].isLetter()) {
            shiftState = ShiftState.OFF
        }
        onQueryChange(query + out)
    }

    fun deleteLast() {
        if (query.isEmpty()) return
        val lastIdx = query.length - 1
        val del = if (
            lastIdx > 0 &&
            Character.isLowSurrogate(query[lastIdx]) &&
            Character.isHighSurrogate(query[lastIdx - 1])
        ) 2 else 1
        onQueryChange(query.dropLast(del))
    }

    KeyboardSurface(
        layout = languageLayout,
        symbolLayout = symbolLayout,
        theme = theme,
        fxConfig = fxConfig,
        shiftState = shiftState,
        layerMode = layerMode,
        showNumberRow = false,
        showLongPressHints = false,
        heightPercent = 76,
        imeActionLabel = "Done",
        multiFingerGesturesEnabled = false,
        spacebarCursorSwipeEnabled = false,
        backspaceSwipeWordDeleteEnabled = false,
        onKeyTap = { key ->
            when (key.action) {
                KeyActionType.CHARACTER, KeyActionType.COMMA, KeyActionType.PERIOD -> appendChar(key.output)
                KeyActionType.SPACE -> onQueryChange("$query ")
                KeyActionType.BACKSPACE -> deleteLast()
                KeyActionType.SHIFT -> {
                    shiftState = when (shiftState) {
                        ShiftState.OFF -> ShiftState.SHIFTED
                        ShiftState.SHIFTED -> ShiftState.CAPS_LOCK
                        ShiftState.CAPS_LOCK -> ShiftState.OFF
                    }
                }
                KeyActionType.SYMBOLS -> {
                    layerMode = if (layerMode == LayerMode.LETTERS) LayerMode.SYMBOLS_1 else LayerMode.LETTERS
                }
                KeyActionType.SYMBOLS_PAGE_2 -> {
                    layerMode = if (layerMode == LayerMode.SYMBOLS_1) LayerMode.SYMBOLS_2 else LayerMode.SYMBOLS_1
                }
                KeyActionType.ENTER, KeyActionType.DISMISS -> onDone()
                else -> Unit
            }
        },
        onLongPressChar = { ch -> appendChar(ch) },
        onBackspaceRepeat = { deleteLast() },
        modifier = Modifier.fillMaxWidth(),
    )
}
