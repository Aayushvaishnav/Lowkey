package io.github.aayushvaishnav.lowkey.asr

import android.content.Context
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Wraps bundled `assets/vad/silero_vad.int8.onnx` (<1 MB) for:
 * 1. Live speech-detected state & silence countdown for auto-stop
 * 2. VAD-segmented speech chunks (needed for Whisper's 30 s window and offline models)
 */
class SileroVadController(private val context: Context) {

    private var vad: Vad? = null

    private val _isSpeechDetected = MutableStateFlow(false)
    val isSpeechDetected: StateFlow<Boolean> = _isSpeechDetected.asStateFlow()

    private val _silenceDurationSec = MutableStateFlow(0f)
    val silenceDurationSec: StateFlow<Float> = _silenceDurationSec.asStateFlow()

    private var hasHeardSpeech = false
    private var silenceSamples = 0L

    @Synchronized
    fun init(minSilenceDurationSec: Float = 0.6f, maxSpeechDurationSec: Float = 25f) {
        release()
        val sileroConfig = SileroVadModelConfig(
            model = ASSET_VAD_PATH,
            threshold = 0.45f,
            minSilenceDuration = minSilenceDurationSec.coerceIn(0.25f, 3.0f),
            minSpeechDuration = 0.2f,
            windowSize = 512,
            maxSpeechDuration = maxSpeechDurationSec.coerceIn(5f, 29f),
        )
        val vadConfig = VadModelConfig(
            sileroVadModelConfig = sileroConfig,
            sampleRate = AudioRecorderController.SAMPLE_RATE,
            numThreads = 1,
            provider = "cpu",
            debug = false,
        )
        vad = runCatching { Vad(context.assets, vadConfig) }.getOrNull()
        hasHeardSpeech = false
        silenceSamples = 0L
        _isSpeechDetected.value = false
        _silenceDurationSec.value = 0f
    }

    @Synchronized
    fun acceptSamples(samples: FloatArray): List<FloatArray> {
        val instance = vad ?: return emptyList()
        instance.acceptWaveform(samples)
        val speaking = instance.isSpeechDetected()
        _isSpeechDetected.value = speaking
        if (speaking) {
            hasHeardSpeech = true
            silenceSamples = 0L
            _silenceDurationSec.value = 0f
        } else if (hasHeardSpeech) {
            silenceSamples += samples.size
            _silenceDurationSec.value = silenceSamples.toFloat() / AudioRecorderController.SAMPLE_RATE
        }

        val segments = mutableListOf<FloatArray>()
        while (!instance.empty()) {
            val seg = instance.front()
            if (seg.samples.isNotEmpty()) {
                segments.add(seg.samples)
            }
            instance.pop()
        }
        return segments
    }

    @Synchronized
    fun flushAndDrain(): List<FloatArray> {
        val instance = vad ?: return emptyList()
        instance.flush()
        val segments = mutableListOf<FloatArray>()
        while (!instance.empty()) {
            val seg = instance.front()
            if (seg.samples.isNotEmpty()) {
                segments.add(seg.samples)
            }
            instance.pop()
        }
        return segments
    }

    fun shouldAutoStop(timeoutSec: Float): Boolean =
        hasHeardSpeech && _silenceDurationSec.value >= timeoutSec

    @Synchronized
    fun reset() {
        vad?.reset()
        hasHeardSpeech = false
        silenceSamples = 0L
        _isSpeechDetected.value = false
        _silenceDurationSec.value = 0f
    }

    @Synchronized
    fun release() {
        runCatching { vad?.release() }
        vad = null
        hasHeardSpeech = false
        silenceSamples = 0L
        _isSpeechDetected.value = false
        _silenceDurationSec.value = 0f
    }

    companion object {
        const val ASSET_VAD_PATH = "vad/silero_vad.int8.onnx"
    }
}
