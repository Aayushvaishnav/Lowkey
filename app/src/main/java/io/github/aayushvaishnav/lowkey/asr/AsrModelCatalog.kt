package io.github.aayushvaishnav.lowkey.asr

enum class AsrTier(val label: String) {
    ULTRA_LIGHT("Ultra-light"),
    LIGHT("Light"),
    BALANCED("Balanced"),
    QUALITY("Quality"),
    BEST_QUALITY("Best quality"),
}

enum class AsrMode(val label: String) {
    STREAMING("Streaming"),
    OFFLINE("Offline"),
}

enum class AsrRecognizerType {
    ONLINE_TRANSDUCER,
    OFFLINE_MOONSHINE_V2,
    OFFLINE_WHISPER,
    OFFLINE_NEMO_TRANSDUCER,
    OFFLINE_NEMO_CTC,
}

data class AsrModelDescriptor(
    val id: String,
    val displayName: String,
    val tier: AsrTier,
    val mode: AsrMode,
    val recognizerType: AsrRecognizerType,
    val archiveName: String,
    val downloadBytes: Long,
    val estimatedExtractedBytes: Long,
    val estimatedPeakExtractBytes: Long = estimatedExtractedBytes,
    val ramHintMb: Int,
    val requiresHighRam: Boolean = false,
    val speedRating: Int, // 1..5
    val accuracyRating: Int, // 1..5
    val summary: String,
    val sha256: String, // lowercase 64-char hex pinned SHA-256
) {
    val downloadUrl: String
        get() = "$BASE_RELEASE_URL/$archiveName"

    val downloadSizeMb: Double
        get() = downloadBytes / 1_000_000.0

    companion object {
        const val BASE_RELEASE_URL =
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models"
    }
}

object AsrModelCatalog {
    val MODELS: List<AsrModelDescriptor> = listOf(
        AsrModelDescriptor(
            id = "zipformer_en_20m",
            displayName = "Streaming Zipformer en-20M",
            tier = AsrTier.ULTRA_LIGHT,
            mode = AsrMode.STREAMING,
            recognizerType = AsrRecognizerType.ONLINE_TRANSDUCER,
            archiveName = "sherpa-onnx-streaming-zipformer-en-20M-2023-02-17-mobile.tar.bz2",
            downloadBytes = 107_569_151L,
            estimatedExtractedBytes = 140_000_000L,
            ramHintMb = 140,
            speedRating = 5,
            accuracyRating = 2,
            summary = "Smallest live-typing option, suited to very weak phones",
            sha256 = "753a5362538539212442efbfb8dd5748db82e35e7deaec5330f49c56e81e40fd",
        ),
        AsrModelDescriptor(
            id = "moonshine_tiny_en",
            displayName = "Moonshine Tiny",
            tier = AsrTier.ULTRA_LIGHT,
            mode = AsrMode.OFFLINE,
            recognizerType = AsrRecognizerType.OFFLINE_MOONSHINE_V2,
            archiveName = "sherpa-onnx-moonshine-tiny-en-quantized-2026-02-27.tar.bz2",
            downloadBytes = 29_858_559L,
            estimatedExtractedBytes = 42_000_000L,
            ramHintMb = 120,
            speedRating = 5,
            accuracyRating = 3,
            summary = "Fast dictation on very little RAM (29.9 MB download)",
            sha256 = "9ec31b342d8fa3240c3b81b8f82e1cf7e3ac467c93ca5a999b741d5887164f8d",
        ),
        AsrModelDescriptor(
            id = "zipformer_en_kroko",
            displayName = "Zipformer Kroko",
            tier = AsrTier.LIGHT,
            mode = AsrMode.STREAMING,
            recognizerType = AsrRecognizerType.ONLINE_TRANSDUCER,
            archiveName = "sherpa-onnx-streaming-zipformer-en-kroko-2025-08-06.tar.bz2",
            downloadBytes = 57_267_600L,
            estimatedExtractedBytes = 85_000_000L,
            ramHintMb = 180,
            speedRating = 5,
            accuracyRating = 3,
            summary = "Best small model for typing words live as you speak",
            sha256 = "c8676e5ff9ac2a85296e53ee0fd4d5fb1db6770e7a7647166eeafe349ade6834",
        ),
        AsrModelDescriptor(
            id = "whisper_tiny_en",
            displayName = "Whisper tiny.en",
            tier = AsrTier.LIGHT,
            mode = AsrMode.OFFLINE,
            recognizerType = AsrRecognizerType.OFFLINE_WHISPER,
            archiveName = "sherpa-onnx-whisper-tiny.en.tar.bz2",
            downloadBytes = 118_071_777L,
            estimatedExtractedBytes = 85_000_000L,
            estimatedPeakExtractBytes = 250_000_000L,
            ramHintMb = 220,
            speedRating = 4,
            accuracyRating = 3,
            summary = "Familiar and widely tested, though weaker on strong accents",
            sha256 = "2bd6cf965c8bb3e068ef9fa2191387ee63a9dfa2a4e37582a8109641c20005dd",
        ),
        AsrModelDescriptor(
            id = "zipformer_en_2023",
            displayName = "Streaming Zipformer en",
            tier = AsrTier.BALANCED,
            mode = AsrMode.STREAMING,
            recognizerType = AsrRecognizerType.ONLINE_TRANSDUCER,
            archiveName = "sherpa-onnx-streaming-zipformer-en-2023-06-26-mobile.tar.bz2",
            downloadBytes = 305_410_008L,
            estimatedExtractedBytes = 340_000_000L,
            ramHintMb = 320,
            speedRating = 4,
            accuracyRating = 4,
            summary = "Bigger, more accurate live-streaming model than the 20M",
            sha256 = "4dad6f4849cad551042eb875505b3fdc0fac9f1c88d709165c48b921681e61dc",
        ),
        AsrModelDescriptor(
            id = "parakeet_tdt_ctc_110m",
            displayName = "Parakeet TDT-CTC 110M",
            tier = AsrTier.BALANCED,
            mode = AsrMode.OFFLINE,
            recognizerType = AsrRecognizerType.OFFLINE_NEMO_CTC,
            archiveName = "sherpa-onnx-nemo-parakeet_tdt_ctc_110m-en-36000-int8.tar.bz2",
            downloadBytes = 104_337_827L,
            estimatedExtractedBytes = 155_000_000L,
            ramHintMb = 280,
            speedRating = 4,
            accuracyRating = 4,
            summary = "Good punctuation and capitalization for its size",
            sha256 = "17f945007b52ccd8b7200ffc7c5652e9e8e961dfdf479cefcabd06cf5703630b",
        ),
        AsrModelDescriptor(
            id = "moonshine_base_en",
            displayName = "Moonshine Base",
            tier = AsrTier.BALANCED,
            mode = AsrMode.OFFLINE,
            recognizerType = AsrRecognizerType.OFFLINE_MOONSHINE_V2,
            archiveName = "sherpa-onnx-moonshine-base-en-quantized-2026-02-27.tar.bz2",
            downloadBytes = 111_266_225L,
            estimatedExtractedBytes = 150_000_000L,
            ramHintMb = 260,
            speedRating = 4,
            accuracyRating = 4,
            summary = "A clear step up from Tiny while staying fast on-device",
            sha256 = "43232c1d13013d37317163baec3135bd771a186a4356f28c889bab453bb0e891",
        ),
        AsrModelDescriptor(
            id = "whisper_base_en",
            displayName = "Whisper base.en",
            tier = AsrTier.BALANCED,
            mode = AsrMode.OFFLINE,
            recognizerType = AsrRecognizerType.OFFLINE_WHISPER,
            archiveName = "sherpa-onnx-whisper-base.en.tar.bz2",
            downloadBytes = 208_576_005L,
            estimatedExtractedBytes = 150_000_000L,
            estimatedPeakExtractBytes = 460_000_000L,
            ramHintMb = 340,
            speedRating = 3,
            accuracyRating = 4,
            summary = "Decent accent handling at a modest size",
            sha256 = "475bc7052ce299c007f6d5d5407ba8601f819a2867f6eecee510ed17df581542",
        ),
        AsrModelDescriptor(
            id = "whisper_small_en",
            displayName = "Whisper small.en",
            tier = AsrTier.QUALITY,
            mode = AsrMode.OFFLINE,
            recognizerType = AsrRecognizerType.OFFLINE_WHISPER,
            archiveName = "sherpa-onnx-whisper-small.en.tar.bz2",
            downloadBytes = 635_693_775L,
            estimatedExtractedBytes = 380_000_000L,
            estimatedPeakExtractBytes = 1_300_000_000L,
            ramHintMb = 720,
            requiresHighRam = true,
            speedRating = 2,
            accuracyRating = 5,
            summary = "Strong accuracy, though slower than Parakeet models",
            sha256 = "0cdba2b8aaab69e04847f3427cc9709574112e67913a1a84b7fec3a8729faa9a",
        ),
        AsrModelDescriptor(
            id = "parakeet_tdt_06b_v2",
            displayName = "Parakeet TDT 0.6B v2 (int8)",
            tier = AsrTier.BEST_QUALITY,
            mode = AsrMode.OFFLINE,
            recognizerType = AsrRecognizerType.OFFLINE_NEMO_TRANSDUCER,
            archiveName = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8.tar.bz2",
            downloadBytes = 482_440_461L,
            estimatedExtractedBytes = 680_000_000L,
            ramHintMb = 880,
            requiresHighRam = true,
            speedRating = 3,
            accuracyRating = 5,
            summary = "Best English accuracy with native punctuation and casing",
            sha256 = "6fc4426b54aa549a0019b8a75b8dea59164e71790a37ac56a045ad57f915f714",
        ),
    )

    fun byId(id: String): AsrModelDescriptor? = MODELS.firstOrNull { it.id == id }

    fun groupedByTier(): Map<AsrTier, List<AsrModelDescriptor>> =
        AsrTier.entries.associateWith { tier -> MODELS.filter { it.tier == tier } }

    /**
     * Pure local filesystem check (zero networking) so the IME service can list
     * ready models without importing any download/networking classes.
     */
    fun listReadyModelsOnDisk(filesDir: java.io.File): List<AsrModelDescriptor> {
        val root = java.io.File(filesDir, "asr_models")
        if (!root.exists()) return emptyList()
        return MODELS.filter { model ->
            java.io.File(java.io.File(root, model.id), ".ready").exists()
        }
    }
}
