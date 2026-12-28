package io.github.aayushvaishnav.lowkey.ime.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import kotlin.math.roundToInt
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.core.animation.KeyPressEffect
import io.github.aayushvaishnav.lowkey.core.prefs.KeyboardMode
import io.github.aayushvaishnav.lowkey.core.prefs.ToolbarSlot
import io.github.aayushvaishnav.lowkey.core.theme.BuiltInThemes
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec

/**
 * Samsung-inspired 44dp top toolbar that automatically switches to a 3-slot local
 * suggestion strip while typing, and hides the Clipboard slot whenever locked.
 */
@Composable
fun KeyboardToolbar(
    slots: List<ToolbarSlot>,
    suggestions: List<String>,
    currentWord: String,
    forceToolbarVisible: Boolean,
    canShowHistoryUi: Boolean,
    incognitoMode: Boolean,
    theme: KeyboardThemeSpec,
    onSlotClick: (ToolbarSlot) -> Unit,
    onSuggestionClick: (String) -> Unit,
    onToggleForceToolbar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = Color(theme.toolbarBackgroundColor)
    val iconColor = Color(theme.contentColorOn(theme.toolbarBackgroundColor))
    val accent = Color(theme.accentColor)
    val showSuggestions = currentWord.isNotEmpty() && suggestions.isNotEmpty() && !forceToolbarVisible

    AnimatedContent(
        targetState = showSuggestions,
        transitionSpec = {
            if (targetState) {
                (fadeIn(tween(120)) + slideInVertically(tween(130)) { -it / 3 }) togetherWith
                    (fadeOut(tween(90)) + slideOutVertically(tween(100)) { it / 3 })
            } else {
                (fadeIn(tween(120)) + slideInVertically(tween(130)) { it / 3 }) togetherWith
                    (fadeOut(tween(90)) + slideOutVertically(tween(100)) { -it / 3 })
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(bgColor)
            .padding(horizontal = 6.dp),
        label = "toolbar_suggestions_swap",
    ) { showingSuggestions ->
        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showingSuggestions) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleForceToolbar),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Show toolbar",
                        tint = iconColor.copy(alpha = 0.8f),
                    )
                }
                suggestions.take(3).forEachIndexed { idx, suggestion ->
                    if (idx > 0) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(18.dp)
                                .background(iconColor.copy(alpha = 0.16f))
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSuggestionClick(suggestion) }
                            .padding(horizontal = 6.dp),
                    ) {
                        Text(
                            text = suggestion,
                            color = if (idx == 0) accent else iconColor,
                            fontSize = 15.sp,
                            fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                val visibleSlots = slots.filter { slot ->
                    if (slot == ToolbarSlot.CLIPBOARD && !canShowHistoryUi) false else true
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    visibleSlots.forEach { slot ->
                        val tint = when {
                            slot == ToolbarSlot.INCOGNITO && incognitoMode -> accent
                            slot == ToolbarSlot.VOICE -> iconColor
                            else -> iconColor.copy(alpha = 0.9f)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onSlotClick(slot) },
                        ) {
                            Icon(
                                imageVector = iconForSlot(slot),
                                contentDescription = slot.displayName,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                            if (slot == ToolbarSlot.OVERFLOW && incognitoMode) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun iconForSlot(slot: ToolbarSlot): ImageVector = when (slot) {
    ToolbarSlot.VOICE -> Icons.Rounded.Mic
    ToolbarSlot.EMOJI -> Icons.Rounded.SentimentSatisfiedAlt
    ToolbarSlot.TOOLS -> Icons.Rounded.OpenWith
    ToolbarSlot.CLIPBOARD -> Icons.Rounded.ContentPaste
    ToolbarSlot.SETTINGS -> Icons.Rounded.Settings
    ToolbarSlot.OVERFLOW -> Icons.Rounded.MoreHoriz
    ToolbarSlot.TEXT_EDIT -> Icons.Rounded.OpenWith
    ToolbarSlot.THEMES -> Icons.Rounded.Palette
    ToolbarSlot.INCOGNITO -> Icons.Rounded.Security
}

private enum class OverflowSubMenu { NONE, MODES, THEMES, RESIZE, FX }

/**
 * 4x2 overflow drawer inside the IME: Modes, Text Editing, Themes, Voice Model,
 * Resize, FX, Incognito, and Settings/Edit Toolbar.
 */
@Composable
fun OverflowDrawerPanel(
    theme: KeyboardThemeSpec,
    currentMode: KeyboardMode,
    currentHeightPercent: Int,
    currentPressEffect: KeyPressEffect,
    incognitoMode: Boolean,
    allThemes: List<KeyboardThemeSpec>,
    onBackToKeyboard: () -> Unit,
    onSelectMode: (KeyboardMode) -> Unit,
    onOpenTextEdit: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onOpenVoicePanel: () -> Unit,
    onChangeHeightPercent: (Int) -> Unit,
    onSelectPressEffect: (KeyPressEffect) -> Unit,
    onToggleIncognito: () -> Unit,
    onOpenSettings: () -> Unit,
    panelHeightDp: Dp = 280.dp,
) {
    var subMenu by remember { mutableStateOf(OverflowSubMenu.NONE) }
    val bg = Color(theme.backgroundColor)
    val cardBg = Color(theme.modifierKeyColor)
    val fg = Color(theme.contentColorOn(theme.backgroundColor))
    val accent = Color(theme.accentColor)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeightDp)
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = when (subMenu) {
                    OverflowSubMenu.NONE -> "Quick Tools"
                    OverflowSubMenu.MODES -> "Keyboard Modes"
                    OverflowSubMenu.THEMES -> "Quick Themes"
                    OverflowSubMenu.RESIZE -> "Keyboard Height ($currentHeightPercent%)"
                    OverflowSubMenu.FX -> "Key Press FX"
                },
                color = fg,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (subMenu == OverflowSubMenu.NONE) "Done" else "Back",
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        if (subMenu == OverflowSubMenu.NONE) onBackToKeyboard() else subMenu = OverflowSubMenu.NONE
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        Spacer(Modifier.height(10.dp))

        AnimatedContent(
            targetState = subMenu,
            transitionSpec = {
                val forward = targetState != OverflowSubMenu.NONE
                if (forward) {
                    (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)) { it / 5 } + fadeIn(tween(140))) togetherWith
                        (slideOutHorizontally(tween(110)) { -it / 8 } + fadeOut(tween(100)))
                } else {
                    (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)) { -it / 5 } + fadeIn(tween(140))) togetherWith
                        (slideOutHorizontally(tween(110)) { it / 8 } + fadeOut(tween(100)))
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "overflow_submenu",
        ) { currentSubMenu ->
        when (currentSubMenu) {
            OverflowSubMenu.NONE -> {
                Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                val row1 = listOf(
                    Triple("Modes", Icons.Rounded.GridView) { subMenu = OverflowSubMenu.MODES },
                    Triple("Text Edit", Icons.Rounded.OpenWith) { onOpenTextEdit() },
                    Triple("Themes", Icons.Rounded.Palette) { subMenu = OverflowSubMenu.THEMES },
                    Triple("Voice AI", Icons.Rounded.Mic) { onOpenVoicePanel() },
                )
                val row2 = listOf(
                    Triple("Resize", Icons.Rounded.Height) { subMenu = OverflowSubMenu.RESIZE },
                    Triple("FX", Icons.Rounded.AutoAwesome) { subMenu = OverflowSubMenu.FX },
                    Triple(if (incognitoMode) "Incognito ON" else "Incognito", Icons.Rounded.Security) { onToggleIncognito() },
                    Triple("Settings", Icons.Rounded.Tune) { onOpenSettings() },
                )
                listOf(row1, row2).forEach { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { (label, icon, action) ->
                            val highlighted = label == "Incognito ON"
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (highlighted) accent.copy(alpha = 0.22f) else cardBg)
                                    .clickable(onClick = action),
                            ) {
                                Icon(icon, contentDescription = label, tint = if (highlighted) accent else fg, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(5.dp))
                                Text(label, color = if (highlighted) accent else fg, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
                }
            }

            OverflowSubMenu.MODES -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KeyboardMode.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { mode ->
                                val selected = mode == currentMode
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) accent.copy(alpha = 0.25f) else cardBg)
                                        .clickable { onSelectMode(mode) },
                                ) {
                                    Text(
                                        text = mode.displayName,
                                        color = if (selected) accent else fg,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OverflowSubMenu.THEMES -> {
                val themes = allThemes.ifEmpty { BuiltInThemes.ALL }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(themes) { spec ->
                        val active = spec.id == theme.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(104.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) accent.copy(alpha = 0.22f) else cardBg)
                                .clickable { onSelectTheme(spec.id) }
                                .padding(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(spec.backgroundColor))
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(3) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(24.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(spec.keyBackgroundColor))
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(spec.name, color = if (active) accent else fg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            OverflowSubMenu.RESIZE -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Slider(
                        value = currentHeightPercent.toFloat(),
                        onValueChange = { onChangeHeightPercent(it.roundToInt()) },
                        valueRange = 75f..130f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Compact (75%)", color = fg.copy(alpha = 0.65f), fontSize = 12.sp)
                        Text("Default (100%)", color = accent, fontSize = 12.sp, modifier = Modifier.clickable { onChangeHeightPercent(100) })
                        Text("Tall (130%)", color = fg.copy(alpha = 0.65f), fontSize = 12.sp)
                    }
                }
            }

            OverflowSubMenu.FX -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyPressEffect.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { fx ->
                                val selected = fx == currentPressEffect
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) accent.copy(alpha = 0.25f) else cardBg)
                                        .clickable { onSelectPressEffect(fx) },
                                ) {
                                    Text(
                                        text = fx.displayName,
                                        color = if (selected) accent else fg,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
