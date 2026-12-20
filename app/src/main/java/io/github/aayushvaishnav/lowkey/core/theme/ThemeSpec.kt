package io.github.aayushvaishnav.lowkey.core.theme

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.pow

@Serializable
data class KeyboardThemeSpec(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean = false,
    val backgroundColor: Long,
    val backgroundGradientEnd: Long? = null,
    val backgroundImagePath: String? = null,
    val backgroundBlurDp: Float = 0f,
    val backgroundDimAlpha: Float = 0.35f,
    val keyBackgroundColor: Long,
    val keyPressedColor: Long,
    val modifierKeyColor: Long,
    val actionKeyColor: Long,
    val keyTextColor: Long,
    val secondaryTextColor: Long,
    val keyBorderColor: Long? = null,
    val keyBorderWidthDp: Float = 0f,
    val keyCornerRadiusDp: Float = 8f,
    val keyShadowEnabled: Boolean = false,
    val keyOpacity: Float = 1.0f,
    val toolbarBackgroundColor: Long,
    val accentColor: Long,
    val fontFamily: String = "system",
    val fontBold: Boolean = false,
) {
    /**
     * Returns [preferredArgb] when it achieves at least [minContrast] against [backgroundArgb];
     * otherwise picks a high-contrast neutral light or dark foreground.
     */
    fun contentColorOn(
        backgroundArgb: Long,
        preferredArgb: Long = keyTextColor,
        minContrast: Double = 4.5,
    ): Long {
        if (contrastRatio(preferredArgb, backgroundArgb) >= minContrast) return preferredArgb
        val softLight = contrastRatio(DEFAULT_ON_DARK, backgroundArgb)
        val softDark = contrastRatio(DEFAULT_ON_LIGHT, backgroundArgb)
        val softBest = if (softLight >= softDark) DEFAULT_ON_DARK else DEFAULT_ON_LIGHT
        if (maxOf(softLight, softDark) >= minContrast) return softBest
        val pureWhite = contrastRatio(0xFFFFFFFFL, backgroundArgb)
        val pureBlack = contrastRatio(0xFF000000L, backgroundArgb)
        return if (pureWhite >= pureBlack) 0xFFFFFFFFL else 0xFF000000L
    }

    companion object {
        const val SCHEMA_VERSION = 1
        private const val DEFAULT_ON_DARK = 0xFFF5F5F7L
        private const val DEFAULT_ON_LIGHT = 0xFF181612L

        fun relativeLuminance(argb: Long): Double {
            fun linearize(channel: Long): Double {
                val c = (channel and 0xFFL) / 255.0
                return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
            }
            val r = linearize(argb shr 16)
            val g = linearize(argb shr 8)
            val b = linearize(argb)
            return 0.2126 * r + 0.7152 * g + 0.0722 * b
        }

        fun contrastRatio(fgArgb: Long, bgArgb: Long): Double {
            val l1 = relativeLuminance(fgArgb)
            val l2 = relativeLuminance(bgArgb)
            val hi = maxOf(l1, l2)
            val lo = minOf(l1, l2)
            return (hi + 0.05) / (lo + 0.05)
        }

        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        }

        fun toJson(spec: KeyboardThemeSpec): String = json.encodeToString(spec)

        fun fromJson(raw: String): Result<KeyboardThemeSpec> = runCatching {
            val decoded = json.decodeFromString<KeyboardThemeSpec>(raw)
            require(decoded.id.isNotBlank()) { "Theme id must not be blank" }
            require(decoded.name.isNotBlank()) { "Theme name must not be blank" }
            require(decoded.keyCornerRadiusDp in 0f..32f) { "Corner radius out of range (0..32)" }
            require(decoded.keyBorderWidthDp in 0f..6f) { "Border width out of range (0..6)" }
            require(decoded.backgroundBlurDp in 0f..40f) { "Blur radius out of range (0..40)" }
            require(decoded.backgroundDimAlpha in 0f..1f) { "Dim alpha out of range (0..1)" }
            require(decoded.keyOpacity in 0.1f..1f) { "Key opacity out of range (0.1..1)" }
            require(decoded.fontFamily in setOf("system", "rounded", "mono", "serif")) {
                "Unsupported fontFamily: ${decoded.fontFamily}"
            }
            // Strip any untrusted external file path during JSON import
            decoded.copy(isBuiltIn = false, backgroundImagePath = null)
        }
    }
}

object BuiltInThemes {
    val OLED_DARK = KeyboardThemeSpec(
        id = "oled_dark",
        name = "OLED Dark",
        isBuiltIn = true,
        backgroundColor = 0xFF000000,
        keyBackgroundColor = 0xFF2B2B2D,
        keyPressedColor = 0xFF47474A,
        modifierKeyColor = 0xFF1F1F21,
        actionKeyColor = 0xFF2B2B2D,
        keyTextColor = 0xFFFFFFFF,
        secondaryTextColor = 0xFF9E9EA4,
        keyCornerRadiusDp = 8f,
        toolbarBackgroundColor = 0xFF000000,
        accentColor = 0xFF7AA7FF,
    )

    val STRAWBERRY_MILK = KeyboardThemeSpec(
        id = "strawberry_milk",
        name = "Strawberry Milk",
        isBuiltIn = true,
        backgroundColor = 0xFFFCE4EC,
        backgroundGradientEnd = 0xFFF8D0DE,
        keyBackgroundColor = 0xFFFFF8FA,
        keyPressedColor = 0xFFF6B8CC,
        modifierKeyColor = 0xFFFBE7EE,
        actionKeyColor = 0xFFF4B6C8,
        keyTextColor = 0xFF5D3A45,
        secondaryTextColor = 0xFFA27684,
        keyBorderColor = 0xFFF2C6D4,
        keyBorderWidthDp = 1f,
        keyCornerRadiusDp = 11f,
        toolbarBackgroundColor = 0xFFFCE4EC,
        accentColor = 0xFFE86F94,
        fontFamily = "rounded",
    )

    val LUXURY_BLACK_GOLD = KeyboardThemeSpec(
        id = "luxury_black_gold",
        name = "Luxury Black & Gold",
        isBuiltIn = true,
        backgroundColor = 0xFF0E0E10,
        backgroundGradientEnd = 0xFF1A1814,
        keyBackgroundColor = 0xFFF4F1E6,
        keyPressedColor = 0xFFD9C07A,
        modifierKeyColor = 0xFF1E1D1A,
        actionKeyColor = 0xFF1E1D1A,
        keyTextColor = 0xFF181612,
        secondaryTextColor = 0xFF7D6220,
        keyBorderColor = 0xFFC5A85C,
        keyBorderWidthDp = 1.2f,
        keyCornerRadiusDp = 14f,
        toolbarBackgroundColor = 0xFF0E0E10,
        accentColor = 0xFFD9B65B,
        fontFamily = "serif",
    )

    val PASTEL_MINT = KeyboardThemeSpec(
        id = "pastel_mint",
        name = "Pastel Mint",
        isBuiltIn = true,
        backgroundColor = 0xFFDDF1EE,
        backgroundGradientEnd = 0xFFCDE9E5,
        keyBackgroundColor = 0xFFFFFFFF,
        keyPressedColor = 0xFFB8E2DC,
        modifierKeyColor = 0xFFFFF5E8,
        actionKeyColor = 0xFFFBDCD2,
        keyTextColor = 0xFF2C3E3B,
        secondaryTextColor = 0xFF70918C,
        keyBorderColor = 0xFF4C6864,
        keyBorderWidthDp = 1f,
        keyCornerRadiusDp = 12f,
        toolbarBackgroundColor = 0xFFDDF1EE,
        accentColor = 0xFF4EA699,
        fontFamily = "rounded",
    )

    val SIMPLE_PURPLE = KeyboardThemeSpec(
        id = "simple_purple",
        name = "Simple Purple",
        isBuiltIn = true,
        backgroundColor = 0xFFEDE2F8,
        backgroundGradientEnd = 0xFFE3D3F6,
        keyBackgroundColor = 0xFFFAF6FF,
        keyPressedColor = 0xFFD4BAFA,
        modifierKeyColor = 0xFFF2EAFC,
        actionKeyColor = 0xFFDFC8FA,
        keyTextColor = 0xFF3E2D58,
        secondaryTextColor = 0xFF8A74AA,
        keyBorderColor = 0xFFD9C4F2,
        keyBorderWidthDp = 0.8f,
        keyCornerRadiusDp = 10f,
        toolbarBackgroundColor = 0xFFEDE2F8,
        accentColor = 0xFF8A63F2,
    )

    val SIMPLE_SKY = KeyboardThemeSpec(
        id = "simple_sky",
        name = "Simple Sky",
        isBuiltIn = true,
        backgroundColor = 0xFFDCECFB,
        backgroundGradientEnd = 0xFFCCE3F8,
        keyBackgroundColor = 0xFFF7FBFF,
        keyPressedColor = 0xFFB5D8FA,
        modifierKeyColor = 0xFFEAF4FD,
        actionKeyColor = 0xFFC5E1FA,
        keyTextColor = 0xFF20384E,
        secondaryTextColor = 0xFF6B8BA8,
        keyBorderColor = 0xFFC3DDF5,
        keyBorderWidthDp = 0.8f,
        keyCornerRadiusDp = 10f,
        toolbarBackgroundColor = 0xFFDCECFB,
        accentColor = 0xFF4292E8,
    )

    val CYBER_NEON = KeyboardThemeSpec(
        id = "cyber_neon",
        name = "Cyber Neon",
        isBuiltIn = true,
        backgroundColor = 0xFF090714,
        backgroundGradientEnd = 0xFF140C28,
        keyBackgroundColor = 0xFF161229,
        keyPressedColor = 0xFF2A1A4D,
        modifierKeyColor = 0xFF1D1536,
        actionKeyColor = 0xFF00D4FF,
        keyTextColor = 0xFFF0F4FF,
        secondaryTextColor = 0xFF00E5FF,
        keyBorderColor = 0xFF8A2BE2,
        keyBorderWidthDp = 1.2f,
        keyCornerRadiusDp = 8f,
        toolbarBackgroundColor = 0xFF090714,
        accentColor = 0xFF00E5FF,
        fontFamily = "mono",
    )

    val NORD_FROST = KeyboardThemeSpec(
        id = "nord_frost",
        name = "Nord Frost",
        isBuiltIn = true,
        backgroundColor = 0xFF242933,
        backgroundGradientEnd = 0xFF2E3440,
        keyBackgroundColor = 0xFF3B4252,
        keyPressedColor = 0xFF4C566A,
        modifierKeyColor = 0xFF2E3440,
        actionKeyColor = 0xFF48668B,
        keyTextColor = 0xFFECEFF4,
        secondaryTextColor = 0xFF88C0D0,
        keyCornerRadiusDp = 8f,
        toolbarBackgroundColor = 0xFF242933,
        accentColor = 0xFF88C0D0,
    )

    val ROSE_PINE = KeyboardThemeSpec(
        id = "rose_pine",
        name = "Rosé Pine",
        isBuiltIn = true,
        backgroundColor = 0xFF191724,
        backgroundGradientEnd = 0xFF1F1D2E,
        keyBackgroundColor = 0xFF26233A,
        keyPressedColor = 0xFF403D52,
        modifierKeyColor = 0xFF1F1D2E,
        actionKeyColor = 0xFF26596E,
        keyTextColor = 0xFFE0DEF4,
        secondaryTextColor = 0xFF908CAA,
        keyBorderColor = 0xFF403D52,
        keyBorderWidthDp = 0.8f,
        keyCornerRadiusDp = 10f,
        toolbarBackgroundColor = 0xFF191724,
        accentColor = 0xFFEBBCBA,
    )

    val AYU_DARK = KeyboardThemeSpec(
        id = "ayu_dark",
        name = "Ayu Dark",
        isBuiltIn = true,
        backgroundColor = 0xFF0B0E14,
        backgroundGradientEnd = 0xFF0F131A,
        keyBackgroundColor = 0xFF1B202B,
        keyPressedColor = 0xFF272E3C,
        modifierKeyColor = 0xFF12161E,
        actionKeyColor = 0xFFE6B450,
        keyTextColor = 0xFFBFBDB6,
        secondaryTextColor = 0xFF8A93A2,
        keyBorderColor = 0xFF232834,
        keyBorderWidthDp = 0.8f,
        keyCornerRadiusDp = 9f,
        toolbarBackgroundColor = 0xFF0B0E14,
        accentColor = 0xFFE6B450,
    )

    val ALL: List<KeyboardThemeSpec> = listOf(
        OLED_DARK,
        STRAWBERRY_MILK,
        LUXURY_BLACK_GOLD,
        PASTEL_MINT,
        SIMPLE_PURPLE,
        SIMPLE_SKY,
        CYBER_NEON,
        NORD_FROST,
        ROSE_PINE,
        AYU_DARK,
    )

    fun byId(id: String): KeyboardThemeSpec = ALL.firstOrNull { it.id == id } ?: OLED_DARK
}
