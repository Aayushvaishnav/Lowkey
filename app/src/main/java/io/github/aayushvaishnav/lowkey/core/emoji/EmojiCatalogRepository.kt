package io.github.aayushvaishnav.lowkey.core.emoji

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class EmojiEntry(
    val char: String,
    val name: String,
    val category: String,
    val keywords: List<String> = emptyList(),
    val skinTone: Boolean = false,
)

object EmojiSkinTones {
    val MODIFIERS = listOf(
        "\uD83C\uDFFB", // Light
        "\uD83C\uDFFC", // Medium-Light
        "\uD83C\uDFFD", // Medium
        "\uD83C\uDFFE", // Medium-Dark
        "\uD83C\uDFFF", // Dark
    )

    fun variantsFor(baseEmoji: String): List<String> {
        if (baseEmoji.isEmpty()) return emptyList()
        val firstCp = Character.codePointAt(baseEmoji, 0)
        val firstLen = Character.charCount(firstCp)
        val baseChar = baseEmoji.substring(0, firstLen)
        val afterBase = if (firstLen < baseEmoji.length && baseEmoji[firstLen] == '\uFE0F') {
            baseEmoji.substring(firstLen + 1)
        } else {
            baseEmoji.substring(firstLen)
        }
        return listOf(baseEmoji) + MODIFIERS.map { mod -> baseChar + mod + afterBase }
    }
}

object OfflineEmoticonCatalog {
    val KAOMOJI: List<String> = listOf(
        "(╯°□°)╯︵ ┻━┻", "┬─┬ノ( º _ ºノ)", "¯\\_(ツ)_/¯", "(づ｡◕‿‿◕｡)づ",
        "(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧", "(っ˘ω˘ς )", "(｡•́︿•̀｡)", "(ಥ﹏ಥ)",
        "(¬_¬)", "(☞ﾟヮﾟ)☞", "☜(ﾟヮﾟ☜)", "(•_•)",
        "( •_•)>⌐■-■", "(⌐■_■)", "ʕ•ᴥ•ʔ", "(ᵔᴥᵔ)",
        "(=^･ω･^=)", "ヾ(⌐■_■)ノ♪", "(*^▽^*)", "(⁄ ⁄•⁄ω⁄•⁄ ⁄)",
        "(╬ಠ益ಠ)", "(⊙_⊙;)", "(｡♥‿♥｡)", "(°ロ°)!",
        "♪(´ε｀ )", "(ง'̀-'́)ง", "ヽ(´▽`)/", "(o_O)",
        "(T_T)", "(^_~)", "(>_<)", "(✿◠‿◠)",
    )

    val TEXT_EMOTICONS: List<String> = listOf(
        ":-)", ":-(", ";-)", ":-D", ":-P", ":-O", ":-/", ":-*",
        "<3", "</3", ":')", ":'(", "XD", "xD", "B-)", "O:-)",
        ">:(", ":-|", ":-$", ":3", "^_^", "-_-", "o_O", "T_T",
        "\\o/", "(*_*)", "(@_@)", "(\u0024_\u0024)", ":-X", ":-S",
    )

    val MATH_SYMBOLS: List<String> = listOf(
        "±", "×", "÷", "≠", "≈", "≡", "≤", "≥", "∞", "√",
        "∛", "∑", "∏", "∫", "∂", "∆", "∇", "∈", "∉", "⊂",
        "⊃", "∪", "∩", "∅", "∀", "∃", "¬", "∧", "∨", "⇒",
        "⇔", "°", "′", "″", "‰", "α", "β", "γ", "δ", "ε",
        "θ", "λ", "μ", "π", "ρ", "σ", "τ", "φ", "ω", "Ω",
        "¹", "²", "³", "⁴", "ⁿ", "½", "⅓", "¼", "⅔", "¾",
        "→", "←", "↑", "↓", "↔", "⇒", "⇐", "✓", "✗", "★",
    )

    val QUICK_FAVORITES: List<String> = listOf(
        "😂", "❤️", "🔥", "👍", "🙏", "😍", "🎉", "💯",
        "😭", "😊", "👀", "💀", "✨", "🙌", "🤝", "🚀",
        "🤔", "😅", "🥳", "💪", "👏", "😎", "🥺", "🫡",
    )
}

class EmojiCatalogRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cached: List<EmojiEntry>? = null

    fun getAll(): List<EmojiEntry> {
        cached?.let { return it }
        val loaded = runCatching {
            context.assets.open("emoji/emoji_catalog.json").bufferedReader(Charsets.UTF_8).use { reader ->
                json.decodeFromString<List<EmojiEntry>>(reader.readText())
            }
        }.getOrElse { emptyList() }
        cached = loaded
        return loaded
    }

    fun byCategory(category: String): List<EmojiEntry> =
        getAll().filter { it.category == category }

    fun search(query: String, limit: Int = 64): List<EmojiEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return getAll().asSequence()
            .filter { entry ->
                entry.name.lowercase().contains(q) || entry.keywords.any { it.startsWith(q) || it.contains(q) }
            }
            .take(limit)
            .toList()
    }

    fun suggestForWord(word: String, limit: Int = 2): List<String> {
        val q = word.trim().lowercase()
        if (q.length < 3) return emptyList()
        return getAll().asSequence()
            .filter { entry -> entry.keywords.any { it == q } }
            .map { it.char }
            .distinct()
            .take(limit)
            .toList()
    }
}
