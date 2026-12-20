package io.github.aayushvaishnav.lowkey.asr

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import io.github.aayushvaishnav.lowkey.core.prefs.UserPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class VoiceSessionStatus {
    IDLE,
    LOADING_MODEL,
    LISTENING,
    TRANSCRIBING,
    ERROR,
}

data class VoiceSessionState(
    val status: VoiceSessionStatus = VoiceSessionStatus.IDLE,
    val activeModelId: String = "",
    val liveTranscript: String = "",
    val finalTranscript: String = "",
    val amplitude: Float = 0f,
    val isSpeechDetected: Boolean = false,
    val silenceProgress: Float = 0f, // 0..1 countdown toward VAD auto-stop
    val elapsedMs: Long = 0L,
    val lastInferenceMs: Long = 0L,
    val errorMessage: String? = null,
)

/**
 * Coordinates 16kHz PCM audio recording, Silero VAD segmentation/auto-stop,
 * and sherpa-onnx streaming / offline inference for both the IME Voice Overlay
 * and the Companion App Voice AI Hub test bench.
 */
class VoiceSessionController(
    private val context: Context,
    private val asrEngine: SherpaAsrEngine,
) {
    private val recorder = AudioRecorderController()
    private val vad = SileroVadController(context)
    private val chimeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(VoiceSessionState())
    val state: StateFlow<VoiceSessionState> = _state.asStateFlow()

    private val bufferLock = Any()
    private val offlinePcmBuffer = ArrayList<Float>(16_000 * 10)
    private val offlineSegmentTranscripts = mutableListOf<String>()

    private val sessionIdGen = AtomicLong(0L)
    private val isFinalizing = AtomicBoolean(false)

    @Volatile
    private var activeSessionId: Long = 0L

    private var sessionScope: CoroutineScope? = null
    private var sessionJob: Job? = null
    private var audioConsumerJob: Job? = null
    private var monitorJob: Job? = null
    private var finalizeJob: Job? = null
    private var audioChannel: Channel<FloatArray>? = null

    private var activeDescriptor: AsrModelDescriptor? = null
    private var activePrefs: UserPreferences = UserPreferences.DEFAULT
    private var sessionStartMs: Long = 0L
    private var onFinalCallback: ((transcript: String, modelId: String, durationMs: Long, inferenceMs: Long) -> Unit)? = null

    fun startSession(
        scope: CoroutineScope,
        descriptor: AsrModelDescriptor,
        prefs: UserPreferences,
        onFinal: (transcript: String, modelId: String, durationMs: Long, inferenceMs: Long) -> Unit,
    ) {
        stopAndCancel()

        val mySessionId = sessionIdGen.incrementAndGet()
        activeSessionId = mySessionId
        isFinalizing.set(false)

        sessionScope = scope
        activeDescriptor = descriptor
        activePrefs = prefs
        onFinalCallback = onFinal
        synchronized(bufferLock) {
            offlinePcmBuffer.clear()
            offlineSegmentTranscripts.clear()
        }

        asrEngine.setSessionActive(true)
        _state.value = VoiceSessionState(
            status = VoiceSessionStatus.LOADING_MODEL,
            activeModelId = descriptor.id,
        )

        val channel = Channel<FloatArray>(capacity = Channel.UNLIMITED)
        audioChannel = channel

        sessionJob = scope.launch {
            try {
                val loaded = asrEngine.ensureModelLoaded(descriptor)
                if (activeSessionId != mySessionId || !isActive) return@launch
                if (loaded.isFailure) {
                    asrEngine.setSessionActive(false)
                    _state.value = _state.value.copy(
                        status = VoiceSessionStatus.ERROR,
                        errorMessage = loaded.exceptionOrNull()?.message ?: "Could not load voice model",
                    )
                    return@launch
                }

                if (descriptor.mode == AsrMode.STREAMING) {
                    asrEngine.startOnlineStream()
                }
                if (activeSessionId != mySessionId || !isActive) return@launch

                vad.init(
                    minSilenceDurationSec = (prefs.vadSilenceTimeoutSec * 0.45f).coerceIn(0.35f, 1.5f),
                    maxSpeechDurationSec = if (descriptor.recognizerType == AsrRecognizerType.OFFLINE_WHISPER) 26f else 28f,
                )

                if (prefs.voiceAudioChime) playChime(start = true)

                sessionStartMs = System.currentTimeMillis()
                _state.value = _state.value.copy(status = VoiceSessionStatus.LISTENING, errorMessage = null)

                // Single serialized consumer guarantees FIFO sample order & thread-safe VAD/ASR calls
                audioConsumerJob = scope.launch(Dispatchers.Default) {
                    for (chunk in channel) {
                        if (activeSessionId != mySessionId || !isActive) break
                        processAudioChunk(mySessionId, descriptor, prefs, chunk)
                    }
                }

                val started = recorder.start(
                    scope = scope,
                    onSamples = { chunk ->
                        if (activeSessionId == mySessionId) {
                            channel.trySend(chunk)
                        }
                    },
                    onError = { err ->
                        if (activeSessionId == mySessionId) {
                            channel.close()
                            asrEngine.setSessionActive(false)
                            _state.value = _state.value.copy(
                                status = VoiceSessionStatus.ERROR,
                                errorMessage = err,
                                amplitude = 0f,
                            )
                        }
                    },
                )
                if (!started) {
                    channel.close()
                    asrEngine.setSessionActive(false)
                    return@launch
                }

                monitorJob = scope.launch(Dispatchers.Default) {
                    while (isActive && activeSessionId == mySessionId && recorder.isRecording.value) {
                        val elapsed = System.currentTimeMillis() - sessionStartMs
                        val silSec = vad.silenceDurationSec.value
                        val progress = if (prefs.vadAutoStop && prefs.vadSilenceTimeoutSec > 0f) {
                            (silSec / prefs.vadSilenceTimeoutSec).coerceIn(0f, 1f)
                        } else 0f

                        _state.value = _state.value.copy(
                            amplitude = recorder.rmsAmplitude.value,
                            isSpeechDetected = vad.isSpeechDetected.value,
                            silenceProgress = progress,
                            elapsedMs = elapsed,
                        )

                        if (prefs.vadAutoStop && vad.shouldAutoStop(prefs.vadSilenceTimeoutSec)) {
                            stopAndTranscribe()
                            break
                        }
                        delay(33L)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (activeSessionId == mySessionId) {
                    asrEngine.setSessionActive(false)
                    _state.value = _state.value.copy(
                        status = VoiceSessionStatus.ERROR,
                        errorMessage = e.message ?: "Voice session failed",
                    )
                }
            }
        }
    }

    private suspend fun processAudioChunk(
        sessionId: Long,
        descriptor: AsrModelDescriptor,
        prefs: UserPreferences,
        chunk: FloatArray,
    ) {
        val completedVadSegments = vad.acceptSamples(chunk)

        if (descriptor.mode == AsrMode.STREAMING) {
            val partial = asrEngine.feedOnlineSamples(chunk)
            if (activeSessionId == sessionId && partial.isNotEmpty()) {
                _state.value = _state.value.copy(liveTranscript = formatTranscript(partial, prefs))
            }
        } else {
            synchronized(bufferLock) {
                for (s in chunk) offlinePcmBuffer.add(s)
            }
            // Decode completed VAD segments incrementally for long dictation (e.g., Whisper 30s window)
            if (completedVadSegments.isNotEmpty()) {
                for (seg in completedVadSegments) {
                    if (activeSessionId != sessionId) return
                    val res = asrEngine.transcribeOffline(seg)
                    if (activeSessionId != sessionId) return
                    if (res.text.isNotBlank()) {
                        val combinedRaw = synchronized(bufferLock) {
                            offlineSegmentTranscripts.add(res.text.trim())
                            offlineSegmentTranscripts.joinToString(" ")
                        }
                        _state.value = _state.value.copy(
                            liveTranscript = formatTranscript(combinedRaw, prefs),
                            lastInferenceMs = res.inferenceMs,
                        )
                    }
                }
                synchronized(bufferLock) { offlinePcmBuffer.clear() }
            }
        }
    }

    fun stopAndTranscribe() {
        val descriptor = activeDescriptor ?: return
        val scope = sessionScope ?: return
        val prefs = activePrefs
        val mySessionId = activeSessionId

        if (_state.value.status != VoiceSessionStatus.LISTENING) return
        if (!isFinalizing.compareAndSet(false, true)) return

        monitorJob?.cancel()
        monitorJob = null
        recorder.stop()
        audioChannel?.close()
        if (prefs.voiceAudioChime) playChime(start = false)

        val totalDurationMs = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
        _state.value = _state.value.copy(status = VoiceSessionStatus.TRANSCRIBING, amplitude = 0f)

        val consumerToAwait = audioConsumerJob
        finalizeJob = scope.launch(Dispatchers.Default) {
            try {
                // Drain all queued audio chunks & in-flight VAD segment decodes before finalizing
                consumerToAwait?.join()
                if (activeSessionId != mySessionId || !isActive) return@launch

                val result = if (descriptor.mode == AsrMode.STREAMING) {
                    asrEngine.finishOnlineStream()
                } else {
                    val trailingSegments = vad.flushAndDrain()
                    var totalInfMs = 0L
                    if (trailingSegments.isNotEmpty()) {
                        for (seg in trailingSegments) {
                            if (activeSessionId != mySessionId || !isActive) return@launch
                            val segRes = asrEngine.transcribeOffline(seg)
                            totalInfMs += segRes.inferenceMs
                            if (segRes.text.isNotBlank()) {
                                synchronized(bufferLock) {
                                    offlineSegmentTranscripts.add(segRes.text.trim())
                                }
                            }
                        }
                    } else {
                        val hasExistingSegments = synchronized(bufferLock) { offlineSegmentTranscripts.isNotEmpty() }
                        if (!hasExistingSegments) {
                            val pcm = synchronized(bufferLock) {
                                val arr = FloatArray(offlinePcmBuffer.size) { offlinePcmBuffer[it] }
                                offlinePcmBuffer.clear()
                                arr
                            }
                            if (pcm.isNotEmpty()) {
                                val fullRes = asrEngine.transcribeOffline(pcm)
                                totalInfMs += fullRes.inferenceMs
                                if (fullRes.text.isNotBlank()) {
                                    synchronized(bufferLock) {
                                        offlineSegmentTranscripts.add(fullRes.text.trim())
                                    }
                                }
                            }
                        }
                    }
                    val joined = synchronized(bufferLock) { offlineSegmentTranscripts.joinToString(" ") }
                    TranscriptionResult(
                        text = joined,
                        inferenceMs = totalInfMs,
                        modelId = descriptor.id,
                    )
                }

                vad.reset()
                asrEngine.setSessionActive(false)
                if (activeSessionId != mySessionId || !isActive) return@launch

                val formatted = formatTranscript(result.text, prefs)
                _state.value = _state.value.copy(
                    status = VoiceSessionStatus.IDLE,
                    liveTranscript = formatted,
                    finalTranscript = formatted,
                    lastInferenceMs = result.inferenceMs,
                    elapsedMs = totalDurationMs,
                )
                if (formatted.isNotBlank()) {
                    val callback = onFinalCallback
                    if (callback != null) {
                        withContext(Dispatchers.Main) {
                            if (activeSessionId == mySessionId) {
                                callback.invoke(formatted, descriptor.id, totalDurationMs, result.inferenceMs)
                            }
                        }
                    }
                }
            } finally {
                if (activeSessionId == mySessionId) {
                    asrEngine.setSessionActive(false)
                }
                isFinalizing.set(false)
            }
        }
    }

    fun stopAndCancel() {
        activeSessionId = sessionIdGen.incrementAndGet()
        isFinalizing.set(false)
        sessionJob?.cancel()
        sessionJob = null
        monitorJob?.cancel()
        monitorJob = null
        finalizeJob?.cancel()
        finalizeJob = null
        audioChannel?.close()
        audioChannel = null
        audioConsumerJob?.cancel()
        audioConsumerJob = null
        recorder.stop()
        vad.reset()
        asrEngine.setSessionActive(false)
        synchronized(bufferLock) {
            offlinePcmBuffer.clear()
            offlineSegmentTranscripts.clear()
        }
        _state.value = VoiceSessionState(activeModelId = activeDescriptor?.id.orEmpty())
    }

    fun clearTranscript() {
        _state.value = _state.value.copy(liveTranscript = "", finalTranscript = "")
    }

    fun release() {
        stopAndCancel()
        vad.release()
    }

    private fun formatTranscript(raw: String, prefs: UserPreferences): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return ""
        return if (prefs.voiceAutoCaps) {
            cleaned.replaceFirstChar { it.uppercase() }
        } else {
            cleaned
        }
    }

    private fun playChime(start: Boolean) {
        chimeScope.launch {
            var tg: ToneGenerator? = null
            try {
                tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 45)
                tg.startTone(
                    if (start) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_ACK,
                    90,
                )
                delay(130L)
            } catch (_: Exception) {
                // Ignore audio tone failure on restricted devices
            } finally {
                runCatching { tg?.release() }
            }
        }
    }
}
