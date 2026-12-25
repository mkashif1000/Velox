package com.velox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velox.app.data.DownloadEntity
import com.velox.app.data.LinkCollectionEntity
import com.velox.app.data.SavedLinkEntity
import com.velox.app.ui.components.PosterArt
import com.velox.app.util.FormatUtils
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ElectricTealDim
import com.velox.app.ui.theme.ObsidianBorder
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianCardElevated
import com.velox.app.ui.theme.ObsidianVoid
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VermilionPrimary
import java.net.URI

@Composable
fun VaultScreen(
    collections: List<LinkCollectionEntity>,
    allLinks: List<SavedLinkEntity>,
    standaloneLinks: List<SavedLinkEntity>,
    downloadsById: Map<Long, DownloadEntity> = emptyMap(),
    onNewCollectionClick: () -> Unit,
    onNewLinkClick: () -> Unit,
    onOpenCollection: (LinkCollectionEntity) -> Unit,
    onEditCollection: (LinkCollectionEntity) -> Unit,
    onWatchSavedLink: (SavedLinkEntity) -> Unit,
    onDownloadSavedLink: (SavedLinkEntity) -> Unit,
    onEditSavedLink: (SavedLinkEntity) -> Unit,
    onDeleteSavedLink: (SavedLinkEntity) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ElectricTeal.copy(alpha = 0.11f),
                            VermilionPrimary.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(220f, 0f),
                        radius = 750f
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 124.dp)
        ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Vault",
                    color = TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ObsidianCard)
                            .clickable(onClick = onNewCollectionClick)
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CreateNewFolder,
                            contentDescription = "New Collection",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Collection", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(VermilionPrimary)
                            .clickable(onClick = onNewLinkClick)
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Save Link",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Link", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Collections Poster Carousel Section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Collections (${collections.size})",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(collections, key = { it.id }) { collection ->
                    val count = allLinks.count { it.collectionId == collection.id }
                    CollectionPosterCard(
                        collection = collection,
                        episodeCount = count,
                        onClick = { onOpenCollection(collection) },
                        onEditClick = { onEditCollection(collection) }
                    )
                }

                // Quick "+ New Collection" poster slot
                item {
                    Box(
                        modifier = Modifier
                            .width(132.dp)
                            .height(194.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCard)
                            .clickable(onClick = onNewCollectionClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(ElectricTealDim),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = ElectricTeal)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "New Show\nCollection",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }

        // Standalone Saved Links Section
        item {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Saved Links (${standaloneLinks.size})",
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }

        if (standaloneLinks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianCard)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.CollectionsBookmark,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No standalone links saved yet",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Save movies or videos with custom titles and posters so you can play them anytime.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        } else {
            items(standaloneLinks, key = { it.id }) { link ->
                SavedLinkCard(
                    link = link,
                    linkedDownload = link.lastDownloadId?.let { downloadsById[it] },
                    fallbackPosterUri = null,
                    episodeTag = null,
                    onWatchClick = { onWatchSavedLink(link) },
                    onDownloadClick = { onDownloadSavedLink(link) },
                    onEditClick = { onEditSavedLink(link) },
                    onDeleteClick = { onDeleteSavedLink(link) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
        }
        }
    }
}

@Composable
fun CollectionDetailScreen(
    collection: LinkCollectionEntity,
    episodes: List<SavedLinkEntity>,
    downloadsById: Map<Long, DownloadEntity> = emptyMap(),
    onBack: () -> Unit,
    onAddEpisode: () -> Unit,
    onEditCollection: () -> Unit,
    onDeleteCollection: () -> Unit,
    onDownloadAll: () -> Unit,
    onWatchEpisode: (SavedLinkEntity) -> Unit,
    onDownloadEpisode: (SavedLinkEntity) -> Unit,
    onEditEpisode: (SavedLinkEntity) -> Unit,
    onDeleteEpisode: (SavedLinkEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
            ) {
                PosterArt(
                    posterUri = collection.posterUri,
                    title = collection.name,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Black.copy(alpha = 0.25f),
                                    ObsidianVoid
                                )
                            )
                        )
                )

                // Top Bar over Hero
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onEditCollection,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = TextPrimary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = onDeleteCollection,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = TextPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Collection Title + Meta at Bottom of Hero
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "${episodes.size} ${if (episodes.size == 1) "EPISODE" else "EPISODES"}",
                        color = ElectricTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = collection.name,
                        color = TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (collection.description.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = collection.description,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Metadata Overview & Cast (populated automatically from Movie/Show Search)
        if (collection.overview.isNotBlank() || collection.cast.isNotBlank()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianCard)
                        .padding(14.dp)
                ) {
                    val metaLine = listOfNotNull(
                        collection.year.takeIf { it.isNotBlank() },
                        collection.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                        collection.genres.takeIf { it.isNotBlank() }
                    ).joinToString("  ·  ")
                    if (metaLine.isNotBlank()) {
                        Text(metaLine, color = ElectricTeal, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                    }
                    if (collection.overview.isNotBlank()) {
                        Text(
                            text = collection.overview,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (collection.cast.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Cast: ${collection.cast}",
                            color = TextMuted,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Action Bar: + Add Episode | Download All
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VermilionPrimary)
                        .clickable(onClick = onAddEpisode)
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Episode", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                if (episodes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCard)
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                            .clickable(onClick = onDownloadAll)
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download All", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (episodes.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianCard)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap 'Add Episode' to save episode links into this collection.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(episodes, key = { it.id }) { ep ->
                val epLabel = if (ep.episodeOrder > 0) "E${ep.episodeOrder.toString().padStart(2, '0')}" else null
                SavedLinkCard(
                    link = ep,
                    linkedDownload = ep.lastDownloadId?.let { downloadsById[it] },
                    fallbackPosterUri = collection.posterUri,
                    episodeTag = epLabel,
                    onWatchClick = { onWatchEpisode(ep) },
                    onDownloadClick = { onDownloadEpisode(ep) },
                    onEditClick = { onEditEpisode(ep) },
                    onDeleteClick = { onDeleteEpisode(ep) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun CollectionPosterCard(
    collection: LinkCollectionEntity,
    episodeCount: Int,
    onClick: () -> Unit,
    onEditClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(132.dp)
            .height(194.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        PosterArt(
            posterUri = collection.posterUri,
            title = collection.name,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                    )
                )
        )

        // Episode Count Badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .border(1.dp, ElectricTeal.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = "$episodeCount EP",
                color = ElectricTeal,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Quick Edit Icon
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(onClick = onEditClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = TextPrimary, modifier = Modifier.size(14.dp))
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Text(
                text = collection.name,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
            )
            if (collection.description.isNotBlank()) {
                Text(
                    text = collection.description,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SavedLinkCard(
    link: SavedLinkEntity,
    linkedDownload: DownloadEntity?,
    fallbackPosterUri: String?,
    episodeTag: String?,
    onWatchClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val host = runCatching { URI(link.url).host ?: link.url }.getOrDefault(link.url)
    val watchedFraction = if (linkedDownload != null && linkedDownload.durationMs > 0L) {
        (linkedDownload.lastPositionMs.toFloat() / linkedDownload.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val isWatched = watchedFraction >= 0.92f
    val watchLabel = when {
        isWatched -> "Watched ✓"
        linkedDownload != null && linkedDownload.lastPositionMs > 3000L ->
            "Resume ${FormatUtils.formatDuration(linkedDownload.lastPositionMs)}"
        else -> "Watch"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianCard)
            .clickable(onClick = onWatchClick)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(62.dp)
                    .height(84.dp)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                PosterArt(
                    posterUri = link.posterUri ?: fallbackPosterUri,
                    title = link.name,
                    modifier = Modifier.fillMaxSize()
                )
                if (episodeTag != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(episodeTag, color = ElectricTeal, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = link.name,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val metaLine = listOfNotNull(
                    link.year.takeIf { it.isNotBlank() },
                    link.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                    link.genres.takeIf { it.isNotBlank() }
                ).joinToString(" · ").ifBlank { host }
                Text(
                    text = metaLine,
                    color = if (link.year.isNotBlank() || link.rating.isNotBlank()) ElectricTeal else TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (link.cast.isNotBlank()) {
                    Text(
                        text = link.cast,
                        color = TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isWatched) ObsidianCardElevated else VermilionPrimary)
                            .clickable(onClick = onWatchClick)
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Watch", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(watchLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(ObsidianCardElevated)
                            .clickable(onClick = onDownloadClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download", tint = ElectricTeal, modifier = Modifier.size(15.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(ObsidianCardElevated)
                            .clickable(onClick = onEditClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = TextSecondary, modifier = Modifier.size(14.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(ObsidianCardElevated)
                            .clickable(onClick = onDeleteClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = TextSecondary, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }

        if (watchedFraction > 0f) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(watchedFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(VermilionPrimary)
                )
            }
        }
    }
}
