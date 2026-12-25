package com.velox.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads")
    suspend fun getAllOnce(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE id = :id")
    fun observeById(id: Long): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status IN ('DOWNLOADING', 'QUEUED')")
    suspend fun getActiveDownloads(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadEntity): Long

    @Query(
        "UPDATE downloads SET downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, " +
            "speedBytesPerSec = :speedBytesPerSec, status = :status, errorMessage = :errorMessage " +
            "WHERE id = :id"
    )
    suspend fun updateProgress(
        id: Long,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        status: String,
        errorMessage: String? = null
    )

    @Query("UPDATE downloads SET status = :status, speedBytesPerSec = 0, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, errorMessage: String? = null)

    @Query("UPDATE downloads SET fileName = :fileName, filePath = :filePath WHERE id = :id")
    suspend fun updateFile(id: Long, fileName: String, filePath: String)

    @Query("UPDATE downloads SET lastPositionMs = :positionMs, durationMs = :durationMs WHERE id = :id")
    suspend fun updatePlaybackPosition(id: Long, positionMs: Long, durationMs: Long)

    @Query(
        "UPDATE downloads SET displayTitle = :displayTitle, posterUri = :posterUri, " +
            "overview = :overview, cast = :cast, year = :year, rating = :rating, " +
            "genres = :genres, mediaType = :mediaType WHERE id = :id"
    )
    suspend fun updateMetadata(
        id: Long,
        displayTitle: String,
        posterUri: String?,
        overview: String,
        cast: String,
        year: String,
        rating: String,
        genres: String,
        mediaType: String
    )

    @Query(
        "UPDATE downloads SET status = 'PAUSED', speedBytesPerSec = 0 " +
            "WHERE status IN ('DOWNLOADING', 'QUEUED')"
    )
    suspend fun reconcileStaleActiveDownloads()

    @Query(
        "UPDATE downloads SET url = :url, headersJson = :headersJson, errorMessage = NULL, " +
            "status = CASE WHEN status = 'FAILED' THEN (CASE WHEN downloadedBytes > 0 THEN 'PAUSED' ELSE 'SAVED' END) ELSE status END " +
            "WHERE id = :id"
    )
    suspend fun updateUrlAndHeaders(id: Long, url: String, headersJson: String)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)
}
