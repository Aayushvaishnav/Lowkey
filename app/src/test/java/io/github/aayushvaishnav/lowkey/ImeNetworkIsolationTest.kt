package io.github.aayushvaishnav.lowkey

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Architecture guard: fails the build if ANY file under the `ime/` package references
 * OkHttp, java.net, HttpURLConnection, or the `asr.download` package.
 */
class ImeNetworkIsolationTest {

    private val forbiddenTokens = listOf(
        "okhttp3",
        "java.net.",
        "javax.net.",
        "HttpURLConnection",
        "HttpsURLConnection",
        "asr.download",
        "ModelDownloadManager",
        "ModelDownloadWorker",
    )

    @Test
    fun imePackageContainsZeroNetworkingReferences() {
        val candidates = listOf(
            File("src/main/java/io/github/aayushvaishnav/lowkey/ime"),
            File("app/src/main/java/io/github/aayushvaishnav/lowkey/ime"),
        )
        val imeDir = candidates.firstOrNull { it.exists() && it.isDirectory }
            ?: error("Could not locate ime/ source directory from ${File(".").absolutePath}")

        val ktFiles = imeDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("Expected Kotlin source files under ime/", ktFiles.isNotEmpty())

        val violations = mutableListOf<String>()
        for (file in ktFiles) {
            val content = file.readText(Charsets.UTF_8)
            for (token in forbiddenTokens) {
                if (content.contains(token)) {
                    violations += "${file.name} references forbidden networking symbol '$token'"
                }
            }
        }
        assertTrue(
            "IME package must remain 100% free of networking code:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }
}
