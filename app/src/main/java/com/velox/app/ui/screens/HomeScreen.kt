package com.velox.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velox.app.data.DownloadEntity
import com.velox.app.data.DownloadStatus
import com.velox.app.download.ActiveTransferSummary
import com.velox.app.ui.components.DownloadCard
import com.velox.app.ui.components.PosterArt
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ErrorCrimson
import com.velox.app.ui.theme.ObsidianBorderSubtle
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianCardElevated
import com.velox.app.ui.theme.ObsidianSurface
import com.velox.app.ui.theme.ObsidianVoid
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VermilionPrimary
import com.velox.app.util.FormatUtils
import com.velox.app.util.MediaFilenameParser

private enum class LibraryFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    TV_SHOWS("TV Shows"),
    ACTIVE("Active")
}

private fun DownloadEntity.isTvShow(): Boolean {
    if (mediaType.equals("TV Show", ignoreCase = true)) return true
    if (seasonNumber != null || episodeNumber != null) return true
    return MediaFilenameParser.parse(fileName).isSeries
}

private data class GroupedShow(
    val representative: DownloadEntity,
    val episodeCount: Int
)

private fun groupTvShows(items: List<DownloadEntity>): List<GroupedShow> {
    if (items.isEmpty()) return emptyList()
    return items.groupBy { dl ->
        dl.displayTitle.ifBlank { MediaFilenameParser.parse(dl.fileName).cleanTitle }
            .trim()
            .lowercase()
    }.values.map { eps ->
        val rep = eps.firstOrNull { it.lastPositionMs > 0L }
            ?: eps.sortedWith(compareBy({ it.seasonNumber ?: 999 }, { it.episodeNumber ?: 999 })).first()
        GroupedShow(representative = rep, episodeCount = eps.size)
    }
}

@Composable
fun HomeScreen(
    downloads: List<DownloadEntity>,
    summary: ActiveTransferSummary,
    onAddLinkClick: () -> Unit,
    onOpenLocalVideoClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onPauseAllClick: () -> Unit,
    onOpenDetail: (DownloadEntity) -> Unit,
    onWatchDownload: (DownloadEntity) -> Unit,
    onTogglePauseResume: (DownloadEntity) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit,
    onRemoveFromContinueWatching: (DownloadEntity) -> Unit = {},
    onMarkItemWatched: (DownloadEntity, Boolean) -> Unit = { _, _ -> },
    onMarkSeasonWatched: (DownloadEntity) -> Unit = {}
) {
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }

    val continueWatching = remember(downloads) {
        downloads.filter { dl ->
            dl.lastPositionMs > 3000L &&
                (dl.durationMs <= 0L || dl.lastPositionMs < dl.durationMs * 0.92f)
        }
    }
    val movies = remember(downloads) { downloads.filter { !it.isTvShow() } }
    val tvShows = remember(downloads) { downloads.filter { it.isTvShow() } }
    val groupedTvShows = remember(tvShows) { groupTvShows(tvShows) }
    val active = remember(downloads) {
        downloads.filter {
            it.downloadStatus == DownloadStatus.DOWNLOADING ||
                it.downloadStatus == DownloadStatus.QUEUED ||
                it.downloadStatus == DownloadStatus.PAUSED ||
                it.downloadStatus == DownloadStatus.FAILED
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding()
    ) {
        // Editorial Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Velox",
                color = TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                modifier = Modifier.weight(1f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ObsidianCard)
                        .border(1.dp, ObsidianBorderSubtle, CircleShape)
                        .clickable(onClick = onOpenLocalVideoClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.FolderOpen,
                        contentDescription = "Open Local Video",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ObsidianCard)
                        .border(1.dp, ObsidianBorderSubtle, CircleShape)
                        .clickable(onClick = onOpenSettingsClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(VermilionPrimary)
                        .clickable(onClick = onAddLinkClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Add Link",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Minimalist Editorial Filter Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            LibraryFilter.entries.forEach { tab ->
                val selected = filter == tab
                val count = when (tab) {
                    LibraryFilter.ALL -> downloads.size
                    LibraryFilter.MOVIES -> movies.size
                    LibraryFilter.TV_SHOWS -> groupedTvShows.size
                    LibraryFilter.ACTIVE -> active.size
                }
                Column(
                    modifier = Modifier
                        .clickable { filter = tab }
                        .padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) TextPrimary else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                        if (count > 0 && tab != LibraryFilter.ALL) {
                            Text(
                                text = "$count",
                                color = if (selected) VermilionPrimary else TextMuted.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) VermilionPrimary else Color.Transparent)
                    )
                }
            }
        }

        HorizontalDivider(color = ObsidianBorderSubtle, thickness = 1.dp)

        // Subtle Live Throughput Strip when downloading
        if (summary.activeCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianCard.copy(alpha = 0.6f))
                    .padding(horizontal = 20.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ElectricTeal)
                    )
                    Text(
                        text = "${FormatUtils.formatSpeed(summary.totalSpeedBytesPerSec)}  ·  ${summary.activeCount} downloading",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ObsidianCardElevated)
                        .clickable(onClick = onPauseAllClick)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                    Text("Pause all", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            HorizontalDivider(color = ObsidianBorderSubtle, thickness = 1.dp)
        }

        if (downloads.isEmpty()) {
            EmptyLibraryState(
                onAddLinkClick = onAddLinkClick,
                onOpenLocalVideoClick = onOpenLocalVideoClick
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // 1. Continue Watching Carousel at Top (when on All tab)
                if (filter == LibraryFilter.ALL && continueWatching.isNotEmpty()) {
                    item {
                        SectionHeader("Continue Watching", continueWatching.size)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(continueWatching, key = { "cw_${it.id}" }) { item ->
                                ContinueWatchingCard(
                                    item = item,
                                    onWatchClick = { onWatchDownload(item) },
                                    onOpenDetail = { onOpenDetail(item) },
                                    onDismissClick = { onRemoveFromContinueWatching(item) },
                                    onMarkWatched = { onMarkItemWatched(item, true) },
                                    onMarkUnwatched = { onMarkItemWatched(item, false) },
                                    onMarkSeasonWatched = { onMarkSeasonWatched(item) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }

                // 2. Filtered or Grouped Downloading + Movies + TV Shows
                when (filter) {
                    LibraryFilter.ALL -> {
                        if (active.isNotEmpty()) {
                            item { SectionHeader("Downloading", active.size) }
                            items(active, key = { "dl_${it.id}" }) { item ->
                                DownloadCard(
                                    item = item,
                                    onOpenDetail = { onOpenDetail(item) },
                                    onWatchClick = { onWatchDownload(item) },
                                    onTogglePauseResume = { onTogglePauseResume(item) },
                                    onDeleteClick = { onDeleteDownload(item) },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }

                        val libraryMovies = movies.filter {
                            it.downloadStatus == DownloadStatus.COMPLETED || it.downloadStatus == DownloadStatus.SAVED
                        }
                        if (libraryMovies.isNotEmpty()) {
                            item { SectionHeader("Movies", libraryMovies.size) }
                            items(libraryMovies, key = { "m_${it.id}" }) { item ->
                                DownloadCard(
                                    item = item,
                                    onOpenDetail = { onOpenDetail(item) },
                                    onWatchClick = { onWatchDownload(item) },
                                    onTogglePauseResume = { onTogglePauseResume(item) },
                                    onDeleteClick = { onDeleteDownload(item) },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }

                        val libraryTv = groupTvShows(
                            tvShows.filter {
                                it.downloadStatus == DownloadStatus.COMPLETED || it.downloadStatus == DownloadStatus.SAVED
                            }
                        )
                        if (libraryTv.isNotEmpty()) {
                            item { SectionHeader("TV Shows", libraryTv.size) }
                            items(libraryTv, key = { "tv_${it.representative.id}" }) { group ->
                                DownloadCard(
                                    item = group.representative,
                                    onOpenDetail = { onOpenDetail(group.representative) },
                                    onWatchClick = { onWatchDownload(group.representative) },
                                    onTogglePauseResume = { onTogglePauseResume(group.representative) },
                                    onDeleteClick = { onDeleteDownload(group.representative) },
                                    badgeOverride = if (group.episodeCount > 1) "${group.episodeCount} EPS" else null,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    LibraryFilter.MOVIES -> {
                        if (movies.isEmpty()) {
                            item {
                                EmptyFilterState(
                                    title = "No movies yet",
                                    subtitle = "Add a direct movie link to stream or save it for later.",
                                    actionLabel = "Add Movie Link",
                                    onAction = onAddLinkClick
                                )
                            }
                        } else {
                            items(movies, key = { "fm_${it.id}" }) { item ->
                                DownloadCard(
                                    item = item,
                                    onOpenDetail = { onOpenDetail(item) },
                                    onWatchClick = { onWatchDownload(item) },
                                    onTogglePauseResume = { onTogglePauseResume(item) },
                                    onDeleteClick = { onDeleteDownload(item) },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    LibraryFilter.TV_SHOWS -> {
                        if (groupedTvShows.isEmpty()) {
                            item {
                                EmptyFilterState(
                                    title = "No TV shows yet",
                                    subtitle = "Add an episode link and Velox will automatically detect the show, season & episodes.",
                                    actionLabel = "Add Episode Link",
                                    onAction = onAddLinkClick
                                )
                            }
                        } else {
                            items(groupedTvShows, key = { "ftv_${it.representative.id}" }) { group ->
                                DownloadCard(
                                    item = group.representative,
                                    onOpenDetail = { onOpenDetail(group.representative) },
                                    onWatchClick = { onWatchDownload(group.representative) },
                                    onTogglePauseResume = { onTogglePauseResume(group.representative) },
                                    onDeleteClick = { onDeleteDownload(group.representative) },
                                    badgeOverride = if (group.episodeCount > 1) "${group.episodeCount} EPS" else null,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    LibraryFilter.ACTIVE -> {
                        if (active.isEmpty()) {
                            item {
                                EmptyFilterState(
                                    title = "No active downloads",
                                    subtitle = "Downloads in progress, paused, or queued will appear here.",
                                    actionLabel = "Add Link",
                                    onAction = onAddLinkClick
                                )
                            }
                        } else {
                            items(active, key = { "fa_${it.id}" }) { item ->
                                DownloadCard(
                                    item = item,
                                    onOpenDetail = { onOpenDetail(item) },
                                    onWatchClick = { onWatchDownload(item) },
                                    onTogglePauseResume = { onTogglePauseResume(item) },
                                    onDeleteClick = { onDeleteDownload(item) },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "$count",
            color = TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueWatchingCard(
    item: DownloadEntity,
    onWatchClick: () -> Unit,
    onOpenDetail: () -> Unit,
    onDismissClick: () -> Unit,
    onMarkWatched: () -> Unit = {},
    onMarkUnwatched: () -> Unit = {},
    onMarkSeasonWatched: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var showContextMenu by remember { mutableStateOf(false) }
    val parsed = remember(item.fileName) { MediaFilenameParser.parse(item.fileName) }
    val title = item.displayTitle.ifBlank { parsed.cleanTitle.ifBlank { item.fileName } }
    val isSeries = item.isTvShow()
    val seasonNum = item.seasonNumber ?: parsed.season
    val seasonEpTag = when {
        item.seasonNumber != null && item.episodeNumber != null ->
            "S${item.seasonNumber.toString().padStart(2, '0')}E${item.episodeNumber.toString().padStart(2, '0')}"
        item.episodeNumber != null -> "E${item.episodeNumber.toString().padStart(2, '0')}"
        else -> parsed.seasonEpisodeTag
    }
    val watchedFrac = if (item.durationMs > 0L) {
        (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0.05f

    // True 2:3 Portrait Cinema Poster Card so movie & show posters display uncropped!
    Box {
        Column(
            modifier = Modifier
                .width(136.dp)
                .combinedClickable(
                    onClick = onOpenDetail,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showContextMenu = true
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .combinedClickable(
                        onClick = onWatchClick,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showContextMenu = true
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
            PosterArt(
                posterUri = item.posterUri,
                title = title,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.20f), Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )
            // TV Show Episode Badge (e.g. S01E01)
            if (seasonEpTag != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = seasonEpTag,
                        color = ElectricTeal,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    )
                }
            }
            // Subtle Remove from Continue Watching (×) button in top-right (aligned with S01E01 badge!)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(onClick = onDismissClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Remove from Continue Watching",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(13.dp)
                )
            }
            // Centered Translucent Play Circle
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = Color.White, modifier = Modifier.size(24.dp))
            }
            // Watch progress bar along bottom edge of poster
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color.White.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(watchedFrac)
                        .fillMaxHeight()
                        .background(VermilionPrimary)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val remaining = (item.durationMs - item.lastPositionMs).coerceAtLeast(0L)
        val sub = if (item.durationMs > 0L) "${FormatUtils.formatDuration(remaining)} left"
        else "Resume ${FormatUtils.formatDuration(item.lastPositionMs)}"
        Text(
            text = sub,
            color = TextMuted,
            fontSize = 11.sp,
            maxLines = 1
        )
        }

        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
            containerColor = ObsidianSurface
        ) {
            DropdownMenuItem(
                text = { Text("Go to Details", color = TextPrimary, fontSize = 14.sp) },
                leadingIcon = {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(19.dp))
                },
                onClick = {
                    showContextMenu = false
                    onOpenDetail()
                }
            )
            if (isSeries) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (seasonEpTag != null) "Mark $seasonEpTag as Watched" else "Mark Episode as Watched",
                            color = TextPrimary,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(19.dp))
                    },
                    onClick = {
                        showContextMenu = false
                        onMarkWatched()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (seasonNum != null) "Mark Season $seasonNum as Watched" else "Mark Season as Watched",
                            color = TextPrimary,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(19.dp))
                    },
                    onClick = {
                        showContextMenu = false
                        onMarkSeasonWatched()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Mark Episode as Unwatched", color = TextPrimary, fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Replay, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(19.dp))
                    },
                    onClick = {
                        showContextMenu = false
                        onMarkUnwatched()
                    }
                )
            } else {
                DropdownMenuItem(
                    text = { Text("Mark as Watched", color = TextPrimary, fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(19.dp))
                    },
                    onClick = {
                        showContextMenu = false
                        onMarkWatched()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Mark as Unwatched", color = TextPrimary, fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Replay, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(19.dp))
                    },
                    onClick = {
                        showContextMenu = false
                        onMarkUnwatched()
                    }
                )
            }
            HorizontalDivider(color = ObsidianBorderSubtle)
            DropdownMenuItem(
                text = { Text("Remove from Continue Watching", color = ErrorCrimson, fontSize = 14.sp) },
                leadingIcon = {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(19.dp))
                },
                onClick = {
                    showContextMenu = false
                    onDismissClick()
                }
            )
        }
    }
}

@Composable
private fun EmptyFilterState(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 84.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = TextMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(ObsidianCard)
                .clickable(onClick = onAction)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(actionLabel, color = ElectricTeal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun EmptyLibraryState(
    onAddLinkClick: () -> Unit,
    onOpenLocalVideoClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(ObsidianCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = VermilionPrimary,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Nothing in your library",
            color = TextPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Paste a direct video link or send downloads from Firefox to start watching immediately.",
            color = TextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(VermilionPrimary)
                    .clickable(onClick = onAddLinkClick)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text("Add Link", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ObsidianCard)
                    .clickable(onClick = onOpenLocalVideoClick)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text("Local File", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
