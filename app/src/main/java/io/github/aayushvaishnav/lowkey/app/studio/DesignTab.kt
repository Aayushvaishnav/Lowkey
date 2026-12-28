package io.github.aayushvaishnav.lowkey.app.studio

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.LowkeyApp
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyColors
import io.github.aayushvaishnav.lowkey.app.ui.OneUiCard
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import io.github.aayushvaishnav.lowkey.core.theme.BuiltInThemes
import io.github.aayushvaishnav.lowkey.core.theme.KeyboardThemeSpec
import io.github.aayushvaishnav.lowkey.ime.ui.MiniatureKeyboardCanvas
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesignTab(
    app: LowkeyApp,
    onOpenThemeEditor: (themeId: String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by app.preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences.DEFAULT)
    val userThemes by app.userThemeRepository.userThemes.collectAsState()

    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Add colors and effects to your keyboard — works even in Dark Mode.",
            color = LowkeyColors.TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        // MY User-Made Themes Card
        OneUiCard {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("MY", color = LowkeyColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(LowkeyColors.PillBg)
                                .clickable { showImportDialog = true },
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = "Import JSON", tint = LowkeyColors.AccentBlue, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(LowkeyColors.AccentPurple)
                                .clickable { onOpenThemeEditor(null) },
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Create theme", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }

                if (userThemes.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Tap + to design your own keyboard theme or import a .lowkeytheme.json.",
                        color = LowkeyColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                } else {
                    Spacer(Modifier.height(14.dp))
                    userThemes.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { spec ->
                                var menuOpen by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.weight(1f)) {
                                    ThemePreviewTile(
                                        spec = spec,
                                        isSelected = prefs.activeThemeId == spec.id,
                                        onClick = {
                                            scope.launch { app.preferencesRepository.setActiveThemeId(spec.id) }
                                        },
                                        onLongClick = { menuOpen = true },
                                    )
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Edit") },
                                            onClick = { menuOpen = false; onOpenThemeEditor(spec.id) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Duplicate") },
                                            onClick = {
                                                menuOpen = false
                                                scope.launch { app.userThemeRepository.duplicateTheme(spec) }
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Export JSON (Copy)") },
                                            onClick = {
                                                menuOpen = false
                                                val jsonStr = app.userThemeRepository.exportToJson(spec)
                                                val cm = context.getSystemService(ClipboardManager::class.java)
                                                cm?.setPrimaryClip(ClipData.newPlainText("Lowkey Theme", jsonStr))
                                                Toast.makeText(context, "Theme JSON copied to clipboard", Toast.LENGTH_SHORT).show()
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = LowkeyColors.AccentRed) },
                                            onClick = {
                                                menuOpen = false
                                                scope.launch {
                                                    app.userThemeRepository.deleteTheme(spec.id)
                                                    if (prefs.activeThemeId == spec.id) {
                                                        app.preferencesRepository.setActiveThemeId(BuiltInThemes.OLED_DARK.id)
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Recommend Built-in 10 Themes Card
        OneUiCard {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Recommend", color = LowkeyColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                BuiltInThemes.ALL.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { spec ->
                            ThemePreviewTile(
                                spec = spec,
                                isSelected = prefs.activeThemeId == spec.id,
                                onClick = {
                                    scope.launch { app.preferencesRepository.setActiveThemeId(spec.id) }
                                },
                                onLongClick = {
                                    scope.launch {
                                        val cloned = app.userThemeRepository.duplicateTheme(spec)
                                        onOpenThemeEditor(cloned.id)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false; importError = null },
            title = { Text("Import Theme JSON") },
            text = {
                Column {
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importError = null },
                        placeholder = { Text("Paste .lowkeytheme.json here...") },
                        minLines = 4,
                        maxLines = 8,
                    )
                    if (importError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(importError!!, color = LowkeyColors.AccentRed, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val res = app.userThemeRepository.importFromJson(importText)
                            if (res.isSuccess) {
                                app.preferencesRepository.setActiveThemeId(res.getOrThrow().id)
                                showImportDialog = false
                                importText = ""
                                importError = null
                            } else {
                                importError = res.exceptionOrNull()?.message ?: "Invalid theme JSON"
                            }
                        }
                    }
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThemePreviewTile(
    spec: KeyboardThemeSpec,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) LowkeyColors.AccentPurple else LowkeyColors.Divider,
        animationSpec = tween(160),
        label = "theme_tile_border",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(12.dp),
                ),
        ) {
            MiniatureKeyboardCanvas(
                layout = BuiltInLayouts.EN_SIMPLE,
                theme = spec,
                showNumberRow = true,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = LowkeyColors.AccentPurple,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = spec.name,
                color = if (isSelected) LowkeyColors.AccentLavender else LowkeyColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
