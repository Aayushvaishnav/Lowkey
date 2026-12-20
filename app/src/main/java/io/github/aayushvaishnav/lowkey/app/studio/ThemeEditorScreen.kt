package io.github.aayushvaishnav.lowkey.app.studio

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.LowkeyApp
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyColors
import io.github.aayushvaishnav.lowkey.app.ui.OneUiCard
import io.github.aayushvaishnav.lowkey.app.ui.OneUiSliderRow
import io.github.aayushvaishnav.lowkey.app.ui.OneUiToggleRow
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.theme.BuiltInThemes
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec
import io.github.aayushvaishnav.lowkey.ime.ui.KeyboardSurface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

private enum class EditorTab(val label: String) {
    BACKGROUND("Background"),
    KEYS("Keys"),
    TEXT("Text & Font"),
}

private val COLOR_SWATCHES = listOf(
    0xFF000000L, 0xFF141418L, 0xFF2B2B2DL, 0xFF3B4252L, 0xFF1A1038L,
    0xFFFCE4ECL, 0xFFDDF1EEL, 0xFFEDE2F8L, 0xFFDCECFBL, 0xFFFFFFFFL,
    0xFF7AA7FFL, 0xFF8A63F2L, 0xFF00E5FFL, 0xFF4CD964L, 0xFFFFD166L,
    0xFFE86F94L, 0xFFFF6B6BL, 0xFFF0B27AL, 0xFFC5A85CL, 0xFFFFEA00L,
)

@Composable
fun ThemeEditorScreen(
    app: LowkeyApp,
    themeId: String?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val initialSpec = remember(themeId) {
        val existing = themeId?.let { id ->
            app.userThemeRepository.userThemes.value.firstOrNull { it.id == id }
        }
        existing ?: BuiltInThemes.OLED_DARK.copy(
            id = "user_${UUID.randomUUID().toString().take(8)}",
            name = "My Custom Theme",
            isBuiltIn = false,
        )
    }

    var draft by remember { mutableStateOf(initialSpec) }
    var activeTab by remember { mutableStateOf(EditorTab.BACKGROUND) }
    var wasSaved by remember { mutableStateOf(false) }
    val stagedWallpaperPaths = remember { mutableStateListOf<String>() }

    DisposableEffect(Unit) {
        onDispose {
            val toClean = stagedWallpaperPaths.toList()
            if (!wasSaved && toClean.isNotEmpty()) {
                CoroutineScope(Dispatchers.IO).launch {
                    toClean.forEach { app.userThemeRepository.discardStagedWallpaper(it) }
                }
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val stagedPath = app.userThemeRepository.stageWallpaperFromUri(uri)
                if (stagedPath != null) {
                    val prev = draft.backgroundImagePath
                    if (prev != null && prev in stagedWallpaperPaths) {
                        app.userThemeRepository.discardStagedWallpaper(prev)
                        stagedWallpaperPaths.remove(prev)
                    }
                    stagedWallpaperPaths.add(stagedPath)
                    draft = draft.copy(backgroundImagePath = stagedPath)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LowkeyColors.OledBlack),
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = LowkeyColors.TextPrimary)
                }
                Text("Theme Creator", color = LowkeyColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LowkeyColors.PillBg)
                        .clickable {
                            val jsonStr = app.userThemeRepository.exportToJson(draft)
                            val cm = context.getSystemService(ClipboardManager::class.java)
                            cm?.setPrimaryClip(ClipData.newPlainText("Lowkey Theme", jsonStr))
                            Toast.makeText(context, "Exported theme JSON to clipboard", Toast.LENGTH_SHORT).show()
                        },
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Export JSON", tint = LowkeyColors.AccentBlue, modifier = Modifier.size(18.dp))
                }
                Button(
                    enabled = draft.name.isNotBlank(),
                    onClick = {
                        val trimmed = draft.name.trim()
                        if (trimmed.isEmpty()) return@Button
                        scope.launch {
                            wasSaved = true
                            val saved = app.userThemeRepository.saveTheme(draft.copy(name = trimmed))
                            stagedWallpaperPaths.filter { it != draft.backgroundImagePath }.forEach {
                                app.userThemeRepository.discardStagedWallpaper(it)
                            }
                            stagedWallpaperPaths.clear()
                            app.preferencesRepository.setActiveThemeId(saved.id)
                            onBack()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LowkeyColors.AccentPurple),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Text("Save & Apply", fontSize = 13.sp)
                }
            }
        }

        // Pinned Interactive Live Keyboard Preview (tap keys to test live!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, LowkeyColors.Divider, RoundedCornerShape(16.dp)),
        ) {
            KeyboardSurface(
                layout = BuiltInLayouts.EN_SIMPLE,
                theme = draft,
                showNumberRow = true,
                heightPercent = 84,
            )
        }

        Spacer(Modifier.height(10.dp))

        // Tab Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EditorTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) LowkeyColors.AccentPurple else LowkeyColors.CardDark)
                        .clickable { activeTab = tab }
                        .padding(vertical = 10.dp),
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) Color.White else LowkeyColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Scrollable Controls
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                label = { Text("Theme Name") },
                isError = draft.name.isBlank(),
                supportingText = if (draft.name.isBlank()) {
                    { Text("Theme name cannot be empty", color = LowkeyColors.AccentRed, fontSize = 11.sp) }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            when (activeTab) {
                EditorTab.BACKGROUND -> {
                    OneUiCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ColorSwatchRow("Background Color", draft.backgroundColor) { c ->
                                draft = draft.copy(backgroundColor = c, toolbarBackgroundColor = c)
                            }
                            ColorSwatchRow("Gradient End (optional)", draft.backgroundGradientEnd ?: draft.backgroundColor) { c ->
                                draft = draft.copy(backgroundGradientEnd = c)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { imagePickerLauncher.launch("image/*") }) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Pick Local Wallpaper")
                                }
                                if (draft.backgroundImagePath != null) {
                                    OutlinedButton(onClick = {
                                        val prev = draft.backgroundImagePath
                                        if (prev != null && prev in stagedWallpaperPaths) {
                                            scope.launch { app.userThemeRepository.discardStagedWallpaper(prev) }
                                            stagedWallpaperPaths.remove(prev)
                                        }
                                        draft = draft.copy(backgroundImagePath = null)
                                    }) {
                                        Text("Remove")
                                    }
                                }
                            }
                            if (draft.backgroundImagePath != null) {
                                OneUiSliderRow(
                                    title = "Wallpaper Blur",
                                    valueLabel = "${draft.backgroundBlurDp.toInt()} dp",
                                    value = draft.backgroundBlurDp,
                                    valueRange = 0f..24f,
                                    onValueChange = { draft = draft.copy(backgroundBlurDp = it) },
                                )
                                OneUiSliderRow(
                                    title = "Wallpaper Dim",
                                    valueLabel = "${(draft.backgroundDimAlpha * 100).toInt()}%",
                                    value = draft.backgroundDimAlpha,
                                    valueRange = 0f..0.85f,
                                    onValueChange = { draft = draft.copy(backgroundDimAlpha = it) },
                                )
                            }
                        }
                    }
                }

                EditorTab.KEYS -> {
                    OneUiCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ColorSwatchRow("Key Background", draft.keyBackgroundColor) { draft = draft.copy(keyBackgroundColor = it) }
                            ColorSwatchRow("Pressed Key Color", draft.keyPressedColor) { draft = draft.copy(keyPressedColor = it) }
                            ColorSwatchRow("Modifier Key Color", draft.modifierKeyColor) { draft = draft.copy(modifierKeyColor = it) }
                            ColorSwatchRow("Action / Enter Key", draft.actionKeyColor) { draft = draft.copy(actionKeyColor = it) }
                            ColorSwatchRow("Border Color", draft.keyBorderColor ?: draft.accentColor) { draft = draft.copy(keyBorderColor = it) }
                            OneUiSliderRow(
                                title = "Key Corner Radius",
                                valueLabel = "${draft.keyCornerRadiusDp.toInt()} dp",
                                value = draft.keyCornerRadiusDp,
                                valueRange = 0f..24f,
                                onValueChange = { draft = draft.copy(keyCornerRadiusDp = it) },
                            )
                            OneUiSliderRow(
                                title = "Key Border Width",
                                valueLabel = String.format("%.1f dp", draft.keyBorderWidthDp),
                                value = draft.keyBorderWidthDp,
                                valueRange = 0f..3f,
                                onValueChange = { draft = draft.copy(keyBorderWidthDp = it) },
                            )
                            OneUiSliderRow(
                                title = "Key Opacity",
                                valueLabel = "${(draft.keyOpacity * 100).toInt()}%",
                                value = draft.keyOpacity,
                                valueRange = 0.25f..1.0f,
                                onValueChange = { draft = draft.copy(keyOpacity = it) },
                            )
                            OneUiToggleRow(
                                title = "Key Shadow",
                                checked = draft.keyShadowEnabled,
                                onCheckedChange = { draft = draft.copy(keyShadowEnabled = it) },
                            )
                        }
                    }
                }

                EditorTab.TEXT -> {
                    OneUiCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ColorSwatchRow("Key Label Color", draft.keyTextColor) { draft = draft.copy(keyTextColor = it) }
                            ColorSwatchRow("Secondary Hint Color", draft.secondaryTextColor) { draft = draft.copy(secondaryTextColor = it) }
                            ColorSwatchRow("Accent & FX Color", draft.accentColor) { draft = draft.copy(accentColor = it) }
                            Text("Font Family", color = LowkeyColors.TextPrimary, fontSize = 14.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("system" to "System", "rounded" to "Rounded", "mono" to "Mono", "serif" to "Serif").forEach { (id, label) ->
                                    val active = draft.fontFamily == id
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (active) LowkeyColors.AccentPurple else LowkeyColors.PillBg)
                                            .clickable { draft = draft.copy(fontFamily = id) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(label, color = Color.White, fontSize = 12.sp)
                                    }
                                }
                            }
                            OneUiToggleRow(
                                title = "Bold Key Labels",
                                checked = draft.fontBold,
                                onCheckedChange = { draft = draft.copy(fontBold = it) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    selectedArgb: Long,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = LowkeyColors.TextPrimary, fontSize = 14.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(COLOR_SWATCHES) { argb ->
                val selected = argb == selectedArgb
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) LowkeyColors.AccentBlue else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape,
                        )
                        .clickable { onSelect(argb) },
                )
            }
        }
    }
}
