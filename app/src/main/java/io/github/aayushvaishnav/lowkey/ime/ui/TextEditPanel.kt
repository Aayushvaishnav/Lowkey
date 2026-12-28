package io.github.aayushvaishnav.lowkey.ime.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SelectAll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec

@Composable
fun TextEditPanel(
    theme: KeyboardThemeSpec,
    onBackToKeyboard: () -> Unit,
    onMoveLeft: (Boolean) -> Unit,
    onMoveRight: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCursorStart: () -> Unit,
    onCursorEnd: () -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPaste: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onBackspace: () -> Unit,
    panelHeightDp: Dp = 280.dp,
) {
    var selectMode by remember { mutableStateOf(false) }

    val bg = Color(theme.backgroundColor)
    val keyBg = Color(theme.keyBackgroundColor)
    val modBg = Color(theme.modifierKeyColor)
    val actionBg = Color(theme.actionKeyColor)
    val fg = Color(theme.contentColorOn(theme.backgroundColor))
    val keyFg = Color(theme.contentColorOn(theme.keyBackgroundColor))
    val modFg = Color(theme.contentColorOn(theme.modifierKeyColor))
    val actionFg = Color(theme.contentColorOn(theme.actionKeyColor))
    val accent = Color(theme.accentColor)

    val selectBg by animateColorAsState(
        targetValue = if (selectMode) actionBg else modBg,
        animationSpec = tween(140),
        label = "select_bg",
    )
    val selectFg by animateColorAsState(
        targetValue = if (selectMode) actionFg else modFg,
        animationSpec = tween(140),
        label = "select_fg",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeightDp)
            .background(bg)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBackToKeyboard),
                ) {
                    Icon(Icons.Rounded.Keyboard, contentDescription = "Keyboard", tint = fg)
                }
                Text("Text Editing", color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditPill("Undo", Icons.AutoMirrored.Rounded.Undo, modBg, modFg, onUndo)
                EditPill("Redo", Icons.AutoMirrored.Rounded.Redo, modBg, modFg, onRedo)
            }
        }

        // Main D-Pad + Clipboard Grid
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Left: 4-way D-Pad + Select Toggle
            Column(
                modifier = Modifier.weight(1.4f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EditKey("Start", modBg, modFg, Modifier.weight(1f), onCursorStart)
                    EditIconKey(Icons.Rounded.KeyboardArrowUp, "Up", keyBg, keyFg, Modifier.weight(1f), onMoveUp)
                    EditKey("End", modBg, modFg, Modifier.weight(1f), onCursorEnd)
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EditIconKey(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Left", keyBg, keyFg, Modifier.weight(1f)) {
                        onMoveLeft(selectMode)
                    }
                    EditKey(
                        label = if (selectMode) "Selecting" else "Select",
                        bg = selectBg,
                        fg = selectFg,
                        modifier = Modifier.weight(1f),
                        onClick = { selectMode = !selectMode },
                    )
                    EditIconKey(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Right", keyBg, keyFg, Modifier.weight(1f)) {
                        onMoveRight(selectMode)
                    }
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EditKey("Select All", modBg, modFg, Modifier.weight(1f), onSelectAll)
                    EditIconKey(Icons.Rounded.KeyboardArrowDown, "Down", keyBg, keyFg, Modifier.weight(1f), onMoveDown)
                    EditIconKey(Icons.AutoMirrored.Rounded.Backspace, "Backspace", modBg, modFg, Modifier.weight(1f), onBackspace)
                }
            }

            // Right: Copy / Cut / Paste
            Column(
                modifier = Modifier.weight(0.75f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EditPillColumn("Copy", Icons.Rounded.ContentCopy, keyBg, keyFg, Modifier.weight(1f), onCopy)
                EditPillColumn("Cut", Icons.Rounded.ContentCut, keyBg, keyFg, Modifier.weight(1f), onCut)
                EditPillColumn("Paste", Icons.Rounded.ContentPaste, actionBg, actionFg, Modifier.weight(1f), onPaste)
            }
        }
    }
}

@Composable
private fun EditPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
        Text(label, color = fg, fontSize = 12.sp)
    }
}

@Composable
private fun EditKey(
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick),
    ) {
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun EditIconKey(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    bg: Color,
    fg: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = desc, tint = fg, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun EditPillColumn(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: Color,
    fg: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(6.dp))
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
