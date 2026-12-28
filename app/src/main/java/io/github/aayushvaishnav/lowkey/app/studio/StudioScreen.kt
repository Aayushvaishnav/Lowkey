package io.github.aayushvaishnav.lowkey.app.studio

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.Brush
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

            AnimatedContent(
                targetState = activeSubTab,
                transitionSpec = {
                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                    (slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) { dir * it / 6 } + fadeIn(tween(160))) togetherWith
                        (slideOutHorizontally(tween(120)) { -dir * it / 10 } + fadeOut(tween(110)))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "studio_subtab_transition",
            ) { tab ->
                when (tab) {
                    StudioSubTab.DESIGN -> DesignTab(app = app, onOpenThemeEditor = onOpenThemeEditor)
                    StudioSubTab.MAKE -> MakeTab(app = app)
                    StudioSubTab.GESTURE -> GestureTab(app = app)
                    StudioSubTab.FX -> FxTab(app = app)
                }
            }
        }

        // Soft bottom gradient scrim so scrolling cards fade smoothly behind the floating pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(84.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            LowkeyColors.OledBlack.copy(alpha = 0.82f),
                            LowkeyColors.OledBlack,
                        )
                    )
                ),
        )

        // Signature Floating Pill Switcher with spring-animated sliding active pill
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
                .height(48.dp)
                .shadow(14.dp, RoundedCornerShape(30.dp))
                .clip(RoundedCornerShape(30.dp))
                .background(LowkeyColors.PillBg.copy(alpha = 0.96f))
                .padding(4.dp),
        ) {
            val tabCount = StudioSubTab.entries.size
            val slotWidth = maxWidth / tabCount
            val pillOffset by animateDpAsState(
                targetValue = slotWidth * activeSubTab.ordinal,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                label = "studio_pill_offset",
            )

            // Sliding purple capsule
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(LowkeyColors.AccentPurple),
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioSubTab.entries.forEach { tab ->
                    val selected = tab == activeSubTab
                    val textColor by animateColorAsState(
                        targetValue = if (selected) Color.White else LowkeyColors.TextPrimary.copy(alpha = 0.78f),
                        animationSpec = tween(150),
                        label = "studio_pill_text",
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { activeSubTab = tab },
                    ) {
                        Text(
                            text = tab.label,
                            color = textColor,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
