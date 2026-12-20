package io.github.aayushvaishnav.lowkey.core.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class UserThemeRepository(private val context: Context) {
    private val ioMutex = Mutex()

    private val themesDir: File
        get() = File(context.filesDir, "themes").apply { mkdirs() }
    private val wallpapersDir: File
        get() = File(context.filesDir, "theme_wallpapers").apply { mkdirs() }

    private val _userThemes = MutableStateFlow<List<KeyboardThemeSpec>>(emptyList())
    val userThemes: StateFlow<List<KeyboardThemeSpec>> = _userThemes.asStateFlow()

    fun loadAllSync(): List<KeyboardThemeSpec> {
        val loaded = themesDir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.sortedByDescending { it.lastModified() }
            ?.mapNotNull { file ->
                runCatching {
                    val text = file.readText(Charsets.UTF_8)
                    val parsed = KeyboardThemeSpec.fromJson(text).getOrNull() ?: return@mapNotNull null
                    // Re-attach latest local wallpaper if present inside our private wallpapers dir
                    val wpFile = findWallpaperFile(parsed.id)
                    if (wpFile != null) parsed.copy(backgroundImagePath = wpFile.absolutePath) else parsed
                }.getOrNull()
            }
            .orEmpty()
        _userThemes.value = loaded
        return loaded
    }

    suspend fun reload() = withContext(Dispatchers.IO) {
        ioMutex.withLock { loadAllSync() }
    }

    suspend fun saveTheme(spec: KeyboardThemeSpec): KeyboardThemeSpec = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val safeId = sanitizeId(spec.id.ifBlank { "user_${UUID.randomUUID().toString().take(8)}" })
            val trimmedName = spec.name.trim().ifBlank { "Custom Theme" }
            val committedWallpaperPath = commitWallpaperForTheme(safeId, spec.backgroundImagePath)
            val clean = spec.copy(
                id = safeId,
                name = trimmedName,
                isBuiltIn = false,
                backgroundImagePath = committedWallpaperPath,
            )
            val target = File(themesDir, "$safeId.json")
            writeAtomically(target, KeyboardThemeSpec.toJson(clean))
            loadAllSync()
            clean
        }
    }

    /**
     * Stages a downsampled copy of the user-selected wallpaper without mutating the
     * theme's currently committed wallpaper on disk. Only committed on [saveTheme].
     */
    suspend fun stageWallpaperFromUri(uri: Uri, maxDimensionPx: Int = 1440): String? = withContext(Dispatchers.IO) {
        val staged = File(wallpapersDir, "staging_${UUID.randomUUID().toString().take(12)}.img")
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: return@runCatching null

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sampleSize = 1
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSide / (sampleSize * 2) >= maxDimensionPx) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return@runCatching null

            val scaled = if (maxOf(decoded.width, decoded.height) > maxDimensionPx) {
                val scale = maxDimensionPx.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
                val w = (decoded.width * scale).toInt().coerceAtLeast(1)
                val h = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, w, h, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            try {
                staged.outputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
            } finally {
                scaled.recycle()
            }
            staged.absolutePath
        }.onFailure {
            staged.delete()
        }.getOrNull()
    }

    suspend fun discardStagedWallpaper(path: String?) = withContext(Dispatchers.IO) {
        if (path == null) return@withContext
        val file = File(path)
        val canonicalDir = wallpapersDir.canonicalFile
        if (file.canonicalFile.parentFile == canonicalDir && file.name.startsWith("staging_")) {
            file.delete()
        }
    }

    suspend fun deleteTheme(themeId: String) = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val safeId = sanitizeId(themeId)
            File(themesDir, "$safeId.json").delete()
            deleteWallpapersForTheme(safeId)
            loadAllSync()
        }
    }

    suspend fun duplicateTheme(source: KeyboardThemeSpec): KeyboardThemeSpec {
        val newId = "user_${UUID.randomUUID().toString().take(8)}"
        val copySpec = source.copy(
            id = newId,
            name = "${source.name} Copy",
            isBuiltIn = false,
            backgroundImagePath = null,
        )
        return saveTheme(copySpec)
    }

    suspend fun importFromJson(rawJson: String): Result<KeyboardThemeSpec> = withContext(Dispatchers.IO) {
        KeyboardThemeSpec.fromJson(rawJson).map { parsed ->
            val uniqueId = "user_${UUID.randomUUID().toString().take(8)}"
            saveTheme(parsed.copy(id = uniqueId, isBuiltIn = false))
        }
    }

    fun exportToJson(spec: KeyboardThemeSpec): String = KeyboardThemeSpec.toJson(spec)

    fun resolveTheme(themeId: String, highContrast: Boolean): KeyboardThemeSpec {
        if (highContrast) return BuiltInThemes.HIGH_CONTRAST_YELLOW
        return _userThemes.value.firstOrNull { it.id == themeId } ?: BuiltInThemes.byId(themeId)
    }

    private fun commitWallpaperForTheme(safeId: String, requestedPath: String?): String? {
        if (requestedPath.isNullOrBlank()) {
            deleteWallpapersForTheme(safeId)
            return null
        }
        val requestedFile = File(requestedPath)
        val canonicalDir = wallpapersDir.canonicalFile
        if (!requestedFile.exists() || requestedFile.canonicalFile.parentFile != canonicalDir) {
            return findWallpaperFile(safeId)?.absolutePath
        }
        if (requestedFile.name.startsWith("staging_")) {
            val versioned = File(wallpapersDir, "${safeId}_${System.currentTimeMillis()}.img")
            deleteWallpapersForTheme(safeId)
            if (!requestedFile.renameTo(versioned)) {
                requestedFile.copyTo(versioned, overwrite = true)
                requestedFile.delete()
            }
            return versioned.absolutePath
        }
        return requestedFile.absolutePath
    }

    private fun findWallpaperFile(themeId: String): File? {
        val safeId = sanitizeId(themeId)
        val legacyName = "$safeId.img"
        val prefix = "${safeId}_"
        return wallpapersDir.listFiles { f ->
            f.isFile && (f.name == legacyName || (f.name.startsWith(prefix) && f.name.endsWith(".img")))
        }?.maxByOrNull { it.lastModified() }
    }

    private fun deleteWallpapersForTheme(safeId: String) {
        val legacyName = "$safeId.img"
        val prefix = "${safeId}_"
        wallpapersDir.listFiles { f ->
            f.isFile && (f.name == legacyName || (f.name.startsWith(prefix) && f.name.endsWith(".img")))
        }?.forEach { it.delete() }
    }

    private fun writeAtomically(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48).ifBlank { "theme" }
}
