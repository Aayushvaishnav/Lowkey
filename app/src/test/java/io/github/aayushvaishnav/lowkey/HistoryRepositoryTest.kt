package io.github.aayushvaishnav.lowkey

import io.github.aayushvaishnav.lowkey.core.db.ClipboardDao
import io.github.aayushvaishnav.lowkey.core.db.ClipboardItemEntity
import io.github.aayushvaishnav.lowkey.core.db.HistoryRepository
import io.github.aayushvaishnav.lowkey.core.db.PersonalWordDao
import io.github.aayushvaishnav.lowkey.core.db.PersonalWordEntity
import io.github.aayushvaishnav.lowkey.core.db.RecentEmojiDao
import io.github.aayushvaishnav.lowkey.core.db.RecentEmojiEntity
import io.github.aayushvaishnav.lowkey.core.db.TextShortcutDao
import io.github.aayushvaishnav.lowkey.core.db.TextShortcutEntity
import io.github.aayushvaishnav.lowkey.core.db.TypingHistoryDao
import io.github.aayushvaishnav.lowkey.core.db.TypingHistoryEntity
import io.github.aayushvaishnav.lowkey.core.db.VoiceHistoryDao
import io.github.aayushvaishnav.lowkey.core.db.VoiceHistoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryRepositoryTest {

    private class FakeClipboardDao : ClipboardDao {
        private var seq = 1L
        val items = MutableStateFlow<List<ClipboardItemEntity>>(emptyList())

        override fun observeAll(): Flow<List<ClipboardItemEntity>> = items
        override suspend fun getAll(): List<ClipboardItemEntity> = items.value
        override suspend fun findByHash(hash: String) = items.value.firstOrNull { it.contentHash == hash }
        override fun search(query: String) = items.map { list -> list.filter { it.text?.contains(query, true) == true } }
        override suspend fun upsert(item: ClipboardItemEntity): Long {
            val id = if (item.id == 0L) seq++ else item.id
            val next = items.value.filterNot { it.id == id || it.contentHash == item.contentHash } + item.copy(id = id)
            items.value = next.sortedWith(compareByDescending<ClipboardItemEntity> { it.isPinned }.thenByDescending { it.createdAt })
            return id
        }
        override suspend fun setPinned(id: Long, pinned: Boolean) {
            items.value = items.value.map { if (it.id == id) it.copy(isPinned = pinned) else it }
        }
        override suspend fun deleteById(id: Long) { items.value = items.value.filterNot { it.id == id } }
        override suspend fun clearUnpinned() { items.value = items.value.filter { it.isPinned } }
        override suspend fun clearAll() { items.value = emptyList() }
        override suspend fun deleteUnpinnedOlderThan(cutoffMs: Long) {
            items.value = items.value.filter { it.isPinned || it.createdAt >= cutoffMs }
        }
        override suspend fun pruneUnpinnedToLimit(keepCount: Int) {
            val pinned = items.value.filter { it.isPinned }
            val unpinned = items.value.filterNot { it.isPinned }.sortedByDescending { it.createdAt }.take(keepCount)
            items.value = pinned + unpinned
        }
        override fun observeCount() = items.map { it.size }
    }

    private class FakeVoiceDao : VoiceHistoryDao {
        private var seq = 1L
        val items = MutableStateFlow<List<VoiceHistoryEntity>>(emptyList())
        override fun observeAll() = items
        override suspend fun getAll() = items.value
        override fun search(query: String) = items
        override suspend fun insert(item: VoiceHistoryEntity): Long {
            val id = seq++
            items.value = listOf(item.copy(id = id)) + items.value
            return id
        }
        override suspend fun deleteById(id: Long) { items.value = items.value.filterNot { it.id == id } }
        override suspend fun clearAll() { items.value = emptyList() }
        override fun observeCount() = items.map { it.size }
    }

    private class FakeTypingDao : TypingHistoryDao {
        private var seq = 1L
        val items = MutableStateFlow<List<TypingHistoryEntity>>(emptyList())
        override fun observeAll() = items
        override suspend fun getAll() = items.value
        override fun search(query: String) = items
        override suspend fun insert(item: TypingHistoryEntity): Long {
            val id = seq++
            items.value = listOf(item.copy(id = id)) + items.value
            return id
        }
        override suspend fun deleteById(id: Long) { items.value = items.value.filterNot { it.id == id } }
        override suspend fun clearAll() { items.value = emptyList() }
        override fun observeCount() = items.map { it.size }
    }

    private class FakeShortcutDao : TextShortcutDao {
        private var seq = 1L
        val items = MutableStateFlow<List<TextShortcutEntity>>(emptyList())
        override fun observeAll() = items
        override suspend fun getAll() = items.value
        override suspend fun findByTrigger(trigger: String) = items.value.firstOrNull { it.trigger.equals(trigger, true) }
        override suspend fun insert(shortcut: TextShortcutEntity): Long {
            val id = if (shortcut.id == 0L) seq++ else shortcut.id
            items.value = items.value + shortcut.copy(id = id)
            return id
        }
        override suspend fun update(shortcut: TextShortcutEntity) {
            items.value = items.value.map { if (it.id == shortcut.id) shortcut else it }
        }
        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }
        override suspend fun clearAll() { items.value = emptyList() }
    }

    private class FakeWordDao : PersonalWordDao {
        private val items = MutableStateFlow<List<PersonalWordEntity>>(emptyList())
        override fun observeAll() = items
        override suspend fun getWord(word: String) = items.value.firstOrNull { it.word == word }
        override suspend fun findByPrefix(prefix: String, limit: Int) = emptyList<PersonalWordEntity>()
        override suspend fun upsert(entry: PersonalWordEntity) {
            items.value = items.value.filterNot { it.word == entry.word } + entry
        }
        override suspend fun deleteWord(word: String) {}
        override suspend fun clearAll() { items.value = emptyList() }
    }

    private class FakeEmojiDao : RecentEmojiDao {
        override fun observeRecent(limit: Int) = MutableStateFlow(emptyList<RecentEmojiEntity>())
        override suspend fun get(emoji: String) = null
        override suspend fun upsert(entry: RecentEmojiEntity) {}
        override suspend fun clearAll() {}
    }

    @Test
    fun clipboardDeduplicatesPreservesPinAndPrunesUnpinned() = runTest {
        var now = 1_000_000L
        val clipDao = FakeClipboardDao()
        val repo = HistoryRepository(
            clipDao, FakeVoiceDao(), FakeTypingDao(), FakeShortcutDao(), FakeWordDao(), FakeEmojiDao(),
            clock = { now },
        )

        assertTrue(repo.recordClipboard("hello", null, allowRecording = true, maxItems = 2))
        val firstId = clipDao.items.value.first().id
        repo.setClipboardPinned(firstId, true)

        // Duplicate re-copy should keep single row and preserve pin
        now += 1000L
        assertTrue(repo.recordClipboard("hello", null, allowRecording = true, maxItems = 2))
        assertEquals(1, clipDao.items.value.size)
        assertTrue(clipDao.items.value.first().isPinned)

        // Add 3 unpinned items with maxItems=2 -> pinned stays + 2 newest unpinned
        now += 1000L; repo.recordClipboard("one", null, allowRecording = true, maxItems = 2)
        now += 1000L; repo.recordClipboard("two", null, allowRecording = true, maxItems = 2)
        now += 1000L; repo.recordClipboard("three", null, allowRecording = true, maxItems = 2)

        assertEquals(3, clipDao.items.value.size)
        assertTrue(clipDao.items.value.any { it.text == "hello" && it.isPinned })
        assertFalse(clipDao.items.value.any { it.text == "one" })
    }

    @Test
    fun privacyBlockedRecordingStoresNothing() = runTest {
        val clipDao = FakeClipboardDao()
        val voiceDao = FakeVoiceDao()
        val typingDao = FakeTypingDao()
        val repo = HistoryRepository(clipDao, voiceDao, typingDao, FakeShortcutDao(), FakeWordDao(), FakeEmojiDao())

        assertFalse(repo.recordClipboard("secret", null, allowRecording = false))
        assertFalse(repo.recordVoiceTranscript("private note", "moonshine_tiny_en", 1000, 100, allowRecording = false))
        assertFalse(repo.recordTypingEntry("my password", "com.bank", allowRecording = false))

        assertTrue(clipDao.items.value.isEmpty())
        assertTrue(voiceDao.items.value.isEmpty())
        assertTrue(typingDao.items.value.isEmpty())
    }
}
