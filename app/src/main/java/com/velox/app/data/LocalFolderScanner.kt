package com.velox.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.velox.app.util.MediaFilenameParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class FolderScanResult(
    val scannedVideos: Int,
    val newlyAdded: Int
)

/**
 * Recursively scans user-selected Android Storage Access Framework (SAF) folders for local
 * movies and TV show episodes, automatically parses filenames, fetches Movie/Show metadata
 * (with per-title caching so multi-episode shows only query once), and adds them to the library.
 */
class LocalFolderScanner(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val metadataService: MetadataSearchService
) {
    companion object {
        private val VIDEO_EXTENSIONS = setOf(
            "mkv", "mp4", "m4v", "mov", "avi", "webm", "ts", "m2ts", "flv", "wmv", "mpg", "mpeg", "3gp"
        )
        private const val MAX_DEPTH = 6
    }

    private data class DiscoveredVideo(
        val uri: Uri,
        val fileName: String,
        val sizeBytes: Long,
        val mimeType: String
    )

    suspend fun scanFolders(
        folderUris: Set<String>,
        tmdbApiKey: String = "",
        onProgress: (String) -> Unit = {}
    ): FolderScanResult = withContext(Dispatchers.IO) {
        if (folderUris.isEmpty()) return@withContext FolderScanResult(0, 0)

        val existing = downloadDao.getAllOnce()
        val existingPaths = existing.map { it.filePath }.toHashSet()

        val discovered = mutableListOf<DiscoveredVideo>()
        var successfullyScannedFolders = 0
        for (treeUriStr in folderUris) {
            val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull() ?: continue
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
            if (scanTreeRecursive(treeUri, rootDocId, 0, discovered)) {
                successfullyScannedFolders++
            }
        }

        // Remove orphaned local-folder entries whose files were deleted outside the app
        // (only when every watched folder was reachable, so an unmounted SD card never wipes entries!)
        if (successfullyScannedFolders == folderUris.size && successfullyScannedFolders > 0) {
            val discoveredUriSet = discovered.map { it.uri.toString() }.toHashSet()
            existing.forEach { item ->
                if (item.url.isBlank() &&
                    item.filePath.startsWith("content://") &&
                    item.filePath !in discoveredUriSet
                ) {
                    downloadDao.deleteById(item.id)
                }
            }
        }

        val newVideos = discovered.filter { it.uri.toString() !in existingPaths }
        if (newVideos.isEmpty()) {
            return@withContext FolderScanResult(scannedVideos = discovered.size, newlyAdded = 0)
        }

        // Cache metadata lookups by normalized (title, isSeries) during this scan so a 20-episode
        // season only queries IMDb/TVMaze once!
        val metaCache = HashMap<String, MediaMetadataResult?>()
        var addedCount = 0

        newVideos.forEachIndexed { index, video ->
            val parsed = MediaFilenameParser.parse(video.fileName)
            val cleanTitle = parsed.cleanTitle.ifBlank { video.fileName.substringBeforeLast('.') }
            onProgress("Matching ${index + 1}/${newVideos.size}: $cleanTitle")

            val cacheKey = "${cleanTitle.lowercase(Locale.US)}_${parsed.isSeries}"
            val metadata = if (metaCache.containsKey(cacheKey)) {
                metaCache[cacheKey]
            } else {
                val fetched = runCatching {
                    if (cleanTitle.length < 2) null
                    else {
                        val results = metadataService.search(cleanTitle, tmdbApiKey)
                        val preferred = if (parsed.isSeries) {
                            results.firstOrNull { it.mediaType == "TV Show" } ?: results.firstOrNull()
                        } else {
                            results.firstOrNull {
                                it.mediaType == "Movie" && (parsed.year == null || it.year == parsed.year)
                            } ?: results.firstOrNull()
                        }
                        preferred?.let { metadataService.enrichDetails(it, tmdbApiKey) }
                    }
                }.getOrNull()
                metaCache[cacheKey] = fetched
                fetched
            }

            val entity = DownloadEntity(
                url = "",
                fileName = video.fileName,
                filePath = video.uri.toString(),
                totalBytes = video.sizeBytes,
                downloadedBytes = video.sizeBytes,
                speedBytesPerSec = 0L,
                status = DownloadStatus.COMPLETED.name,
                sequentialMode = false,
                connectionCount = 1,
                displayTitle = metadata?.title ?: cleanTitle,
                posterUri = metadata?.posterUrl,
                overview = metadata?.overview ?: "",
                cast = metadata?.cast ?: "",
                year = metadata?.year ?: (parsed.year ?: ""),
                rating = metadata?.rating ?: "",
                genres = metadata?.genres ?: "",
                mediaType = metadata?.mediaType ?: if (parsed.isSeries) "TV Show" else "Movie",
                seasonNumber = parsed.season,
                episodeNumber = parsed.episode
            )
            downloadDao.insert(entity)
            addedCount++
        }

        FolderScanResult(scannedVideos = discovered.size, newlyAdded = addedCount)
    }

    private fun scanTreeRecursive(
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        out: MutableList<DiscoveredVideo>
    ): Boolean {
        if (depth > MAX_DEPTH) return true
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        return runCatching {
            val cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
                ?: return@runCatching false
            cursor.use {
                val idCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                while (it.moveToNext()) {
                    val docId = if (idCol >= 0) it.getString(idCol) else continue
                    val name = if (nameCol >= 0) it.getString(nameCol) ?: "" else ""
                    val mime = if (mimeCol >= 0) it.getString(mimeCol) ?: "" else ""
                    val size = if (sizeCol >= 0) it.getLong(sizeCol) else 0L

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        // Skip hidden/system folders like .thumbnails
                        if (!name.startsWith(".")) {
                            scanTreeRecursive(treeUri, docId, depth + 1, out)
                        }
                    } else if (isVideoFile(name, mime)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        out.add(DiscoveredVideo(docUri, name, size, mime))
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun isVideoFile(name: String, mime: String): Boolean {
        if (name.startsWith(".")) return false
        if (mime.startsWith("video/", ignoreCase = true)) return true
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in VIDEO_EXTENSIONS
    }

    fun formatFolderName(treeUriStr: String): String {
        val uri = runCatching { Uri.parse(treeUriStr) }.getOrNull() ?: return treeUriStr
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
            ?: return uri.lastPathSegment ?: treeUriStr
        val clean = docId.substringAfter(':', docId).trim('/')
        return if (clean.isBlank()) "Internal Storage" else clean
    }
}
