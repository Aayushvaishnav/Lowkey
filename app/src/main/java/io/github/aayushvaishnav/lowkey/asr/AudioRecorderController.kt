package io.github.aayushvaishnav.lowkey.asr

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * Captures 16 kHz, 16-bit mono PCM audio on a dedicated IO coroutine and emits:
 * - Normalized [-1f, 1f] float sample chunks to the consumer
 * - Real-time RMS amplitude [0f, 1f] for 60fps voice visualizers
 */
class AudioRecorderController {

    private val lock = Any()

    private val _rmsAmplitude = MutableStateFlow(0f)
    val rmsAmplitude: StateFlow<Float> = _rmsAmplitude.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private var recordJob: Job? = null
    private var activeRecorder: AudioRecord? = null
    private var activeStopFlag: AtomicBoolean? = null

    @SuppressLint("MissingPermission")
    fun start(
        scope: CoroutineScope,
        onSamples: (FloatArray) -> Unit,
        onError: (String) -> Unit = {},
    ): Boolean {
        synchronized(lock) {
            if (_isRecording.value) return true
        }

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            onError("AudioRecord not supported on this device")
            return false
        }

        val bufferBytes = maxOf(minBuf * 2, CHUNK_SAMPLES * 2 * 4)
        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
        }.getOrElse {
            onError(it.message ?: "Failed to initialize microphone")
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            onError("Microphone failed to initialize")
            return false
        }

        val sessionStopped = AtomicBoolean(false)
        val job = scope.launch(Dispatchers.IO) {
            val shortBuf = ShortArray(CHUNK_SAMPLES)
            try {
                recorder.startRecording()
                while (isActive && !sessionStopped.get()) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read > 0) {
                        val floats = FloatArray(read)
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val v = shortBuf[i] / 32768.0f
                            floats[i] = v
                            sumSq += (v * v)
                        }
                        val rms = sqrt(sumSq / read).toFloat()
                        val boosted = (rms * 4.5f).coerceIn(0f, 1f)
                        _rmsAmplitude.value = _rmsAmplitude.value * 0.35f + boosted * 0.65f
                        onSamples(floats)
                    } else if (read < 0) {
                        if (!sessionStopped.get()) {
                            onError("Microphone interrupted (code $read)")
                        }
                        break
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (!sessionStopped.get()) {
                    onError(e.message ?: "Audio capture interrupted")
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                synchronized(lock) {
                    if (activeRecorder === recorder) {
                        activeRecorder = null
                        activeStopFlag = null
                        recordJob = null
                        _isRecording.value = false
                        _rmsAmplitude.value = 0f
                    }
                }
            }
        }

        synchronized(lock) {
            activeRecorder = recorder
            activeStopFlag = sessionStopped
            recordJob = job
            _isRecording.value = true
        }
        return true
    }

    fun stop() {
        val toStop: AudioRecord?
        val jobToCancel: Job?
        synchronized(lock) {
            activeStopFlag?.set(true)
            activeStopFlag = null
            toStop = activeRecorder
            activeRecorder = null
            jobToCancel = recordJob
            recordJob = null
            _isRecording.value = false
            _rmsAmplitude.value = 0f
        }
        // Only call stop() here to unblock read(); the IO coroutine exclusively calls release() in finally.
        runCatching { toStop?.stop() }
        jobToCancel?.cancel()
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        const val CHUNK_SAMPLES = 512 // 32 ms frames — matches Silero VAD window size cleanly!
    }
}
