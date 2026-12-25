package com.velox.app.download

import android.util.Log
import com.velox.app.data.DownloadDao
import com.velox.app.data.DownloadEntity
import com.velox.app.data.DownloadStatus
import com.velox.app.util.FormatUtils
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

/**
 * Ultra-fast loopback HTTP/1.1 Range server (127.0.0.1) serving directly from
 * [DownloadManagerEngine]'s sliding-window sequential file.
 *
 * Because the downloader pre-fetches BOTH Chunk 0 (byte 0+) AND the final 2MB tail chunk
 * (MP4 moov atom / MKV Cues) immediately on startup, LibVLC receives both head and tail
 * directly from local flash storage with ZERO conflicting remote connections and starts
 * playback almost instantaneously!
 */
class LocalStreamProxy(
    private val downloadDao: DownloadDao,
    private val engine: DownloadManagerEngine,
    @Suppress("UNUSED_PARAMETER") private val okHttpClient: OkHttpClient
) {
    companion object {
        private const val TAG = "LocalStreamProxy"
        private const val CHUNK_READ_SIZE = 128 * 1024
    }

    private var serverSocket: ServerSocket? = null
    private val isRunning = AtomicBoolean(false)
    private val acceptExecutor = Executors.newSingleThreadExecutor()
    private val clientExecutor = Executors.newCachedThreadPool()

    @Volatile
    var port: Int = 0
        private set

    fun start() {
        if (!isRunning.compareAndSet(false, true)) return
        try {
            val socket = ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"))
            serverSocket = socket
            port = socket.localPort
            Log.i(TAG, "LocalStreamProxy listening on 127.0.0.1:$port")
            acceptExecutor.execute {
                while (isRunning.get()) {
                    try {
                        val client = socket.accept()
                        client.tcpNoDelay = true
                        client.soTimeout = 30_000
                        clientExecutor.execute { handleClient(client) }
                    } catch (e: Exception) {
                        if (isRunning.get()) Log.w(TAG, "Accept error: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            isRunning.set(false)
            Log.e(TAG, "Failed to start LocalStreamProxy", e)
        }
    }

    fun getStreamUrl(downloadId: Long): String {
        if (!isRunning.get()) start()
        return "http://127.0.0.1:$port/stream/$downloadId"
    }

    fun stop() {
        isRunning.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val path = parts[1]

                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase()] =
                            line.substring(idx + 1).trim()
                    }
                }

                val out = client.getOutputStream()
                val downloadId = path.removePrefix("/stream/").substringBefore('?').toLongOrNull()
                if (downloadId == null) {
                    writeSimpleResponse(out, 404, "Not Found")
                    return
                }

                val entity = runBlocking { downloadDao.getById(downloadId) }
                if (entity == null) {
                    writeSimpleResponse(out, 404, "Download Not Found")
                    return
                }

                val file = engine.getLiveFile(downloadId) ?: File(entity.filePath)
                val totalBytes = resolveTotalBytes(entity, file)
                val mimeType = engine.getLiveMimeType(downloadId) ?: FormatUtils.guessMimeType(file.name)
                val rangeHeader = headers["range"]
                Log.i(TAG, "HTTP $method $path range=$rangeHeader total=$totalBytes mime=$mimeType")

                if (totalBytes <= 0L) {
                    writeSimpleResponse(out, 503, "Waiting for file metadata")
                    return
                }

                val (rangeStart, rangeEnd, isPartial) = parseRange(rangeHeader, totalBytes)
                if (rangeStart >= totalBytes || rangeStart > rangeEnd) {
                    out.write(
                        ("HTTP/1.1 416 Range Not Satisfiable\r\n" +
                            "Content-Range: bytes */$totalBytes\r\n" +
                            "Connection: close\r\n\r\n").toByteArray()
                    )
                    out.flush()
                    return
                }

                val contentLength = (rangeEnd - rangeStart) + 1L
                writeHeaders(out, isPartial, rangeStart, rangeEnd, totalBytes, contentLength, mimeType)
                if (method == "HEAD") return

                streamRangeFromLocalFile(
                    downloadId = downloadId,
                    file = file,
                    rangeStart = rangeStart,
                    rangeEnd = rangeEnd,
                    out = out
                )
            } catch (e: Exception) {
                // Normal when LibVLC probes & closes connections quickly
                Log.d(TAG, "Stream client closed: ${e.message}")
            }
        }
    }

    private fun resolveTotalBytes(entity: DownloadEntity, file: File): Long {
        if (entity.totalBytes > 0L) return entity.totalBytes
        val live = engine.getLiveTotalBytes(entity.id)
        if (live > 0L) return live

        // Wait up to 4 seconds for the downloader probe to complete
        repeat(40) {
            val t = engine.getLiveTotalBytes(entity.id)
            if (t > 0L) return t
            Thread.sleep(100)
        }
        return if (file.exists()) file.length() else -1L
    }

    private fun streamRangeFromLocalFile(
        downloadId: Long,
        file: File,
        rangeStart: Long,
        rangeEnd: Long,
        out: OutputStream
    ) {
        // Tell the sliding-window downloader to prioritize this offset if not yet downloaded!
        if (engine.availableReadableBytesAt(downloadId, rangeStart, file) <= 0L) {
            engine.prioritizeOffset(downloadId, rangeStart)
        }

        // Wait briefly for file creation if download literally just started
        var createWait = 0
        while (!file.exists() && createWait < 60 && isRunning.get()) {
            engine.awaitBytes(downloadId, 80L)
            createWait++
        }
        if (!file.exists()) return

        RandomAccessFile(file, "r").use { raf ->
            val channel = raf.channel
            val buffer = ByteArray(CHUNK_READ_SIZE)
            var cursor = rangeStart
            var idleWaits = 0

            while (cursor <= rangeEnd && isRunning.get()) {
                val readable = engine.availableReadableBytesAt(downloadId, cursor, file)
                if (readable > 0L) {
                    idleWaits = 0
                    val toRead = min(min(readable, (rangeEnd - cursor) + 1L), buffer.size.toLong()).toInt()
                    val bb = ByteBuffer.wrap(buffer, 0, toRead)
                    val read = channel.read(bb, cursor)
                    if (read <= 0) {
                        engine.awaitBytes(downloadId, 40L)
                        continue
                    }
                    out.write(buffer, 0, read)
                    cursor += read
                } else {
                    if (!engine.isActivelyDownloading(downloadId)) {
                        val refreshed = runBlocking { downloadDao.getById(downloadId) }
                        if (refreshed?.downloadStatus == DownloadStatus.COMPLETED) {
                            if (cursor < file.length()) continue else break
                        }
                        // Paused or failed: break cleanly instead of hanging forever
                        idleWaits++
                        if (idleWaits > 15) break
                    } else {
                        engine.prioritizeOffset(downloadId, cursor)
                    }
                    engine.awaitBytes(downloadId, 80L)
                }
            }
            out.flush()
        }
    }

    private fun parseRange(rangeHeader: String?, totalBytes: Long): Triple<Long, Long, Boolean> {
        if (rangeHeader.isNullOrBlank() || !rangeHeader.startsWith("bytes=")) {
            return Triple(0L, totalBytes - 1L, false)
        }
        val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
        val dashIdx = spec.indexOf('-')
        if (dashIdx < 0) return Triple(0L, totalBytes - 1L, false)

        val startStr = spec.substring(0, dashIdx).trim()
        val endStr = spec.substring(dashIdx + 1).trim()

        val start = if (startStr.isEmpty()) {
            val suffix = endStr.toLongOrNull() ?: 0L
            (totalBytes - suffix).coerceAtLeast(0L)
        } else {
            startStr.toLongOrNull() ?: 0L
        }

        val end = if (endStr.isEmpty() || startStr.isEmpty()) {
            totalBytes - 1L
        } else {
            (endStr.toLongOrNull() ?: (totalBytes - 1L)).coerceAtMost(totalBytes - 1L)
        }

        return Triple(start, end, true)
    }

    private fun writeHeaders(
        out: OutputStream,
        isPartial: Boolean,
        start: Long,
        end: Long,
        totalBytes: Long,
        contentLength: Long,
        mimeType: String
    ) {
        val status = if (isPartial) "206 Partial Content" else "200 OK"
        val sb = StringBuilder()
        sb.append("HTTP/1.1 $status\r\n")
        sb.append("Content-Type: $mimeType\r\n")
        sb.append("Accept-Ranges: bytes\r\n")
        sb.append("Content-Length: $contentLength\r\n")
        if (isPartial) {
            sb.append("Content-Range: bytes $start-$end/$totalBytes\r\n")
        }
        sb.append("Connection: close\r\n\r\n")
        out.write(sb.toString().toByteArray())
        out.flush()
    }

    private fun writeSimpleResponse(out: OutputStream, code: Int, message: String) {
        val resp = "HTTP/1.1 $code $message\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        out.write(resp.toByteArray())
        out.flush()
    }
}
