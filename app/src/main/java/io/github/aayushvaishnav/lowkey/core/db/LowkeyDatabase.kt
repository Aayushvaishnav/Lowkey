package io.github.aayushvaishnav.lowkey.core.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ClipboardItemEntity::class,
        VoiceHistoryEntity::class,
        TypingHistoryEntity::class,
        TextShortcutEntity::class,
        PersonalWordEntity::class,
        RecentEmojiEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class LowkeyDatabase : RoomDatabase() {
    abstract fun clipboardDao(): ClipboardDao
    abstract fun voiceHistoryDao(): VoiceHistoryDao
    abstract fun typingHistoryDao(): TypingHistoryDao
    abstract fun textShortcutDao(): TextShortcutDao
    abstract fun personalWordDao(): PersonalWordDao
    abstract fun recentEmojiDao(): RecentEmojiDao

    companion object {
        const val DB_NAME = "lowkey_local.db"

        fun create(context: Context): LowkeyDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                LowkeyDatabase::class.java,
                DB_NAME,
            ).fallbackToDestructiveMigration().build()
    }
}
