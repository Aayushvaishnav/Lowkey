package io.github.aayushvaishnav.lowkey.app.studio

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aayushvaishnav.lowkey.LowkeyApp
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyColors

enum class StudioSubTab(val label: String) {
    DESIGN("Design"),
    MAKE("Make"),
    GESTURE("Gesture"),
    FX("FX"),
}

/**
 * Keys Cafe-inspired customization studio with the signature floating pill switcher
 * [ Design | Make | Gesture | FX ] anchored above the bottom bar.
 */
@Composable
fun StudioScreen(
    app: LowkeyApp,
    onOpenThemeEditor: (themeId: String?) -> Unit,
) {
    var activeSubTab by rememberSaveable { mutableStateOf(StudioSubTab.DESIGN) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LowkeyColors.OledBlack),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = LowkeyColors.TextPrimary, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Text("Studio", color = LowkeyColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (activeSubTab) {
                    StudioSubTab.DESIGN -> DesignTab(app = app, onOpenThemeEditor = onOpenThemeEditor)
                    StudioSubTab.MAKE -> MakeTab(app = app)
                    StudioSubTab.GESTURE -> GestureTab(app = app)
                    StudioSubTab.FX -> FxTab(app = app)
                }
            }
        }

        // Signature Floating Pill Switcher [ Design | Make | Gesture | FX ]
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .shadow(12.dp, RoundedCornerShape(30.dp))
                .clip(RoundedCornerShape(30.dp))
                .background(LowkeyColors.PillBg.copy(alpha = 0.96f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioSubTab.entries.forEach { tab ->
                val selected = tab == activeSubTab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (selected) LowkeyColors.AccentPurple else Color.Transparent)
                        .clickable { activeSubTab = tab }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) Color.White else LowkeyColors.TextPrimary.copy(alpha = 0.85f),
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
