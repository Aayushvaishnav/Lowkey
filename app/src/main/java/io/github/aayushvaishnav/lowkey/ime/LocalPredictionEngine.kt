package io.github.aayushvaishnav.lowkey.ime

import android.content.Context
import io.github.aayushvaishnav.lowkey.core.db.PersonalWordEntity
import io.github.aayushvaishnav.lowkey.core.db.TextShortcutEntity

/**
 * 100% offline suggestion-only prediction engine (NO autocorrect per locked Phase 0 decision).
 * Combines:
 * 1. Exact text shortcut expansion
 * 2. Personal learned word frequencies (suppressed in password / no-learning / incognito / locked fields)
 * 3. Prefix trie over bundled English frequency lexicon (en_top_10k.txt)
 * 4. Optional offline emoji keyword suggestions
 */
class LocalPredictionEngine(
    lexiconLines: Sequence<String> = emptySequence(),
    private val emojiSuggester: (String) -> List<String> = { emptyList() },
) {
    private class TrieNode {
        val children = HashMap<Char, TrieNode>()
        var word: String? = null
        var frequency: Int = 0
    }

    private val root = TrieNode()

    init {
        loadLexicon(lexiconLines)
    }

    fun loadLexicon(lines: Sequence<String>) {
        var defaultRank = 10_000
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val tabIdx = line.indexOf('\t')
            val word: String
            val freq: Int
            if (tabIdx > 0) {
                word = line.substring(0, tabIdx).lowercase()
                freq = line.substring(tabIdx + 1).toIntOrNull() ?: defaultRank
            } else {
                word = line.lowercase()
                freq = defaultRank
            }
            defaultRank = (defaultRank - 1).coerceAtLeast(1)
            insertWord(word, freq)
        }
    }

    private fun insertWord(word: String, frequency: Int) {
        var node = root
        for (c in word) {
            node = node.children.getOrPut(c) { TrieNode() }
        }
        node.word = word
        if (frequency > node.frequency) {
            node.frequency = frequency
        }
    }

    fun suggest(
        currentWord: String,
        privacyContext: PrivacyContext,
        shortcuts: List<TextShortcutEntity> = emptyList(),
        personalWords: List<PersonalWordEntity> = emptyList(),
        includeEmoji: Boolean = true,
        limit: Int = 3,
    ): List<String> {
        val trimmed = currentWord.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Suppress all suggestions in password fields
        if (PrivacyGuard.isPassword(privacyContext.inputType)) return emptyList()

        val results = LinkedHashSet<String>()
        val lower = trimmed.lowercase()
        val isCapitalized = trimmed.first().isUpperCase()
        val isAllCaps = trimmed.length > 1 && trimmed.all { it.isUpperCase() }

        // 1. Exact shortcut match takes slot #1
        shortcuts.firstOrNull { it.trigger.equals(trimmed, ignoreCase = true) }?.let {
            results.add(it.expansion)
        }

        // 2. Personal learned words (only if privacy allows personalized context)
        val allowPersonal = PrivacyGuard.canLearnWord(privacyContext)
        if (allowPersonal) {
            personalWords.asSequence()
                .filter { it.word.startsWith(lower) && !it.word.equals(lower, ignoreCase = true) }
                .sortedByDescending { it.frequency }
                .take(limit)
                .forEach { results.add(matchCasing(it.word, isCapitalized, isAllCaps)) }
        }

        // 3. Offline trie prefix matches
        val trieMatches = queryTrie(lower, maxMatches = limit * 3)
        for (candidate in trieMatches) {
            if (results.size >= limit) break
            if (!candidate.equals(lower, ignoreCase = true)) {
                results.add(matchCasing(candidate, isCapitalized, isAllCaps))
            }
        }

        // 4. Optional offline emoji suggestion in the last slot if room or exact keyword match
        if (includeEmoji && trimmed.length >= 3) {
            val emojis = emojiSuggester(lower)
            if (emojis.isNotEmpty()) {
                if (results.size < limit) {
                    results.add(emojis.first())
                } else if (results.size >= limit) {
                    val list = results.toMutableList()
                    list[limit - 1] = emojis.first()
                    return list.take(limit)
                }
            }
        }

        return results.take(limit)
    }

    private fun queryTrie(prefix: String, maxMatches: Int): List<String> {
        var node = root
        for (c in prefix) {
            node = node.children[c] ?: return emptyList()
        }
        val collected = ArrayList<Pair<String, Int>>(32)
        collectDfs(node, collected, maxNodes = 400)
        return collected
            .sortedByDescending { it.second }
            .take(maxMatches)
            .map { it.first }
    }

    private fun collectDfs(node: TrieNode, out: MutableList<Pair<String, Int>>, maxNodes: Int) {
        if (out.size >= maxNodes) return
        node.word?.let { out.add(it to node.frequency) }
        for (child in node.children.values) {
            collectDfs(child, out, maxNodes)
            if (out.size >= maxNodes) return
        }
    }

    private fun matchCasing(word: String, capitalized: Boolean, allCaps: Boolean): String = when {
        allCaps -> word.uppercase()
        capitalized -> word.replaceFirstChar { it.uppercase() }
        else -> word
    }

    companion object {
        fun fromAssets(
            context: Context,
            emojiSuggester: (String) -> List<String> = { emptyList() },
        ): LocalPredictionEngine {
            val lines = runCatching {
                context.assets.open("dict/en_top_10k.txt").bufferedReader(Charsets.UTF_8).readLines()
            }.getOrElse { emptyList() }
            return LocalPredictionEngine(lines.asSequence(), emojiSuggester)
        }
    }
}
