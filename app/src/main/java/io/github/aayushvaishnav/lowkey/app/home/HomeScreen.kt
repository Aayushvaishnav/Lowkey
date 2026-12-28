package io.github.aayushvaishnav.lowkey.app.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.aayushvaishnav.lowkey.LowkeyApp
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyColors
import io.github.aayushvaishnav.lowkey.app.ui.OneUiCard
import io.github.aayushvaishnav.lowkey.asr.AsrModelCatalog
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import io.github.aayushvaishnav.lowkey.core.theme.BuiltInThemes
import io.github.aayushvaishnav.lowkey.ime.MicPermissionActivity

@Composable
fun HomeScreen(
    app: LowkeyApp,
    onNavigateStudio: () -> Unit,
    onNavigateVoice: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigatePrivacy: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val prefs by app.preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences.DEFAULT)
    val downloadedIds by app.modelDownloadManager.downloadedIds.collectAsState()
    val clipCount by app.historyRepository.observeClipboardCount().collectAsState(initial = 0)
    val voiceCount by app.historyRepository.observeVoiceCount().collectAsState(initial = 0)
    val userThemes by app.userThemeRepository.userThemes.collectAsState()

    var imeEnabled by remember { mutableStateOf(isLowkeyImeEnabled(context)) }
    var imeDefault by remember { mutableStateOf(isLowkeyDefaultIme(context)) }
    var micGranted by remember { mutableStateOf(MicPermissionActivity.hasMicPermission(context)) }
    var sandboxText by remember { mutableStateOf("") }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        micGranted = granted
    }

    fun refreshSystemStatus() {
        imeEnabled = isLowkeyImeEnabled(context)
        imeDefault = isLowkeyDefaultIme(context)
        micGranted = MicPermissionActivity.hasMicPermission(context)
        app.modelDownloadManager.refreshDownloadedModels()
    }

    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            refreshSystemStatus()
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshSystemStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refreshSystemStatus()
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.DEFAULT_INPUT_METHOD),
                false,
                settingsObserver,
            )
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_INPUT_METHODS),
                false,
                settingsObserver,
            )
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            runCatching { context.contentResolver.unregisterContentObserver(settingsObserver) }
        }
    }

    val activeThemeName = remember(prefs.activeThemeId, userThemes) {
        (userThemes + BuiltInThemes.ALL).firstOrNull { it.id == prefs.activeThemeId }?.name ?: "OLED Dark"
    }
    val activeModel = remember(prefs.activeAsrModelId, downloadedIds) {
        val chosen = AsrModelCatalog.byId(prefs.activeAsrModelId)?.takeIf { it.id in downloadedIds }
        chosen ?: AsrModelCatalog.MODELS.firstOrNull { it.id in downloadedIds }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LowkeyColors.OledBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Lowkey", color = LowkeyColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("100% Local AI Keyboard", color = LowkeyColors.TextSecondary, fontSize = 13.sp)
            }
            if (imeEnabled && imeDefault) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(LowkeyColors.AccentGreen.copy(alpha = 0.18f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LowkeyColors.AccentGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Active IME", color = LowkeyColors.AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 3-Step Setup Wizard Card (auto-hides once all 3 steps complete; top-right pill shows Active IME)
        AnimatedVisibility(
            visible = !(imeEnabled && imeDefault && micGranted),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            OneUiCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Quick Setup", color = LowkeyColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    SetupStepRow(
                        step = 1,
                        title = "Enable Lowkey in System Settings",
                        done = imeEnabled,
                        buttonLabel = "Enable",
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                            }
                        },
                    )
                    SetupStepRow(
                        step = 2,
                        title = "Set as Default Keyboard",
                        done = imeDefault,
                        buttonLabel = "Select",
                        onClick = {
                            val imm = context.getSystemService(InputMethodManager::class.java)
                            imm?.showInputMethodPicker()
                        },
                    )
                    SetupStepRow(
                        step = 3,
                        title = "Allow Microphone for Local Voice AI",
                        done = micGranted,
                        buttonLabel = "Allow",
                        onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    )
                }
            }
        }

        // Interactive Test Sandbox
        OneUiCard {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Live Typing & Voice Sandbox", color = LowkeyColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Tap below to test themes, FX, multi-finger gestures, and offline voice.", color = LowkeyColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = sandboxText,
                    onValueChange = { sandboxText = it },
                    placeholder = { Text("Try typing or tapping the mic icon...", color = LowkeyColors.TextSecondary) },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LowkeyColors.AccentPurple,
                        unfocusedBorderColor = LowkeyColors.Divider,
                        focusedTextColor = LowkeyColors.TextPrimary,
                        unfocusedTextColor = LowkeyColors.TextPrimary,
                        cursorColor = LowkeyColors.AccentPurple,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 2x2 Quick Status Cards (equal height rows)
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickStatusCard(
                icon = Icons.Rounded.Mic,
                iconTint = LowkeyColors.AccentBlue,
                title = "Voice Model",
                value = activeModel?.displayName ?: "Download Model",
                subtitle = if (activeModel != null) "${activeModel.mode.label} · Ready" else "From 29.9 MB",
                onClick = onNavigateVoice,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            QuickStatusCard(
                icon = Icons.Rounded.Palette,
                iconTint = LowkeyColors.AccentPurple,
                title = "Active Theme",
                value = activeThemeName,
                subtitle = "FX: ${prefs.fxConfig.pressEffect.displayName}",
                onClick = onNavigateStudio,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickStatusCard(
                icon = Icons.Rounded.Shield,
                iconTint = LowkeyColors.AccentGreen,
                title = "Privacy Shield",
                value = "Zero Telemetry",
                subtitle = "Backup off · Local models only",
                onClick = onNavigatePrivacy,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            QuickStatusCard(
                icon = Icons.Rounded.History,
                iconTint = LowkeyColors.AccentOrange,
                title = "Local History",
                value = "$clipCount Clip · $voiceCount Voice",
                subtitle = "100% on-device · Manage",
                onClick = onNavigateHistory,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SetupStepRow(
    step: Int,
    title: String,
    done: Boolean,
    buttonLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (done) LowkeyColors.AccentGreen else LowkeyColors.PillBg),
            ) {
                Text(
                    text = if (done) "✓" else "$step",
                    color = if (done) Color.Black else LowkeyColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(title, color = LowkeyColors.TextPrimary, fontSize = 14.sp)
        }
        if (!done) {
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = LowkeyColors.AccentPurple),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(buttonLabel, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun QuickStatusCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(LowkeyColors.CardDark)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(22.dp))
        Text(title, color = LowkeyColors.TextSecondary, fontSize = 12.sp)
        Text(
            text = value,
            color = LowkeyColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            color = LowkeyColors.TextSecondary,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun isLowkeyImeEnabled(context: Context): Boolean {
    val imm = context.getSystemService(InputMethodManager::class.java) ?: return false
    return imm.enabledInputMethodList.any { it.packageName == context.packageName }
}

private fun isLowkeyDefaultIme(context: Context): Boolean {
    val current = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
    }.getOrNull().orEmpty()
    return current.startsWith(context.packageName)
}
