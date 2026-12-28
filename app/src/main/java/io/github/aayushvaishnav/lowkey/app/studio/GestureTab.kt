package io.github.aayushvaishnav.lowkey.app.studio

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import io.github.aayushvaishnav.lowkey.app.ui.OneUiCard
import io.github.aayushvaishnav.lowkey.app.ui.OneUiDivider
import io.github.aayushvaishnav.lowkey.app.ui.OneUiSectionHeader
import io.github.aayushvaishnav.lowkey.app.ui.OneUiToggleRow
import io.github.aayushvaishnav.lowkey.core.animation.GestureTrailStyle
import io.github.aayushvaishnav.lowkey.core.gesture.DirectionalGestureMap
import io.github.aayushvaishnav.lowkey.core.gesture.GestureAction
import io.github.aayushvaishnav.lowkey.core.gesture.GestureDirection
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import kotlinx.coroutines.launch

@Composable
fun GestureTab(app: LowkeyApp) {
    val scope = rememberCoroutineScope()
    val prefs by app.preferencesRepository.preferencesFlow.collectAsState(initial = UserPreferences.DEFAULT)
    val gestureConfig = prefs.gestureConfig
    val fxConfig = prefs.fxConfig

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 86.dp),
    ) {
        Text(
            text = "Set your own multi-finger gestures. Fast rolling typing never triggers them.",
            color = LowkeyColors.TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )

        // Gesture Design Card
        OneUiSectionHeader("Gesture design")
        OneUiCard {
            Column(modifier = Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Trail style", color = LowkeyColors.TextPrimary, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 16.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(GestureTrailStyle.entries) { style ->
                        val active = fxConfig.gestureTrail == style
                        val chipBg by animateColorAsState(
                            targetValue = if (active) LowkeyColors.AccentPurple else LowkeyColors.PillBg,
                            animationSpec = tween(150),
                            label = "trail_chip_bg",
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(chipBg)
                                .clickable {
                                    scope.launch {
                                        app.preferencesRepository.updateFxConfig { it.copy(gestureTrail = style) }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(style.displayName, color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
            OneUiDivider()
            OneUiToggleRow(
                title = "Apply design to all gestures",
                subtitle = fxConfig.gestureTrail.displayName,
                checked = fxConfig.applyTrailToAllGestures,
                onCheckedChange = { enabled ->
                    scope.launch {
                        app.preferencesRepository.updateFxConfig { it.copy(applyTrailToAllGestures = enabled) }
                    }
                },
            )
        }

        // Two-Finger Gesture Card
        OneUiSectionHeader("Two finger gesture")
        OneUiCard {
            OneUiToggleRow(
                title = "Use two finger gesture",
                checked = gestureConfig.twoFingerEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        app.preferencesRepository.updateGestureConfig { it.copy(twoFingerEnabled = enabled) }
                    }
                },
            )
            OneUiDivider()
            DirectionalGestureSection(
                map = gestureConfig.twoFinger,
                enabled = gestureConfig.twoFingerEnabled,
                onUpdate = { dir, action ->
                    scope.launch {
                        app.preferencesRepository.updateGestureConfig {
                            it.copy(twoFinger = it.twoFinger.withDirection(dir, action))
                        }
                    }
                },
            )
        }

        // Three-Finger Gesture Card
        OneUiSectionHeader("Three finger gesture")
        OneUiCard {
            OneUiToggleRow(
                title = "Use three finger gesture",
                checked = gestureConfig.threeFingerEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        app.preferencesRepository.updateGestureConfig { it.copy(threeFingerEnabled = enabled) }
                    }
                },
            )
            OneUiDivider()
            DirectionalGestureSection(
                map = gestureConfig.threeFinger,
                enabled = gestureConfig.threeFingerEnabled,
                onUpdate = { dir, action ->
                    scope.launch {
                        app.preferencesRepository.updateGestureConfig {
                            it.copy(threeFinger = it.threeFinger.withDirection(dir, action))
                        }
                    }
                },
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DirectionalGestureSection(
    map: DirectionalGestureMap,
    enabled: Boolean,
    onUpdate: (GestureDirection, GestureAction) -> Unit,
) {
    GestureDirection.entries.forEachIndexed { idx, dir ->
        val currentAction = map.actionFor(dir)
        var expanded by remember { mutableStateOf(false) }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { expanded = true }
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = dir.label,
                color = if (enabled) LowkeyColors.TextPrimary else LowkeyColors.TextSecondary.copy(alpha = 0.5f),
                fontSize = 16.sp,
            )

            Box {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = currentAction.displayName,
                        color = when {
                            !enabled -> LowkeyColors.TextSecondary.copy(alpha = 0.45f)
                            currentAction == GestureAction.NONE -> LowkeyColors.TextSecondary
                            else -> LowkeyColors.AccentBlue
                        },
                        fontSize = 15.sp,
                        fontWeight = if (currentAction != GestureAction.NONE) FontWeight.Medium else FontWeight.Normal,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = LowkeyColors.TextSecondary,
                    )
                }

                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    GestureAction.entries.forEach { act ->
                        DropdownMenuItem(
                            text = { Text(act.displayName) },
                            onClick = {
                                expanded = false
                                onUpdate(dir, act)
                            },
                        )
                    }
                }
            }
        }
        if (idx < GestureDirection.entries.lastIndex) {
            OneUiDivider()
        }
    }
}
