package io.github.aayushvaishnav.lowkey

import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnectionWrapper
import io.github.aayushvaishnav.lowkey.asr.ArchiveExtractor
import io.github.aayushvaishnav.lowkey.asr.AsrModelCatalog
import io.github.aayushvaishnav.lowkey.asr.AsrRecognizerType
import io.github.aayushvaishnav.lowkey.core.animation.KeyFxConfig
import io.github.aayushvaishnav.lowkey.core.animation.KeyFxEngine
import io.github.aayushvaishnav.lowkey.core.animation.KeyPressEffect
import io.github.aayushvaishnav.lowkey.core.db.ClipboardDao
import io.github.aayushvaishnav.lowkey.core.db.ClipboardItemEntity
import io.github.aayushvaishnav.lowkey.core.db.HistoryRepository
import io.github.aayushvaishnav.lowkey.core.db.PersonalWordDao
import io.github.aayushvaishnav.lowkey.core.db.PersonalWordEntity
import io.github.aayushvaishnav.lowkey.core.db.RecentEmojiDao
import io.github.aayushvaishnav.lowkey.core.db.RecentEmojiEntity
import io.github.aayushvaishnav.lowkey.core.db.TextShortcutDao
import io.github.aayushvaishnav.lowkey.core.db.TextShortcutEntity
import io.github.aayushvaishnav.lowkey.core.db.TransactionRunner
import io.github.aayushvaishnav.lowkey.core.db.TypingHistoryDao
import io.github.aayushvaishnav.lowkey.core.db.TypingHistoryEntity
import io.github.aayushvaishnav.lowkey.core.db.VoiceHistoryDao
import io.github.aayushvaishnav.lowkey.core.db.VoiceHistoryEntity
import io.github.aayushvaishnav.lowkey.core.emoji.EmojiSkinTones
import io.github.aayushvaishnav.lowkey.core.layout.BuiltInLayouts
import io.github.aayushvaishnav.lowkey.core.layout.KeyRowSpec
import io.github.aayushvaishnav.lowkey.core.layout.KeySpec
import io.github.aayushvaishnav.lowkey.core.layout.KeyboardLayoutSpec
import io.github.aayushvaishnav.lowkey.ime.InputController
import io.github.aayushvaishnav.lowkey.ime.KeyboardStateEngine
import io.github.aayushvaishnav.lowkey.ime.ShiftState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream

class BugFixesRegressionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // Bug #6: KeyFxEngine monotonic pruning, caps, and hasActiveEffectsState lifecycle
    @Test
    fun keyFxEnginePrunesMonotonicallyAndCapsCollections() {
        val fx = KeyFxEngine()
        val cfg = KeyFxConfig(pressEffect = KeyPressEffect.RIPPLE_WAVE, effectSpeed = 1.0f)
        assertFalse(fx.hasActiveEffectsState.value)

        val t0 = 5_000L
        repeat(50) { i ->
            fx.emitKeyPress("k_$i", 100f, 100f, 60f, 50f, t0, cfg, 0xFF7AA7FFL)
        }
        assertTrue(fx.hasActiveEffectsState.value)
        assertTrue("Ripples must be capped", fx.ripples.size <= 32)

        // Mid-animation: still alive
        fx.prune(t0 + 100L)
        assertTrue(fx.hasActiveEffects())
        assertTrue(fx.hasActiveEffectsState.value)

        // After duration (380ms): pruned cleanly and flag turns off
        fx.prune(t0 + 500L)
        assertFalse(fx.hasActiveEffects())
        assertFalse(fx.hasActiveEffectsState.value)
    }

    // Bug #7 & #11: Parakeet TDT-CTC 110M uses OFFLINE_NEMO_CTC and Whisper small accounts for peak extract size
    @Test
    fun parakeetCtcUsesNemoCtcAndWhisperSmallAccountsForPeakExtractBytes() {
        val parakeet = AsrModelCatalog.byId("parakeet_tdt_ctc_110m")!!
        assertEquals(AsrRecognizerType.OFFLINE_NEMO_CTC, parakeet.recognizerType)

        val whisperSmall = AsrModelCatalog.byId("whisper_small_en")!!
        assertTrue(
            "Whisper small peak extract size must account for pre-pruning fp32+int8 files",
            whisperSmall.estimatedPeakExtractBytes >= 1_000_000_000L,
        )
    }

    // Bug #11: ArchiveExtractor honors cooperative cancellation and skips unused entries
    @Test
    fun archiveExtractorHonorsCancellationAndSkipsUnusedEntries() {
        val archive = tempFolder.newFile("sample.tar.bz2")
        FileOutputStream(archive).use { fos ->
            BZip2CompressorOutputStream(fos).use { bzos ->
                TarArchiveOutputStream(bzos).use { tos ->
                    fun addEntry(name: String, content: String) {
                        val bytes = content.toByteArray()
                        val entry = TarArchiveEntry(name).apply { size = bytes.size.toLong() }
                        tos.putArchiveEntry(entry)
                        tos.write(bytes)
                        tos.closeArchiveEntry()
                    }
                    addEntry("model/tokens.txt", "a b c")
                    addEntry("model/test_wavs/0.wav", "RIFF")
                    addEntry("model/README.md", "docs")
                }
            }
        }

        // Test skipUnusedEntries
        val dest1 = tempFolder.newFolder("dest1")
        ArchiveExtractor.extractTarBz2(archive, dest1, skipUnusedEntries = true)
        assertTrue(File(dest1, "model/tokens.txt").exists())
        assertFalse(File(dest1, "model/test_wavs/0.wav").exists())
        assertFalse(File(dest1, "model/README.md").exists())

        // Test cancellation
        val dest2 = tempFolder.newFolder("dest2")
        try {
            ArchiveExtractor.extractTarBz2(archive, dest2, isCancelled = { true })
            fail("Expected InterruptedException on cancelled extraction")
        } catch (_: InterruptedException) {
            // expected
        }
    }

    // Bug #13: KeyboardLayoutSpec validates secondaryRows
    @Test
    fun layoutValidationRejectsInvalidSecondaryRows() {
        val badWeight = BuiltInLayouts.SYM_SIMPLE.copy(
            secondaryRows = listOf(KeyRowSpec(listOf(KeySpec("k_bad", "x", "x", weight = 0f))))
        )
        assertTrue(KeyboardLayoutSpec.fromJson(KeyboardLayoutSpec.toJson(badWeight)).isFailure)

        val emptySecondaryRow = BuiltInLayouts.SYM_SIMPLE.copy(
            secondaryRows = listOf(KeyRowSpec(emptyList()))
        )
        assertTrue(KeyboardLayoutSpec.fromJson(KeyboardLayoutSpec.toJson(emptySecondaryRow)).isFailure)
    }

    // Bug #15: updateFieldMeta clears shift in passwords/non-auto-shift; applyAutoShift works mid-sentence
    @Test
    fun shiftDoesNotLeakIntoPasswordsAndAutoShiftReengagesMidSentence() {
        val engine = KeyboardStateEngine()
        engine.updateFieldMeta("↵", isPasswordField = false, shouldAutoShift = true)
        assertEquals(ShiftState.SHIFTED, engine.uiState.value.shiftState)

        // Switching to password field clears shift
        engine.updateFieldMeta("Done", isPasswordField = true, shouldAutoShift = false)
        assertEquals(ShiftState.OFF, engine.uiState.value.shiftState)

        // applyAutoShift does nothing in password field
        engine.applyAutoShift(true)
        assertEquals(ShiftState.OFF, engine.uiState.value.shiftState)

        // Switching to normal field and re-engaging auto-shift mid-sentence
        engine.updateFieldMeta("↵", isPasswordField = false, shouldAutoShift = false)
        assertEquals(ShiftState.OFF, engine.uiState.value.shiftState)
        engine.applyAutoShift(true)
        assertEquals(ShiftState.SHIFTED, engine.uiState.value.shiftState)
    }

    // Bug #15: InputController surrogate-pair backspace, double-space word learning, and ExtractedText null/offset handling
    @Test
    fun inputControllerHandlesSurrogateBackspaceDoubleSpaceAndExtractedOffsets() {
        var now = 1_000L
        val engine = KeyboardStateEngine(clock = { now })
        val learnedWords = mutableListOf<String>()
        val sentences = mutableListOf<String>()

        val ic = FakeInputConnection("hello 😀")
        val controller = InputController(
            stateEngine = engine,
            inputConnectionProvider = { ic },
            editorInfoProvider = { EditorInfo() },
            onWordCommitted = { learnedWords.add(it) },
            onSentenceCommitted = { s, _ -> sentences.add(s) },
        )

        // Backspace deletes the full surrogate pair 😀 (2 UTF-16 chars) instead of half
        controller.backspace()
        assertEquals("hello ", ic.text.toString())

        // Reset to "hello" and test double-space period
        ic.reset("hello")
        controller.commitCharacter(" ", doubleSpacePeriodEnabled = true, autoSpacing = true)
        now += 150L
        controller.commitCharacter(" ", doubleSpacePeriodEnabled = true, autoSpacing = true)
        assertEquals("hello. ", ic.text.toString())
        assertEquals(listOf("hello"), learnedWords) // Must NOT contain truncated "llo"

        // ExtractedText with null text falls back to DPAD instead of setSelection(0, 0)
        ic.extractedOverride = ExtractedText().apply {
            text = null
            selectionStart = 0
            selectionEnd = 0
        }
        ic.sendKeyEventCalls = 0
        ic.lastSelection = null
        controller.moveCursorHorizontal(-1)
        assertEquals("Expected DPAD fallback (DOWN+UP) when extracted.text is null", 2, ic.sendKeyEventCalls)
        assertEquals(null, ic.lastSelection)

        // ExtractedText with startOffset > 0 applies offset
        ic.extractedOverride = ExtractedText().apply {
            text = "world"
            startOffset = 10
            selectionStart = 2
            selectionEnd = 2
        }
        controller.moveCursorHorizontal(1)
        assertEquals(13 to 13, ic.lastSelection)
    }

    // Bug #16: EmojiSkinTones handles ZWJ sequences and base VS16 properly
    @Test
    fun emojiSkinTonesHandlesZwjAndVariationSelectors() {
        // Simple emoji
        val thumbs = EmojiSkinTones.variantsFor("👍")
        assertEquals(6, thumbs.size)
        assertEquals("👍🏻", thumbs[1])

        // Base with FE0F (victory hand ✌️ = U+270C U+FE0F)
        val victory = EmojiSkinTones.variantsFor("\u270C\uFE0F")
        assertEquals("\u270C\uD83C\uDFFB", victory[1])

        // ZWJ sequence (man: beard 🧔‍♂️ = U+1F9D4 U+200D U+2642 U+FE0F)
        val beardMan = EmojiSkinTones.variantsFor("\uD83E\uDDD4\u200D\u2642\uFE0F")
        assertEquals("\uD83E\uDDD4\uD83C\uDFFB\u200D\u2642\uFE0F", beardMan[1])

        // ZWJ with FE0F before ZWJ (man detective 🕵️‍♂️ = U+1F575 U+FE0F U+200D U+2642 U+FE0F)
        val detective = EmojiSkinTones.variantsFor("\uD83D\uDD75\uFE0F\u200D\u2642\uFE0F")
        assertEquals("\uD83D\uDD75\uD83C\uDFFB\u200D\u2642\uFE0F", detective[1])
    }

    // Bug #20: Case-insensitive shortcut collision rejection, LIKE escaping, and transaction runner
    @Test
    fun shortcutRenameCollisionRejectedAndLikeEscaped() = runTest {
        var txCount = 0
        val shortcutDao = object : TextShortcutDao {
            var seq = 1L
            val list = MutableStateFlow<List<TextShortcutEntity>>(emptyList())
            override fun observeAll() = list
            override suspend fun getAll() = list.value
            override suspend fun findByTrigger(trigger: String) = list.value.firstOrNull { it.trigger.equals(trigger, true) }
            override suspend fun insert(shortcut: TextShortcutEntity): Long {
                val id = seq++
                list.value = list.value + shortcut.copy(id = id)
                return id
            }
            override suspend fun update(shortcut: TextShortcutEntity) {
                list.value = list.value.map { if (it.id == shortcut.id) shortcut else it }
            }
            override suspend fun deleteById(id: Long) { list.value = list.value.filterNot { it.id == id } }
            override suspend fun clearAll() { list.value = emptyList() }
        }
        val repo = HistoryRepository(
            clipboardDao = NoopClipboardDao(),
            voiceHistoryDao = NoopVoiceDao(),
            typingHistoryDao = NoopTypingDao(),
            textShortcutDao = shortcutDao,
            personalWordDao = NoopWordDao(),
            recentEmojiDao = NoopEmojiDao(),
            transactionRunner = TransactionRunner { block ->
                txCount++
                block()
            },
        )

        assertTrue(repo.upsertShortcut("omw", "On my way!").isSuccess)
        assertTrue(repo.upsertShortcut("brb", "Be right back").isSuccess)
        // Case-insensitive duplicate insert fails
        assertTrue(repo.upsertShortcut("OMW", "Duplicate").isFailure)
        // Renaming "brb" to "OMW" fails without deleting "omw"
        val brbId = shortcutDao.list.value.first { it.trigger == "brb" }.id
        assertTrue(repo.upsertShortcut("OMW", "Clash", existingId = brbId).isFailure)
        assertEquals(2, shortcutDao.list.value.size)
        // Updating "brb" in-place with same trigger succeeds
        assertTrue(repo.upsertShortcut("BRB", "Be right back!", existingId = brbId).isSuccess)
        assertTrue(txCount >= 5)

        // LIKE wildcard escaping
        assertEquals("100\\%\\_\\\\test", HistoryRepository.escapeLike("100%_\\test"))
    }

    private class FakeInputConnection(initial: String) : InputConnectionWrapper(null, false) {
        val text = StringBuilder(initial)
        var cursor: Int = initial.length
        var extractedOverride: ExtractedText? = null
        var lastSelection: Pair<Int, Int>? = null
        var sendKeyEventCalls = 0

        fun reset(value: String) {
            text.clear()
            text.append(value)
            cursor = value.length
        }

        override fun getTextBeforeCursor(length: Int, flags: Int): CharSequence {
            val start = (cursor - length).coerceAtLeast(0)
            return text.substring(start, cursor)
        }

        override fun getSelectedText(flags: Int): CharSequence? = null

        override fun commitText(txt: CharSequence?, newCursorPosition: Int): Boolean {
            val s = txt?.toString().orEmpty()
            text.insert(cursor, s)
            cursor += s.length
            return true
        }

        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            val delStart = (cursor - beforeLength).coerceAtLeast(0)
            text.delete(delStart, cursor)
            cursor = delStart
            return true
        }

        override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText? =
            extractedOverride

        override fun setSelection(start: Int, end: Int): Boolean {
            lastSelection = start to end
            return true
        }

        override fun sendKeyEvent(event: KeyEvent?): Boolean {
            sendKeyEventCalls++
            return true
        }
    }

    private class NoopClipboardDao : ClipboardDao {
        override fun observeAll(): Flow<List<ClipboardItemEntity>> = MutableStateFlow(emptyList())
        override suspend fun getAll() = emptyList<ClipboardItemEntity>()
        override suspend fun findByHash(hash: String): ClipboardItemEntity? = null
        override fun search(query: String): Flow<List<ClipboardItemEntity>> = MutableStateFlow(emptyList())
        override suspend fun upsert(item: ClipboardItemEntity) = 1L
        override suspend fun setPinned(id: Long, pinned: Boolean) {}
        override suspend fun deleteById(id: Long) {}
        override suspend fun clearUnpinned() {}
        override suspend fun clearAll() {}
        override suspend fun deleteUnpinnedOlderThan(cutoffMs: Long) {}
        override suspend fun pruneUnpinnedToLimit(keepCount: Int) {}
        override fun observeCount() = MutableStateFlow(0)
    }

    private class NoopVoiceDao : VoiceHistoryDao {
        override fun observeAll(): Flow<List<VoiceHistoryEntity>> = MutableStateFlow(emptyList())
        override suspend fun getAll() = emptyList<VoiceHistoryEntity>()
        override fun search(query: String): Flow<List<VoiceHistoryEntity>> = MutableStateFlow(emptyList())
        override suspend fun insert(item: VoiceHistoryEntity) = 1L
        override suspend fun deleteById(id: Long) {}
        override suspend fun clearAll() {}
        override fun observeCount() = MutableStateFlow(0)
    }

    private class NoopTypingDao : TypingHistoryDao {
        override fun observeAll(): Flow<List<TypingHistoryEntity>> = MutableStateFlow(emptyList())
        override suspend fun getAll() = emptyList<TypingHistoryEntity>()
        override fun search(query: String): Flow<List<TypingHistoryEntity>> = MutableStateFlow(emptyList())
        override suspend fun insert(item: TypingHistoryEntity) = 1L
        override suspend fun deleteById(id: Long) {}
        override suspend fun clearAll() {}
        override fun observeCount() = MutableStateFlow(0)
    }

    private class NoopWordDao : PersonalWordDao {
        override fun observeAll(): Flow<List<PersonalWordEntity>> = MutableStateFlow(emptyList())
        override suspend fun getWord(word: String): PersonalWordEntity? = null
        override suspend fun findByPrefix(prefix: String, limit: Int) = emptyList<PersonalWordEntity>()
        override suspend fun upsert(entry: PersonalWordEntity) {}
        override suspend fun deleteWord(word: String) {}
        override suspend fun clearAll() {}
    }

    private class NoopEmojiDao : RecentEmojiDao {
        override fun observeRecent(limit: Int): Flow<List<RecentEmojiEntity>> = MutableStateFlow(emptyList())
        override suspend fun get(emoji: String): RecentEmojiEntity? = null
        override suspend fun upsert(entry: RecentEmojiEntity) {}
        override suspend fun clearAll() {}
    }
}
