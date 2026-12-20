package io.github.aayushvaishnav.lowkey.asr

import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Pure-JVM archive integrity verification, Zip-Slip safe tar.bz2 extraction,
 * and post-extraction pruning of unused fp32 weights & test WAVs.
 */
object ArchiveExtractor {

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(file).use { fis ->
            while (true) {
                val read = fis.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Verifies both exact byte size and pinned SHA-256 digest before extraction.
     * Throws SecurityException on mismatch.
     */
    fun verifyArchiveIntegrity(
        file: File,
        expectedBytes: Long,
        expectedSha256: String,
    ) {
        if (!file.exists()) {
            throw SecurityException("Archive file does not exist: ${file.name}")
        }
        if (expectedBytes > 0 && file.length() != expectedBytes) {
            throw SecurityException(
                "Archive size mismatch: expected $expectedBytes bytes, got ${file.length()} bytes"
            )
        }
        val cleanExpected = expectedSha256.trim().lowercase().removePrefix("sha256:")
        require(cleanExpected.length == 64 && cleanExpected.all { it in '0'..'9' || it in 'a'..'f' }) {
            "Invalid pinned SHA-256 format: $expectedSha256"
        }
        val actual = computeSha256(file)
        if (actual != cleanExpected) {
            throw SecurityException(
                "Archive SHA-256 mismatch: expected $cleanExpected, got $actual"
            )
        }
    }

    /**
     * Resolves an archive entry path safely inside [destDir], throwing SecurityException
     * on any Zip-Slip path traversal attempt (absolute paths, `..`, or symlink escapes).
     */
    fun resolveSafeTarget(destDir: File, entryName: String): File {
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.contains("..")) {
            throw SecurityException("Unsafe archive entry path: $entryName")
        }
        val canonicalDest = destDir.canonicalFile
        val target = File(canonicalDest, normalized).canonicalFile
        val destPrefix = canonicalDest.path + File.separator
        if (target != canonicalDest && !target.path.startsWith(destPrefix)) {
            throw SecurityException("Zip-Slip traversal blocked for entry: $entryName")
        }
        return target
    }

    /**
     * Extracts a `.tar.bz2` archive into [destDir] with Zip-Slip & symlink protection,
     * cooperative cancellation via [isCancelled], and optional skipping of non-runtime files.
     */
    fun extractTarBz2(
        archiveFile: File,
        destDir: File,
        isCancelled: () -> Boolean = { false },
        skipUnusedEntries: Boolean = false,
    ) {
        destDir.mkdirs()
        FileInputStream(archiveFile).use { fis ->
            BufferedInputStream(fis, 64 * 1024).use { bis ->
                BZip2CompressorInputStream(bis).use { bzis ->
                    TarArchiveInputStream(bzis).use { tis ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (isCancelled()) throw InterruptedException("Extraction cancelled")
                            val entry = tis.nextEntry ?: break
                            if (entry.isSymbolicLink || entry.isLink) {
                                // Reject symlinks/hardlinks to prevent escape attacks
                                continue
                            }
                            if (skipUnusedEntries && isNonRuntimeEntry(entry.name)) {
                                continue
                            }
                            val target = resolveSafeTarget(destDir, entry.name)
                            if (entry.isDirectory) {
                                target.mkdirs()
                            } else {
                                target.parentFile?.mkdirs()
                                FileOutputStream(target).use { fos ->
                                    while (true) {
                                        if (isCancelled()) throw InterruptedException("Extraction cancelled")
                                        val count = tis.read(buffer)
                                        if (count <= 0) break
                                        fos.write(buffer, 0, count)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun isNonRuntimeEntry(entryName: String): Boolean {
        val normalized = entryName.replace('\\', '/').lowercase()
        val segments = normalized.split('/')
        if (segments.any { it == "test_wavs" }) return true
        val fileName = segments.lastOrNull().orEmpty()
        return fileName.endsWith(".wav") ||
            fileName.endsWith(".md") ||
            fileName.endsWith(".py") ||
            fileName.endsWith(".sh")
    }

    /**
     * Prunes files the runtime does not need:
     * - Test WAV files and `test_wavs` directories
     * - Redundant fp32 `.onnx` files whenever a corresponding `.int8.onnx` exists
     * - Markdown / license / readme artifacts
     */
    fun pruneUnusedFiles(modelDir: File) {
        val allFiles = modelDir.walkBottomUp().toList()
        val int8Bases = allFiles
            .filter { it.isFile && it.name.endsWith(".int8.onnx") }
            .map { it.parentFile?.absolutePath + "/" + it.name.removeSuffix(".int8.onnx") + ".onnx" }
            .toSet()

        for (file in allFiles) {
            if (file == modelDir) continue
            if (file.isFile) {
                val lower = file.name.lowercase()
                val shouldDelete = lower.endsWith(".wav") ||
                    lower.endsWith(".md") ||
                    lower.endsWith(".py") ||
                    lower.endsWith(".sh") ||
                    (lower.endsWith(".onnx") && !lower.endsWith(".int8.onnx") && file.absolutePath in int8Bases)
                if (shouldDelete) {
                    file.delete()
                }
            } else if (file.isDirectory) {
                if (file.name.equals("test_wavs", ignoreCase = true) || file.list()?.isEmpty() == true) {
                    file.deleteRecursively()
                }
            }
        }
    }
}
