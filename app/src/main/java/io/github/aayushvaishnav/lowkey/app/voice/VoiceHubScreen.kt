package io.github.aayushvaishnav.lowkey.app.voice

import android.Manifest
import android.app.ActivityManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import io.github.aayushvaishnav.lowkey.app.ui.OneUiDivider
import io.github.aayushvaishnav.lowkey.app.ui.OneUiSectionHeader
import io.github.aayushvaishnav.lowkey.app.ui.OneUiSliderRow
import io.github.aayushvaishnav.lowkey.app.ui.OneUiToggleRow
import io.github.aayushvaishnav.lowkey.asr.AsrMode
import io.github.aayushvaishnav.lowkey.asr.AsrModelCatalog
import io.github.aayushvaishnav.lowkey.asr.AsrModelDescriptor
import io.github.aayushvaishnav.lowkey.asr.VoiceSessionStatus
import io.github.aayushvaishnav.lowkey.asr.download.ModelDownloadPhase
import io.github.aayushvaishnav.lowkey.asr.download.ModelDownloadStatus
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import io.github.aayushvaishnav.lowkey.core.prefs.VoiceTriggerMode
import io.github.aayushvaishnav.lowkey.ime.MicPermissionActivity
import io.github.aayushvaishnav.lowkey.ime.ui.VoiceVisualizerCanvas
import kotlinx.coroutines.launch

@Composable
fun VoiceHubScreen(app: LowkeyApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs by app.preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences.DEFAULT)
    val downloadedIds by app.modelDownloadManager.downloadedIds.collectAsState()
    val downloadStatuses by app.modelDownloadManager.observeDownloadStatuses().collectAsState(initial = emptyMap())
    val voiceState by app.voiceSessionController.state.collectAsState()

    var hasMicPermission by remember { mutableStateOf(MicPermissionActivity.hasMicPermission(context)) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPermission = granted
    }

    var pendingDownloadModelId by remember { mutableStateOf<String?>(null) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        pendingDownloadModelId?.let { id ->
            app.modelDownloadManager.enqueueDownload(id)
            pendingDownloadModelId = null
        }
    }

    fun startModelDownload(modelId: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingDownloadModelId = modelId
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            app.modelDownloadManager.enqueueDownload(modelId)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            app.voiceSessionController.stopAndCancel()
        }
    }

    val deviceRamGb = remember {
        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        memInfo.totalMem / 1_073_741_824.0
    }
    val isLowRamDevice = deviceRamGb in 0.1..5.8

    val activeModel = remember(prefs.activeAsrModelId, downloadedIds) {
        AsrModelCatalog.byId(prefs.activeAsrModelId)?.takeIf { it.id in downloadedIds }
            ?: AsrModelCatalog.MODELS.firstOrNull { it.id in downloadedIds }
    }
    val totalUsedMb = remember(downloadedIds) {
        app.modelDownloadManager.getTotalStorageUsedBytes() / 1_000_000.0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LowkeyColors.OledBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text("Voice AI Hub", color = LowkeyColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
        Text(
            text = "100% on-device sherpa-onnx ASR + bundled Silero VAD · ${String.format("%.1f", totalUsedMb)} MB used",
            color = LowkeyColors.TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(10.dp))

        // Active Model Banner + Live Offline Mic Test Bench
        OneUiCard {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Active Local Model", color = LowkeyColors.TextSecondary, fontSize = 12.sp)
                        Text(
                            text = activeModel?.displayName ?: "No model installed yet",
                            color = LowkeyColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Button(
                        onClick = {
                            if (!hasMicPermission) {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                return@Button
                            }
                            if (activeModel == null) return@Button
                            if (voiceState.status == VoiceSessionStatus.LISTENING) {
                                app.voiceSessionController.stopAndTranscribe()
                            } else {
                                app.voiceSessionController.startSession(
                                    scope = scope,
                                    descriptor = activeModel,
                                    prefs = prefs,
                                    onFinal = { _, _, _, _ -> },
                                )
                            }
                        },
                        enabled = activeModel != null || !hasMicPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (voiceState.status == VoiceSessionStatus.LISTENING) LowkeyColors.AccentRed else LowkeyColors.AccentPurple
                        ),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Icon(
                            imageVector = if (voiceState.status == VoiceSessionStatus.LISTENING) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                !hasMicPermission -> "Allow Mic"
                                voiceState.status == VoiceSessionStatus.LISTENING -> "Stop"
                                else -> "Test Mic"
                            },
                            fontSize = 12.sp,
                        )
                    }
                }

                if (voiceState.status == VoiceSessionStatus.LISTENING) {
                    VoiceVisualizerCanvas(
                        style = prefs.fxConfig.voiceVisualizer,
                        amplitude = voiceState.amplitude,
                        isActive = true,
                        isSpeechDetected = voiceState.isSpeechDetected,
                        silenceProgress = voiceState.silenceProgress,
                        accentColor = LowkeyColors.AccentBlue,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    )
                }

                val benchOutput = when {
                    voiceState.errorMessage != null -> voiceState.errorMessage!!
                    voiceState.liveTranscript.isNotBlank() -> voiceState.liveTranscript
                    voiceState.status == VoiceSessionStatus.LOADING_MODEL -> "Loading model into RAM..."
                    voiceState.status == VoiceSessionStatus.TRANSCRIBING -> "Decoding locally..."
                    activeModel == null -> "Download Moonshine Tiny (29.9 MB) or Zipformer Kroko (57.3 MB) below to test offline dictation."
                    else -> "Tap \"Test Mic\" to benchmark on-device transcription latency."
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LowkeyColors.OledBlack)
                        .padding(12.dp),
                ) {
                    Column {
                        Text(benchOutput, color = LowkeyColors.TextPrimary, fontSize = 13.sp)
                        if (voiceState.lastInferenceMs > 0L) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Transcribed in ${voiceState.lastInferenceMs} ms · 100% Local",
                                color = LowkeyColors.AccentGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        // 10 Curated English Models Grouped by Tier
        AsrModelCatalog.groupedByTier().forEach { (tier, models) ->
            OneUiSectionHeader(tier.label)
            OneUiCard {
                models.forEachIndexed { idx, model ->
                    val isDownloaded = model.id in downloadedIds
                    val isSelected = activeModel?.id == model.id && isDownloaded
                    val status = downloadStatuses[model.id]
                    ModelCatalogRow(
                        model = model,
                        isDownloaded = isDownloaded,
                        isSelected = isSelected,
                        status = status,
                        showRamWarning = model.requiresHighRam && isLowRamDevice,
                        onDownload = { startModelDownload(model.id) },
                        onCancel = { app.modelDownloadManager.cancelDownload(model.id) },
                        onSelect = {
                            scope.launch { app.preferencesRepository.setActiveAsrModelId(model.id) }
                        },
                        onDelete = {
                            scope.launch {
                                app.modelDownloadManager.deleteModel(model.id)
                                if (prefs.activeAsrModelId == model.id) {
                                    val next = app.modelDownloadManager.downloadedIds.value.firstOrNull().orEmpty()
                                    app.preferencesRepository.setActiveAsrModelId(next)
                                }
                            }
                        },
                    )
                    if (idx < models.lastIndex) OneUiDivider()
                }
            }
        }

        // Voice Behavior & Silero VAD Settings
        OneUiSectionHeader("Voice behavior & Silero VAD")
        OneUiCard {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text("Mic trigger mode", color = LowkeyColors.TextPrimary, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceTriggerMode.entries.forEach { mode ->
                        val active = prefs.voiceTriggerMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) LowkeyColors.AccentPurple else LowkeyColors.PillBg)
                                .clickable { scope.launch { app.preferencesRepository.setVoiceTriggerMode(mode) } }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(mode.displayName, color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
            OneUiDivider()
            OneUiToggleRow(
                title = "Auto-stop on silence (Silero VAD)",
                subtitle = "Automatically stops listening after a pause",
                checked = prefs.vadAutoStop,
                onCheckedChange = { scope.launch { app.preferencesRepository.setVadAutoStop(it) } },
            )
            if (prefs.vadAutoStop) {
                OneUiDivider()
                OneUiSliderRow(
                    title = "Silence timeout",
                    valueLabel = String.format("%.1f s", prefs.vadSilenceTimeoutSec),
                    value = prefs.vadSilenceTimeoutSec,
                    valueRange = 1.0f..4.0f,
                    onValueChange = { scope.launch { app.preferencesRepository.setVadSilenceTimeoutSec(it) } },
                )
            }
            OneUiDivider()
            OneUiToggleRow(
                title = "Auto-insert trailing space",
                checked = prefs.voiceAutoSpace,
                onCheckedChange = { scope.launch { app.preferencesRepository.setVoiceAutoSpace(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Auto-capitalize first word",
                checked = prefs.voiceAutoCaps,
                onCheckedChange = { scope.launch { app.preferencesRepository.setVoiceAutoCaps(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Audio feedback chime",
                checked = prefs.voiceAudioChime,
                onCheckedChange = { scope.launch { app.preferencesRepository.setVoiceAudioChime(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Preview transcript before inserting",
                checked = prefs.voicePreviewBeforeInsert,
                onCheckedChange = { scope.launch { app.preferencesRepository.setVoicePreviewBeforeInsert(it) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Save to local Voice History",
                checked = prefs.voiceHistoryEnabled,
                onCheckedChange = { scope.launch { app.preferencesRepository.setVoiceHistoryEnabled(it) } },
            )
        }

        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun ModelCatalogRow(
    model: AsrModelDescriptor,
    isDownloaded: Boolean,
    isSelected: Boolean,
    status: ModelDownloadStatus?,
    showRamWarning: Boolean,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val isBusy = status?.phase in setOf(
        ModelDownloadPhase.QUEUED,
        ModelDownloadPhase.DOWNLOADING,
        ModelDownloadPhase.VERIFYING,
        ModelDownloadPhase.EXTRACTING,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isDownloaded) { onSelect() }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = model.displayName,
                        color = LowkeyColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (model.mode == AsrMode.STREAMING) LowkeyColors.AccentGreen.copy(alpha = 0.2f)
                                else LowkeyColors.AccentBlue.copy(alpha = 0.2f)
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = model.mode.label,
                            color = if (model.mode == AsrMode.STREAMING) LowkeyColors.AccentGreen else LowkeyColors.AccentBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(model.summary, color = LowkeyColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = String.format("%.1f MB · ~%d MB RAM · %d/5 spd · %d/5 acc", model.downloadSizeMb, model.ramHintMb, model.speedRating, model.accuracyRating),
                    color = LowkeyColors.TextSecondary.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(10.dp))

            when {
                isBusy -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(LowkeyColors.AccentRed.copy(alpha = 0.2f))
                            .clickable(onClick = onCancel),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel download", tint = LowkeyColors.AccentRed, modifier = Modifier.size(18.dp))
                    }
                }

                isDownloaded -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Select model",
                            tint = if (isSelected) LowkeyColors.AccentBlue else LowkeyColors.TextSecondary,
                            modifier = Modifier.size(24.dp).clickable(onClick = onSelect),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete model",
                            tint = LowkeyColors.TextSecondary,
                            modifier = Modifier.size(20.dp).clickable(onClick = onDelete),
                        )
                    }
                }

                else -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(LowkeyColors.AccentPurple.copy(alpha = 0.24f))
                            .clickable(onClick = onDownload),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download", tint = LowkeyColors.AccentPurple, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        if (showRamWarning) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(LowkeyColors.AccentOrange.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = LowkeyColors.AccentOrange, modifier = Modifier.size(14.dp))
                Text(
                    text = "High RAM model — devices under 6 GB RAM may warm up slowly",
                    color = LowkeyColors.AccentOrange,
                    fontSize = 11.sp,
                )
            }
        }

        if (isBusy && status != null) {
            LinearProgressIndicator(
                progress = { status.progressFraction },
                color = LowkeyColors.AccentBlue,
                trackColor = LowkeyColors.Divider,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
            )
            val label = when (status.phase) {
                ModelDownloadPhase.QUEUED -> "Queued..."
                ModelDownloadPhase.VERIFYING -> "Verifying pinned SHA-256..."
                ModelDownloadPhase.EXTRACTING -> "Extracting & pruning unused files..."
                else -> String.format(
                    "Downloading %d%% (%.1f MB/s)",
                    (status.progressFraction * 100).toInt(),
                    status.speedBytesPerSec / 1_000_000.0,
                )
            }
            Text(label, color = LowkeyColors.AccentBlue, fontSize = 11.sp)
        } else if (status?.phase == ModelDownloadPhase.FAILED && !status.errorMessage.isNullOrBlank()) {
            Text(status.errorMessage, color = LowkeyColors.AccentRed, fontSize = 11.sp)
        }
    }
}
