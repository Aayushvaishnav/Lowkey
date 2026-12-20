package io.github.aayushvaishnav.lowkey

import android.app.Application
import androidx.room.withTransaction
import androidx.work.Configuration
import io.github.aayushvaishnav.lowkey.asr.SherpaAsrEngine
import io.github.aayushvaishnav.lowkey.asr.VoiceSessionController
import io.github.aayushvaishnav.lowkey.asr.download.ModelDownloadManager
import io.github.aayushvaishnav.lowkey.core.db.HistoryRepository
import io.github.aayushvaishnav.lowkey.core.db.LowkeyDatabase
import io.github.aayushvaishnav.lowkey.core.db.TransactionRunner
import io.github.aayushvaishnav.lowkey.core.emoji.EmojiCatalogRepository
import io.github.aayushvaishnav.lowkey.core.layout.UserLayoutRepository
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferencesRepository
import io.github.aayushvaishnav.lowkey.core.theme.UserThemeRepository
import io.github.aayushvaishnav.lowkey.ime.DeviceLockState
import io.github.aayushvaishnav.lowkey.ime.LocalPredictionEngine

/**
 * Application container with strictly LAZY credential-encrypted storage access.
 * Never opens Room, DataStore, or filesDir in onCreate() so Direct Boot / pre-unlock
 * IME startup is guaranteed crash-free.
 */
class LowkeyApp : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    lateinit var deviceLockState: DeviceLockState
        private set

    // Asset-only repositories are safe even before user unlock
    val emojiCatalog: EmojiCatalogRepository by lazy { EmojiCatalogRepository(this) }
    val predictionEngine: LocalPredictionEngine by lazy {
        LocalPredictionEngine.fromAssets(this) { word -> emojiCatalog.suggestForWord(word) }
    }

    // Credential-encrypted storage — ONLY access when deviceLockState.state.value.isStorageAccessible
    private val preferencesRepoLazy = lazy { UserPreferencesRepository(this) }
    private val databaseLazy = lazy { LowkeyDatabase.create(this) }
    private val historyRepoLazy = lazy {
        val db = databaseLazy.value
        HistoryRepository(
            clipboardDao = db.clipboardDao(),
            voiceHistoryDao = db.voiceHistoryDao(),
            typingHistoryDao = db.typingHistoryDao(),
            textShortcutDao = db.textShortcutDao(),
            personalWordDao = db.personalWordDao(),
            recentEmojiDao = db.recentEmojiDao(),
            transactionRunner = TransactionRunner { block -> db.withTransaction { block() } },
        )
    }
    private val userThemeRepoLazy = lazy {
        UserThemeRepository(this).apply { loadAllSync() }
    }
    private val userLayoutRepoLazy = lazy {
        UserLayoutRepository(this).apply { loadAllSync() }
    }
    private val modelDownloadManagerLazy = lazy { ModelDownloadManager(this) }
    private val asrEngineLazy = lazy { SherpaAsrEngine(this) }
    private val voiceSessionControllerLazy = lazy { VoiceSessionController(this, asrEngineLazy.value) }

    val preferencesRepositoryOrNull: UserPreferencesRepository?
        get() = if (deviceLockState.state.value.isStorageAccessible) preferencesRepoLazy.value else null

    val historyRepositoryOrNull: HistoryRepository?
        get() = if (deviceLockState.state.value.isStorageAccessible) historyRepoLazy.value else null

    val userThemeRepositoryOrNull: UserThemeRepository?
        get() = if (deviceLockState.state.value.isStorageAccessible) userThemeRepoLazy.value else null

    val userLayoutRepositoryOrNull: UserLayoutRepository?
        get() = if (deviceLockState.state.value.isStorageAccessible) userLayoutRepoLazy.value else null

    val modelDownloadManagerOrNull: ModelDownloadManager?
        get() = if (deviceLockState.state.value.isStorageAccessible) modelDownloadManagerLazy.value else null

    val asrEngineOrNull: SherpaAsrEngine?
        get() = if (deviceLockState.state.value.isStorageAccessible) asrEngineLazy.value else null

    val voiceSessionControllerOrNull: VoiceSessionController?
        get() = if (deviceLockState.state.value.isStorageAccessible) voiceSessionControllerLazy.value else null

    /** Safe for Companion App activities (only run after user unlock). */
    val preferencesRepository: UserPreferencesRepository
        get() = preferencesRepoLazy.value

    val historyRepository: HistoryRepository
        get() = historyRepoLazy.value

    val userThemeRepository: UserThemeRepository
        get() = userThemeRepoLazy.value

    val userLayoutRepository: UserLayoutRepository
        get() = userLayoutRepoLazy.value

    val modelDownloadManager: ModelDownloadManager
        get() = modelDownloadManagerLazy.value

    val asrEngine: SherpaAsrEngine
        get() = asrEngineLazy.value

    val voiceSessionController: VoiceSessionController
        get() = voiceSessionControllerLazy.value

    override fun onCreate() {
        super.onCreate()
        deviceLockState = DeviceLockState(this)
        deviceLockState.register()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (asrEngineLazy.isInitialized()) {
            asrEngineLazy.value.onTrimMemory(level)
        }
    }
}
