package io.github.aayushvaishnav.lowkey.app.settings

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.LowkeyApp
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyColors
import kotlinx.coroutines.launch

@Composable
fun ShortcutsScreen(
    app: LowkeyApp,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val shortcuts by app.historyRepository.observeShortcuts().collectAsState(initial = emptyList())

    var dialogOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf(0L) }
    var trigger by remember { mutableStateOf("") }
    var expansion by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LowkeyColors.OledBlack)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onBack),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = LowkeyColors.TextPrimary)
                }
                Text("Text Shortcuts", color = LowkeyColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LowkeyColors.AccentPurple)
                    .clickable {
                        editingId = 0L
                        trigger = ""
                        expansion = ""
                        errorMessage = null
                        dialogOpen = true
                    },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add shortcut", tint = Color.White)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (shortcuts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No shortcuts yet. Tap + to map a trigger (e.g. \"omw\") to an expansion (e.g. \"On my way!\").",
                    color = LowkeyColors.TextSecondary,
                    fontSize = 13.sp,
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shortcuts, key = { it.id }) { sc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(LowkeyColors.CardDark)
                            .clickable {
                                editingId = sc.id
                                trigger = sc.trigger
                                expansion = sc.expansion
                                errorMessage = null
                                dialogOpen = true
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sc.trigger, color = LowkeyColors.AccentBlue, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text(sc.expansion, color = LowkeyColors.TextPrimary, fontSize = 13.sp)
                        }
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = LowkeyColors.TextSecondary,
                            modifier = Modifier
                                .size(22.dp)
                                .clickable { scope.launch { app.historyRepository.deleteShortcut(sc.id) } },
                        )
                    }
                }
            }
        }
    }

    if (dialogOpen) {
        AlertDialog(
            onDismissRequest = { dialogOpen = false },
            title = { Text(if (editingId == 0L) "New Shortcut" else "Edit Shortcut") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = trigger,
                        onValueChange = {
                            trigger = it
                            errorMessage = null
                        },
                        label = { Text("Trigger (e.g. omw)") },
                        singleLine = true,
                        isError = errorMessage != null,
                    )
                    OutlinedTextField(
                        value = expansion,
                        onValueChange = {
                            expansion = it
                            errorMessage = null
                        },
                        label = { Text("Expanded text") },
                        maxLines = 4,
                    )
                    if (errorMessage != null) {
                        Text(errorMessage.orEmpty(), color = LowkeyColors.AccentRed, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val result = app.historyRepository.upsertShortcut(trigger, expansion, editingId)
                            result.onSuccess {
                                errorMessage = null
                                dialogOpen = false
                            }.onFailure { err ->
                                errorMessage = err.message ?: "Unable to save shortcut"
                            }
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { dialogOpen = false }) { Text("Cancel") }
            },
        )
    }
}
