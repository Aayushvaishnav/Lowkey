package io.github.aayushvaishnav.lowkey.ime.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.core.animation.KeyFxConfig
import io.github.aayushvaishnav.lowkey.core.emoji.EmojiCatalogRepository
import io.github.aayushvaishnav.lowkey.core.emoji.EmojiEntry
import io.github.aayushvaishnav.lowkey.core.emoji.EmojiSkinTones
import io.github.aayushvaishnav.lowkey.core.emoji.OfflineEmoticonCatalog
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.layout.KeyboardLayoutSpec
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec

private enum class EmojiModeTab(val badge: String) {
    FAVORITES("☆"),
    QUICK("✦"),
    EMOJI("☺"),
    KAOMOJI("(ツ)"),
    EMOTICON(":-)"),
    MATH("∑"),
}

private val EMOJI_CATEGORIES = listOf(
    "recent" to "🕒",
    "smileys" to "☺",
    "people" to "👋",
    "animals" to "🐶",
    "food" to "🍴",
    "travel" to "🏠",
    "activities" to "🏀",
    "objects" to "📖",
    "symbols" to "!?",
    "flags" to "🚩",
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiPanel(
    theme: KeyboardThemeSpec,
    catalog: EmojiCatalogRepository,
    recentEmojis: List<String>,
    onBackToKeyboard: () -> Unit,
    onInsertEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
    languageLayout: KeyboardLayoutSpec = BuiltInLayouts.EN_SIMPLE,
    symbolLayout: KeyboardLayoutSpec = BuiltInLayouts.SYM_SIMPLE,
    fxConfig: KeyFxConfig = KeyFxConfig(),
) {
    var modeTab by remember { mutableStateOf(EmojiModeTab.EMOJI) }
    var selectedCategory by remember { mutableStateOf("smileys") }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var skinTonePopupEntry by remember { mutableStateOf<EmojiEntry?>(null) }

    val bg = Color(theme.backgroundColor)
    val cardBg = Color(theme.modifierKeyColor)
    val fg = Color(theme.contentColorOn(theme.backgroundColor))
    val secondary = Color(theme.contentColorOn(theme.backgroundColor, theme.secondaryTextColor, minContrast = 3.5))
    val accent = Color(theme.accentColor)

    val displayedEmojis: List<EmojiEntry> = remember(selectedCategory, searchQuery, recentEmojis) {
        when {
            searchQuery.isNotBlank() -> catalog.search(searchQuery)
            selectedCategory == "recent" -> {
                val rec = recentEmojis.ifEmpty { OfflineEmoticonCatalog.QUICK_FAVORITES }
                rec.map { ch -> EmojiEntry(char = ch, name = ch, category = "recent") }
            }
            else -> catalog.byCategory(selectedCategory)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (searchOpen && modeTab == EmojiModeTab.EMOJI) 156.dp else 276.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
            // Top Mode Bar (Samsung layout)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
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

                EmojiModeTab.entries.forEach { tab ->
                    val active = tab == modeTab
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) accent.copy(alpha = 0.24f) else Color.Transparent)
                            .clickable {
                                modeTab = tab
                                skinTonePopupEntry = null
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        if (tab == EmojiModeTab.EMOJI) {
                            Icon(
                                imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                                contentDescription = "Emoji",
                                tint = if (active) accent else fg,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                text = tab.badge,
                                color = if (active) accent else fg,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBackspace),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = fg, modifier = Modifier.size(19.dp))
                }
            }

            if (modeTab == EmojiModeTab.EMOJI) {
                Spacer(Modifier.height(4.dp))
                // Category Strip + Offline Search
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search emojis",
                        tint = if (searchOpen) accent else secondary,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable {
                                searchOpen = !searchOpen
                                if (!searchOpen) searchQuery = ""
                            }
                            .padding(5.dp),
                    )
                    if (searchOpen) {
                        InlineSearchBar(
                            query = searchQuery,
                            placeholder = "Search offline (e.g. fire, heart)...",
                            theme = theme,
                            onClear = { searchQuery = "" },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(EMOJI_CATEGORIES) { (catId, icon) ->
                                val active = selectedCategory == catId
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
                                        .clickable { selectedCategory = catId },
                                ) {
                                    if (catId == "smileys") {
                                        Icon(
                                            imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                                            contentDescription = "Smileys",
                                            tint = if (active) accent else fg,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        Text(icon, fontSize = 15.sp, color = if (active) accent else fg)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            when (modeTab) {
                EmojiModeTab.EMOJI -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(8),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(displayedEmojis, key = { "${it.category}_${it.char}" }) { entry ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        onClick = { onInsertEmoji(entry.char) },
                                        onLongClick = {
                                            if (entry.skinTone) skinTonePopupEntry = entry
                                        },
                                    ),
                            ) {
                                Text(entry.char, fontSize = 23.sp)
                                if (entry.skinTone) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                }
                            }
                        }
                    }
                }

                EmojiModeTab.FAVORITES, EmojiModeTab.QUICK -> {
                    val list = if (modeTab == EmojiModeTab.FAVORITES) {
                        (recentEmojis + OfflineEmoticonCatalog.QUICK_FAVORITES).distinct()
                    } else {
                        OfflineEmoticonCatalog.QUICK_FAVORITES
                    }
                    LazyVerticalGrid(columns = GridCells.Fixed(8), modifier = Modifier.fillMaxSize()) {
                        items(list) { emoji ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onInsertEmoji(emoji) },
                            ) {
                                Text(emoji, fontSize = 24.sp)
                            }
                        }
                    }
                }

                EmojiModeTab.KAOMOJI -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(OfflineEmoticonCatalog.KAOMOJI) { item ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cardBg)
                                    .clickable { onInsertEmoji(item) }
                                    .padding(horizontal = 6.dp),
                            ) {
                                Text(item, color = fg, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 1)
                            }
                        }
                    }
                }

                EmojiModeTab.EMOTICON -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(OfflineEmoticonCatalog.TEXT_EMOTICONS) { item ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cardBg)
                                    .clickable { onInsertEmoji(item) },
                            ) {
                                Text(item, color = fg, fontSize = 14.sp)
                            }
                        }
                    }
                }

                EmojiModeTab.MATH -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(7),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(OfflineEmoticonCatalog.MATH_SYMBOLS) { sym ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(cardBg)
                                    .clickable { onInsertEmoji(sym) },
                            ) {
                                Text(sym, color = fg, fontSize = 17.sp)
                            }
                        }
                    }
                }
            }
            }

            if (searchOpen && modeTab == EmojiModeTab.EMOJI) {
                InlineSearchKeyboard(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onDone = { searchOpen = false },
                    theme = theme,
                    languageLayout = languageLayout,
                    symbolLayout = symbolLayout,
                    fxConfig = fxConfig,
                )
            }
        }

        // Skin-tone long-press popup
        skinTonePopupEntry?.let { entry ->
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EmojiSkinTones.variantsFor(entry.char).forEach { variant ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(theme.keyBackgroundColor))
                            .clickable {
                                onInsertEmoji(variant)
                                skinTonePopupEntry = null
                            },
                    ) {
                        Text(variant, fontSize = 24.sp)
                    }
                }
            }
        }
    }
}
