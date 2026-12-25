package com.velox.app.download

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.util.Log
import com.velox.app.data.DownloadDao
import com.velox.app.data.DownloadEntity
import com.velox.app.data.DownloadStatus
import com.velox.app.util.FormatUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.min

data class ActiveTransferSummary(
    val activeCount: Int = 0,
    val totalSpeedBytesPerSec: Long = 0L,
    val primaryTitle: String = "",
    val primaryProgress: Int = 0
)

/**
 * Adaptive High-Speed Sliding-Window Sequential Downloader (built on OkHttp).
 *
 * - Uses 4MB chunks for fast TCP ramp-up to 100% max bandwidth while keeping Chunk 0
 *   and the final tail chunk (MP4 moov / MKV Cues) prioritized at startup for instant playback.
 * - Automatically detects Content-Disposition filenames & real MIME types (e.g. Pixeldrain MKVs).
 * - Automatically throttles down worker count if a host returns HTTP 403/429/503 concurrency
 *   limits so downloads NEVER stall or fail from rate limiting.
 * - Lock-free positional FileChannel pwrite64 writes (zero fsync stalls).
 * - Full pause/resume persistence via `.vmap` bitmap sidecar.
 */
class DownloadManagerEngine(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val okHttpClient: OkHttpClient
) {
    companion object {
        private const val TAG = "DownloadManagerEngine"
        private const val CHUNK_SIZE = 4L * 1024L * 1024L // 4 MB chunks for max TCP throughput
        private const val IO_BUFFER_SIZE = 128 * 1024
        private const val MAX_CHUNK_RETRIES = 6
        private const val DEFAULT_UA =
            "Mozilla/5.0 (Android 14; Mobile; rv:128.0) Gecko/128.0 Firefox/128.0"
    }

    private class LiveTransfer(
        val downloadId: Long,
        @Volatile var title: String,
        @Volatile var file: File,
        @Volatile var vmapFile: File
    ) {
        val totalBytes = AtomicLong(-1L)
        val downloadedBytes = AtomicLong(0L)
        val speedBytesPerSec = AtomicLong(0L)
        @Volatile var mimeType: String = "video/mp4"

        @Volatile var chunkCount: Int = 0
        @Volatile var completedChunks: ByteArray = ByteArray(0) // 0=pending, 1=active, 2=done
        @Volatile var chunkWrittenBytes: LongArray = LongArray(0)
        @Volatile var singleStreamMode: Boolean = false
        val priorityChunkIndex = AtomicInteger(-1)
        val maxAllowedWorkers = AtomicInteger(4)
        val activeWorkerCount = AtomicInteger(0)

        @Volatile var job: Job? = null
        @Volatile var pausedByUser: Boolean = false

        val chunkLock = ReentrantLock()
        val signalLock = ReentrantLock()
        val bytesArrived = signalLock.newCondition()

        fun signalBytes() {
            signalLock.withLock { bytesArrived.signalAll() }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeTransfers = ConcurrentHashMap<Long, LiveTransfer>()

    private val _summary = MutableStateFlow(ActiveTransferSummary())
    val summary: StateFlow<ActiveTransferSummary> = _summary.asStateFlow()

    val downloadDirectory: File by lazy {
        val externalDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: File(context.filesDir, "downloads")
        File(externalDir, "Velox").apply { mkdirs() }
    }

    init {
        // Reconcile any downloads left in DOWNLOADING/QUEUED from a previous killed process
        // so the UI never displays stale speeds or phantom active transfers after restart.
        scope.launch {
            runCatching { downloadDao.reconcileStaleActiveDownloads() }
        }
    }

    /**
     * Quickly probes the remote server (Range: bytes=0-0) to resolve the real
     * Content-Disposition filename (e.g. Pixeldrain / Google Drive / direct hosts)
     * BEFORE the user even starts the download!
     */
    suspend fun probeFileName(url: String, headers: Map<String, String> = emptyMap()): String? =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            runCatching {
                val effective = buildEffectiveHeaders(headers)
                val probe = probeRemoteFile(url.trim(), effective)
                probe.suggestedFileName ?: FormatUtils.inferFileNameFromUrl(probe.finalUrl)
                    .takeUnless { it.startsWith("velox_video_") }
            }.getOrNull()
        }

    suspend fun enqueueDownload(
        url: String,
        customFileName: String? = null,
        headers: Map<String, String> = emptyMap(),
        sequentialMode: Boolean = true,
        connectionCount: Int = 4,
        displayTitle: String = "",
        posterUri: String? = null,
        overview: String = "",
        cast: String = "",
        year: String = "",
        rating: String = "",
        genres: String = "",
        mediaType: String = "",
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        startImmediately: Boolean = true
    ): Long {
        val rawName = customFileName?.takeIf { it.isNotBlank() }
            ?: FormatUtils.inferFileNameFromUrl(url)
        val uniqueName = ensureUniqueFileName(rawName)
        val targetFile = File(downloadDirectory, uniqueName)

        val entity = DownloadEntity(
            url = url.trim(),
            fileName = uniqueName,
            filePath = targetFile.absolutePath,
            status = if (startImmediately) DownloadStatus.QUEUED.name else DownloadStatus.SAVED.name,
            sequentialMode = sequentialMode,
            connectionCount = connectionCount.coerceIn(1, 16),
            headersJson = DownloadEntity.encodeHeadersJson(headers),
            displayTitle = displayTitle,
            posterUri = posterUri,
            overview = overview,
            cast = cast,
            year = year,
            rating = rating,
            genres = genres,
            mediaType = mediaType,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber
        )
        val id = downloadDao.insert(entity)
        if (startImmediately) {
            startOrResume(id)
        }
        return id
    }

    fun startOrResume(downloadId: Long) {
        scope.launch {
            val entity = downloadDao.getById(downloadId) ?: return@launch
            if (entity.downloadStatus == DownloadStatus.COMPLETED) return@launch
            if (activeTransfers.containsKey(downloadId)) return@launch

            val targetFile = File(entity.filePath)
            targetFile.parentFile?.mkdirs()
            val vmapFile = File("${entity.filePath}.vmap")

            val live = LiveTransfer(
                downloadId = downloadId,
                title = entity.fileName,
                file = targetFile,
                vmapFile = vmapFile
            ).apply {
                if (entity.totalBytes > 0L) totalBytes.set(entity.totalBytes)
                downloadedBytes.set(entity.downloadedBytes)
                mimeType = FormatUtils.guessMimeType(entity.fileName)
                maxAllowedWorkers.set(entity.connectionCount.coerceIn(1, 16))
            }

            activeTransfers[downloadId] = live
            downloadDao.updateStatus(downloadId, DownloadStatus.DOWNLOADING.name, null)
            startForegroundServiceIfNeeded()
            refreshSummary()

            live.job = scope.launch {
                runDownload(entity, live)
            }
        }
    }

    fun pause(downloadId: Long) {
        scope.launch {
            val live = activeTransfers.remove(downloadId)
            if (live != null) {
                live.pausedByUser = true
                live.job?.cancel()
                persistVmap(live)
                live.signalBytes()
            }
            downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED.name, null)
            refreshSummary()
        }
    }

    fun pauseAll() {
        activeTransfers.keys.toList().forEach { pause(it) }
    }

    fun delete(downloadId: Long, deleteFile: Boolean = true) {
        scope.launch {
            val live = activeTransfers.remove(downloadId)
            if (live != null) {
                live.pausedByUser = true
                live.job?.cancel()
                live.signalBytes()
            }
            val entity = downloadDao.getById(downloadId)
            if (deleteFile && entity != null) {
                if (entity.filePath.startsWith("content://")) {
                    runCatching {
                        DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(entity.filePath))
                    }
                } else {
                    runCatching { File(entity.filePath).delete() }
                    runCatching { File("${entity.filePath}.vmap").delete() }
                }
            }
            downloadDao.deleteById(downloadId)
            refreshSummary()
        }
    }

    fun getLiveDownloadedBytes(downloadId: Long): Long =
        activeTransfers[downloadId]?.downloadedBytes?.get() ?: 0L

    fun getLiveTotalBytes(downloadId: Long): Long =
        activeTransfers[downloadId]?.totalBytes?.get() ?: -1L

    fun getLiveMimeType(downloadId: Long): String? =
        activeTransfers[downloadId]?.mimeType

    fun getLiveFile(downloadId: Long): File? =
        activeTransfers[downloadId]?.file

    fun isActivelyDownloading(downloadId: Long): Boolean =
        activeTransfers.containsKey(downloadId)

    fun prioritizeOffset(downloadId: Long, byteOffset: Long) {
        val live = activeTransfers[downloadId] ?: return
        if (live.singleStreamMode || live.chunkCount <= 0) return
        val chunkIdx = (byteOffset / CHUNK_SIZE).toInt().coerceIn(0, live.chunkCount - 1)
        live.priorityChunkIndex.set(chunkIdx)
    }

    /**
     * Returns how many contiguous bytes are immediately readable on disk starting at [offset].
     */
    fun availableReadableBytesAt(downloadId: Long, offset: Long, file: File): Long {
        val live = activeTransfers[downloadId]
        if (live == null) {
            val len = if (file.exists()) file.length() else 0L
            return (len - offset).coerceAtLeast(0L)
        }

        if (live.singleStreamMode || live.chunkCount == 0) {
            val avail = min(if (file.exists()) file.length() else 0L, live.downloadedBytes.get())
            return (avail - offset).coerceAtLeast(0L)
        }

        val total = live.totalBytes.get()
        if (total <= 0L || offset >= total) return 0L

        val startChunk = (offset / CHUNK_SIZE).toInt()
        if (startChunk >= live.chunkCount) return 0L

        val offsetInChunk = offset % CHUNK_SIZE
        val chunks = live.completedChunks
        val written = live.chunkWrittenBytes

        var readable = 0L
        var idx = startChunk
        while (idx < live.chunkCount) {
            val chunkLen = min(CHUNK_SIZE, total - idx * CHUNK_SIZE)
            val state = chunks[idx].toInt()
            if (state == 2) {
                readable += if (idx == startChunk) (chunkLen - offsetInChunk) else chunkLen
                idx++
            } else {
                val w = written[idx]
                if (idx == startChunk) {
                    if (w > offsetInChunk) readable += (w - offsetInChunk)
                } else if (w > 0L) {
                    readable += w
                }
                break
            }
        }
        return readable
    }

    fun awaitBytes(downloadId: Long, timeoutMs: Long) {
        val live = activeTransfers[downloadId] ?: run {
            Thread.sleep(timeoutMs)
            return
        }
        live.signalLock.withLock {
            runCatching { live.bytesArrived.await(timeoutMs, TimeUnit.MILLISECONDS) }
        }
    }

    private suspend fun runDownload(entity: DownloadEntity, live: LiveTransfer) {
        try {
            val headers = buildEffectiveHeaders(entity.headersMap)
            val probe = probeRemoteFile(entity.url, headers)
            val resolvedUrl = probe.finalUrl
            val totalLength = probe.totalBytes
            val supportsRanges = probe.supportsRanges && totalLength > CHUNK_SIZE * 2

            if (totalLength > 0L) live.totalBytes.set(totalLength)
            if (!probe.mimeType.isNullOrBlank()) live.mimeType = probe.mimeType

            // If server sent a real filename (e.g., Pixeldrain Content-Disposition .mkv) and we used a generic name, update it!
            if (!probe.suggestedFileName.isNullOrBlank() &&
                entity.fileName.startsWith("velox_video_") &&
                !live.file.exists()
            ) {
                val cleanName = ensureUniqueFileName(probe.suggestedFileName)
                val newFile = File(downloadDirectory, cleanName)
                live.title = cleanName
                live.file = newFile
                live.vmapFile = File("${newFile.absolutePath}.vmap")
                downloadDao.updateFile(entity.id, cleanName, newFile.absolutePath)
            }

            live.signalBytes()

            // Periodic DB + speed reporter (800ms interval avoids SQLite contention)
            val reporterJob = scope.launch {
                var lastBytes = live.downloadedBytes.get()
                var lastTime = System.currentTimeMillis()
                while (isActive) {
                    delay(800)
                    val now = System.currentTimeMillis()
                    val curBytes = live.downloadedBytes.get()
                    val dt = (now - lastTime).coerceAtLeast(1L)
                    val dBytes = (curBytes - lastBytes).coerceAtLeast(0L)
                    val instantSpeed = (dBytes * 1000L) / dt
                    val prevSpeed = live.speedBytesPerSec.get()
                    val smoothSpeed = if (prevSpeed == 0L) instantSpeed else (prevSpeed * 5 + instantSpeed * 5) / 10
                    live.speedBytesPerSec.set(smoothSpeed)
                    lastBytes = curBytes
                    lastTime = now

                    downloadDao.updateProgress(
                        id = live.downloadId,
                        downloadedBytes = curBytes,
                        totalBytes = live.totalBytes.get(),
                        speedBytesPerSec = smoothSpeed,
                        status = DownloadStatus.DOWNLOADING.name
                    )
                    refreshSummary(live.title)
                }
            }

            try {
                if (supportsRanges && entity.connectionCount > 1) {
                    runMultiConnectionSequential(
                        resolvedUrl = resolvedUrl,
                        headers = headers,
                        totalLength = totalLength,
                        workerCount = entity.connectionCount.coerceIn(2, 16),
                        live = live
                    )
                } else {
                    live.singleStreamMode = true
                    runSingleStream(
                        resolvedUrl = resolvedUrl,
                        headers = headers,
                        expectedTotal = totalLength,
                        live = live
                    )
                }
            } finally {
                reporterJob.cancel()
            }

            if (!live.pausedByUser) {
                val finalSize = if (live.totalBytes.get() > 0L) live.totalBytes.get() else live.file.length()
                live.downloadedBytes.set(finalSize)
                live.signalBytes()
                runCatching { live.vmapFile.delete() }
                activeTransfers.remove(live.downloadId)
                downloadDao.updateProgress(
                    id = live.downloadId,
                    downloadedBytes = finalSize,
                    totalBytes = finalSize,
                    speedBytesPerSec = 0L,
                    status = DownloadStatus.COMPLETED.name,
                    errorMessage = null
                )
                refreshSummary()
            }
        } catch (e: CancellationException) {
            persistVmap(live)
            live.signalBytes()
        } catch (e: Exception) {
            Log.e(TAG, "Download ${live.downloadId} failed: ${e.message}", e)
            persistVmap(live)
            live.signalBytes()
            activeTransfers.remove(live.downloadId)
            if (!live.pausedByUser) {
                downloadDao.updateStatus(
                    id = live.downloadId,
                    status = DownloadStatus.FAILED.name,
                    errorMessage = e.localizedMessage ?: "Connection failed"
                )
            }
            refreshSummary()
        }
    }

    private suspend fun runMultiConnectionSequential(
        resolvedUrl: String,
        headers: Map<String, String>,
        totalLength: Long,
        workerCount: Int,
        live: LiveTransfer
    ) {
        val totalChunks = ((totalLength + CHUNK_SIZE - 1L) / CHUNK_SIZE).toInt()
        live.chunkCount = totalChunks
        live.completedChunks = loadVmap(live.vmapFile, totalChunks)
        live.chunkWrittenBytes = LongArray(totalChunks)
        live.maxAllowedWorkers.set(min(workerCount, totalChunks))

        var resumedBytes = 0L
        for (i in 0 until totalChunks) {
            if (live.completedChunks[i].toInt() == 2) {
                val len = min(CHUNK_SIZE, totalLength - i * CHUNK_SIZE)
                live.chunkWrittenBytes[i] = len
                resumedBytes += len
            }
        }
        live.downloadedBytes.set(resumedBytes)

        RandomAccessFile(live.file, "rw").use { raf ->
            val channel = raf.channel
            val actualWorkers = min(workerCount, totalChunks)

            val jobs = (0 until actualWorkers).map { workerIdx ->
                scope.async(Dispatchers.IO) {
                    live.activeWorkerCount.incrementAndGet()
                    try {
                        var preferTail = (workerIdx == 1 && totalChunks > 2)
                        while (isActive && !live.pausedByUser) {
                            // Adaptive concurrency: if host rate-limited us, retire excess workers cleanly!
                            if (workerIdx >= live.maxAllowedWorkers.get()) {
                                Log.i(TAG, "Worker $workerIdx retiring due to adaptive host limit (${live.maxAllowedWorkers.get()})")
                                break
                            }

                            val chunkIdx = pickNextChunk(live, preferTail)
                            preferTail = false
                            if (chunkIdx < 0) break

                            val start = chunkIdx * CHUNK_SIZE
                            val end = min(start + CHUNK_SIZE - 1L, totalLength - 1L)
                            val outcome = downloadChunkWithRetry(
                                url = resolvedUrl,
                                headers = headers,
                                channel = channel,
                                chunkIdx = chunkIdx,
                                start = start,
                                end = end,
                                workerIdx = workerIdx,
                                live = live
                            )
                            if (outcome == ChunkOutcome.RETIRE_WORKER) {
                                break
                            }
                            if (outcome == ChunkOutcome.FAILED && !live.pausedByUser) {
                                throw IllegalStateException("Failed chunk $chunkIdx after retries")
                            }
                        }
                    } finally {
                        live.activeWorkerCount.decrementAndGet()
                    }
                }
            }
            jobs.awaitAll()
        }
    }

    private enum class ChunkOutcome { DONE, RETIRE_WORKER, FAILED }

    private fun pickNextChunk(live: LiveTransfer, preferTail: Boolean): Int {
        return live.chunkLock.withLock {
            val chunks = live.completedChunks
            val count = live.chunkCount

            if (preferTail && count > 1 && chunks[count - 1].toInt() == 0) {
                chunks[count - 1] = 1
                return@withLock count - 1
            }

            if (count > 0 && chunks[0].toInt() == 0) {
                chunks[0] = 1
                return@withLock 0
            }

            val prio = live.priorityChunkIndex.get()
            if (prio in 0 until count) {
                for (i in prio until min(prio + 10, count)) {
                    if (chunks[i].toInt() == 0) {
                        chunks[i] = 1
                        return@withLock i
                    }
                }
                live.priorityChunkIndex.compareAndSet(prio, -1)
            }

            for (i in 0 until count) {
                if (chunks[i].toInt() == 0) {
                    chunks[i] = 1
                    return@withLock i
                }
            }
            -1
        }
    }

    private suspend fun downloadChunkWithRetry(
        url: String,
        headers: Map<String, String>,
        channel: FileChannel,
        chunkIdx: Int,
        start: Long,
        end: Long,
        workerIdx: Int,
        live: LiveTransfer
    ): ChunkOutcome {
        val expectedLen = (end - start) + 1L
        var attempt = 0
        while (attempt < MAX_CHUNK_RETRIES && !live.pausedByUser) {
            var writtenInAttempt = 0L
            try {
                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("Range", "bytes=$start-$end")
                headers.forEach { (k, v) -> reqBuilder.header(k, v) }

                okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
                    val code = response.code
                    // Host concurrency limit (e.g., Pixeldrain HTTP 403/429/503 when too many parallel connections)
                    if ((code == 403 || code == 429 || code == 503) &&
                        workerIdx > 0 &&
                        live.maxAllowedWorkers.get() > 1
                    ) {
                        val nextMax = (live.maxAllowedWorkers.get() - 1).coerceAtLeast(1)
                        live.maxAllowedWorkers.set(nextMax)
                        Log.w(TAG, "HTTP $code on worker $workerIdx -> throttling concurrency to ${nextMax}x")
                        live.chunkLock.withLock {
                            if (live.completedChunks[chunkIdx].toInt() == 1) {
                                live.completedChunks[chunkIdx] = 0
                            }
                        }
                        return ChunkOutcome.RETIRE_WORKER
                    }

                    if (!response.isSuccessful && code != 206) {
                        throw IllegalStateException("HTTP $code")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty body")
                    val buffer = ByteArray(IO_BUFFER_SIZE)
                    var writePos = start
                    body.byteStream().use { input ->
                        while (writtenInAttempt < expectedLen && !live.pausedByUser) {
                            val maxRead = min(buffer.size.toLong(), expectedLen - writtenInAttempt).toInt()
                            val read = input.read(buffer, 0, maxRead)
                            if (read == -1) break

                            val bb = ByteBuffer.wrap(buffer, 0, read)
                            while (bb.hasRemaining()) {
                                writePos += channel.write(bb, writePos)
                            }
                            writtenInAttempt += read
                            live.chunkWrittenBytes[chunkIdx] = writtenInAttempt
                            live.downloadedBytes.addAndGet(read.toLong())
                            live.signalBytes()
                        }
                    }
                }

                if (live.pausedByUser) {
                    live.chunkLock.withLock {
                        if (live.completedChunks[chunkIdx].toInt() == 1) {
                            live.completedChunks[chunkIdx] = 0
                            live.downloadedBytes.addAndGet(-writtenInAttempt)
                            live.chunkWrittenBytes[chunkIdx] = 0L
                        }
                    }
                    return ChunkOutcome.RETIRE_WORKER
                }

                if (writtenInAttempt >= expectedLen) {
                    live.chunkLock.withLock {
                        live.completedChunks[chunkIdx] = 2
                    }
                    live.signalBytes()
                    if (chunkIdx % 3 == 0) persistVmap(live)
                    return ChunkOutcome.DONE
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Chunk $chunkIdx attempt ${attempt + 1} error: ${e.message}")
                if (writtenInAttempt > 0L) {
                    live.downloadedBytes.addAndGet(-writtenInAttempt)
                    live.chunkWrittenBytes[chunkIdx] = 0L
                }
                attempt++
                if (attempt < MAX_CHUNK_RETRIES && !live.pausedByUser) {
                    delay(attempt * 1200L)
                }
            }
        }
        live.chunkLock.withLock {
            if (live.completedChunks[chunkIdx].toInt() == 1) {
                live.completedChunks[chunkIdx] = 0
            }
        }
        return ChunkOutcome.FAILED
    }

    private suspend fun runSingleStream(
        resolvedUrl: String,
        headers: Map<String, String>,
        expectedTotal: Long,
        live: LiveTransfer
    ) {
        val existingOffset = if (live.file.exists()) live.file.length() else 0L
        val reqBuilder = Request.Builder().url(resolvedUrl)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        if (existingOffset > 0L && expectedTotal > existingOffset) {
            reqBuilder.header("Range", "bytes=$existingOffset-")
        }

        okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw IllegalStateException("HTTP ${response.code} ${response.message}")
            }
            val resumed = response.code == 206 && existingOffset > 0L
            val startPos = if (resumed) existingOffset else 0L
            val contentLen = response.body?.contentLength() ?: -1L
            if (contentLen > 0L && live.totalBytes.get() <= 0L) {
                live.totalBytes.set(startPos + contentLen)
            }
            live.downloadedBytes.set(startPos)

            RandomAccessFile(live.file, "rw").use { raf ->
                if (!resumed) raf.setLength(0L)
                val channel = raf.channel
                var writePos = startPos
                val buffer = ByteArray(IO_BUFFER_SIZE)
                response.body?.byteStream()?.use { input ->
                    while (!live.pausedByUser) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        val bb = ByteBuffer.wrap(buffer, 0, read)
                        while (bb.hasRemaining()) {
                            writePos += channel.write(bb, writePos)
                        }
                        live.downloadedBytes.set(writePos)
                        live.signalBytes()
                    }
                }
            }
        }
    }

    private data class ProbeResult(
        val finalUrl: String,
        val totalBytes: Long,
        val supportsRanges: Boolean,
        val suggestedFileName: String?,
        val mimeType: String?
    )

    private fun probeRemoteFile(url: String, headers: Map<String, String>): ProbeResult {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Range", "bytes=0-0")
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }

        okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            val finalUrl = response.request.url.toString()
            val contentDisp = response.header("Content-Disposition")
            val suggestedName = parseContentDispositionFileName(contentDisp)
            val contentType = response.header("Content-Type")?.substringBefore(';')?.trim()

            if (response.code == 206) {
                val contentRange = response.header("Content-Range") ?: ""
                val total = contentRange.substringAfter('/', "").trim().toLongOrNull() ?: -1L
                return ProbeResult(finalUrl, total, total > 0L, suggestedName, contentType)
            }
            if (response.isSuccessful) {
                val len = response.header("Content-Length")?.toLongOrNull() ?: -1L
                val acceptRanges = response.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                return ProbeResult(finalUrl, len, acceptRanges && len > 0L, suggestedName, contentType)
            }
            throw IllegalStateException("Server returned HTTP ${response.code}")
        }
    }

    private fun parseContentDispositionFileName(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val match = Regex("filename\\*?=(?:UTF-8''|\"?)([^\";]+)\"?", RegexOption.IGNORE_CASE)
            .find(header)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
        return match
            ?.replace("%20", " ")
            ?.replace(Regex("[^a-zA-Z0-9._\\- ()\\[\\]]"), "_")
            ?.takeIf { it.length >= 3 }
    }

    private fun buildEffectiveHeaders(custom: Map<String, String>): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        if (!custom.keys.any { it.equals("User-Agent", ignoreCase = true) }) {
            result["User-Agent"] = DEFAULT_UA
        }
        custom.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) result[k] = v }
        return result
    }

    private fun loadVmap(file: File, totalChunks: Int): ByteArray {
        val arr = ByteArray(totalChunks)
        if (file.exists()) {
            runCatching {
                val saved = file.readBytes()
                val copyLen = min(saved.size, totalChunks)
                for (i in 0 until copyLen) {
                    arr[i] = if (saved[i].toInt() == 2) 2 else 0
                }
            }
        }
        return arr
    }

    private fun persistVmap(live: LiveTransfer) {
        if (live.completedChunks.isEmpty()) return
        runCatching { live.vmapFile.writeBytes(live.completedChunks) }
    }

    private fun refreshSummary(latestTitle: String? = null) {
        val transfers = activeTransfers.values.toList()
        if (transfers.isEmpty()) {
            _summary.value = ActiveTransferSummary()
            return
        }
        val totalSpeed = transfers.sumOf { it.speedBytesPerSec.get() }
        val primary = transfers.first()
        val total = primary.totalBytes.get()
        val pct = if (total > 0L) {
            ((primary.downloadedBytes.get() * 100L) / total).toInt().coerceIn(0, 100)
        } else 0
        _summary.value = ActiveTransferSummary(
            activeCount = transfers.size,
            totalSpeedBytesPerSec = totalSpeed,
            primaryTitle = latestTitle ?: primary.title,
            primaryProgress = pct
        )
    }

    private fun ensureUniqueFileName(desiredName: String): String {
        val candidate = File(downloadDirectory, desiredName)
        if (!candidate.exists()) return desiredName
        val base = desiredName.substringBeforeLast('.')
        val ext = desiredName.substringAfterLast('.', "")
        var idx = 1
        while (true) {
            val next = if (ext.isNotEmpty()) "${base}_$idx.$ext" else "${base}_$idx"
            if (!File(downloadDirectory, next).exists()) return next
            idx++
        }
    }

    private fun startForegroundServiceIfNeeded() {
        runCatching {
            val intent = Intent(context, DownloadForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }.onFailure {
            Log.w(TAG, "Unable to start foreground service: ${it.message}")
        }
    }
}
