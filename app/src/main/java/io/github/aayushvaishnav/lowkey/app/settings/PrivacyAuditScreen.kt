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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyColors
import io.github.aayushvaishnav.lowkey.app.ui.OneUiCard
import io.github.aayushvaishnav.lowkey.app.ui.OneUiDivider
import io.github.aayushvaishnav.lowkey.app.ui.OneUiSectionHeader

@Composable
fun PrivacyAuditScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LowkeyColors.OledBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onBack),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = LowkeyColors.TextPrimary)
            }
            Text("Privacy & Permissions Audit", color = LowkeyColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        OneUiSectionHeader("Architecture & Backup Policy")
        OneUiCard {
            AuditRow(
                title = "Zero Telemetry & Offline Core",
                detail = "No analytics, no crash reporters, no Google Play Services, and no cloud spellcheck or GIF APIs. All typing, prediction, themes, history, and voice inference happen 100% locally.",
            )
            OneUiDivider()
            AuditRow(
                title = "Android Auto Backup Disabled",
                detail = "android:allowBackup=\"false\" with exclude-all dataExtractionRules and backup_rules so your local SQLite history, personal dictionary, and clipboard never leave this device.",
            )
            OneUiDivider()
            AuditRow(
                title = "Lock-Screen & Direct-Boot Isolation",
                detail = "Before first unlock or while the screen is locked, Room/DataStore history is unreachable, the History panel is hidden, and clipboard/voice/typing recording is paused.",
            )
        }

        OneUiSectionHeader("Why Every Permission Exists")
        OneUiCard {
            AuditRow(
                title = "INTERNET",
                detail = "Used ONLY by asr/download/ModelDownloadManager to download user-selected sherpa-onnx voice models from GitHub Releases (verified against pinned SHA-256). The IME package contains zero networking code.",
            )
            OneUiDivider()
            AuditRow(
                title = "RECORD_AUDIO",
                detail = "Captures 16 kHz PCM audio locally for on-device sherpa-onnx transcription and bundled Silero VAD silence detection. Raw audio is never stored or transmitted.",
            )
            OneUiDivider()
            AuditRow(
                title = "VIBRATE",
                detail = "Provides tactile haptic feedback on key taps.",
            )
            OneUiDivider()
            AuditRow(
                title = "FOREGROUND_SERVICE_DATA_SYNC & POST_NOTIFICATIONS",
                detail = "Displays progress notifications while downloading large voice model archives in the background via WorkManager.",
            )
        }

        OneUiSectionHeader("Honest Scope of Sensitive Field Detection")
        OneUiCard {
            AuditRow(
                title = "What Lowkey Detects & Blocks",
                detail = "Password fields (via InputType class + variation masking for text & number passwords), IME_FLAG_NO_PERSONALIZED_LEARNING, sensitive clipboard flags (EXTRA_IS_SENSITIVE), Incognito mode, and locked-device state.",
            )
            OneUiDivider()
            AuditRow(
                title = "What Android Does Not Expose",
                detail = "Android has no standardized input type for OTP codes or credit card numbers. Typing History is therefore OFF by default; keep it off or toggle Incognito when entering sensitive non-password fields.",
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AuditRow(title: String, detail: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, color = LowkeyColors.AccentBlue, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(detail, color = LowkeyColors.TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}
