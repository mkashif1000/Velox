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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velox.app.data.DownloadEntity
import com.velox.app.data.DownloadStatus
import com.velox.app.ui.theme.ChampagneGold
import com.velox.app.ui.theme.ChampagneGoldDim
import com.velox.app.ui.theme.ErrorCrimson
import com.velox.app.ui.theme.LuminousIvory
import com.velox.app.ui.theme.ObsidianBorderSubtle
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.util.FormatUtils
import com.velox.app.util.MediaFilenameParser
import kotlin.math.roundToInt

/**
 * v3.0 Ultra-Clean Minimalist Transfer Row (Noir Carbon & Warm Amber, zero clutter):
 * - Unobstructed 2:3 poster art (no noisy play circle covering faces!)
 * - Crisp 3-row precision stack: Title + Tag | Slim progress bar | Telemetry + Actions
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
    val isSaved = status == DownloadStatus.SAVED

    val parsed = remember(item.fileName) { MediaFilenameParser.parse(item.fileName) }
    val shownTitle = item.displayTitle.ifBlank { parsed.cleanTitle.ifBlank { item.fileName } }
    val seasonEpTag = when {
        item.seasonNumber != null && item.episodeNumber != null ->
            "S${item.seasonNumber.toString().padStart(2, '0')}E${item.episodeNumber.toString().padStart(2, '0')}"
        item.episodeNumber != null -> "E${item.episodeNumber.toString().padStart(2, '0')}"
        else -> parsed.seasonEpisodeTag
    }
    val topTag = badgeOverride ?: seasonEpTag ?: parsed.qualityBadges.firstOrNull()
    val shownYear = item.year.ifBlank { parsed.year ?: "" }
    val watchedFraction = if (item.durationMs > 0L) {
        (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianCard)
            .border(1.dp, ObsidianBorderSubtle, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenDetail)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Clean, Unobstructed 2:3 Poster Thumbnail (tap to play immediately)
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(84.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                .clickable(onClick = onWatchClick)
        ) {
            PosterArt(
                posterUri = item.posterUri,
                title = shownTitle,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            // Line 1: Title + Clean Inline Tag (S01E01 / 1080p)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = shownTitle,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (topTag != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(ChampagneGoldDim)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = topTag,
                            color = ChampagneGold,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(3.dp))

            // Line 2: Compact Metadata (Year · Quality · Size)
            val pct = (item.progressFraction * 100).roundToInt()
            val metaLine = buildList {
                if (shownYear.isNotBlank()) add(shownYear)
                parsed.qualityBadges.take(2).forEach { badge ->
                    if (badge != topTag) add(badge)
                }
                if (item.totalBytes > 0L) add(FormatUtils.formatBytes(item.totalBytes))
            }.joinToString("  ·  ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    color = TextMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Line 3: Whisper-Slim Progress Track (Warm Amber = download, Warm Ivory = watched)
            if (!isSaved || watchedFraction > 0f) {
                Spacer(Modifier.height(9.dp))
                val barFrac = if (isCompleted) watchedFraction else item.progressFraction
                val barColor = when {
                    isFailed -> ErrorCrimson
                    isCompleted -> LuminousIvory
                    else -> ChampagneGold
                }
                if (barFrac > 0f || !isCompleted) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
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

            // Line 4: Status Telemetry + Primary Action / Quiet Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val statusText = when (status) {
                    DownloadStatus.SAVED -> "Link saved"
                    DownloadStatus.DOWNLOADING -> {
                        val remaining = (item.totalBytes - item.downloadedBytes).coerceAtLeast(0L)
                        val eta = FormatUtils.formatEta(remaining, item.speedBytesPerSec)
                        "$pct%  ·  ${FormatUtils.formatSpeed(item.speedBytesPerSec)}  ·  $eta"
                    }
                    DownloadStatus.COMPLETED -> {
                        if (item.durationMs > 0L && item.lastPositionMs >= item.durationMs * 0.92f) "Watched"
                        else if (item.lastPositionMs > 3000L) "Resume ${FormatUtils.formatDuration(item.lastPositionMs)}"
                        else "Offline ready"
                    }
                    DownloadStatus.PAUSED -> "Paused $pct%  ·  ${FormatUtils.formatBytes(item.downloadedBytes)}"
                    DownloadStatus.QUEUED -> "Connecting..."
                    DownloadStatus.FAILED -> item.errorMessage ?: "Download failed"
                }

                Text(
                    text = statusText,
                    color = when {
                        isFailed -> ErrorCrimson
                        isDownloading || isSaved -> ChampagneGold
                        else -> TextSecondary
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isCompleted) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (isFailed) ErrorCrimson.copy(alpha = 0.14f) else ChampagneGoldDim)
                                .border(
                                    1.dp,
                                    if (isFailed) ErrorCrimson.copy(alpha = 0.35f) else ChampagneGold.copy(alpha = 0.38f),
                                    CircleShape
                                )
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
                                tint = if (isFailed) ErrorCrimson else ChampagneGold,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.04f))
                            .clickable(onClick = onDeleteClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
