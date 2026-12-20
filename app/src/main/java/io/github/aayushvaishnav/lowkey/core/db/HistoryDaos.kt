package io.github.aayushvaishnav.lowkey.core.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipboardDao {
    @Query("SELECT * FROM clipboard_items ORDER BY isPinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<ClipboardItemEntity>>

    @Query("SELECT * FROM clipboard_items ORDER BY isPinned DESC, createdAt DESC")
    suspend fun getAll(): List<ClipboardItemEntity>

    @Query("SELECT * FROM clipboard_items WHERE contentHash = :hash LIMIT 1")
    suspend fun findByHash(hash: String): ClipboardItemEntity?

    @Query("SELECT * FROM clipboard_items WHERE text LIKE '%' || :query || '%' ESCAPE '\\' ORDER BY isPinned DESC, createdAt DESC")
    fun search(query: String): Flow<List<ClipboardItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ClipboardItemEntity): Long

    @Query("UPDATE clipboard_items SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM clipboard_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0")
    suspend fun clearUnpinned()

    @Query("DELETE FROM clipboard_items")
    suspend fun clearAll()

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0 AND createdAt < :cutoffMs")
    suspend fun deleteUnpinnedOlderThan(cutoffMs: Long)

    @Query(
        """
        DELETE FROM clipboard_items WHERE id IN (
            SELECT id FROM clipboard_items WHERE isPinned = 0
            ORDER BY createdAt DESC LIMIT -1 OFFSET :keepCount
        )
        """
    )
    suspend fun pruneUnpinnedToLimit(keepCount: Int)

    @Query("SELECT COUNT(*) FROM clipboard_items")
    fun observeCount(): Flow<Int>
}

@Dao
interface VoiceHistoryDao {
    @Query("SELECT * FROM voice_history ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VoiceHistoryEntity>>

    @Query("SELECT * FROM voice_history ORDER BY createdAt DESC")
    suspend fun getAll(): List<VoiceHistoryEntity>

    @Query("SELECT * FROM voice_history WHERE transcript LIKE '%' || :query || '%' ESCAPE '\\' ORDER BY createdAt DESC")
    fun search(query: String): Flow<List<VoiceHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VoiceHistoryEntity): Long

    @Query("DELETE FROM voice_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM voice_history")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM voice_history")
    fun observeCount(): Flow<Int>
}

@Dao
interface TypingHistoryDao {
    @Query("SELECT * FROM typing_history ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TypingHistoryEntity>>

    @Query("SELECT * FROM typing_history ORDER BY createdAt DESC")
    suspend fun getAll(): List<TypingHistoryEntity>

    @Query("SELECT * FROM typing_history WHERE text LIKE '%' || :query || '%' ESCAPE '\\' ORDER BY createdAt DESC")
    fun search(query: String): Flow<List<TypingHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TypingHistoryEntity): Long

    @Query("DELETE FROM typing_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM typing_history")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM typing_history")
    fun observeCount(): Flow<Int>
}

@Dao
interface TextShortcutDao {
    @Query("SELECT * FROM text_shortcuts ORDER BY trigger ASC")
    fun observeAll(): Flow<List<TextShortcutEntity>>

    @Query("SELECT * FROM text_shortcuts ORDER BY trigger ASC")
    suspend fun getAll(): List<TextShortcutEntity>

    @Query("SELECT * FROM text_shortcuts WHERE LOWER(trigger) = LOWER(:trigger) LIMIT 1")
    suspend fun findByTrigger(trigger: String): TextShortcutEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(shortcut: TextShortcutEntity): Long

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun update(shortcut: TextShortcutEntity)

    @Query("DELETE FROM text_shortcuts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM text_shortcuts")
    suspend fun clearAll()
}

@Dao
interface PersonalWordDao {
    @Query("SELECT * FROM personal_words ORDER BY frequency DESC, lastUsedAt DESC")
    fun observeAll(): Flow<List<PersonalWordEntity>>

    @Query("SELECT * FROM personal_words WHERE word = :word LIMIT 1")
    suspend fun getWord(word: String): PersonalWordEntity?

    @Query("SELECT * FROM personal_words WHERE word LIKE :prefix || '%' ESCAPE '\\' ORDER BY frequency DESC, lastUsedAt DESC LIMIT :limit")
    suspend fun findByPrefix(prefix: String, limit: Int = 5): List<PersonalWordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PersonalWordEntity)

    @Query("DELETE FROM personal_words WHERE word = :word")
    suspend fun deleteWord(word: String)

    @Query("DELETE FROM personal_words")
    suspend fun clearAll()
}

@Dao
interface RecentEmojiDao {
    @Query("SELECT * FROM recent_emojis ORDER BY lastUsedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 48): Flow<List<RecentEmojiEntity>>

    @Query("SELECT * FROM recent_emojis WHERE emoji = :emoji LIMIT 1")
    suspend fun get(emoji: String): RecentEmojiEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RecentEmojiEntity)

    @Query("DELETE FROM recent_emojis")
    suspend fun clearAll()
}
