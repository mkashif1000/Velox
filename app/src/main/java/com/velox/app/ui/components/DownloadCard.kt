package com.velox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velox.app.data.DownloadEntity
import com.velox.app.data.DownloadStatus
import com.velox.app.ui.theme.ChampagneGold
import com.velox.app.ui.theme.CinemaAmber
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ErrorCrimson
import com.velox.app.ui.theme.LuminousIvory
import com.velox.app.ui.theme.ObsidianBorderSubtle
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianCardElevated
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VermilionPrimary
import com.velox.app.util.FormatUtils
import com.velox.app.util.MediaFilenameParser
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Rich Cinema Download Card:
 * - Displays actual movie/show Poster (from metadata search) with quick Play overlay.
 * - Shows parsed Title, Season/Episode tag, Year, ★ Rating, and Genres.
 * - Tapping the Poster plays immediately; tapping the Card opens the Netflix-style Detail page.
 */
@Composable
fun DownloadCard(
    item: DownloadEntity,
    onOpenDetail: () -> Unit,
    onWatchClick: () -> Unit,
    onTogglePauseResume: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeOverride: String? = null
) {
    val status = item.downloadStatus
    val isDownloading = status == DownloadStatus.DOWNLOADING || status == DownloadStatus.QUEUED
    val isCompleted = status == DownloadStatus.COMPLETED
    val isFailed = status == DownloadStatus.FAILED

    val ext = item.fileName.substringAfterLast('.', "VID").uppercase(Locale.US).take(4)
    val parsed = MediaFilenameParser.parse(item.fileName)
    val shownTitle = item.displayTitle.ifBlank { parsed.cleanTitle.ifBlank { item.fileName } }
    val seasonEpTag = when {
        item.seasonNumber != null && item.episodeNumber != null ->
            "S${item.seasonNumber.toString().padStart(2, '0')}E${item.episodeNumber.toString().padStart(2, '0')}"
        item.episodeNumber != null -> "E${item.episodeNumber.toString().padStart(2, '0')}"
        else -> parsed.seasonEpisodeTag
    }
    val shownYear = item.year.ifBlank { parsed.year ?: "" }

    val watchedFraction = if (item.durationMs > 0L) {
        (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianCard)
            .border(1.dp, ObsidianBorderSubtle, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenDetail)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Poster / Play Thumbnail (tapping plays immediately!)
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(108.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onWatchClick),
                contentAlignment = Alignment.Center
            ) {
                PosterArt(
                    posterUri = item.posterUri,
                    title = shownTitle,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.12f), Color.Transparent, Color.Black.copy(alpha = 0.62f))
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                val posterBadge = badgeOverride ?: seasonEpTag ?: ext
                Text(
                    text = posterBadge,
                    color = ChampagneGold,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shownTitle,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp
                )

                // Metadata Row: Year · ★ Rating · Genres
                val metaParts = listOfNotNull(
                    shownYear.takeIf { it.isNotBlank() },
                    item.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                    item.genres.takeIf { it.isNotBlank() },
                    item.mediaType.takeIf { it.isNotBlank() && item.genres.isBlank() }
                )
                if (metaParts.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = metaParts.joinToString("  ·  "),
                        color = if (item.rating.isNotBlank()) CinemaAmber else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Technical Quality Micro-Badges (4K, 1080p, DV, HDR, WEB-DL, BluRay, Atmos, DDP, HEVC)
                if (parsed.qualityBadges.isNotEmpty()) {
                    Spacer(Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        parsed.qualityBadges.forEach { badge ->
                            val isPremium = badge == "4K" || badge == "DV" || badge == "HDR10+" || badge == "HDR" || badge == "Atmos"
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isPremium) Color(0xFF282015) else ObsidianCardElevated)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = badge,
                                    color = if (isPremium) CinemaAmber else TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.3.sp
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(5.dp))

                val pct = (item.progressFraction * 100).roundToInt()
                val sizeLine = when (status) {
                    DownloadStatus.SAVED -> "Link saved  ·  Ready to download"
                    DownloadStatus.DOWNLOADING ->
                        "$pct%  ·  ${FormatUtils.formatBytes(item.downloadedBytes)} / ${FormatUtils.formatBytes(item.totalBytes)}"
                    DownloadStatus.COMPLETED -> {
                        val dur = if (item.durationMs > 0L) "  ·  ${FormatUtils.formatDuration(item.durationMs)}" else ""
                        "Offline  ·  ${FormatUtils.formatBytes(item.totalBytes)}$dur"
                    }
                    DownloadStatus.PAUSED ->
                        "Paused $pct%  ·  ${FormatUtils.formatBytes(item.downloadedBytes)}"
                    DownloadStatus.QUEUED -> "Connecting..."
                    DownloadStatus.FAILED -> item.errorMessage ?: "Download failed"
                }

                Text(
                    text = sizeLine,
                    color = when {
                        isFailed -> ErrorCrimson
                        isDownloading || status == DownloadStatus.SAVED -> ElectricTeal
                        else -> TextSecondary
                    },
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Clean Single-Semantic Progress Bar (Arctic Blue = download progress; Luminous Ivory = watch progress once offline)
                if (status != DownloadStatus.SAVED || watchedFraction > 0f) {
                    Spacer(Modifier.height(8.dp))
                    val barFrac = if (isCompleted) watchedFraction else item.progressFraction
                    val barColor = when {
                        isFailed -> ErrorCrimson
                        isCompleted -> LuminousIvory
                        else -> ElectricTeal
                    }
                    if (barFrac > 0f || !isCompleted) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.09f))
                        ) {
                            if (barFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(barFrac.coerceIn(0.03f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(50))
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Bottom Telemetry + Action Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val footer = when (status) {
                        DownloadStatus.SAVED -> "Tap download or play"
                        DownloadStatus.DOWNLOADING -> {
                            val remaining = (item.totalBytes - item.downloadedBytes).coerceAtLeast(0L)
                            val eta = FormatUtils.formatEta(remaining, item.speedBytesPerSec)
                            "${FormatUtils.formatSpeed(item.speedBytesPerSec)}  ·  $eta"
                        }
                        DownloadStatus.COMPLETED -> {
                            if (item.durationMs > 0L && item.lastPositionMs >= item.durationMs * 0.92f) "Watched ✓"
                            else if (item.lastPositionMs > 3000L) "Resume ${FormatUtils.formatDuration(item.lastPositionMs)}"
                            else "Tap for details"
                        }
                        DownloadStatus.PAUSED -> {
                            if (item.lastPositionMs > 3000L) "Resume ${FormatUtils.formatDuration(item.lastPositionMs)}"
                            else "${item.connectionCount}x Sequential"
                        }
                        DownloadStatus.QUEUED -> "Preparing stream..."
                        DownloadStatus.FAILED -> "Tap retry"
                    }

                    Text(
                        text = footer,
                        color = TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(Modifier.width(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (status == DownloadStatus.SAVED) {
                            Row(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(ElectricTeal.copy(alpha = 0.14f))
                                    .clickable(onClick = onTogglePauseResume)
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Download",
                                    tint = ElectricTeal,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Download",
                                    color = ElectricTeal,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else if (!isCompleted) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (isFailed) ErrorCrimson.copy(alpha = 0.14f) else ElectricTeal.copy(alpha = 0.16f))
                                    .border(1.dp, if (isFailed) ErrorCrimson.copy(alpha = 0.35f) else ElectricTeal.copy(alpha = 0.35f), CircleShape)
                                    .clickable(onClick = onTogglePauseResume),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        isDownloading -> Icons.Rounded.Pause
                                        isFailed -> Icons.Rounded.Refresh
                                        else -> Icons.Rounded.Download
                                    },
                                    contentDescription = "Pause/Resume",
                                    tint = if (isFailed) ErrorCrimson else ElectricTeal,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.04f))
                                .clickable(onClick = onDeleteClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
