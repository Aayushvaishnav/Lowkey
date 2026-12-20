package io.github.aayushvaishnav.lowkey.core.layout

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class KeyActionType {
    CHARACTER,
    SHIFT,
    BACKSPACE,
    SYMBOLS,
    SYMBOLS_PAGE_2,
    SPACE,
    ENTER,
    COMMA,
    PERIOD,
    VOICE,
    EMOJI,
    CLIPBOARD,
    UNDO,
    REDO,
    TAB,
    ARROW_LEFT,
    ARROW_RIGHT,
    ARROW_UP,
    ARROW_DOWN,
    DISMISS,
    LANGUAGE,
}

@Serializable
enum class LayoutCategory {
    LANGUAGE,
    SYMBOL,
}

@Serializable
data class KeySpec(
    val id: String,
    val label: String,
    val output: String = label,
    val longPressChars: List<String> = emptyList(),
    val weight: Float = 1.0f,
    val action: KeyActionType = KeyActionType.CHARACTER,
    val isModifier: Boolean = false,
)

@Serializable
data class KeyRowSpec(
    val keys: List<KeySpec>,
    val horizontalInsetFraction: Float = 0f,
)

@Serializable
data class KeyboardLayoutSpec(
    val id: String,
    val name: String,
    val category: LayoutCategory = LayoutCategory.LANGUAGE,
    val isBuiltIn: Boolean = false,
    val rows: List<KeyRowSpec>,
    val secondaryRows: List<KeyRowSpec> = emptyList(),
) {
    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        }

        fun toJson(spec: KeyboardLayoutSpec): String = json.encodeToString(spec)

        fun validate(spec: KeyboardLayoutSpec) {
            require(spec.id.isNotBlank()) { "Layout id must not be blank" }
            require(spec.name.isNotBlank()) { "Layout name must not be blank" }
            require(spec.rows.isNotEmpty()) { "Layout must contain at least one row" }
            require(spec.rows.all { it.keys.isNotEmpty() }) { "Every row must have at least one key" }
            require(spec.rows.all { r -> r.keys.all { !it.weight.isNaN() && it.weight in 0.4f..6.0f } }) {
                "Key weight out of range (0.4..6.0)"
            }
            require(spec.secondaryRows.all { it.keys.isNotEmpty() }) { "Every secondary row must have at least one key" }
            require(spec.secondaryRows.all { r -> r.keys.all { !it.weight.isNaN() && it.weight in 0.4f..6.0f } }) {
                "Secondary key weight out of range (0.4..6.0)"
            }
        }

        fun fromJson(raw: String): Result<KeyboardLayoutSpec> = runCatching {
            val decoded = json.decodeFromString<KeyboardLayoutSpec>(raw)
            validate(decoded)
            decoded.copy(isBuiltIn = false)
        }
    }
}
