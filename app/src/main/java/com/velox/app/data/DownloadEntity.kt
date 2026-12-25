package com.velox.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONObject

enum class DownloadStatus {
    SAVED,
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val url: String,
    val fileName: String,
    val filePath: String,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: String = DownloadStatus.QUEUED.name,
    val sequentialMode: Boolean = true,
    val connectionCount: Int = 1,
    val headersJson: String = "{}",
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    // Movie / TV Show metadata (from search or smart filename parser)
    val displayTitle: String = "",
    val posterUri: String? = null,
    val overview: String = "",
    val cast: String = "",
    val year: String = "",
    val rating: String = "",
    val genres: String = "",
    val mediaType: String = "",
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val downloadStatus: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.PAUSED)

    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
        } else if (downloadStatus == DownloadStatus.COMPLETED) {
            1f
        } else {
            0f
        }

    val headersMap: Map<String, String>
        get() = parseHeadersJson(headersJson)

    companion object {
        fun encodeHeadersJson(headers: Map<String, String>): String {
            val json = JSONObject()
            headers.forEach { (k, v) ->
                if (k.isNotBlank() && v.isNotBlank()) json.put(k.trim(), v.trim())
            }
            return json.toString()
        }

        fun parseHeadersJson(raw: String): Map<String, String> {
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val json = JSONObject(raw)
                buildMap {
                    val keys = json.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = json.optString(key, "")
                        if (value.isNotBlank()) put(key, value)
                    }
                }
            }.getOrDefault(emptyMap())
        }
    }
}
