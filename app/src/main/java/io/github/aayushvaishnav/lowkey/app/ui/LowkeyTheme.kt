package io.github.aayushvaishnav.lowkey.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object LowkeyColors {
    val OledBlack = Color(0xFF000000)
    val CardDark = Color(0xFF1C191A)
    val CardSurface = Color(0xFF242123)
    val PillBg = Color(0xFF2B282C)
    val AccentBlue = Color(0xFF7AA7FF)
    val AccentPurple = Color(0xFF8A63F2)
    val AccentLavender = Color(0xFFB39DFF)
    val AccentGreen = Color(0xFF4CD964)
    val AccentOrange = Color(0xFFFFB347)
    val AccentRed = Color(0xFFFF6B6B)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF9C99A0)
    val Divider = Color(0xFF2F2B2E)
}

private val LowkeyColorScheme = darkColorScheme(
    primary = LowkeyColors.AccentPurple,
    secondary = LowkeyColors.AccentBlue,
    background = LowkeyColors.OledBlack,
    surface = LowkeyColors.CardDark,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onBackground = LowkeyColors.TextPrimary,
    onSurface = LowkeyColors.TextPrimary,
)

@Composable
fun LowkeyCompanionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LowkeyColorScheme,
        content = content,
    )
}

@Composable
fun OneUiSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        color = LowkeyColors.TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier.padding(start = 18.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
fun OneUiCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(LowkeyColors.CardDark)
            .padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
fun OneUiDivider() {
    HorizontalDivider(
        color = LowkeyColors.Divider,
        thickness = 0.7.dp,
        modifier = Modifier.padding(horizontal = 18.dp),
    )
}

@Composable
fun OneUiNavRow(
    title: String,
    subtitle: String? = null,
    subtitleColor: Color = LowkeyColors.AccentLavender,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = LowkeyColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Normal)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = subtitleColor, fontSize = 13.sp)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun OneUiToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = LowkeyColors.TextPrimary, fontSize = 16.sp)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = LowkeyColors.TextSecondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = LowkeyColors.AccentPurple,
                uncheckedThumbColor = Color(0xFFBDBDBD),
                uncheckedTrackColor = Color(0xFF3E3B3F),
            ),
        )
    }
}

@Composable
fun OneUiSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = LowkeyColors.TextPrimary, fontSize = 15.sp)
            Text(valueLabel, color = LowkeyColors.AccentLavender, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = LowkeyColors.AccentPurple,
                activeTrackColor = LowkeyColors.AccentPurple,
                inactiveTrackColor = LowkeyColors.Divider,
            ),
        )
    }
}
