package io.github.aayushvaishnav.lowkey.core.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "clipboard_items",
    indices = [
        Index(value = ["contentHash"], unique = true),
        Index(value = ["createdAt"]),
    ]
)
data class ClipboardItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String? = null,
    val imageUri: String? = null,
    val contentHash: String,
    val isPinned: Boolean = false,
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "voice_history",
    indices = [Index(value = ["createdAt"])]
)
data class VoiceHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transcript: String,
    val modelId: String,
    val durationMs: Long,
    val inferenceMs: Long,
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "typing_history",
    indices = [Index(value = ["createdAt"])]
)
data class TypingHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val packageName: String? = null,
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "text_shortcuts",
    indices = [Index(value = ["trigger"], unique = true)]
)
data class TextShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val trigger: String,
    val expansion: String,
    val createdAt: Long,
)

@Serializable
@Entity(tableName = "personal_words")
data class PersonalWordEntity(
    @PrimaryKey val word: String,
    val frequency: Int = 1,
    val lastUsedAt: Long,
)

@Serializable
@Entity(tableName = "recent_emojis")
data class RecentEmojiEntity(
    @PrimaryKey val emoji: String,
    val useCount: Int = 1,
    val lastUsedAt: Long,
)
