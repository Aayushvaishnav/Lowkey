package io.github.aayushvaishnav.lowkey

import io.github.aayushvaishnav.lowkey.asr.ArchiveExtractor
import io.github.aayushvaishnav.lowkey.asr.AsrModelCatalog
import io.github.aayushvaishnav.lowkey.asr.AsrTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AsrModelCatalogAndArchiveTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun catalogHasTenModelsAcrossFiveTiersWithValidPinnedSha256() {
        assertEquals(10, AsrModelCatalog.MODELS.size)
        assertEquals(10, AsrModelCatalog.MODELS.map { it.id }.toSet().size)
        assertEquals(AsrTier.entries.toSet(), AsrModelCatalog.MODELS.map { it.tier }.toSet())

        val hexRegex = Regex("^[0-9a-f]{64}$")
        for (m in AsrModelCatalog.MODELS) {
            assertTrue("Model ${m.id} must have valid 64-hex SHA-256, got: ${m.sha256}", hexRegex.matches(m.sha256))
            assertTrue("Model ${m.id} must have positive downloadBytes", m.downloadBytes > 0L)
            assertTrue(m.downloadUrl.startsWith("https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/"))
        }
    }

    @Test
    fun zipSlipTraversalIsBlocked() {
        val dest = tempFolder.newFolder("extract")
        val badPaths = listOf(
            "../evil.so",
            "subdir/../../escape.txt",
            "/etc/passwd",
            "..\\windows\\escape.dll",
        )
        for (bad in badPaths) {
            try {
                ArchiveExtractor.resolveSafeTarget(dest, bad)
                fail("Expected SecurityException for unsafe path: $bad")
            } catch (_: SecurityException) {
                // expected
            }
        }
        val good = ArchiveExtractor.resolveSafeTarget(dest, "model-dir/encoder.int8.onnx")
        assertTrue(good.canonicalPath.startsWith(dest.canonicalPath))
    }

    @Test
    fun sha256AndSizeMismatchAreRejected() {
        val f = tempFolder.newFile("fake.tar.bz2")
        f.writeText("lowkey-test-payload")
        val realHash = ArchiveExtractor.computeSha256(f)

        // Passes when both size and SHA-256 match
        ArchiveExtractor.verifyArchiveIntegrity(f, f.length(), realHash)

        // Fails on wrong SHA-256
        val wrongHash = "0".repeat(64)
        try {
            ArchiveExtractor.verifyArchiveIntegrity(f, f.length(), wrongHash)
            fail("Expected SecurityException on SHA-256 mismatch")
        } catch (_: SecurityException) {
            // expected
        }

        // Fails on wrong byte size
        try {
            ArchiveExtractor.verifyArchiveIntegrity(f, f.length() + 10, realHash)
            fail("Expected SecurityException on size mismatch")
        } catch (_: SecurityException) {
            // expected
        }
    }

    @Test
    fun pruneUnusedFilesDeletesRedundantFp32AndTestWavs() {
        val dir = tempFolder.newFolder("whisper")
        val fp32 = File(dir, "encoder.onnx").apply { writeText("fp32") }
        val int8 = File(dir, "encoder.int8.onnx").apply { writeText("int8") }
        val tokens = File(dir, "tokens.txt").apply { writeText("tok") }
        val wavDir = File(dir, "test_wavs").apply { mkdirs() }
        val wav = File(wavDir, "0.wav").apply { writeText("wav") }

        ArchiveExtractor.pruneUnusedFiles(dir)

        assertFalse("Redundant fp32 encoder.onnx should be pruned", fp32.exists())
        assertTrue("Quantized int8 encoder should be kept", int8.exists())
        assertTrue("tokens.txt must be kept", tokens.exists())
        assertFalse("test_wavs should be pruned", wav.exists())
    }
}
