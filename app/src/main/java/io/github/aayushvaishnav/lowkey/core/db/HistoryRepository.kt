package io.github.aayushvaishnav.lowkey.core.db

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest

fun interface TransactionRunner {
    suspend fun run(block: suspend () -> Unit)
}

@Serializable
data class HistoryExportBundle(
    val exportedAt: Long,
    val clipboard: List<ClipboardItemEntity>,
    val voice: List<VoiceHistoryEntity>,
    val typing: List<TypingHistoryEntity>,
    val shortcuts: List<TextShortcutEntity>,
)

class HistoryRepository(
    private val clipboardDao: ClipboardDao,
    private val voiceHistoryDao: VoiceHistoryDao,
    private val typingHistoryDao: TypingHistoryDao,
    private val textShortcutDao: TextShortcutDao,
    private val personalWordDao: PersonalWordDao,
    private val recentEmojiDao: RecentEmojiDao,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val transactionRunner: TransactionRunner = TransactionRunner { it() },
) {
    private val json = Json { prettyPrint = true; encodeDefaults = true }
    private val rmwMutex = Mutex()

    fun observeClipboard(): Flow<List<ClipboardItemEntity>> = clipboardDao.observeAll()
    fun observeClipboardCount(): Flow<Int> = clipboardDao.observeCount()
    fun searchClipboard(query: String): Flow<List<ClipboardItemEntity>> = clipboardDao.search(escapeLike(query))

    fun observeVoiceHistory(): Flow<List<VoiceHistoryEntity>> = voiceHistoryDao.observeAll()
    fun observeVoiceCount(): Flow<Int> = voiceHistoryDao.observeCount()
    fun searchVoiceHistory(query: String): Flow<List<VoiceHistoryEntity>> = voiceHistoryDao.search(escapeLike(query))

    fun observeTypingHistory(): Flow<List<TypingHistoryEntity>> = typingHistoryDao.observeAll()
    fun observeTypingCount(): Flow<Int> = typingHistoryDao.observeCount()
    fun searchTypingHistory(query: String): Flow<List<TypingHistoryEntity>> = typingHistoryDao.search(escapeLike(query))

    fun observeShortcuts(): Flow<List<TextShortcutEntity>> = textShortcutDao.observeAll()
    fun observePersonalWords(): Flow<List<PersonalWordEntity>> = personalWordDao.observeAll()
    fun observeRecentEmojis(limit: Int = 48): Flow<List<RecentEmojiEntity>> = recentEmojiDao.observeRecent(limit)

    /**
     * Records a clipboard item with deduplication via SHA-256 content hash.
     * Preserves pin status if the identical item already existed, and enforces retention limits.
     */
    suspend fun recordClipboard(
        text: String?,
        imageUri: String?,
        allowRecording: Boolean,
        maxItems: Int = 100,
        expireHours: Int = 0,
    ): Boolean {
        if (!allowRecording) return false
        val normalizedText = text?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedUri = imageUri?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedText == null && normalizedUri == null) return false

        val hash = sha256("${normalizedText.orEmpty()}|${normalizedUri.orEmpty()}")
        rmwMutex.withLock {
            transactionRunner.run {
                val now = clock()
                val existing = clipboardDao.findByHash(hash)
                val entity = ClipboardItemEntity(
                    id = existing?.id ?: 0,
                    text = normalizedText,
                    imageUri = normalizedUri,
                    contentHash = hash,
                    isPinned = existing?.isPinned ?: false,
                    createdAt = now,
                )
                clipboardDao.upsert(entity)
                pruneClipboard(maxItems = maxItems, expireHours = expireHours, nowMs = now)
            }
        }
        return true
    }

    suspend fun pruneClipboard(maxItems: Int, expireHours: Int, nowMs: Long = clock()) {
        if (expireHours > 0) {
            val cutoff = nowMs - expireHours * 3_600_000L
            clipboardDao.deleteUnpinnedOlderThan(cutoff)
        }
        if (maxItems > 0) {
            clipboardDao.pruneUnpinnedToLimit(maxItems)
        }
    }

    suspend fun setClipboardPinned(id: Long, pinned: Boolean) = clipboardDao.setPinned(id, pinned)
    suspend fun deleteClipboardItem(id: Long) = clipboardDao.deleteById(id)
    suspend fun clearUnpinnedClipboard() = clipboardDao.clearUnpinned()
    suspend fun clearAllClipboard() = clipboardDao.clearAll()

    suspend fun recordVoiceTranscript(
        transcript: String,
        modelId: String,
        durationMs: Long,
        inferenceMs: Long,
        allowRecording: Boolean,
    ): Boolean {
        if (!allowRecording) return false
        val cleaned = transcript.trim()
        if (cleaned.isEmpty()) return false
        voiceHistoryDao.insert(
            VoiceHistoryEntity(
                transcript = cleaned,
                modelId = modelId,
                durationMs = durationMs,
                inferenceMs = inferenceMs,
                createdAt = clock(),
            )
        )
        return true
    }

    suspend fun deleteVoiceItem(id: Long) = voiceHistoryDao.deleteById(id)
    suspend fun clearVoiceHistory() = voiceHistoryDao.clearAll()

    suspend fun recordTypingEntry(
        text: String,
        packageName: String?,
        allowRecording: Boolean,
    ): Boolean {
        if (!allowRecording) return false
        val cleaned = text.trim()
        if (cleaned.length < 2) return false
        typingHistoryDao.insert(
            TypingHistoryEntity(
                text = cleaned,
                packageName = packageName,
                createdAt = clock(),
            )
        )
        return true
    }

    suspend fun deleteTypingItem(id: Long) = typingHistoryDao.deleteById(id)
    suspend fun clearTypingHistory() = typingHistoryDao.clearAll()

    suspend fun upsertShortcut(trigger: String, expansion: String, existingId: Long = 0): Result<Unit> {
        val cleanTrigger = trigger.trim()
        val cleanExpansion = expansion.trim()
        if (cleanTrigger.isEmpty() || cleanExpansion.isEmpty()) {
            return Result.failure(IllegalArgumentException("Trigger and expansion must not be empty"))
        }
        return rmwMutex.withLock {
            runCatching {
                transactionRunner.run {
                    val conflicting = textShortcutDao.findByTrigger(cleanTrigger)
                    if (conflicting != null && conflicting.id != existingId) {
                        throw IllegalArgumentException("Shortcut \"$cleanTrigger\" already exists")
                    }
                    val entity = TextShortcutEntity(
                        id = existingId,
                        trigger = cleanTrigger,
                        expansion = cleanExpansion,
                        createdAt = clock(),
                    )
                    if (existingId == 0L) {
                        textShortcutDao.insert(entity)
                    } else {
                        textShortcutDao.update(entity)
                    }
                    Unit
                }
            }
        }
    }

    suspend fun deleteShortcut(id: Long) = textShortcutDao.deleteById(id)
    suspend fun findShortcut(trigger: String): TextShortcutEntity? = textShortcutDao.findByTrigger(trigger)
    suspend fun getAllShortcuts(): List<TextShortcutEntity> = textShortcutDao.getAll()

    suspend fun learnPersonalWord(word: String, allowLearning: Boolean) {
        if (!allowLearning) return
        val clean = word.trim().lowercase()
        if (clean.length < 2 || !clean.all { it.isLetter() || it == '\'' }) return
        rmwMutex.withLock {
            transactionRunner.run {
                val existing = personalWordDao.getWord(clean)
                personalWordDao.upsert(
                    PersonalWordEntity(
                        word = clean,
                        frequency = (existing?.frequency ?: 0) + 1,
                        lastUsedAt = clock(),
                    )
                )
            }
        }
    }

    suspend fun queryPersonalWords(prefix: String, limit: Int = 5): List<PersonalWordEntity> {
        if (prefix.isBlank()) return emptyList()
        return personalWordDao.findByPrefix(escapeLike(prefix.lowercase()), limit)
    }

    suspend fun deletePersonalWord(word: String) = personalWordDao.deleteWord(word)
    suspend fun clearPersonalWords() = personalWordDao.clearAll()

    suspend fun recordRecentEmoji(emoji: String) {
        if (emoji.isBlank()) return
        rmwMutex.withLock {
            transactionRunner.run {
                val existing = recentEmojiDao.get(emoji)
                recentEmojiDao.upsert(
                    RecentEmojiEntity(
                        emoji = emoji,
                        useCount = (existing?.useCount ?: 0) + 1,
                        lastUsedAt = clock(),
                    )
                )
            }
        }
    }

    suspend fun wipeAllLocalData() {
        clipboardDao.clearAll()
        voiceHistoryDao.clearAll()
        typingHistoryDao.clearAll()
        personalWordDao.clearAll()
        recentEmojiDao.clearAll()
    }

    suspend fun exportAllAsJson(): String {
        val bundle = HistoryExportBundle(
            exportedAt = clock(),
            clipboard = clipboardDao.getAll(),
            voice = voiceHistoryDao.getAll(),
            typing = typingHistoryDao.getAll(),
            shortcuts = textShortcutDao.getAll(),
        )
        return json.encodeToString(bundle)
    }

    companion object {
        fun escapeLike(raw: String): String = raw
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

        fun sha256(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
