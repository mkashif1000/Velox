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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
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
import com.velox.app.ui.components.VeloxLogoMark
import com.velox.app.ui.theme.ChampagneGold
import com.velox.app.ui.theme.CinemaAmber
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ErrorCrimson
import com.velox.app.ui.theme.InkOnPrimary
import com.velox.app.ui.theme.LuminousIvory
import com.velox.app.ui.theme.ObsidianBorder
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

    val featuredItem = remember(continueWatching, downloads) {
        continueWatching.firstOrNull() ?: downloads.firstOrNull { !it.posterUri.isNullOrBlank() } ?: downloads.firstOrNull()
    }
    val showHeroHeader = filter == LibraryFilter.ALL && featuredItem != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding()
    ) {
        // Pinned Clean Branded Top Bar (never collides with status bar when scrolling!)
        HomeTopBar(
            onOpenLocalVideoClick = onOpenLocalVideoClick,
            onOpenSettingsClick = onOpenSettingsClick,
            onAddLinkClick = onAddLinkClick,
            frostedOverlay = false
        )

        if (downloads.isEmpty()) {
            EmptyLibraryState(
                onAddLinkClick = onAddLinkClick,
                onOpenLocalVideoClick = onOpenLocalVideoClick
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 36.dp)
            ) {
                // Segmented Warm Ivory Pill Filter Strip
                item(key = "filter_strip") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 10.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(LibraryFilter.entries) { tab ->
                            val selected = filter == tab
                            val count = when (tab) {
                                LibraryFilter.ALL -> downloads.size
                                LibraryFilter.MOVIES -> movies.size
                                LibraryFilter.TV_SHOWS -> groupedTvShows.size
                                LibraryFilter.ACTIVE -> active.size
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) LuminousIvory else ObsidianCard)
                                    .border(
                                        1.dp,
                                        if (selected) LuminousIvory else ObsidianBorderSubtle,
                                        RoundedCornerShape(50)
                                    )
                                    .clickable { filter = tab }
                                    .padding(horizontal = 15.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) InkOnPrimary else TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                                if (count > 0 && tab != LibraryFilter.ALL) {
                                    Text(
                                        text = "$count",
                                        color = if (selected) InkOnPrimary.copy(alpha = 0.65f) else TextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // 0b. Netflix-Style Framed Cinema Poster Billboard (uncropped artwork, zero text collision!)
                if (showHeroHeader) {
                    val hero = featuredItem!!
                    item(key = "featured_hero") {
                        FeaturedCinemaHero(
                            item = hero,
                            onWatchClick = { onWatchDownload(hero) },
                            onOpenDetail = { onOpenDetail(hero) }
                        )
                    }
                }

                // Live Throughput Banner when actively downloading
                if (summary.activeCount > 0) {
                    item(key = "throughput_strip") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianCard)
                                .border(1.dp, ElectricTeal.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                    text = "${FormatUtils.formatSpeed(summary.totalSpeedBytesPerSec)}  ·  ${summary.activeCount} active",
                                    color = TextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(ObsidianCardElevated)
                                    .clickable(onClick = onPauseAllClick)
                                    .padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(13.dp))
                                Text("Pause all", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                // 1. Continue Watching Carousel (ALWAYS shown when you have in-progress titles, with press-and-hold quick actions!)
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
                            item {
                                SectionHeader("Movies", libraryMovies.size)
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(libraryMovies, key = { "m_${it.id}" }) { item ->
                                        CinemaPosterCard(
                                            item = item,
                                            onOpenDetail = { onOpenDetail(item) },
                                            onDownloadClick = if (item.downloadStatus == DownloadStatus.SAVED) {
                                                { onTogglePauseResume(item) }
                                            } else null,
                                            modifier = Modifier.width(124.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }

                        val libraryTv = groupTvShows(
                            tvShows.filter {
                                it.downloadStatus == DownloadStatus.COMPLETED || it.downloadStatus == DownloadStatus.SAVED
                            }
                        )
                        if (libraryTv.isNotEmpty()) {
                            item {
                                SectionHeader("TV Shows", libraryTv.size)
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(libraryTv, key = { "tv_${it.representative.id}" }) { group ->
                                        CinemaPosterCard(
                                            item = group.representative,
                                            onOpenDetail = { onOpenDetail(group.representative) },
                                            onDownloadClick = if (group.representative.downloadStatus == DownloadStatus.SAVED) {
                                                { onTogglePauseResume(group.representative) }
                                            } else null,
                                            badgeOverride = if (group.episodeCount > 1) "${group.episodeCount} EPS" else null,
                                            modifier = Modifier.width(124.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }

                    LibraryFilter.MOVIES -> {
                        if (movies.isEmpty()) {
                            item {
                                EmptyFilterState(
                                    title = "No movies yet",
                                    subtitle = "Add a direct movie link or local folder to build your cinema library.",
                                    actionLabel = "Add Movie Link",
                                    onAction = onAddLinkClick
                                )
                            }
                        } else {
                            val rows = movies.chunked(3)
                            items(rows.size, key = { "mrow_$it" }) { rowIdx ->
                                val rowItems = rows[rowIdx]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { item ->
                                        CinemaPosterCard(
                                            item = item,
                                            onOpenDetail = { onOpenDetail(item) },
                                            onDownloadClick = if (item.downloadStatus == DownloadStatus.SAVED) {
                                                { onTogglePauseResume(item) }
                                            } else null,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    LibraryFilter.TV_SHOWS -> {
                        if (groupedTvShows.isEmpty()) {
                            item {
                                EmptyFilterState(
                                    title = "No TV shows yet",
                                    subtitle = "Add an episode link or local folder and Velox will group episodes by season automatically.",
                                    actionLabel = "Add Episode Link",
                                    onAction = onAddLinkClick
                                )
                            }
                        } else {
                            val rows = groupedTvShows.chunked(3)
                            items(rows.size, key = { "tvrow_$it" }) { rowIdx ->
                                val rowItems = rows[rowIdx]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { group ->
                                        CinemaPosterCard(
                                            item = group.representative,
                                            onOpenDetail = { onOpenDetail(group.representative) },
                                            onDownloadClick = if (group.representative.downloadStatus == DownloadStatus.SAVED) {
                                                { onTogglePauseResume(group.representative) }
                                            } else null,
                                            badgeOverride = if (group.episodeCount > 1) "${group.episodeCount} EPS" else null,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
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
private fun HomeTopBar(
    onOpenLocalVideoClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onAddLinkClick: () -> Unit,
    frostedOverlay: Boolean
) {
    val pillBg = if (frostedOverlay) Color.Black.copy(alpha = 0.48f) else ObsidianCard
    val pillBorder = if (frostedOverlay) Color.White.copy(alpha = 0.16f) else ObsidianBorderSubtle

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            VeloxLogoMark(size = 32.dp)
            Text(
                text = "Velox",
                color = LuminousIvory,
                fontSize = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(pillBg)
                    .border(1.dp, pillBorder, CircleShape)
                    .clickable(onClick = onOpenLocalVideoClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.FolderOpen,
                    contentDescription = "Local Library",
                    tint = LuminousIvory.copy(alpha = 0.9f),
                    modifier = Modifier.size(19.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(pillBg)
                    .border(1.dp, pillBorder, CircleShape)
                    .clickable(onClick = onOpenSettingsClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = LuminousIvory.copy(alpha = 0.9f),
                    modifier = Modifier.size(19.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(pillBg)
                    .border(1.dp, ChampagneGold.copy(alpha = 0.55f), CircleShape)
                    .clickable(onClick = onAddLinkClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Add Link",
                    tint = ChampagneGold,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun FeaturedCinemaHero(
    item: DownloadEntity,
    onWatchClick: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val parsed = remember(item.fileName) { MediaFilenameParser.parse(item.fileName) }
    val title = item.displayTitle.ifBlank { parsed.cleanTitle.ifBlank { item.fileName } }
    val year = item.year.ifBlank { parsed.year ?: "" }
    val seasonEpTag = when {
        item.seasonNumber != null && item.episodeNumber != null ->
            "S${item.seasonNumber.toString().padStart(2, '0')}E${item.episodeNumber.toString().padStart(2, '0')}"
        else -> parsed.seasonEpisodeTag
    }
    val hasProgress = item.lastPositionMs > 3000L

    // Iconic Netflix-style Framed Cinema Billboard Card (shows full uncropped poster, zero text clash!)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .height(448.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenDetail)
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
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.36f to Color.Transparent,
                            0.54f to ObsidianVoid.copy(alpha = 0.88f),
                            0.72f to ObsidianVoid.copy(alpha = 0.98f),
                            1.0f to ObsidianVoid
                        )
                    )
                )
        )

        // Centered Editorial Bottom Lockup + Netflix Play / Details Buttons
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val eyebrow = listOfNotNull(
                if (hasProgress) "CONTINUE WATCHING" else "FEATURED",
                seasonEpTag
            ).joinToString("  ·  ")
            Text(
                text = eyebrow,
                color = ChampagneGold,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = title,
                color = LuminousIvory,
                fontSize = 27.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.6).sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 30.sp
            )

            Spacer(Modifier.height(5.dp))

            val metaLine = buildList {
                if (year.isNotBlank()) add(year)
                if (item.rating.isNotBlank()) add("★ ${item.rating}")
                if (item.genres.isNotBlank()) add(item.genres)
                parsed.qualityBadges.take(2).forEach { add(it) }
            }.joinToString("  ·  ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasProgress && item.durationMs > 0L) {
                Spacer(Modifier.height(10.dp))
                val heroFrac = (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.04f, 1f)
                val remaining = (item.durationMs - item.lastPositionMs).coerceAtLeast(0L)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(heroFrac)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(ChampagneGold)
                        )
                    }
                    Text(
                        text = "${FormatUtils.formatDuration(remaining)} left",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Primary Pure White Play Pill (Netflix Signature!)
                Row(
                    modifier = Modifier
                        .weight(1.2f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LuminousIvory)
                        .clickable(onClick = onWatchClick),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = InkOnPrimary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (hasProgress) "Resume" else "Play",
                        color = InkOnPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Secondary Dark Charcoal Details Pill
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenDetail),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = LuminousIvory, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Details",
                        color = LuminousIvory,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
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
        (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.06f, 1f)
    } else 0.08f

    val remaining = (item.durationMs - item.lastPositionMs).coerceAtLeast(0L)
    val sub = if (item.durationMs > 0L) "${FormatUtils.formatDuration(remaining)} left"
    else "Resume ${FormatUtils.formatDuration(item.lastPositionMs)}"

    // Sleek Wide Horizontal Continue Watching Cinema Card (zero empty void, crisp progress bar, press-and-hold menu!)
    Box {
        Row(
            modifier = Modifier
                .width(272.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianCard)
                .border(1.dp, ObsidianBorderSubtle, RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = onWatchClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showContextMenu = true
                    }
                )
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Crisp 2:3 Poster Thumbnail with subtle Play indicator
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(84.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp)),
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
                        .background(Color.Black.copy(alpha = 0.25f))
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = LuminousIvory, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (seasonEpTag != null) {
                        Text(
                            text = seasonEpTag,
                            color = ChampagneGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                    } else {
                        Text(
                            text = "MOVIE",
                            color = ChampagneGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable(onClick = onDismissClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Remove from Continue Watching",
                            tint = TextMuted,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Spacer(Modifier.height(3.dp))

                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(2.dp))

                Text(
                    text = sub,
                    color = TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1
                )

                Spacer(Modifier.height(10.dp))

                // Crisp Amber-Gold Watch Progress Track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(watchedFrac)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(ChampagneGold)
                    )
                }
            }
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
private fun CinemaPosterCard(
    item: DownloadEntity,
    onOpenDetail: () -> Unit,
    onDownloadClick: (() -> Unit)? = null,
    badgeOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val parsed = remember(item.fileName) { MediaFilenameParser.parse(item.fileName) }
    val title = item.displayTitle.ifBlank { parsed.cleanTitle.ifBlank { item.fileName } }
    val year = item.year.ifBlank { parsed.year ?: "" }
    val topBadge = badgeOverride ?: parsed.qualityBadges.firstOrNull()
    val watchedFrac = if (item.durationMs > 0L) {
        (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier.clickable(onClick = onOpenDetail)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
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
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.28f),
                                0.35f to Color.Transparent,
                                0.72f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            )

            // Top-Left Quality / Episode Count Micro-Badge
            if (topBadge != null) {
                val isPremium = topBadge == "4K" || topBadge == "DV" || topBadge == "HDR"
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = topBadge,
                        color = when {
                            badgeOverride != null -> ElectricTeal
                            isPremium -> CinemaAmber
                            else -> Color.White.copy(alpha = 0.92f)
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    )
                }
            }

            // Top-Right Rating Pill
            if (item.rating.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(10.dp))
                    Text(item.rating, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Bottom-Right Quick Download Button for Saved Links
            if (onDownloadClick != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.76f))
                        .border(1.dp, ElectricTeal.copy(alpha = 0.55f), CircleShape)
                        .clickable(onClick = onDownloadClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download",
                        tint = ElectricTeal,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Bottom Watch Progress Strip
            if (watchedFrac > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .background(Color.White.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(watchedFrac)
                            .fillMaxHeight()
                            .background(LuminousIvory)
                    )
                }
            }
        }

        Spacer(Modifier.height(7.dp))
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val subLine = when {
            item.downloadStatus == DownloadStatus.SAVED -> listOfNotNull(year.takeIf { it.isNotBlank() }, "Saved").joinToString(" · ")
            year.isNotBlank() -> year
            else -> ""
        }
        if (subLine.isNotBlank()) {
            Text(
                text = subLine,
                color = if (item.downloadStatus == DownloadStatus.SAVED) ElectricTeal.copy(alpha = 0.85f) else TextMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
        VeloxLogoMark(size = 64.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Your cinema library awaits",
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Paste a direct link, send from Firefox, or scan a local folder to watch movies and shows immediately.",
            color = TextSecondary,
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(LuminousIvory)
                    .clickable(onClick = onAddLinkClick)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text("Add Link", color = InkOnPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ObsidianCard)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(50))
                    .clickable(onClick = onOpenLocalVideoClick)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text("Local Folders", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
