package io.github.aayushvaishnav.lowkey.asr.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.aayushvaishnav.lowkey.asr.ArchiveExtractor
import io.github.aayushvaishnav.lowkey.asr.AsrModelCatalog
import io.github.aayushvaishnav.lowkey.asr.AsrModelDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

enum class ModelDownloadPhase {
    IDLE,
    QUEUED,
    DOWNLOADING,
    VERIFYING,
    EXTRACTING,
    READY,
    FAILED,
}

data class ModelDownloadStatus(
    val modelId: String,
    val phase: ModelDownloadPhase = ModelDownloadPhase.IDLE,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val errorMessage: String? = null,
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

/**
 * The ONLY networking code in the entire Lowkey application.
 * Streams user-selected sherpa-onnx model archives from GitHub Releases via WorkManager + OkHttp,
 * verifies exact byte size + pinned SHA-256, safely extracts tar.bz2, prunes fp32/test files,
 * and manages local model storage under filesDir/asr_models/.
 */
class ModelDownloadManager(private val context: Context) {

    private val workManager = WorkManager.getInstance(context)

    private val _downloadedIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadedIds: StateFlow<Set<String>> = _downloadedIds.asStateFlow()

    init {
        refreshDownloadedModels()
    }

    fun modelsRootDir(): File = File(context.filesDir, "asr_models").apply { mkdirs() }

    fun modelDir(modelId: String): File = File(modelsRootDir(), modelId)

    fun isModelReady(modelId: String): Boolean =
        File(modelDir(modelId), READY_MARKER).exists()

    fun refreshDownloadedModels(): Set<String> {
        val ready = AsrModelCatalog.MODELS
            .filter { isModelReady(it.id) }
            .map { it.id }
            .toSet()
        _downloadedIds.value = ready
        return ready
    }

    fun getModelDiskUsageBytes(modelId: String): Long {
        val dir = modelDir(modelId)
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun getTotalStorageUsedBytes(): Long =
        modelsRootDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun getAvailableDiskBytes(): Long = runCatching {
        StatFs(modelsRootDir().absolutePath).availableBytes
    }.getOrDefault(Long.MAX_VALUE)

    fun enqueueDownload(modelId: String) {
        val input = Data.Builder()
            .putString(ModelDownloadWorker.KEY_MODEL_ID, modelId)
            .build()
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setInputData(input)
            .addTag(WORK_TAG)
            .addTag(workTagFor(modelId))
            .build()
        workManager.enqueueUniqueWork(
            uniqueWorkName(modelId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancelDownload(modelId: String) {
        workManager.cancelUniqueWork(uniqueWorkName(modelId))
        File(modelsRootDir(), "$modelId.tar.bz2.part").delete()
        File(modelsRootDir(), "$modelId.staging").deleteRecursively()
    }

    suspend fun deleteModel(modelId: String) = withContext(Dispatchers.IO) {
        cancelDownload(modelId)
        modelDir(modelId).deleteRecursively()
        File(modelsRootDir(), "$modelId.tar.bz2.part").delete()
        File(modelsRootDir(), "$modelId.staging").deleteRecursively()
        refreshDownloadedModels()
    }

    fun observeDownloadStatuses(): Flow<Map<String, ModelDownloadStatus>> =
        workManager.getWorkInfosByTagFlow(WORK_TAG).map { infos ->
            val result = mutableMapOf<String, ModelDownloadStatus>()
            for (info in infos) {
                val modelId = info.tags.firstOrNull { it.startsWith(MODEL_TAG_PREFIX) }
                    ?.removePrefix(MODEL_TAG_PREFIX) ?: continue
                val p = info.progress
                val out = info.outputData
                val status = when (info.state) {
                    WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> ModelDownloadStatus(
                        modelId = modelId,
                        phase = ModelDownloadPhase.QUEUED,
                    )
                    WorkInfo.State.RUNNING -> {
                        val phaseName = p.getString(ModelDownloadWorker.KEY_PHASE)
                            ?: ModelDownloadPhase.DOWNLOADING.name
                        val phase = runCatching { ModelDownloadPhase.valueOf(phaseName) }
                            .getOrDefault(ModelDownloadPhase.DOWNLOADING)
                        ModelDownloadStatus(
                            modelId = modelId,
                            phase = phase,
                            bytesDownloaded = p.getLong(ModelDownloadWorker.KEY_BYTES_DOWNLOADED, 0L),
                            totalBytes = p.getLong(ModelDownloadWorker.KEY_TOTAL_BYTES, 0L),
                            speedBytesPerSec = p.getLong(ModelDownloadWorker.KEY_SPEED_BPS, 0L),
                        )
                    }
                    WorkInfo.State.SUCCEEDED -> {
                        refreshDownloadedModels()
                        ModelDownloadStatus(modelId = modelId, phase = ModelDownloadPhase.READY)
                    }
                    WorkInfo.State.FAILED -> ModelDownloadStatus(
                        modelId = modelId,
                        phase = ModelDownloadPhase.FAILED,
                        errorMessage = out.getString(ModelDownloadWorker.KEY_ERROR) ?: "Download failed",
                    )
                    WorkInfo.State.CANCELLED -> ModelDownloadStatus(
                        modelId = modelId,
                        phase = ModelDownloadPhase.IDLE,
                    )
                }
                result[modelId] = status
            }
            result
        }

    companion object {
        const val READY_MARKER = ".ready"
        const val WORK_TAG = "lowkey_asr_download"
        private const val MODEL_TAG_PREFIX = "model:"

        fun workTagFor(modelId: String) = "$MODEL_TAG_PREFIX$modelId"
        fun uniqueWorkName(modelId: String) = "lowkey_download_$modelId"
    }
}

class ModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val modelId = inputData.getString(KEY_MODEL_ID) ?: return@withContext failure("Missing model id")
        val descriptor = AsrModelCatalog.byId(modelId) ?: return@withContext failure("Unknown model: $modelId")

        val modelsRoot = File(applicationContext.filesDir, "asr_models").apply { mkdirs() }
        val partFile = File(modelsRoot, "${descriptor.id}.tar.bz2.part")
        val stagingDir = File(modelsRoot, "${descriptor.id}.staging")
        val targetDir = File(modelsRoot, descriptor.id)

        // Check free space before downloading (archive + pre-pruning peak extraction size + 32 MB buffer)
        val requiredBytes = descriptor.downloadBytes + descriptor.estimatedPeakExtractBytes + 32_000_000L
        val availableBytes = runCatching { StatFs(modelsRoot.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
        if (availableBytes < requiredBytes) {
            val needMb = requiredBytes / 1_000_000L
            val availMb = availableBytes / 1_000_000L
            return@withContext failure("Insufficient storage: need ~${needMb} MB, only ${availMb} MB free")
        }

        ensureNotificationChannel()

        try {
            trySetForeground(createForegroundInfo(descriptor, 0, "Starting download..."))
            downloadWithResume(descriptor, partFile)
            if (isStopped) throw InterruptedException("Download cancelled")

            updateProgress(descriptor.id, ModelDownloadPhase.VERIFYING, descriptor.downloadBytes, descriptor.downloadBytes, 0L)
            trySetForeground(createForegroundInfo(descriptor, 100, "Verifying SHA-256 integrity..."))
            ArchiveExtractor.verifyArchiveIntegrity(
                file = partFile,
                expectedBytes = descriptor.downloadBytes,
                expectedSha256 = descriptor.sha256,
            )
            if (isStopped) throw InterruptedException("Download cancelled")

            updateProgress(descriptor.id, ModelDownloadPhase.EXTRACTING, descriptor.downloadBytes, descriptor.downloadBytes, 0L)
            trySetForeground(createForegroundInfo(descriptor, 100, "Extracting local model..."))
            if (stagingDir.exists()) stagingDir.deleteRecursively()
            ArchiveExtractor.extractTarBz2(
                archiveFile = partFile,
                destDir = stagingDir,
                isCancelled = { isStopped },
                skipUnusedEntries = true,
            )
            if (isStopped) throw InterruptedException("Download cancelled")

            ArchiveExtractor.pruneUnusedFiles(stagingDir)
            File(stagingDir, ModelDownloadManager.READY_MARKER).writeText(
                "modelId=${descriptor.id}\nsha256=${descriptor.sha256}\ninstalledAt=${System.currentTimeMillis()}\n"
            )

            if (targetDir.exists()) targetDir.deleteRecursively()
            if (!stagingDir.renameTo(targetDir)) {
                stagingDir.copyRecursively(targetDir, overwrite = true)
                stagingDir.deleteRecursively()
            }
            partFile.delete()
            Result.success()
        } catch (se: SecurityException) {
            partFile.delete()
            stagingDir.deleteRecursively()
            targetDir.deleteRecursively()
            failure(se.message ?: "Integrity verification failed")
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            if (isStopped) {
                partFile.delete()
            }
            failure(e.message ?: "Download failed")
        }
    }

    private suspend fun trySetForeground(info: ForegroundInfo) {
        try {
            setForeground(info)
        } catch (_: IllegalStateException) {
            // Includes ForegroundServiceStartNotAllowedException on API 31+ when started/updated in background.
        } catch (_: SecurityException) {
            // Continue without foreground promotion if restricted by OS policy.
        }
    }

    private suspend fun downloadWithResume(descriptor: AsrModelDescriptor, partFile: File) {
        var existingLength = if (partFile.exists()) partFile.length() else 0L
        if (existingLength > descriptor.downloadBytes) {
            partFile.delete()
            existingLength = 0L
        }
        if (existingLength == descriptor.downloadBytes && descriptor.downloadBytes > 0L) {
            return
        }

        val reqBuilder = Request.Builder()
            .url(descriptor.downloadUrl)
            .header("User-Agent", "Lowkey-Android-IME/1.0")
        if (existingLength > 0L) {
            reqBuilder.header("Range", "bytes=$existingLength-")
        }

        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw IllegalStateException("HTTP ${response.code} downloading ${descriptor.displayName}")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            val isResumed = response.code == 206 && existingLength > 0L
            var downloaded = if (isResumed) existingLength else 0L
            val total = if (descriptor.downloadBytes > 0L) {
                descriptor.downloadBytes
            } else {
                downloaded + body.contentLength().coerceAtLeast(0L)
            }

            FileOutputStream(partFile, isResumed).use { fos ->
                val buffer = ByteArray(64 * 1024)
                val stream = body.byteStream()
                var lastReportTime = System.currentTimeMillis()
                var bytesSinceLastReport = 0L

                while (true) {
                    if (isStopped) throw InterruptedException("Download cancelled")
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    fos.write(buffer, 0, read)
                    downloaded += read
                    bytesSinceLastReport += read

                    val now = System.currentTimeMillis()
                    val elapsed = now - lastReportTime
                    if (elapsed >= 400L) {
                        val speed = (bytesSinceLastReport * 1000L) / elapsed.coerceAtLeast(1L)
                        updateProgress(descriptor.id, ModelDownloadPhase.DOWNLOADING, downloaded, total, speed)
                        val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                        val mbSec = speed / 1_000_000.0
                        trySetForeground(
                            createForegroundInfo(
                                descriptor,
                                pct,
                                String.format("%.1f / %.1f MB (%.1f MB/s)", downloaded / 1e6, total / 1e6, mbSec),
                            )
                        )
                        lastReportTime = now
                        bytesSinceLastReport = 0L
                    }
                }
            }
        }
    }

    private suspend fun updateProgress(
        modelId: String,
        phase: ModelDownloadPhase,
        downloaded: Long,
        total: Long,
        speedBps: Long,
    ) {
        setProgress(
            Data.Builder()
                .putString(KEY_MODEL_ID, modelId)
                .putString(KEY_PHASE, phase.name)
                .putLong(KEY_BYTES_DOWNLOADED, downloaded)
                .putLong(KEY_TOTAL_BYTES, total)
                .putLong(KEY_SPEED_BPS, speedBps)
                .build()
        )
    }

    private fun failure(message: String): Result =
        Result.failure(Data.Builder().putString(KEY_ERROR, message).build())

    private fun ensureNotificationChannel() {
        val nm = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Voice Model Downloads",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Shows progress while downloading local AI voice models"
                }
            )
        }
    }

    private fun createForegroundInfo(
        descriptor: AsrModelDescriptor,
        progressPercent: Int,
        subtitle: String,
    ): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading ${descriptor.displayName}")
            .setContentText(subtitle)
            .setProgress(100, progressPercent, progressPercent == 0)
            .setOngoing(true)
            .setSilent(true)
            .build()

        val notifId = NOTIF_ID_BASE + (descriptor.id.hashCode() and 0xFF)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notification)
        }
    }

    companion object {
        const val KEY_MODEL_ID = "model_id"
        const val KEY_PHASE = "phase"
        const val KEY_BYTES_DOWNLOADED = "bytes_downloaded"
        const val KEY_TOTAL_BYTES = "total_bytes"
        const val KEY_SPEED_BPS = "speed_bps"
        const val KEY_ERROR = "error"
        private const val CHANNEL_ID = "lowkey_model_downloads"
        private const val NOTIF_ID_BASE = 4100
    }
}
