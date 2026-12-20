package io.github.aayushvaishnav.lowkey.app.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileDownload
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.LowkeyApp
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ManagerTab(val label: String) {
    CLIPBOARD("Clipboard"),
    VOICE("Voice"),
    TYPING("Typing"),
}

@Composable
fun HistoryManagerScreen(
    app: LowkeyApp,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val clips by app.historyRepository.observeClipboard().collectAsState(initial = emptyList())
    val voices by app.historyRepository.observeVoiceHistory().collectAsState(initial = emptyList())
    val typings by app.historyRepository.observeTypingHistory().collectAsState(initial = emptyList())

    var tab by remember { mutableStateOf(ManagerTab.CLIPBOARD) }
    var query by remember { mutableStateOf("") }
    var confirmWipeAll by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val exported = app.historyRepository.exportAllAsJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(exported.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open export destination")
                }
            }.onSuccess {
                Toast.makeText(context, "Exported history JSON", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "Export failed: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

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
                Text("Local History", color = LowkeyColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LowkeyColors.PillBg)
                        .clickable {
                            exportLauncher.launch("lowkey-history-${System.currentTimeMillis()}.json")
                        },
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = "Export JSON", tint = LowkeyColors.AccentBlue, modifier = Modifier.size(18.dp))
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LowkeyColors.AccentRed.copy(alpha = 0.2f))
                        .clickable { confirmWipeAll = true },
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = "Wipe all", tint = LowkeyColors.AccentRed, modifier = Modifier.size(20.dp))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ManagerTab.entries.forEach { item ->
                val active = item == tab
                val count = when (item) {
                    ManagerTab.CLIPBOARD -> clips.size
                    ManagerTab.VOICE -> voices.size
                    ManagerTab.TYPING -> typings.size
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) LowkeyColors.AccentPurple else LowkeyColors.CardDark)
                        .clickable { tab = item }
                        .padding(vertical = 10.dp),
                ) {
                    Text("${item.label} ($count)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search local history...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (tab) {
                ManagerTab.CLIPBOARD -> {
                    val list = clips.filter { query.isBlank() || it.text?.contains(query, ignoreCase = true) == true }
                    items(list, key = { it.id }) { item ->
                        HistoryRowCard(
                            primary = item.text ?: "[Image URI: ${item.imageUri}]",
                            meta = if (item.isPinned) "Pinned" else "Recent",
                            onDelete = { scope.launch { app.historyRepository.deleteClipboardItem(item.id) } },
                        )
                    }
                }
                ManagerTab.VOICE -> {
                    val list = voices.filter { query.isBlank() || it.transcript.contains(query, ignoreCase = true) }
                    items(list, key = { it.id }) { item ->
                        HistoryRowCard(
                            primary = item.transcript,
                            meta = "${item.modelId} · ${item.inferenceMs} ms",
                            onDelete = { scope.launch { app.historyRepository.deleteVoiceItem(item.id) } },
                        )
                    }
                }
                ManagerTab.TYPING -> {
                    val list = typings.filter { query.isBlank() || it.text.contains(query, ignoreCase = true) }
                    items(list, key = { it.id }) { item ->
                        HistoryRowCard(
                            primary = item.text,
                            meta = item.packageName ?: "Local",
                            onDelete = { scope.launch { app.historyRepository.deleteTypingItem(item.id) } },
                        )
                    }
                }
            }
        }
    }

    if (confirmWipeAll) {
        AlertDialog(
            onDismissRequest = { confirmWipeAll = false },
            title = { Text("Wipe All Local Data?") },
            text = { Text("This permanently deletes all Clipboard, Voice, Typing history, learned words, and recent emojis from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch { app.historyRepository.wipeAllLocalData() }
                        confirmWipeAll = false
                    }
                ) { Text("Wipe Everything", color = LowkeyColors.AccentRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipeAll = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun HistoryRowCard(
    primary: String,
    meta: String,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LowkeyColors.CardDark)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(primary, color = LowkeyColors.TextPrimary, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(meta, color = LowkeyColors.TextSecondary, fontSize = 11.sp)
        }
        Icon(
            imageVector = Icons.Rounded.Delete,
            contentDescription = "Delete",
            tint = LowkeyColors.TextSecondary,
            modifier = Modifier.size(22.dp).clickable(onClick = onDelete),
        )
    }
}
