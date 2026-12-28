package io.github.aayushvaishnav.lowkey.app.studio

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.aayushvaishnav.lowkey.core.layout.KeyActionType
import io.github.aayushvaishnav.lowkey.core.layout.KeyRowSpec
import io.github.aayushvaishnav.lowkey.core.layout.KeySpec
import io.github.aayushvaishnav.lowkey.core.layout.KeyboardLayoutSpec
import io.github.aayushvaishnav.lowkey.core.layout.LayoutCategory
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import io.github.aayushvaishnav.lowkey.core.theme.BuiltInThemes
import io.github.aayushvaishnav.lowkey.ime.LayerMode
import io.github.aayushvaishnav.lowkey.ime.ui.KeyboardSurface
import io.github.aayushvaishnav.lowkey.ime.ui.MiniatureKeyboardCanvas
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun MakeTab(app: LowkeyApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by app.preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences.DEFAULT)
    val userLayouts by app.userLayoutRepository.userLayouts.collectAsState()

    var editingLayout by remember { mutableStateOf<KeyboardLayoutSpec?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJson by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    val langLayouts = BuiltInLayouts.ALL_LANGUAGE + userLayouts.filter { it.category == LayoutCategory.LANGUAGE }
    val symLayouts = BuiltInLayouts.ALL_SYMBOL + userLayouts.filter { it.category == LayoutCategory.SYMBOL }

    BackHandler(enabled = editingLayout != null) {
        editingLayout = null
    }

    if (editingLayout != null) {
        VisualLayoutBuilder(
            initial = editingLayout!!,
            onCancel = { editingLayout = null },
            onSave = { updated ->
                scope.launch {
                    val saved = app.userLayoutRepository.saveLayout(updated)
                    if (saved.category == LayoutCategory.LANGUAGE) {
                        app.preferencesRepository.setActiveLayoutId(saved.id)
                    } else {
                        app.preferencesRepository.setActiveSymbolLayoutId(saved.id)
                    }
                    editingLayout = null
                }
            },
            onExportJson = { spec ->
                val jsonStr = app.userLayoutRepository.exportToJson(spec)
                val cm = context.getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("Lowkey Layout", jsonStr))
                Toast.makeText(context, "Layout JSON copied to clipboard", Toast.LENGTH_SHORT).show()
            },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Make your own keyboard layout.", color = LowkeyColors.TextSecondary, fontSize = 13.sp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LowkeyColors.AccentBlue.copy(alpha = 0.22f))
                    .clickable { showImportDialog = true },
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = "Import Layout JSON", tint = LowkeyColors.AccentBlue, modifier = Modifier.size(20.dp))
            }
        }

        // Language Layouts Card
        OneUiCard {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("English (India)", color = LowkeyColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(LowkeyColors.AccentPurple)
                            .clickable {
                                editingLayout = BuiltInLayouts.EN_SIMPLE.copy(
                                    id = "layout_${UUID.randomUUID().toString().take(8)}",
                                    name = "Custom QWERTY",
                                    isBuiltIn = false,
                                )
                            },
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create language layout", tint = Color.White)
                    }
                }
                Spacer(Modifier.height(14.dp))
                LayoutGridSection(
                    layouts = langLayouts,
                    activeId = prefs.activeLayoutId,
                    layerMode = LayerMode.LETTERS,
                    onSelect = { scope.launch { app.preferencesRepository.setActiveLayoutId(it.id) } },
                    onEdit = { spec ->
                        editingLayout = if (spec.isBuiltIn) {
                            spec.copy(id = "layout_${UUID.randomUUID().toString().take(8)}", name = "${spec.name} Custom", isBuiltIn = false)
                        } else spec
                    },
                    onDelete = { spec ->
                        scope.launch {
                            app.userLayoutRepository.deleteLayout(spec.id)
                            if (prefs.activeLayoutId == spec.id) {
                                app.preferencesRepository.setActiveLayoutId(BuiltInLayouts.EN_SIMPLE.id)
                            }
                        }
                    },
                )
            }
        }

        // Symbol Layouts Card
        OneUiCard {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Symbol", color = LowkeyColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(LowkeyColors.AccentPurple)
                            .clickable {
                                editingLayout = BuiltInLayouts.SYM_SIMPLE.copy(
                                    id = "layout_${UUID.randomUUID().toString().take(8)}",
                                    name = "Custom Symbols",
                                    isBuiltIn = false,
                                )
                            },
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create symbol layout", tint = Color.White)
                    }
                }
                Spacer(Modifier.height(14.dp))
                LayoutGridSection(
                    layouts = symLayouts,
                    activeId = prefs.activeSymbolLayoutId,
                    layerMode = LayerMode.SYMBOLS_1,
                    onSelect = { scope.launch { app.preferencesRepository.setActiveSymbolLayoutId(it.id) } },
                    onEdit = { spec ->
                        editingLayout = if (spec.isBuiltIn) {
                            spec.copy(id = "layout_${UUID.randomUUID().toString().take(8)}", name = "${spec.name} Custom", isBuiltIn = false)
                        } else spec
                    },
                    onDelete = { spec ->
                        scope.launch {
                            app.userLayoutRepository.deleteLayout(spec.id)
                            if (prefs.activeSymbolLayoutId == spec.id) {
                                app.preferencesRepository.setActiveSymbolLayoutId(BuiltInLayouts.SYM_SIMPLE.id)
                            }
                        }
                    },
                )
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false; importError = null },
            title = { Text("Import Layout JSON") },
            text = {
                Column {
                    OutlinedTextField(
                        value = importJson,
                        onValueChange = { importJson = it; importError = null },
                        placeholder = { Text("Paste layout JSON...") },
                        minLines = 4,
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
                            val res = app.userLayoutRepository.importFromJson(importJson)
                            if (res.isSuccess) {
                                showImportDialog = false
                                importJson = ""
                            } else {
                                importError = res.exceptionOrNull()?.message ?: "Invalid layout JSON"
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

@Composable
private fun LayoutGridSection(
    layouts: List<KeyboardLayoutSpec>,
    activeId: String,
    layerMode: LayerMode,
    onSelect: (KeyboardLayoutSpec) -> Unit,
    onEdit: (KeyboardLayoutSpec) -> Unit,
    onDelete: (KeyboardLayoutSpec) -> Unit,
) {
    layouts.chunked(2).forEach { pair ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            pair.forEach { spec ->
                val selected = spec.id == activeId
                val borderColor by animateColorAsState(
                    targetValue = if (selected) LowkeyColors.AccentPurple else LowkeyColors.Divider,
                    animationSpec = tween(160),
                    label = "layout_tile_border",
                )
                val shortLabel = spec.name
                    .removePrefix("English (India) — ")
                    .removePrefix("English — ")
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = borderColor,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onSelect(spec) },
                    ) {
                        MiniatureKeyboardCanvas(
                            layout = spec,
                            theme = BuiltInThemes.OLED_DARK,
                            showNumberRow = false,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Active",
                                tint = LowkeyColors.AccentPurple,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = shortLabel,
                            color = if (selected) LowkeyColors.AccentLavender else LowkeyColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit layout",
                            tint = LowkeyColors.TextSecondary,
                            modifier = Modifier.size(15.dp).clickable { onEdit(spec) },
                        )
                        if (!spec.isBuiltIn) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete layout",
                                tint = LowkeyColors.AccentRed,
                                modifier = Modifier.size(15.dp).clickable { onDelete(spec) },
                            )
                        }
                    }
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun VisualLayoutBuilder(
    initial: KeyboardLayoutSpec,
    onCancel: () -> Unit,
    onSave: (KeyboardLayoutSpec) -> Unit,
    onExportJson: (KeyboardLayoutSpec) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var selectedRowIdx by remember { mutableIntStateOf(0) }
    var selectedKeyIdx by remember { mutableIntStateOf(0) }
    var actionMenuOpen by remember { mutableStateOf(false) }

    val safeRowIdx = selectedRowIdx.coerceIn(0, (draft.rows.size - 1).coerceAtLeast(0))
    val currentRow = draft.rows.getOrNull(safeRowIdx)
    val safeKeyIdx = selectedKeyIdx.coerceIn(0, ((currentRow?.keys?.size ?: 1) - 1).coerceAtLeast(0))
    val currentKey = currentRow?.keys?.getOrNull(safeKeyIdx)

    fun updateCurrentKey(transform: (KeySpec) -> KeySpec) {
        val rows = draft.rows.toMutableList()
        val row = rows.getOrNull(safeRowIdx) ?: return
        val keys = row.keys.toMutableList()
        val key = keys.getOrNull(safeKeyIdx) ?: return
        keys[safeKeyIdx] = transform(key)
        rows[safeRowIdx] = row.copy(keys = keys)
        draft = draft.copy(rows = rows)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Visual Layout Builder", color = LowkeyColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onExportJson(draft) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                }
                OutlinedButton(onClick = onCancel) { Text("Cancel", fontSize = 12.sp) }
                Button(
                    enabled = draft.name.isNotBlank(),
                    onClick = {
                        val trimmed = draft.name.trim()
                        if (trimmed.isNotEmpty()) onSave(draft.copy(name = trimmed))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LowkeyColors.AccentPurple),
                ) { Text("Save", fontSize = 12.sp) }
            }
        }

        OutlinedTextField(
            value = draft.name,
            onValueChange = { draft = draft.copy(name = it) },
            label = { Text("Layout Name") },
            isError = draft.name.isBlank(),
            supportingText = if (draft.name.isBlank()) {
                { Text("Layout name cannot be empty", color = LowkeyColors.AccentRed, fontSize = 11.sp) }
            } else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        // Live preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, LowkeyColors.Divider, RoundedCornerShape(14.dp)),
        ) {
            KeyboardSurface(
                layout = if (draft.category == LayoutCategory.LANGUAGE) draft else BuiltInLayouts.EN_SIMPLE,
                symbolLayout = if (draft.category == LayoutCategory.SYMBOL) draft else BuiltInLayouts.SYM_SIMPLE,
                theme = BuiltInThemes.OLED_DARK,
                layerMode = if (draft.category == LayoutCategory.LANGUAGE) LayerMode.LETTERS else LayerMode.SYMBOLS_1,
                showNumberRow = false,
                heightPercent = 82,
            )
        }

        // Row selector
        OneUiCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Rows (${draft.rows.size})", color = LowkeyColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val newRow = KeyRowSpec(listOf(KeySpec("k_${UUID.randomUUID().toString().take(6)}", "?", "?")))
                            draft = draft.copy(rows = draft.rows + newRow)
                            selectedRowIdx = draft.rows.lastIndex
                            selectedKeyIdx = 0
                        }) { Text("+ Row") }
                        if (draft.rows.size > 1) {
                            TextButton(onClick = {
                                val nextRows = draft.rows.toMutableList().apply { removeAt(safeRowIdx) }
                                draft = draft.copy(rows = nextRows)
                                selectedRowIdx = (safeRowIdx - 1).coerceAtLeast(0)
                                selectedKeyIdx = 0
                            }) { Text("- Row", color = LowkeyColors.AccentRed) }
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(draft.rows) { idx, _ ->
                        val active = idx == safeRowIdx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) LowkeyColors.AccentPurple else LowkeyColors.PillBg)
                                .clickable { selectedRowIdx = idx; selectedKeyIdx = 0 }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text("Row ${idx + 1}", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                // Keys in selected row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Keys in Row ${safeRowIdx + 1}", color = LowkeyColors.TextSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val rows = draft.rows.toMutableList()
                            val row = rows[safeRowIdx]
                            val newKey = KeySpec("k_${UUID.randomUUID().toString().take(6)}", "*", "*")
                            rows[safeRowIdx] = row.copy(keys = row.keys + newKey)
                            draft = draft.copy(rows = rows)
                            selectedKeyIdx = rows[safeRowIdx].keys.lastIndex
                        }) { Text("+ Key") }
                        if ((currentRow?.keys?.size ?: 0) > 1) {
                            TextButton(onClick = {
                                val rows = draft.rows.toMutableList()
                                val keys = rows[safeRowIdx].keys.toMutableList().apply { removeAt(safeKeyIdx) }
                                rows[safeRowIdx] = rows[safeRowIdx].copy(keys = keys)
                                draft = draft.copy(rows = rows)
                                selectedKeyIdx = (safeKeyIdx - 1).coerceAtLeast(0)
                            }) { Text("- Key", color = LowkeyColors.AccentRed) }
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(currentRow?.keys.orEmpty()) { idx, k ->
                        val active = idx == safeKeyIdx
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) LowkeyColors.AccentBlue else LowkeyColors.PillBg)
                                .clickable { selectedKeyIdx = idx }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(k.label, color = if (active) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Selected Key Editor
        if (currentKey != null) {
            OneUiCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Edit Selected Key", color = LowkeyColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = currentKey.label,
                            onValueChange = { v ->
                                updateCurrentKey {
                                    val syncOutput = it.action == KeyActionType.CHARACTER ||
                                        it.action == KeyActionType.COMMA ||
                                        it.action == KeyActionType.PERIOD
                                    it.copy(label = v, output = if (syncOutput) v else it.output)
                                }
                            },
                            label = { Text("Label") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = currentKey.longPressChars.joinToString(" "),
                            onValueChange = { v ->
                                val chars = v.split(Regex("\\s+")).filter { it.isNotBlank() }
                                updateCurrentKey { it.copy(longPressChars = chars) }
                            },
                            label = { Text("Long-press (space sep)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box {
                            OutlinedButton(onClick = { actionMenuOpen = true }) {
                                Text("Action: ${currentKey.action.name}", fontSize = 12.sp)
                            }
                            DropdownMenu(expanded = actionMenuOpen, onDismissRequest = { actionMenuOpen = false }) {
                                KeyActionType.entries.forEach { act ->
                                    DropdownMenuItem(
                                        text = { Text(act.name) },
                                        onClick = {
                                            actionMenuOpen = false
                                            updateCurrentKey { key ->
                                                val isMod = act != KeyActionType.CHARACTER &&
                                                    act != KeyActionType.SPACE &&
                                                    act != KeyActionType.COMMA &&
                                                    act != KeyActionType.PERIOD
                                                val nextLabel = when (act) {
                                                    KeyActionType.COMMA -> ","
                                                    KeyActionType.PERIOD -> "."
                                                    KeyActionType.SPACE -> "Space"
                                                    else -> key.label
                                                }
                                                val nextOutput = when (act) {
                                                    KeyActionType.CHARACTER -> nextLabel.ifBlank { "?" }
                                                    KeyActionType.COMMA -> ","
                                                    KeyActionType.PERIOD -> "."
                                                    KeyActionType.SPACE -> " "
                                                    KeyActionType.TAB -> "\t"
                                                    else -> ""
                                                }
                                                key.copy(
                                                    action = act,
                                                    label = nextLabel,
                                                    output = nextOutput,
                                                    isModifier = isMod,
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Width: ${String.format("%.1fx", currentKey.weight)}", color = LowkeyColors.TextSecondary, fontSize = 12.sp)
                            TextButton(onClick = {
                                updateCurrentKey { it.copy(weight = (it.weight - 0.2f).coerceAtLeast(0.6f)) }
                            }) { Text("-") }
                            TextButton(onClick = {
                                updateCurrentKey { it.copy(weight = (it.weight + 0.2f).coerceAtMost(4.5f)) }
                            }) { Text("+") }
                        }
                    }
                }
            }
        }
    }
}
