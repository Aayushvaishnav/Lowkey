package io.github.aayushvaishnav.lowkey.asr

import android.content.ComponentCallbacks2
import android.content.Context
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

data class TranscriptionResult(
    val text: String,
    val inferenceMs: Long,
    val modelId: String,
)

/**
 * Unified thread-safe wrapper around sherpa-onnx OnlineRecognizer (streaming Zipformers)
 * and OfflineRecognizer (Moonshine v2, Whisper, NeMo Parakeet), with lazy load,
 * idle auto-unload, and explicit memory-trim unloading for large models.
 */
class SherpaAsrEngine(private val context: Context) {

    private val mutex = Mutex()
    private val lifecycleScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var loadedModelId: String? = null
    private var loadedDescriptor: AsrModelDescriptor? = null
    private var onlineRecognizer: OnlineRecognizer? = null
    private var offlineRecognizer: OfflineRecognizer? = null
    private var activeOnlineStream: OnlineStream? = null
    private var idleUnloadJob: Job? = null

    @Volatile
    private var sessionActive: Boolean = false

    val currentLoadedModelId: String?
        get() = loadedModelId

    fun setSessionActive(active: Boolean) {
        sessionActive = active
        if (active) {
            idleUnloadJob?.cancel()
            idleUnloadJob = null
        } else {
            loadedDescriptor?.let { scheduleIdleUnload(it) }
        }
    }

    suspend fun ensureModelLoaded(descriptor: AsrModelDescriptor): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (loadedModelId == descriptor.id && (onlineRecognizer != null || offlineRecognizer != null)) {
                    scheduleIdleUnload(descriptor)
                    return@withLock Result.success(Unit)
                }

                releaseLocked()

                val modelRoot = File(File(context.filesDir, "asr_models"), descriptor.id)
                if (!modelRoot.exists()) {
                    return@withLock Result.failure(IllegalStateException("Model not downloaded: ${descriptor.displayName}"))
                }

                runCatching {
                    val threads = chooseThreadCount(descriptor)
                    when (descriptor.recognizerType) {
                        AsrRecognizerType.ONLINE_TRANSDUCER -> {
                            val encoder = findModelFile(modelRoot, "encoder", preferInt8 = true)
                            val decoder = findModelFile(modelRoot, "decoder", preferInt8 = true)
                            val joiner = findModelFile(modelRoot, "joiner", preferInt8 = true)
                            val tokens = findTokensFile(modelRoot)
                            val config = OnlineRecognizerConfig(
                                featConfig = FeatureConfig(sampleRate = 16_000, featureDim = 80),
                                modelConfig = OnlineModelConfig(
                                    transducer = OnlineTransducerModelConfig(
                                        encoder = encoder,
                                        decoder = decoder,
                                        joiner = joiner,
                                    ),
                                    tokens = tokens,
                                    numThreads = threads,
                                    provider = "cpu",
                                    debug = false,
                                ),
                                enableEndpoint = true,
                                decodingMethod = "greedy_search",
                            )
                            onlineRecognizer = OnlineRecognizer(assetManager = null, config = config)
                        }

                        AsrRecognizerType.OFFLINE_MOONSHINE_V2 -> {
                            val encoder = findMoonshineFile(modelRoot, isEncoder = true)
                            val mergedDecoder = findMoonshineFile(modelRoot, isEncoder = false)
                            val tokens = findTokensFile(modelRoot)
                            val config = OfflineRecognizerConfig(
                                featConfig = FeatureConfig(sampleRate = 16_000, featureDim = 80),
                                modelConfig = OfflineModelConfig(
                                    moonshine = OfflineMoonshineModelConfig(
                                        encoder = encoder,
                                        mergedDecoder = mergedDecoder,
                                    ),
                                    tokens = tokens,
                                    numThreads = threads,
                                    provider = "cpu",
                                    debug = false,
                                ),
                                decodingMethod = "greedy_search",
                            )
                            offlineRecognizer = OfflineRecognizer(assetManager = null, config = config)
                        }

                        AsrRecognizerType.OFFLINE_WHISPER -> {
                            val encoder = findModelFile(modelRoot, "encoder", preferInt8 = true)
                            val decoder = findModelFile(modelRoot, "decoder", preferInt8 = true)
                            val tokens = findTokensFile(modelRoot)
                            val config = OfflineRecognizerConfig(
                                featConfig = FeatureConfig(sampleRate = 16_000, featureDim = 80),
                                modelConfig = OfflineModelConfig(
                                    whisper = OfflineWhisperModelConfig(
                                        encoder = encoder,
                                        decoder = decoder,
                                        language = "en",
                                        task = "transcribe",
                                    ),
                                    tokens = tokens,
                                    numThreads = threads,
                                    provider = "cpu",
                                    debug = false,
                                ),
                                decodingMethod = "greedy_search",
                            )
                            offlineRecognizer = OfflineRecognizer(assetManager = null, config = config)
                        }

                        AsrRecognizerType.OFFLINE_NEMO_TRANSDUCER -> {
                            val encoder = findModelFile(modelRoot, "encoder", preferInt8 = true)
                            val decoder = findModelFile(modelRoot, "decoder", preferInt8 = true)
                            val joiner = findModelFile(modelRoot, "joiner", preferInt8 = true)
                            val tokens = findTokensFile(modelRoot)
                            val config = OfflineRecognizerConfig(
                                featConfig = FeatureConfig(sampleRate = 16_000, featureDim = 80),
                                modelConfig = OfflineModelConfig(
                                    transducer = OfflineTransducerModelConfig(
                                        encoder = encoder,
                                        decoder = decoder,
                                        joiner = joiner,
                                    ),
                                    tokens = tokens,
                                    modelType = "nemo_transducer",
                                    numThreads = threads,
                                    provider = "cpu",
                                    debug = false,
                                ),
                                decodingMethod = "greedy_search",
                            )
                            offlineRecognizer = OfflineRecognizer(assetManager = null, config = config)
                        }

                        AsrRecognizerType.OFFLINE_NEMO_CTC -> {
                            val model = findModelFile(modelRoot, "model", preferInt8 = true)
                            val tokens = findTokensFile(modelRoot)
                            val config = OfflineRecognizerConfig(
                                featConfig = FeatureConfig(sampleRate = 16_000, featureDim = 80),
                                modelConfig = OfflineModelConfig(
                                    nemo = OfflineNemoEncDecCtcModelConfig(model = model),
                                    tokens = tokens,
                                    numThreads = threads,
                                    provider = "cpu",
                                    debug = false,
                                ),
                                decodingMethod = "greedy_search",
                            )
                            offlineRecognizer = OfflineRecognizer(assetManager = null, config = config)
                        }
                    }
                    loadedModelId = descriptor.id
                    loadedDescriptor = descriptor
                    scheduleIdleUnload(descriptor)
                }
            }
        }

    suspend fun startOnlineStream(): Boolean = mutex.withLock {
        val recognizer = onlineRecognizer ?: return@withLock false
        runCatching { activeOnlineStream?.release() }
        activeOnlineStream = recognizer.createStream("")
        true
    }

    suspend fun feedOnlineSamples(samples: FloatArray): String = withContext(Dispatchers.Default) {
        mutex.withLock {
            val recognizer = onlineRecognizer ?: return@withLock ""
            val stream = activeOnlineStream ?: return@withLock ""
            stream.acceptWaveform(samples, AudioRecorderController.SAMPLE_RATE)
            while (recognizer.isReady(stream)) {
                recognizer.decode(stream)
            }
            recognizer.getResult(stream).text.trim()
        }
    }

    suspend fun finishOnlineStream(): TranscriptionResult = withContext(Dispatchers.Default) {
        mutex.withLock {
            val startNs = System.nanoTime()
            val recognizer = onlineRecognizer
            val stream = activeOnlineStream
            val text = if (recognizer != null && stream != null) {
                stream.inputFinished()
                while (recognizer.isReady(stream)) {
                    recognizer.decode(stream)
                }
                val res = recognizer.getResult(stream).text.trim()
                runCatching { stream.release() }
                activeOnlineStream = null
                res
            } else {
                ""
            }
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            loadedDescriptor?.let { scheduleIdleUnload(it) }
            TranscriptionResult(text = text, inferenceMs = elapsedMs, modelId = loadedModelId.orEmpty())
        }
    }

    suspend fun transcribeOffline(samples: FloatArray): TranscriptionResult = withContext(Dispatchers.Default) {
        mutex.withLock {
            val recognizer = offlineRecognizer
                ?: return@withLock TranscriptionResult("", 0L, loadedModelId.orEmpty())
            if (samples.isEmpty()) {
                return@withLock TranscriptionResult("", 0L, loadedModelId.orEmpty())
            }
            val startNs = System.nanoTime()
            val stream = recognizer.createStream()
            val text = try {
                stream.acceptWaveform(samples, AudioRecorderController.SAMPLE_RATE)
                recognizer.decode(stream)
                recognizer.getResult(stream).text.trim()
            } finally {
                runCatching { stream.release() }
            }
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            loadedDescriptor?.let { scheduleIdleUnload(it) }
            TranscriptionResult(text = text, inferenceMs = elapsedMs, modelId = loadedModelId.orEmpty())
        }
    }

    suspend fun unloadModel() {
        mutex.withLock { releaseLocked() }
    }

    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        if (sessionActive) return
        val isSevere = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        if (!isSevere) return
        lifecycleScope.launch {
            mutex.withLock {
                if (!sessionActive) releaseLocked()
            }
        }
    }

    private fun scheduleIdleUnload(descriptor: AsrModelDescriptor) {
        idleUnloadJob?.cancel()
        idleUnloadJob = null
        if (sessionActive) return
        val timeoutMs = if (descriptor.requiresHighRam) 45_000L else 180_000L
        idleUnloadJob = lifecycleScope.launch {
            delay(timeoutMs)
            mutex.withLock {
                if (!sessionActive) releaseLocked()
            }
        }
    }

    private fun releaseLocked() {
        idleUnloadJob?.cancel()
        idleUnloadJob = null
        runCatching { activeOnlineStream?.release() }
        activeOnlineStream = null
        runCatching { onlineRecognizer?.release() }
        onlineRecognizer = null
        runCatching { offlineRecognizer?.release() }
        offlineRecognizer = null
        loadedModelId = null
        loadedDescriptor = null
    }

    private fun chooseThreadCount(descriptor: AsrModelDescriptor): Int {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        return when {
            descriptor.requiresHighRam -> (cores / 2).coerceIn(2, 4)
            else -> 2.coerceAtMost(cores)
        }
    }

    private fun findModelFile(root: File, roleKeyword: String, preferInt8: Boolean): String {
        val candidates = root.walkTopDown()
            .filter { it.isFile && it.name.endsWith(".onnx") && it.name.contains(roleKeyword, ignoreCase = true) }
            .toList()
        require(candidates.isNotEmpty()) { "Missing $roleKeyword .onnx file in ${root.name}" }
        val chosen = if (preferInt8) {
            candidates.firstOrNull { it.name.contains("int8", ignoreCase = true) } ?: candidates.first()
        } else {
            candidates.first()
        }
        return chosen.absolutePath
    }

    private fun findMoonshineFile(root: File, isEncoder: Boolean): String {
        val candidates = root.walkTopDown()
            .filter {
                it.isFile && (it.name.endsWith(".ort") || it.name.endsWith(".onnx"))
            }
            .toList()
        val chosen = if (isEncoder) {
            candidates.firstOrNull { it.name.contains("encoder", ignoreCase = true) }
        } else {
            candidates.firstOrNull { it.name.contains("merged", ignoreCase = true) }
                ?: candidates.firstOrNull { it.name.contains("decoder", ignoreCase = true) }
        }
        requireNotNull(chosen) {
            "Missing Moonshine ${if (isEncoder) "encoder" else "merged decoder"} file in ${root.name}"
        }
        return chosen.absolutePath
    }

    private fun findTokensFile(root: File): String {
        val tokens = root.walkTopDown()
            .firstOrNull { it.isFile && it.name.endsWith("tokens.txt") }
        requireNotNull(tokens) { "Missing tokens.txt in ${root.name}" }
        return tokens.absolutePath
    }
}
