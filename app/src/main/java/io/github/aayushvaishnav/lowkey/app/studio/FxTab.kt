package io.github.aayushvaishnav.lowkey.app.studio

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import io.github.aayushvaishnav.lowkey.core.animation.KeyPressEffect
import io.github.aayushvaishnav.lowkey.core.animation.PanelTransitionStyle
import io.github.aayushvaishnav.lowkey.core.animation.VoiceVisualizerStyle
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import io.github.aayushvaishnav.lowkey.ime.ui.KeyboardSurface
import io.github.aayushvaishnav.lowkey.ime.ui.VoiceVisualizerCanvas
import kotlinx.coroutines.launch

private val FX_COLORS = listOf(
    0xFF7AA7FFL, 0xFF8A63F2L, 0xFF00E5FFL, 0xFF4CD964L,
    0xFFFFD166L, 0xFFE86F94L, 0xFFFF6B6BL, 0xFFFFFFFFL,
)

@Composable
fun FxTab(app: LowkeyApp) {
    val scope = rememberCoroutineScope()
    val prefs by app.preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences.DEFAULT)
    val userThemes by app.userThemeRepository.userThemes.collectAsState()
    val activeTheme = app.userThemeRepository.resolveTheme(prefs.activeThemeId)
    val fx = prefs.fxConfig

    fun updateFx(transform: (io.github.aayushvaishnav.lowkey.core.animation.KeyFxConfig) -> io.github.aayushvaishnav.lowkey.core.animation.KeyFxConfig) {
        scope.launch { app.preferencesRepository.updateFxConfig(transform) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 86.dp),
    ) {
        Text(
            text = "Tap keys on the live playground below to test 120Hz animations.",
            color = LowkeyColors.TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(6.dp))

        // Live Interactive FX Playground
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, LowkeyColors.Divider, RoundedCornerShape(16.dp)),
        ) {
            KeyboardSurface(
                layout = BuiltInLayouts.EN_SIMPLE,
                theme = activeTheme,
                fxConfig = fx,
                showNumberRow = false,
                heightPercent = 84,
            )
        }

        // Key Press Animation Selector (all 8 styles)
        OneUiSectionHeader("Key press animation")
        OneUiCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyPressEffect.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { effect ->
                            val selected = fx.pressEffect == effect
                            val cardBg by animateColorAsState(
                                targetValue = if (selected) LowkeyColors.AccentPurple.copy(alpha = 0.25f) else LowkeyColors.PillBg,
                                animationSpec = tween(150),
                                label = "fx_card_bg",
                            )
                            val borderColor by animateColorAsState(
                                targetValue = if (selected) LowkeyColors.AccentPurple else Color.Transparent,
                                animationSpec = tween(150),
                                label = "fx_card_border",
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        borderColor,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable { updateFx { it.copy(pressEffect = effect) } }
                                    .padding(12.dp),
                            ) {
                                Text(
                                    text = effect.displayName,
                                    color = if (selected) LowkeyColors.AccentLavender else LowkeyColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = effect.description,
                                    color = LowkeyColors.TextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    minLines = 2,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tuning Sliders & Colors
        OneUiSectionHeader("Effect tuning")
        OneUiCard {
            OneUiSliderRow(
                title = "Animation Speed",
                valueLabel = String.format("%.1fx", fx.effectSpeed),
                value = fx.effectSpeed,
                valueRange = 0.5f..2.0f,
                onValueChange = { v -> updateFx { it.copy(effectSpeed = v) } },
            )
            OneUiDivider()
            OneUiSliderRow(
                title = "Effect Intensity",
                valueLabel = "${(fx.effectIntensity * 100).toInt()}%",
                value = fx.effectIntensity,
                valueRange = 0.1f..1.0f,
                onValueChange = { v -> updateFx { it.copy(effectIntensity = v) } },
            )
            OneUiDivider()
            OneUiSliderRow(
                title = "Glow Radius",
                valueLabel = "${fx.glowRadiusDp.toInt()} dp",
                value = fx.glowRadiusDp,
                valueRange = 4f..28f,
                onValueChange = { v -> updateFx { it.copy(glowRadiusDp = v) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Follow theme accent color",
                checked = fx.useThemeAccent,
                onCheckedChange = { v -> updateFx { it.copy(useThemeAccent = v) } },
            )
            OneUiDivider()
            OneUiToggleRow(
                title = "Rainbow cycle",
                checked = fx.rainbowCycle,
                onCheckedChange = { v -> updateFx { it.copy(rainbowCycle = v) } },
            )
            if (!fx.useThemeAccent && !fx.rainbowCycle) {
                OneUiDivider()
                LazyRow(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(FX_COLORS) { argb ->
                        val active = fx.customEffectColor == argb
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(if (active) 3.dp else 1.dp, if (active) Color.White else Color.Gray, CircleShape)
                                .clickable { updateFx { it.copy(customEffectColor = argb) } },
                        )
                    }
                }
            }
            OneUiDivider()
            OneUiToggleRow(
                title = "Key preview popup bubble",
                checked = fx.showKeyPopup,
                onCheckedChange = { v -> updateFx { it.copy(showKeyPopup = v) } },
            )
        }

        // Panel Transition
        OneUiSectionHeader("Panel transition")
        OneUiCard {
            LazyRow(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(PanelTransitionStyle.entries) { style ->
                    val active = fx.panelTransition == style
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (active) LowkeyColors.AccentPurple else LowkeyColors.PillBg)
                            .clickable { updateFx { it.copy(panelTransition = style) } }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(style.displayName, color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }

        // Voice Visualizer (5 styles with live animated preview)
        OneUiSectionHeader("Voice visualizer style")
        OneUiCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                VoiceVisualizerCanvas(
                    style = fx.voiceVisualizer,
                    amplitude = 0.65f,
                    isActive = true,
                    isSpeechDetected = true,
                    silenceProgress = 0f,
                    accentColor = Color(activeTheme.accentColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(LowkeyColors.OledBlack),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VoiceVisualizerStyle.entries) { vis ->
                        val active = fx.voiceVisualizer == vis
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) LowkeyColors.AccentBlue else LowkeyColors.PillBg)
                                .clickable { updateFx { it.copy(voiceVisualizer = vis) } }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(vis.displayName, color = if (active) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
