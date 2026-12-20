package io.github.aayushvaishnav.lowkey.core.layout

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class UserLayoutRepository(private val context: Context) {
    private val ioMutex = Mutex()

    private val layoutsDir: File
        get() = File(context.filesDir, "layouts").apply { mkdirs() }

    private val _userLayouts = MutableStateFlow<List<KeyboardLayoutSpec>>(emptyList())
    val userLayouts: StateFlow<List<KeyboardLayoutSpec>> = _userLayouts.asStateFlow()

    fun loadAllSync(): List<KeyboardLayoutSpec> {
        val loaded = layoutsDir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.sortedByDescending { it.lastModified() }
            ?.mapNotNull { file ->
                runCatching {
                    KeyboardLayoutSpec.fromJson(file.readText(Charsets.UTF_8)).getOrNull()
                }.getOrNull()
            }
            .orEmpty()
        _userLayouts.value = loaded
        return loaded
    }

    suspend fun reload() = withContext(Dispatchers.IO) {
        ioMutex.withLock { loadAllSync() }
    }

    suspend fun saveLayout(spec: KeyboardLayoutSpec): KeyboardLayoutSpec = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val safeId = sanitizeId(spec.id.ifBlank { "layout_${UUID.randomUUID().toString().take(8)}" })
            val trimmedName = spec.name.trim().ifBlank { "Custom Layout" }
            val clean = spec.copy(id = safeId, name = trimmedName, isBuiltIn = false)
            KeyboardLayoutSpec.validate(clean)
            val target = File(layoutsDir, "$safeId.json")
            val tmp = File(layoutsDir, "$safeId.json.tmp")
            tmp.writeText(KeyboardLayoutSpec.toJson(clean), Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            loadAllSync()
            clean
        }
    }

    suspend fun cloneLayout(source: KeyboardLayoutSpec): KeyboardLayoutSpec {
        val newId = "layout_${UUID.randomUUID().toString().take(8)}"
        return saveLayout(source.copy(id = newId, name = "${source.name} Custom", isBuiltIn = false))
    }

    suspend fun deleteLayout(layoutId: String) = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            File(layoutsDir, "${sanitizeId(layoutId)}.json").delete()
            loadAllSync()
        }
    }

    suspend fun importFromJson(rawJson: String): Result<KeyboardLayoutSpec> = withContext(Dispatchers.IO) {
        KeyboardLayoutSpec.fromJson(rawJson).map { parsed ->
            val newId = "layout_${UUID.randomUUID().toString().take(8)}"
            saveLayout(parsed.copy(id = newId, isBuiltIn = false))
        }
    }

    fun exportToJson(spec: KeyboardLayoutSpec): String = KeyboardLayoutSpec.toJson(spec)

    fun resolveLanguageLayout(id: String): KeyboardLayoutSpec =
        _userLayouts.value.firstOrNull { it.id == id && it.category == LayoutCategory.LANGUAGE }
            ?: BuiltInLayouts.languageById(id)

    fun resolveSymbolLayout(id: String): KeyboardLayoutSpec =
        _userLayouts.value.firstOrNull { it.id == id && it.category == LayoutCategory.SYMBOL }
            ?: BuiltInLayouts.symbolById(id)

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifBlank { "layout" }
}
