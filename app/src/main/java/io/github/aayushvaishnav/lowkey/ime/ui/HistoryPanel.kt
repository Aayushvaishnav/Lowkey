package io.github.aayushvaishnav.lowkey.ime.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.core.animation.KeyFxConfig
import io.github.aayushvaishnav.lowkey.core.db.ClipboardItemEntity
import io.github.aayushvaishnav.lowkey.core.db.TypingHistoryEntity
import io.github.aayushvaishnav.lowkey.core.db.VoiceHistoryEntity
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.layout.KeyboardLayoutSpec
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryTab(val label: String) {
    CLIPBOARD("Clipboard"),
    VOICE("Voice"),
    TYPING("Typing"),
}

@Composable
fun HistoryPanel(
    theme: KeyboardThemeSpec,
    clipboardItems: List<ClipboardItemEntity>,
    voiceItems: List<VoiceHistoryEntity>,
    typingItems: List<TypingHistoryEntity>,
    typingHistoryEnabled: Boolean,
    incognitoMode: Boolean,
    onBackToKeyboard: () -> Unit,
    onInsertText: (String) -> Unit,
    onTogglePinClipboard: (Long, Boolean) -> Unit,
    onDeleteClipboard: (Long) -> Unit,
    onClearClipboard: () -> Unit,
    onDeleteVoice: (Long) -> Unit,
    onClearVoice: () -> Unit,
    onDeleteTyping: (Long) -> Unit,
    onClearTyping: () -> Unit,
    onToggleIncognito: () -> Unit,
    languageLayout: KeyboardLayoutSpec = BuiltInLayouts.EN_SIMPLE,
    symbolLayout: KeyboardLayoutSpec = BuiltInLayouts.SYM_SIMPLE,
    fxConfig: KeyFxConfig = KeyFxConfig(),
    panelHeightDp: Dp = 280.dp,
) {
    var activeTab by remember { mutableStateOf(HistoryTab.CLIPBOARD) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val bg = Color(theme.backgroundColor)
    val cardBg = Color(theme.modifierKeyColor)
    val fg = Color(theme.contentColorOn(theme.backgroundColor))
    val secondary = Color(theme.contentColorOn(theme.backgroundColor, theme.secondaryTextColor, minContrast = 3.5))
    val accent = Color(theme.accentColor)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (searchOpen) 160.dp else panelHeightDp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
        // Segmented Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBackToKeyboard),
            ) {
                Icon(Icons.Rounded.Keyboard, contentDescription = "Keyboard", tint = fg, modifier = Modifier.size(20.dp))
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HistoryTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
                        animationSpec = tween(140),
                        label = "history_tab_bg",
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillBg)
                            .clickable { activeTab = tab }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) accent else secondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = if (searchOpen) accent else secondary,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable {
                        searchOpen = !searchOpen
                        if (!searchOpen) query = ""
                    }
                    .padding(4.dp),
            )
            Icon(
                imageVector = Icons.Rounded.DeleteSweep,
                contentDescription = "Clear",
                tint = secondary,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable {
                        when (activeTab) {
                            HistoryTab.CLIPBOARD -> onClearClipboard()
                            HistoryTab.VOICE -> onClearVoice()
                            HistoryTab.TYPING -> onClearTyping()
                        }
                    }
                    .padding(4.dp),
            )
            Icon(
                imageVector = if (incognitoMode) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = "Incognito",
                tint = if (incognitoMode) accent else secondary,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleIncognito)
                    .padding(4.dp),
            )
        }

        if (searchOpen) {
            Spacer(Modifier.height(6.dp))
            InlineSearchBar(
                query = query,
                placeholder = "Filter local history...",
                theme = theme,
                onClear = { query = "" },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(6.dp))

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                val dir = if (forward) 1 else -1
                (slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMedium)) { dir * it / 6 } + fadeIn(tween(130))) togetherWith
                    (slideOutHorizontally(tween(100)) { -dir * it / 10 } + fadeOut(tween(90)))
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "history_panel_tab",
        ) { currentTab ->
        when (currentTab) {
            HistoryTab.CLIPBOARD -> {
                val filtered = clipboardItems.filter {
                    query.isBlank() || (it.text?.contains(query, ignoreCase = true) == true)
                }
                if (filtered.isEmpty()) {
                    EmptyHistoryBox(
                        title = "No items",
                        subtitle = "Copied text and images will appear here.",
                        fg = fg,
                        secondary = secondary,
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            Column(
                                modifier = Modifier
                                    .height(94.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardBg)
                                    .clickable {
                                        item.text?.let(onInsertText)
                                    }
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = item.text ?: "[Image clip]",
                                    color = fg,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.weight(1f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = "Pin",
                                        tint = if (item.isPinned) accent else secondary.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onTogglePinClipboard(item.id, !item.isPinned) },
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete",
                                        tint = secondary.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onDeleteClipboard(item.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HistoryTab.VOICE -> {
                val filtered = voiceItems.filter {
                    query.isBlank() || it.transcript.contains(query, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    EmptyHistoryBox(
                        title = "No voice transcriptions yet",
                        subtitle = "Your 100% local voice dictations will appear here.",
                        fg = fg,
                        secondary = secondary,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardBg)
                                    .clickable { onInsertText(item.transcript) }
                                    .padding(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.transcript, color = fg, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "${item.modelId} · ${item.inferenceMs} ms · ${formatShortTime(item.createdAt)}",
                                        color = secondary,
                                        fontSize = 10.sp,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete",
                                    tint = secondary,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { onDeleteVoice(item.id) },
                                )
                            }
                        }
                    }
                }
            }

            HistoryTab.TYPING -> {
                if (!typingHistoryEnabled && typingItems.isEmpty()) {
                    EmptyHistoryBox(
                        title = "Typing history is OFF",
                        subtitle = "Opt in anytime under Settings -> Local History & Privacy.",
                        fg = fg,
                        secondary = secondary,
                    )
                } else {
                    val filtered = typingItems.filter {
                        query.isBlank() || it.text.contains(query, ignoreCase = true)
                    }
                    if (filtered.isEmpty()) {
                        EmptyHistoryBox(
                            title = "No typed snippets yet",
                            subtitle = "Passwords & private fields are always excluded.",
                            fg = fg,
                            secondary = secondary,
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cardBg)
                                        .clickable { onInsertText(item.text) }
                                        .padding(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.text, color = fg, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(formatShortTime(item.createdAt), color = secondary, fontSize = 10.sp)
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete",
                                        tint = secondary,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clickable { onDeleteTyping(item.id) },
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

        if (searchOpen) {
            InlineSearchKeyboard(
                query = query,
                onQueryChange = { query = it },
                onDone = { searchOpen = false },
                theme = theme,
                languageLayout = languageLayout,
                symbolLayout = symbolLayout,
                fxConfig = fxConfig,
            )
        }
    }
}

@Composable
private fun EmptyHistoryBox(
    title: String,
    subtitle: String,
    fg: Color,
    secondary: Color,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = secondary, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

private fun formatShortTime(epochMs: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
