package io.github.aayushvaishnav.lowkey.core.layout

object BuiltInLayouts {

    val NUMBER_ROW = KeyRowSpec(
        keys = listOf(
            KeySpec("num_1", "1", longPressChars = listOf("¹", "½", "⅓", "¼")),
            KeySpec("num_2", "2", longPressChars = listOf("²", "⅔", "⅖")),
            KeySpec("num_3", "3", longPressChars = listOf("³", "¾", "⅜")),
            KeySpec("num_4", "4", longPressChars = listOf("⁴", "⅘")),
            KeySpec("num_5", "5", longPressChars = listOf("⁵", "⅝")),
            KeySpec("num_6", "6", longPressChars = listOf("⁶")),
            KeySpec("num_7", "7", longPressChars = listOf("⁷", "⅞")),
            KeySpec("num_8", "8", longPressChars = listOf("⁸", "∞")),
            KeySpec("num_9", "9", longPressChars = listOf("⁹")),
            KeySpec("num_0", "0", longPressChars = listOf("⁰", "°", "∅")),
        )
    )

    private fun charKey(c: String, vararg alts: String) = KeySpec(
        id = "k_$c",
        label = c,
        output = c,
        longPressChars = alts.toList(),
    )

    private val STANDARD_BOTTOM_ROW = KeyRowSpec(
        keys = listOf(
            KeySpec("k_sym", "!#1", output = "", weight = 1.35f, action = KeyActionType.SYMBOLS, isModifier = true),
            KeySpec("k_comma", ",", output = ",", longPressChars = listOf(";", "?", "!", "₹"), weight = 0.9f, action = KeyActionType.COMMA),
            KeySpec("k_space", "English (India)", output = " ", weight = 4.5f, action = KeyActionType.SPACE),
            KeySpec("k_period", ".", output = ".", longPressChars = listOf("?", "!", ",", ":", ";", "-", "/", "@", ".com"), weight = 0.9f, action = KeyActionType.PERIOD),
            KeySpec("k_enter", "↵", output = "\n", weight = 1.45f, action = KeyActionType.ENTER, isModifier = true),
        )
    )

    val EN_SIMPLE = KeyboardLayoutSpec(
        id = "en_simple",
        name = "English (India) — Simple",
        category = LayoutCategory.LANGUAGE,
        isBuiltIn = true,
        rows = listOf(
            KeyRowSpec(
                keys = listOf(
                    charKey("q", "1", "+"),
                    charKey("w", "2", "×"),
                    charKey("e", "3", "é", "è", "ê", "ë", "€"),
                    charKey("r", "4", "₹", "="),
                    charKey("t", "5", "/"),
                    charKey("y", "6", "_"),
                    charKey("u", "7", "ú", "ù", "û", "ü", "<"),
                    charKey("i", "8", "í", "ì", "î", "ï", ">"),
                    charKey("o", "9", "ó", "ò", "ô", "ö", "["),
                    charKey("p", "0", "]"),
                )
            ),
            KeyRowSpec(
                horizontalInsetFraction = 0.045f,
                keys = listOf(
                    charKey("a", "@", "á", "à", "â", "ä", "æ"),
                    charKey("s", "#", "ß", "$"),
                    charKey("d", "₹", "&"),
                    charKey("f", "%", "_"),
                    charKey("g", "&", "-"),
                    charKey("h", "-", "+"),
                    charKey("j", "+", "("),
                    charKey("k", "(", ")"),
                    charKey("l", ")", "/"),
                )
            ),
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_shift", "⇧", output = "", weight = 1.45f, action = KeyActionType.SHIFT, isModifier = true),
                    charKey("z", "*"),
                    charKey("x", "\""),
                    charKey("c", "'", "ç"),
                    charKey("v", ":"),
                    charKey("b", ";"),
                    charKey("n", "!", "ñ"),
                    charKey("m", "?"),
                    KeySpec("k_bksp", "⌫", output = "", weight = 1.45f, action = KeyActionType.BACKSPACE, isModifier = true),
                )
            ),
            STANDARD_BOTTOM_ROW,
        ),
    )

    val EN_COMPACT = KeyboardLayoutSpec(
        id = "en_compact",
        name = "English — Compact",
        category = LayoutCategory.LANGUAGE,
        isBuiltIn = true,
        rows = listOf(
            EN_SIMPLE.rows[0],
            EN_SIMPLE.rows[1].copy(horizontalInsetFraction = 0.02f),
            EN_SIMPLE.rows[2],
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_sym", "!#1", output = "", weight = 1.25f, action = KeyActionType.SYMBOLS, isModifier = true),
                    KeySpec("k_emoji", "☺", output = "", weight = 0.9f, action = KeyActionType.EMOJI, isModifier = true),
                    KeySpec("k_space", "Space", output = " ", weight = 4.6f, action = KeyActionType.SPACE),
                    KeySpec("k_period", ".", output = ".", longPressChars = listOf(",", "?", "!", "@"), weight = 0.95f, action = KeyActionType.PERIOD),
                    KeySpec("k_enter", "↵", output = "\n", weight = 1.3f, action = KeyActionType.ENTER, isModifier = true),
                )
            ),
        ),
    )

    val EN_PROGRAMMER = KeyboardLayoutSpec(
        id = "en_programmer",
        name = "English — Programmer",
        category = LayoutCategory.LANGUAGE,
        isBuiltIn = true,
        rows = listOf(
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_tab", "Tab", output = "\t", weight = 1.15f, action = KeyActionType.TAB, isModifier = true),
                    charKey("{", "["),
                    charKey("}", "]"),
                    charKey("(", "<"),
                    charKey(")", ">"),
                    charKey("_", "-"),
                    charKey("=", "+"),
                    charKey("/", "\\"),
                    charKey(";", ":"),
                    charKey("`", "~"),
                )
            ),
            EN_SIMPLE.rows[0],
            EN_SIMPLE.rows[1],
            EN_SIMPLE.rows[2],
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_sym", "!#1", output = "", weight = 1.2f, action = KeyActionType.SYMBOLS, isModifier = true),
                    KeySpec("k_left", "◀", output = "", weight = 0.85f, action = KeyActionType.ARROW_LEFT, isModifier = true),
                    KeySpec("k_right", "▶", output = "", weight = 0.85f, action = KeyActionType.ARROW_RIGHT, isModifier = true),
                    KeySpec("k_space", "Code", output = " ", weight = 3.8f, action = KeyActionType.SPACE),
                    KeySpec("k_period", ".", output = ".", longPressChars = listOf(",", "->", "=>", "::"), weight = 0.9f, action = KeyActionType.PERIOD),
                    KeySpec("k_enter", "↵", output = "\n", weight = 1.4f, action = KeyActionType.ENTER, isModifier = true),
                )
            ),
        ),
    )

    val SYM_SIMPLE = KeyboardLayoutSpec(
        id = "sym_simple",
        name = "Simple Symbols",
        category = LayoutCategory.SYMBOL,
        isBuiltIn = true,
        rows = listOf(
            NUMBER_ROW,
            KeyRowSpec(
                keys = listOf(
                    charKey("+", "±"),
                    charKey("×", "·"),
                    charKey("÷"),
                    charKey("=", "≠", "≈"),
                    charKey("/", "\\"),
                    charKey("_", "–", "—"),
                    charKey("<", "≤"),
                    charKey(">", "≥"),
                    charKey("[", "{"),
                    charKey("]", "}"),
                )
            ),
            KeyRowSpec(
                keys = listOf(
                    charKey("!"),
                    charKey("@"),
                    charKey("#"),
                    charKey("₹", "$", "€", "£", "¥"),
                    charKey("%"),
                    charKey("^"),
                    charKey("&"),
                    charKey("*"),
                    charKey("(", "{"),
                    charKey(")", "}"),
                )
            ),
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_sym2", "1/2", output = "", weight = 1.45f, action = KeyActionType.SYMBOLS_PAGE_2, isModifier = true),
                    charKey("-", "–", "—"),
                    charKey("'", "‘", "’"),
                    charKey("\"", "“", "”"),
                    charKey(":"),
                    charKey(";"),
                    charKey(","),
                    charKey("?"),
                    KeySpec("k_bksp", "⌫", output = "", weight = 1.45f, action = KeyActionType.BACKSPACE, isModifier = true),
                )
            ),
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_abc", "ABC", output = "", weight = 1.45f, action = KeyActionType.SYMBOLS, isModifier = true),
                    KeySpec("k_comma", ",", output = ",", longPressChars = listOf(";", "?", "!", "₹"), weight = 0.95f, action = KeyActionType.COMMA),
                    KeySpec("k_space", "Space", output = " ", weight = 4.3f, action = KeyActionType.SPACE),
                    KeySpec("k_period", ".", output = ".", longPressChars = listOf("?", "!", ",", ":", ";", "-", "/", "@", ".com"), weight = 0.9f, action = KeyActionType.PERIOD),
                    KeySpec("k_enter", "↵", output = "\n", weight = 1.4f, action = KeyActionType.ENTER, isModifier = true),
                )
            ),
        ),
        secondaryRows = listOf(
            NUMBER_ROW,
            KeyRowSpec(
                keys = listOf(
                    charKey("`"),
                    charKey("~"),
                    charKey("\\"),
                    charKey("|"),
                    charKey("{"),
                    charKey("}"),
                    charKey("€"),
                    charKey("£"),
                    charKey("¥"),
                    charKey("$"),
                )
            ),
            KeyRowSpec(
                keys = listOf(
                    charKey("±"),
                    charKey("≈"),
                    charKey("≠"),
                    charKey("≤"),
                    charKey("≥"),
                    charKey("°"),
                    charKey("•"),
                    charKey("—"),
                    charKey("–"),
                    charKey("…"),
                )
            ),
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_sym1", "2/2", output = "", weight = 1.45f, action = KeyActionType.SYMBOLS_PAGE_2, isModifier = true),
                    charKey("«"),
                    charKey("»"),
                    charKey("„"),
                    charKey("“"),
                    charKey("”"),
                    charKey("¡"),
                    charKey("¿"),
                    KeySpec("k_bksp", "⌫", output = "", weight = 1.45f, action = KeyActionType.BACKSPACE, isModifier = true),
                )
            ),
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_abc", "ABC", output = "", weight = 1.45f, action = KeyActionType.SYMBOLS, isModifier = true),
                    KeySpec("k_comma", ",", output = ",", weight = 0.95f, action = KeyActionType.COMMA),
                    KeySpec("k_space", "Space", output = " ", weight = 4.3f, action = KeyActionType.SPACE),
                    KeySpec("k_period", ".", output = ".", weight = 0.9f, action = KeyActionType.PERIOD),
                    KeySpec("k_enter", "↵", output = "\n", weight = 1.4f, action = KeyActionType.ENTER, isModifier = true),
                )
            ),
        ),
    )

    val SYM_MATH = KeyboardLayoutSpec(
        id = "sym_math",
        name = "Math Keyboard",
        category = LayoutCategory.SYMBOL,
        isBuiltIn = true,
        rows = listOf(
            NUMBER_ROW,
            KeyRowSpec(
                keys = listOf(
                    charKey("+", "±"),
                    charKey("×", "·", "*"),
                    charKey("÷", "/"),
                    charKey("=", "≠", "≈", "≡"),
                    charKey("/", "√"),
                    charKey("_", "∞"),
                    charKey("<", "≤"),
                    charKey(">", "≥"),
                    charKey("π", "θ", "λ", "α", "β"),
                    charKey("∑", "∫", "Δ", "∂"),
                )
            ),
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_sym2", "1/2", output = "", weight = 1.45f, action = KeyActionType.SYMBOLS_PAGE_2, isModifier = true),
                    charKey("!"),
                    charKey("@"),
                    charKey("#"),
                    charKey("~"),
                    charKey("%"),
                    charKey("^"),
                    charKey("("),
                    charKey(")"),
                    KeySpec("k_bksp", "⌫", output = "", weight = 1.45f, action = KeyActionType.BACKSPACE, isModifier = true),
                )
            ),
            KeyRowSpec(
                keys = listOf(
                    KeySpec("k_abc", "ABC", output = "", weight = 1.45f, action = KeyActionType.SYMBOLS, isModifier = true),
                    KeySpec("k_comma", ",", output = ",", weight = 0.95f, action = KeyActionType.COMMA),
                    KeySpec("k_space", "Space", output = " ", weight = 4.3f, action = KeyActionType.SPACE),
                    KeySpec("k_period", ".", output = ".", weight = 0.9f, action = KeyActionType.PERIOD),
                    KeySpec("k_enter", "↵", output = "\n", weight = 1.4f, action = KeyActionType.ENTER, isModifier = true),
                )
            ),
        ),
        secondaryRows = SYM_SIMPLE.secondaryRows,
    )

    val ALL_LANGUAGE: List<KeyboardLayoutSpec> = listOf(EN_SIMPLE, EN_COMPACT, EN_PROGRAMMER)
    val ALL_SYMBOL: List<KeyboardLayoutSpec> = listOf(SYM_SIMPLE, SYM_MATH)
    val ALL: List<KeyboardLayoutSpec> = ALL_LANGUAGE + ALL_SYMBOL

    fun languageById(id: String): KeyboardLayoutSpec = ALL_LANGUAGE.firstOrNull { it.id == id } ?: EN_SIMPLE
    fun symbolById(id: String): KeyboardLayoutSpec = ALL_SYMBOL.firstOrNull { it.id == id } ?: SYM_SIMPLE
}
