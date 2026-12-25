package com.velox.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.velox.app.BuildConfig
import com.velox.app.VeloxApp
import com.velox.app.data.DownloadEntity
import com.velox.app.data.DownloadStatus
import com.velox.app.data.MediaMetadataResult
import com.velox.app.data.VeloxSettings
import com.velox.app.player.PlayerActivity
import com.velox.app.ui.components.AddDownloadSheet
import com.velox.app.ui.components.AddLinkAction
import com.velox.app.ui.components.EpisodeLinkPreset
import com.velox.app.ui.components.LocalFoldersSheet
import com.velox.app.ui.screens.HomeScreen
import com.velox.app.ui.screens.MediaDetailScreen
import com.velox.app.ui.screens.SettingsSheet
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ErrorCrimson
import com.velox.app.ui.theme.ObsidianBorder
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianSurface
import com.velox.app.ui.theme.ObsidianVoid
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VeloxTheme
import com.velox.app.ui.theme.VermilionPrimary
import com.velox.app.update.AppUpdateInfo
import com.velox.app.util.FormatUtils
import com.velox.app.util.MediaFilenameParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class IncomingDownloadRequest(
    val url: String,
    val headers: Map<String, String> = emptyMap()
)

class MainActivity : ComponentActivity() {

    private var pendingIncoming = mutableStateOf<IncomingDownloadRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        requestNotificationPermissionIfNeeded()
        requestBatteryOptimizationExemptionIfNeeded()
        handleIncomingIntent(intent)

        val app = application as VeloxApp

        setContent {
            VeloxTheme {
                val scope = rememberCoroutineScope()
                val downloads by app.database.downloadDao().observeAll().collectAsState(initial = emptyList())
                val summary by app.downloadEngine.summary.collectAsState()
                val settings by app.preferences.settingsFlow.collectAsState(initial = VeloxSettings())

                var openDetailDownloadId by remember { mutableStateOf<Long?>(null) }
                var showAddDownloadSheet by remember { mutableStateOf(false) }
                var pendingEpisodePreset by remember { mutableStateOf<EpisodeLinkPreset?>(null) }
                var showSettingsSheet by remember { mutableStateOf(false) }
                var showLocalFoldersSheet by remember { mutableStateOf(false) }
                var isScanningFolders by remember { mutableStateOf(false) }
                var folderScanStatus by remember { mutableStateOf("") }
                var hasRunStartupFolderScan by remember { mutableStateOf(false) }
                var pendingDeleteDownload by remember { mutableStateOf<DownloadEntity?>(null) }
                var alsoDeleteStorageFile by remember { mutableStateOf(false) }

                // In-app GitHub Release auto-updater state
                var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
                var isCheckingUpdate by remember { mutableStateOf(false) }
                var isDownloadingUpdate by remember { mutableStateOf(false) }
                var updateProgress by remember { mutableFloatStateOf(0f) }
                var updateDownloadedBytes by remember { mutableLongStateOf(0L) }
                var updateTotalBytes by remember { mutableLongStateOf(0L) }
                var downloadedUpdateApk by remember { mutableStateOf<File?>(null) }
                var updateError by remember { mutableStateOf<String?>(null) }

                fun triggerFolderScan(folders: Set<String>, showToast: Boolean) {
                    if (folders.isEmpty() || isScanningFolders) return
                    isScanningFolders = true
                    folderScanStatus = "Scanning folders..."
                    scope.launch {
                        val res = app.folderScanner.scanFolders(
                            folderUris = folders,
                            tmdbApiKey = settings.tmdbApiKey,
                            onProgress = { msg -> folderScanStatus = msg }
                        )
                        isScanningFolders = false
                        folderScanStatus = if (res.newlyAdded > 0) {
                            "Added ${res.newlyAdded} new video${if (res.newlyAdded == 1) "" else "s"} (${res.scannedVideos} scanned)"
                        } else {
                            "Up to date (${res.scannedVideos} video${if (res.scannedVideos == 1) "" else "s"} scanned)"
                        }
                        if (showToast) {
                            Toast.makeText(this@MainActivity, folderScanStatus, Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                LaunchedEffect(Unit) {
                    val found = app.appUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
                    if (found != null) {
                        availableUpdate = found
                    }
                }

                // Automatically scan user's watched local folders ONCE on startup (never redundantly on remove!)
                LaunchedEffect(settings.watchedFolders) {
                    if (!hasRunStartupFolderScan && settings.watchedFolders.isNotEmpty()) {
                        hasRunStartupFolderScan = true
                        triggerFolderScan(settings.watchedFolders, showToast = false)
                    }
                }

                val incoming = pendingIncoming.value

                BackHandler(enabled = openDetailDownloadId != null) {
                    openDetailDownloadId = null
                }

                val localVideoPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        val title = uri.lastPathSegment?.substringAfterLast('/') ?: "Local Video"
                        startActivity(PlayerActivity.createLocalIntent(this, uri, title))
                    }
                }

                val folderTreePicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { treeUri: Uri? ->
                    if (treeUri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                treeUri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        val uriStr = treeUri.toString()
                        scope.launch {
                            app.preferences.addWatchedFolder(uriStr)
                            triggerFolderScan(settings.watchedFolders + uriStr, showToast = true)
                        }
                    }
                }

                fun watchDownloadItem(item: DownloadEntity) {
                    if (item.downloadStatus == DownloadStatus.SAVED ||
                        item.downloadStatus == DownloadStatus.PAUSED ||
                        item.downloadStatus == DownloadStatus.FAILED
                    ) {
                        app.downloadEngine.startOrResume(item.id)
                    }
                    startActivity(PlayerActivity.createDownloadIntent(this@MainActivity, item.id))
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianVoid)
                        .navigationBarsPadding()
                ) {
                    val openDetailDownload = openDetailDownloadId?.let { id ->
                        downloads.find { it.id == id }
                    }

                    if (openDetailDownload != null) {
                        MediaDetailScreen(
                            item = openDetailDownload,
                            allDownloads = downloads,
                            metadataService = app.metadataService,
                            metadataCache = app.metadataCache,
                            tmdbApiKey = settings.tmdbApiKey,
                            onBack = { openDetailDownloadId = null },
                            onWatchClick = { target -> watchDownloadItem(target) },
                            onTogglePauseResume = { target ->
                                if (target.downloadStatus == DownloadStatus.DOWNLOADING ||
                                    target.downloadStatus == DownloadStatus.QUEUED
                                ) {
                                    app.downloadEngine.pause(target.id)
                                } else {
                                    app.downloadEngine.startOrResume(target.id)
                                }
                            },
                            onDeleteClick = { target ->
                                alsoDeleteStorageFile = false
                                pendingDeleteDownload = target
                            },
                            onUpdateMetadata = { meta ->
                                scope.launch {
                                    // For TV Shows, update ALL episodes belonging to this show so the series never splits!
                                    val oldTitle = openDetailDownload.displayTitle.ifBlank {
                                        MediaFilenameParser.parse(openDetailDownload.fileName).cleanTitle
                                    }
                                    val targets = if (openDetailDownload.mediaType.equals("TV Show", ignoreCase = true) ||
                                        openDetailDownload.seasonNumber != null ||
                                        openDetailDownload.episodeNumber != null
                                    ) {
                                        downloads.filter { dl ->
                                            val t = dl.displayTitle.ifBlank { MediaFilenameParser.parse(dl.fileName).cleanTitle }
                                            t.equals(oldTitle, ignoreCase = true)
                                        }.ifEmpty { listOf(openDetailDownload) }
                                    } else {
                                        listOf(openDetailDownload)
                                    }
                                    targets.forEach { target ->
                                        app.database.downloadDao().updateMetadata(
                                            id = target.id,
                                            displayTitle = meta.title,
                                            posterUri = meta.posterUrl,
                                            overview = meta.overview,
                                            cast = meta.cast,
                                            year = meta.year,
                                            rating = meta.rating,
                                            genres = meta.genres,
                                            mediaType = meta.mediaType
                                        )
                                    }
                                }
                                Toast.makeText(this@MainActivity, "Updated match to ${meta.title}", Toast.LENGTH_SHORT).show()
                            },
                            onToggleWatched = { markWatched ->
                                scope.launch {
                                    val dur = openDetailDownload.durationMs.takeIf { it > 0L } ?: 1000L
                                    app.database.downloadDao().updatePlaybackPosition(
                                        id = openDetailDownload.id,
                                        positionMs = if (markWatched) dur else 0L,
                                        durationMs = dur
                                    )
                                }
                                Toast.makeText(
                                    this@MainActivity,
                                    if (markWatched) "Marked as watched" else "Marked as unwatched",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onUpdateLink = { target, newUrl, newHeaders ->
                                scope.launch {
                                    val wasDownloading = target.downloadStatus == DownloadStatus.DOWNLOADING ||
                                        target.downloadStatus == DownloadStatus.FAILED
                                    app.downloadEngine.pause(target.id)
                                    app.database.downloadDao().updateUrlAndHeaders(
                                        id = target.id,
                                        url = newUrl,
                                        headersJson = DownloadEntity.encodeHeadersJson(newHeaders)
                                    )
                                    if (wasDownloading) {
                                        app.downloadEngine.startOrResume(target.id)
                                    }
                                }
                                Toast.makeText(this@MainActivity, "Video link updated", Toast.LENGTH_SHORT).show()
                            },
                            onAddEpisodeLink = { season, episode ->
                                val showTitle = openDetailDownload.displayTitle.ifBlank {
                                    MediaFilenameParser.parse(openDetailDownload.fileName).cleanTitle
                                }
                                pendingEpisodePreset = EpisodeLinkPreset(
                                    showTitle = showTitle,
                                    season = season,
                                    episode = episode,
                                    metadata = MediaMetadataResult(
                                        id = "show_${openDetailDownload.id}",
                                        title = showTitle,
                                        mediaType = "TV Show",
                                        year = openDetailDownload.year,
                                        rating = openDetailDownload.rating,
                                        genres = openDetailDownload.genres,
                                        overview = openDetailDownload.overview,
                                        cast = openDetailDownload.cast,
                                        posterUrl = openDetailDownload.posterUri,
                                        source = "Library"
                                    )
                                )
                                showAddDownloadSheet = true
                            }
                        )
                    } else {
                        HomeScreen(
                            downloads = downloads,
                            summary = summary,
                            onAddLinkClick = { showAddDownloadSheet = true },
                            onOpenLocalVideoClick = { showLocalFoldersSheet = true },
                            onOpenSettingsClick = { showSettingsSheet = true },
                            onPauseAllClick = { app.downloadEngine.pauseAll() },
                            onOpenDetail = { item -> openDetailDownloadId = item.id },
                            onWatchDownload = { item -> watchDownloadItem(item) },
                            onTogglePauseResume = { item ->
                                if (item.downloadStatus == DownloadStatus.DOWNLOADING ||
                                    item.downloadStatus == DownloadStatus.QUEUED
                                ) {
                                    app.downloadEngine.pause(item.id)
                                } else {
                                    app.downloadEngine.startOrResume(item.id)
                                }
                            },
                            onDeleteDownload = { item ->
                                alsoDeleteStorageFile = false
                                pendingDeleteDownload = item
                            },
                            onRemoveFromContinueWatching = { item ->
                                scope.launch {
                                    app.database.downloadDao().updatePlaybackPosition(
                                        id = item.id,
                                        positionMs = 0L,
                                        durationMs = item.durationMs
                                    )
                                }
                                Toast.makeText(this@MainActivity, "Removed from Continue Watching", Toast.LENGTH_SHORT).show()
                            },
                            onMarkItemWatched = { item, watched ->
                                scope.launch {
                                    val dur = item.durationMs.takeIf { it > 0L } ?: 1000L
                                    app.database.downloadDao().updatePlaybackPosition(
                                        id = item.id,
                                        positionMs = if (watched) dur else 0L,
                                        durationMs = dur
                                    )
                                }
                                Toast.makeText(
                                    this@MainActivity,
                                    if (watched) "Marked as watched" else "Marked as unwatched",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onMarkSeasonWatched = { item ->
                                val showTitle = item.displayTitle.ifBlank {
                                    MediaFilenameParser.parse(item.fileName).cleanTitle
                                }
                                val targetSeason = item.seasonNumber ?: MediaFilenameParser.parse(item.fileName).season
                                scope.launch {
                                    val matching = downloads.filter { dl ->
                                        val p = MediaFilenameParser.parse(dl.fileName)
                                        val t = dl.displayTitle.ifBlank { p.cleanTitle }
                                        val s = dl.seasonNumber ?: p.season
                                        t.equals(showTitle, ignoreCase = true) &&
                                            (targetSeason == null || s == targetSeason)
                                    }
                                    matching.forEach { ep ->
                                        val dur = ep.durationMs.takeIf { it > 0L } ?: 1000L
                                        app.database.downloadDao().updatePlaybackPosition(
                                            id = ep.id,
                                            positionMs = dur,
                                            durationMs = dur
                                        )
                                    }
                                }
                                val label = if (targetSeason != null) "Season $targetSeason marked as watched" else "Season marked as watched"
                                Toast.makeText(this@MainActivity, label, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }

                // --- Modals & Bottom Sheets ---
                if (showAddDownloadSheet || incoming != null) {
                    val activePreset = pendingEpisodePreset
                    AddDownloadSheet(
                        metadataService = app.metadataService,
                        downloadEngine = app.downloadEngine,
                        tmdbApiKey = settings.tmdbApiKey,
                        initialUrl = incoming?.url ?: "",
                        initialHeaders = incoming?.headers ?: emptyMap(),
                        defaultSequential = settings.defaultSequentialMode,
                        episodePreset = activePreset,
                        onDismiss = {
                            showAddDownloadSheet = false
                            pendingEpisodePreset = null
                            pendingIncoming.value = null
                        },
                        onSubmit = { url, fileName, headers, sequential, action, metadata ->
                            showAddDownloadSheet = false
                            pendingEpisodePreset = null
                            pendingIncoming.value = null
                            scope.launch {
                                val parsed = MediaFilenameParser.parse(fileName)
                                val id = app.downloadEngine.enqueueDownload(
                                    url = url,
                                    customFileName = fileName,
                                    headers = headers,
                                    sequentialMode = sequential,
                                    connectionCount = settings.defaultConnectionCount,
                                    displayTitle = metadata?.title ?: activePreset?.showTitle ?: parsed.cleanTitle,
                                    posterUri = metadata?.posterUrl ?: activePreset?.metadata?.posterUrl,
                                    overview = metadata?.overview ?: activePreset?.metadata?.overview ?: "",
                                    cast = metadata?.cast ?: activePreset?.metadata?.cast ?: "",
                                    year = metadata?.year ?: activePreset?.metadata?.year ?: (parsed.year ?: ""),
                                    rating = metadata?.rating ?: activePreset?.metadata?.rating ?: "",
                                    genres = metadata?.genres ?: activePreset?.metadata?.genres ?: "",
                                    mediaType = if (activePreset != null) "TV Show" else (metadata?.mediaType ?: if (parsed.isSeries) "TV Show" else "Movie"),
                                    seasonNumber = activePreset?.season ?: parsed.season,
                                    episodeNumber = activePreset?.episode ?: parsed.episode,
                                    startImmediately = action != AddLinkAction.SAVE_LINK_ONLY
                                )
                                when (action) {
                                    AddLinkAction.DOWNLOAD_AND_WATCH -> {
                                        startActivity(PlayerActivity.createDownloadIntent(this@MainActivity, id))
                                    }
                                    AddLinkAction.SAVE_LINK_ONLY -> {
                                        Toast.makeText(this@MainActivity, "Link saved to library", Toast.LENGTH_SHORT).show()
                                    }
                                    AddLinkAction.DOWNLOAD_ONLY -> {
                                        Toast.makeText(this@MainActivity, "Download started", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    )
                }

                if (showLocalFoldersSheet) {
                    LocalFoldersSheet(
                        watchedFolders = settings.watchedFolders,
                        formatFolderName = { app.folderScanner.formatFolderName(it) },
                        isScanning = isScanningFolders,
                        scanStatus = folderScanStatus,
                        onAddFolderClick = { folderTreePicker.launch(null) },
                        onPlaySingleFileClick = {
                            showLocalFoldersSheet = false
                            localVideoPicker.launch(arrayOf("video/*"))
                        },
                        onRescanAllClick = { triggerFolderScan(settings.watchedFolders, showToast = true) },
                        onRemoveFolderClick = { uriStr ->
                            scope.launch {
                                app.preferences.removeWatchedFolder(uriStr)
                            }
                            Toast.makeText(this@MainActivity, "Folder removed", Toast.LENGTH_SHORT).show()
                        },
                        onDismiss = { showLocalFoldersSheet = false }
                    )
                }

                if (showSettingsSheet) {
                    SettingsSheet(
                        settings = settings,
                        downloadPath = app.downloadEngine.downloadDirectory.absolutePath,
                        onDismiss = { showSettingsSheet = false },
                        onDecoderChange = { scope.launch { app.preferences.setDecoderMode(it) } },
                        onSeekSecChange = { scope.launch { app.preferences.setDoubleTapSeekSec(it) } },
                        onDefaultSequentialChange = { scope.launch { app.preferences.setDefaultSequentialMode(it) } },
                        onConnectionCountChange = { scope.launch { app.preferences.setDefaultConnectionCount(it) } },
                        onTmdbApiKeyChange = { scope.launch { app.preferences.setTmdbApiKey(it) } },
                        isUnrestrictedBackground = isIgnoringBatteryOptimizations(),
                        onRequestUnrestrictedBackground = { requestBatteryOptimizationExemptionIfNeeded(force = true) },
                        currentVersion = BuildConfig.VERSION_NAME,
                        isCheckingForUpdate = isCheckingUpdate,
                        onCheckForUpdate = {
                            if (isCheckingUpdate) return@SettingsSheet
                            isCheckingUpdate = true
                            scope.launch {
                                val found = app.appUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
                                isCheckingUpdate = false
                                if (found != null) {
                                    showSettingsSheet = false
                                    downloadedUpdateApk = null
                                    updateError = null
                                    availableUpdate = found
                                } else {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "You're on the latest version (v${BuildConfig.VERSION_NAME})",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    )
                }

                availableUpdate?.let { update ->
                    AlertDialog(
                        onDismissRequest = {
                            if (!isDownloadingUpdate) availableUpdate = null
                        },
                        containerColor = ObsidianSurface,
                        titleContentColor = TextPrimary,
                        textContentColor = TextSecondary,
                        title = {
                            Column {
                                Text(
                                    text = "Update Available",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp,
                                    color = TextPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}  →  ${update.tagName}",
                                    color = ElectricTeal,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        },
                        text = {
                            Column {
                                if (update.releaseNotes.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 180.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(ObsidianCard)
                                            .verticalScroll(rememberScrollState())
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = update.releaseNotes,
                                            color = TextSecondary,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                }

                                if (isDownloadingUpdate) {
                                    val pct = (updateProgress * 100f).roundToInt()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.1f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(updateProgress.coerceIn(0.02f, 1f))
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(50))
                                                .background(ElectricTeal)
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    val sizeLabel = if (updateTotalBytes > 0L) {
                                        "${FormatUtils.formatBytes(updateDownloadedBytes)} / ${FormatUtils.formatBytes(updateTotalBytes)}"
                                    } else {
                                        FormatUtils.formatBytes(updateDownloadedBytes)
                                    }
                                    Text(
                                        text = "Downloading update $pct%  ·  $sizeLabel",
                                        color = ElectricTeal,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                } else if (downloadedUpdateApk != null) {
                                    Text(
                                        text = "Update downloaded and ready to install.",
                                        color = ElectricTeal,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                } else if (update.apkSizeBytes > 0L) {
                                    Text(
                                        text = "Download size: ${FormatUtils.formatBytes(update.apkSizeBytes)}",
                                        color = TextMuted,
                                        fontSize = 11.sp
                                    )
                                }

                                updateError?.let { err ->
                                    Spacer(Modifier.height(6.dp))
                                    Text(text = err, color = ErrorCrimson, fontSize = 11.sp)
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = !isDownloadingUpdate,
                                onClick = {
                                    val readyApk = downloadedUpdateApk
                                    if (readyApk != null && readyApk.exists()) {
                                        val launched = app.appUpdater.installApk(readyApk)
                                        if (!launched) {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Allow 'Install unknown apps' for Velox, then tap Install Update",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                        return@TextButton
                                    }
                                    isDownloadingUpdate = true
                                    updateError = null
                                    updateProgress = 0f
                                    updateDownloadedBytes = 0L
                                    updateTotalBytes = update.apkSizeBytes
                                    scope.launch {
                                        try {
                                            val apkFile = app.appUpdater.downloadUpdateApk(update) { frac, dl, total ->
                                                updateProgress = frac
                                                updateDownloadedBytes = dl
                                                updateTotalBytes = total
                                            }
                                            downloadedUpdateApk = apkFile
                                            isDownloadingUpdate = false
                                            withContext(Dispatchers.Main) {
                                                val launched = app.appUpdater.installApk(apkFile)
                                                if (!launched) {
                                                    Toast.makeText(
                                                        this@MainActivity,
                                                        "Allow 'Install unknown apps' for Velox, then tap Install Update",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            }
                                        } catch (e: Exception) {
                                            isDownloadingUpdate = false
                                            updateError = e.message ?: "Failed to download update"
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    text = when {
                                        isDownloadingUpdate -> "Downloading..."
                                        downloadedUpdateApk != null -> "Install Update"
                                        else -> "Update Now"
                                    },
                                    color = if (isDownloadingUpdate) TextMuted else VermilionPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        dismissButton = {
                            if (!isDownloadingUpdate) {
                                TextButton(onClick = { availableUpdate = null }) {
                                    Text("Later", color = TextSecondary)
                                }
                            }
                        }
                    )
                }

                pendingDeleteDownload?.let { target ->
                    AlertDialog(
                        onDismissRequest = { pendingDeleteDownload = null },
                        containerColor = ObsidianSurface,
                        titleContentColor = TextPrimary,
                        textContentColor = TextSecondary,
                        title = {
                            Text(
                                text = "Remove from Library?",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        },
                        text = {
                            Column {
                                Text(
                                    text = "Are you sure you want to remove \"${target.displayTitle.ifBlank { target.fileName }}\"?",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                                if (target.downloadStatus != DownloadStatus.SAVED && target.downloadedBytes > 0L) {
                                    Spacer(Modifier.size(14.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(ObsidianCard)
                                            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                                            .clickable { alsoDeleteStorageFile = !alsoDeleteStorageFile }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = alsoDeleteStorageFile,
                                            onCheckedChange = { alsoDeleteStorageFile = it },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = ErrorCrimson,
                                                uncheckedColor = TextMuted
                                            )
                                        )
                                        Column {
                                            Text(
                                                text = "Also delete file from storage",
                                                color = TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Permanently frees ${FormatUtils.formatBytes(target.downloadedBytes)} on device",
                                                color = TextMuted,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    app.downloadEngine.delete(target.id, deleteFile = alsoDeleteStorageFile)
                                    if (openDetailDownloadId == target.id) openDetailDownloadId = null
                                    pendingDeleteDownload = null
                                }
                            ) {
                                Text(
                                    text = if (alsoDeleteStorageFile) "Delete Permanently" else "Remove",
                                    color = ErrorCrimson,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingDeleteDownload = null }) {
                                Text("Cancel", color = TextSecondary)
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                val scheme = uri.scheme?.lowercase() ?: ""
                if (scheme == "http" || scheme == "https") {
                    val headers = buildMap {
                        intent.getStringExtra("Referer")?.let { put("Referer", it) }
                        intent.getStringExtra("Cookie")?.let { put("Cookie", it) }
                        intent.getStringExtra("User-Agent")?.let { put("User-Agent", it) }
                        intent.getBundleExtra("com.android.browser.headers")?.let { bundle ->
                            bundle.keySet().forEach { key ->
                                bundle.getString(key)?.let { value -> put(key, value) }
                            }
                        }
                    }
                    pendingIncoming.value = IncomingDownloadRequest(uri.toString(), headers)
                } else if (scheme == "content" || scheme == "file") {
                    val title = uri.lastPathSegment?.substringAfterLast('/') ?: "Local Video"
                    startActivity(PlayerActivity.createLocalIntent(this, uri, title))
                }
            }

            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
                val urlMatch = Regex("https?://\\S+").find(sharedText)?.value ?: return
                pendingIncoming.value = IncomingDownloadRequest(urlMatch)
            }
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(PowerManager::class.java) ?: return true
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun requestBatteryOptimizationExemptionIfNeeded(force: Boolean = false) {
        if (isIgnoringBatteryOptimizations()) return
        val prefs = getSharedPreferences("velox_runtime", MODE_PRIVATE)
        if (!force && prefs.getBoolean("asked_battery_opt", false)) return
        prefs.edit().putBoolean("asked_battery_opt", true).apply()
        runCatching {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }
    }
}
