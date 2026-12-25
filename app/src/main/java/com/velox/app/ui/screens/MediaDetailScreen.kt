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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.velox.app.data.CastMember
import com.velox.app.data.DownloadEntity
import com.velox.app.data.DownloadStatus
import com.velox.app.data.MediaMetadataResult
import com.velox.app.data.MetadataCacheStore
import com.velox.app.data.MetadataSearchService
import com.velox.app.data.TvEpisodeMetadata
import com.velox.app.ui.components.MetadataSearchSheet
import com.velox.app.ui.components.PosterArt
import com.velox.app.ui.theme.ChampagneGold
import com.velox.app.ui.theme.ChampagneGoldDim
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
import kotlin.math.roundToInt

/**
 * Flagship Apple TV+ / Infuse / Netflix Cinema Detail Screen.
 * - Full-bleed 430dp hero poster with lush obsidian gradient & floating top-bar controls
 * - Clean editorial title, rating, quality micro-badges, full-width Play CTA, and inline progress strip
 * - Expandable synopsis
 * - Horizontal Cast carousel with real circular portrait photos + character names
 * - TV Show Season selector + 16:9 Episode Stills with watch progress
 */
@Composable
fun MediaDetailScreen(
    item: DownloadEntity,
    allDownloads: List<DownloadEntity>,
    metadataService: MetadataSearchService,
    metadataCache: MetadataCacheStore,
    tmdbApiKey: String = "",
    onBack: () -> Unit,
    onWatchClick: (DownloadEntity) -> Unit,
    onTogglePauseResume: (DownloadEntity) -> Unit,
    onDeleteClick: (DownloadEntity) -> Unit,
    onUpdateMetadata: (MediaMetadataResult) -> Unit = {},
    onToggleWatched: (Boolean) -> Unit = {},
    onUpdateLink: (target: DownloadEntity, newUrl: String, headers: Map<String, String>) -> Unit = { _, _, _ -> },
    onAddEpisodeLink: (season: Int, episode: Int) -> Unit = { _, _ -> }
) {
    val parsed = remember(item.fileName) { MediaFilenameParser.parse(item.fileName) }
    val title = item.displayTitle.ifBlank { parsed.cleanTitle.ifBlank { item.fileName } }
    val year = item.year.ifBlank { parsed.year ?: "" }
    val isSeries = item.mediaType.equals("TV Show", ignoreCase = true) ||
        item.seasonNumber != null || item.episodeNumber != null || parsed.isSeries
    val status = item.downloadStatus
    val isDownloading = status == DownloadStatus.DOWNLOADING || status == DownloadStatus.QUEUED
    val isCompleted = status == DownloadStatus.COMPLETED
    val isSaved = status == DownloadStatus.SAVED

    var expandOverview by remember { mutableStateOf(false) }
    var showRematchSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var editingLinkTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    val cachedDetail = remember(title, isSeries) { metadataCache.load(title, isSeries) }
    val fallbackCastFromDb = remember(item.cast) {
        item.cast.split(",")
            .map { it.removePrefix("Dir.").trim() }
            .filter { it.length >= 2 }
            .map { CastMember(name = it) }
    }

    var liveOverview by remember(item.id, item.overview, cachedDetail) {
        mutableStateOf(item.overview.ifBlank { cachedDetail?.overview ?: "" })
    }
    var castMembers by remember(title, item.cast, cachedDetail) {
        mutableStateOf(
            cachedDetail?.cast?.takeIf { it.isNotEmpty() } ?: fallbackCastFromDb
        )
    }
    var tvEpisodes by remember(title, isSeries, cachedDetail) {
        mutableStateOf(cachedDetail?.episodes ?: emptyList())
    }
    var selectedSeason by remember { mutableIntStateOf(item.seasonNumber ?: parsed.season ?: 1) }

    // Offline-first: cached data is already shown immediately above; silently refresh from network when online!
    LaunchedEffect(title, isSeries, item.cast, tmdbApiKey) {
        var freshOverview: String? = null
        if (liveOverview.isBlank() && !isSeries && title.length >= 2) {
            val fetched = metadataService.fetchWikipediaMovieSummary(title, year)
            if (!fetched.isNullOrBlank()) {
                liveOverview = fetched
                freshOverview = fetched
            }
        }
        val freshCast = metadataService.fetchCastWithPhotos(
            title = title,
            isSeries = isSeries,
            knownCastNames = item.cast,
            tmdbApiKey = tmdbApiKey
        )
        if (freshCast.isNotEmpty()) {
            castMembers = freshCast
        }
        var freshEpisodes: List<TvEpisodeMetadata>? = null
        if (isSeries && title.length >= 2) {
            val eps = metadataService.fetchShowEpisodes(title)
            if (eps.isNotEmpty()) {
                tvEpisodes = eps
                freshEpisodes = eps
            }
        }
        if (freshOverview != null || freshCast.isNotEmpty() || !freshEpisodes.isNullOrEmpty()) {
            metadataCache.save(
                title = title,
                isSeries = isSeries,
                overview = freshOverview,
                cast = freshCast.takeIf { it.isNotEmpty() },
                episodes = freshEpisodes
            )
        }
    }

    val relatedDownloads = remember(allDownloads, title) {
        allDownloads.filter { dl ->
            val dlTitle = dl.displayTitle.ifBlank { MediaFilenameParser.parse(dl.fileName).cleanTitle }
            dlTitle.equals(title, ignoreCase = true)
        }
    }

    // Merge cached/online episodes with local downloaded/saved episodes so TV show episodes
    // are ALWAYS selectable and playable even 100% offline!
    val mergedEpisodes = remember(tvEpisodes, relatedDownloads, isSeries) {
        if (!isSeries) emptyList()
        else {
            val byKey = LinkedHashMap<Pair<Int, Int>, TvEpisodeMetadata>()
            tvEpisodes.forEach { ep -> byKey[ep.season to ep.number] = ep }
            relatedDownloads.forEach { dl ->
                val p = MediaFilenameParser.parse(dl.fileName)
                val s = dl.seasonNumber ?: p.season ?: 1
                val e = dl.episodeNumber ?: p.episode ?: 1
                if (!byKey.containsKey(s to e)) {
                    byKey[s to e] = TvEpisodeMetadata(
                        season = s,
                        number = e,
                        name = "Episode $e",
                        runtimeMin = (dl.durationMs / 60_000L).toInt().coerceAtLeast(0),
                        summary = "",
                        thumbnailUrl = null
                    )
                }
            }
            byKey.values.sortedWith(compareBy({ it.season }, { it.number }))
        }
    }

    val seasons = remember(mergedEpisodes) { mergedEpisodes.map { it.season }.distinct().sorted() }
    LaunchedEffect(seasons) {
        if (seasons.isNotEmpty() && selectedSeason !in seasons) {
            selectedSeason = seasons.first()
        }
    }
    val seasonEpisodes = remember(mergedEpisodes, selectedSeason) {
        mergedEpisodes.filter { it.season == selectedSeason }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
        // 1. Flagship Centered Framed Poster Hero over Dimmed Atmospheric Backdrop (zero cropped eyeballs, zero text clash!)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                // Softly dimmed atmospheric backdrop behind the framed poster
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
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
                                        0.0f to ObsidianVoid.copy(alpha = 0.78f),
                                        0.45f to ObsidianVoid.copy(alpha = 0.86f),
                                        0.85f to ObsidianVoid.copy(alpha = 0.98f),
                                        1.0f to ObsidianVoid
                                    )
                                )
                            )
                    )
                }

                // Ultra-Clean Floating Top Bar: Identical frosted-dark Back & More (⋮) circles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ObsidianVoid.copy(alpha = 0.64f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = LuminousIvory,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val isMarkedWatched = item.durationMs > 0L && item.lastPositionMs >= item.durationMs * 0.92f
                    Box {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ObsidianVoid.copy(alpha = 0.64f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                .clickable { showMoreMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = LuminousIvory,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = ObsidianSurface
                        ) {
                            if (item.url.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Update Video Link", color = TextPrimary, fontSize = 14.sp) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Link, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(19.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        editingLinkTarget = item
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Change Match", color = TextPrimary, fontSize = 14.sp) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(19.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showRematchSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isMarkedWatched) "Mark as Unwatched" else "Mark as Watched",
                                        color = TextPrimary,
                                        fontSize = 14.sp
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (isMarkedWatched) Icons.Rounded.CheckCircle else Icons.Rounded.CheckCircleOutline,
                                        contentDescription = null,
                                        tint = if (isMarkedWatched) ElectricTeal else TextSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onToggleWatched(!isMarkedWatched)
                                }
                            )
                            HorizontalDivider(color = ObsidianBorderSubtle)
                            DropdownMenuItem(
                                text = { Text("Remove from Library", color = ErrorCrimson, fontSize = 14.sp) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(19.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onDeleteClick(item)
                                }
                            )
                        }
                    }
                }

                // Centered Uncropped 2:3 Cinema Poster + Editorial Title Lockup (ZERO text overlap!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 64.dp, start = 24.dp, end = 24.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(156.dp)
                            .height(234.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                    ) {
                        PosterArt(
                            posterUri = item.posterUri,
                            title = title,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    val topTag = listOfNotNull(
                        if (isSeries) "TV SERIES" else "MOVIE",
                        parsed.seasonEpisodeTag
                    ).joinToString("  ·  ")
                    Text(
                        text = topTag,
                        color = ChampagneGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = title,
                        color = TextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.5).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 32.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    // Year · ★ Rating · Genres
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (item.rating.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(14.dp))
                                Text(item.rating, color = CinemaAmber, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        val metaLine = listOfNotNull(
                            year.takeIf { it.isNotBlank() },
                            item.genres.takeIf { it.isNotBlank() }
                        ).joinToString("  ·  ")
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                color = TextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Sleek Translucent Quality Micro-Badges (4K, DV, 1080p, WEB-DL, HEVC, Atmos)
                    if (parsed.qualityBadges.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            parsed.qualityBadges.forEach { badge ->
                                val isPremium = badge == "4K" || badge == "DV" || badge == "HDR10+" || badge == "HDR" || badge == "Atmos"
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isPremium) ChampagneGoldDim else ObsidianCard)
                                        .border(
                                            1.dp,
                                            if (isPremium) ChampagneGold.copy(alpha = 0.35f) else ObsidianBorderSubtle,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        color = if (isPremium) ChampagneGold else TextPrimary.copy(alpha = 0.88f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Primary Play / Resume CTA + Integrated Slim Telemetry Strip (zero chunky cards!)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                val epTagForCta = if (isSeries) {
                    when {
                        item.seasonNumber != null && item.episodeNumber != null ->
                            "S${item.seasonNumber.toString().padStart(2, '0')}E${item.episodeNumber.toString().padStart(2, '0')}"
                        else -> parsed.seasonEpisodeTag
                    }
                } else null
                val epSuffix = epTagForCta?.let { " $it" } ?: ""
                val playLabel = when {
                    item.lastPositionMs > 3000L -> "Resume$epSuffix  ·  ${FormatUtils.formatDuration(item.lastPositionMs)}"
                    isDownloading || isSaved -> "Watch$epSuffix"
                    else -> "Play$epSuffix"
                }
                val pct = (item.progressFraction * 100).roundToInt()

                // Primary Full-Width Luminous Ivory Play CTA (Apple TV+ / Netflix signature look!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(LuminousIvory)
                        .clickable { onWatchClick(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = InkOnPrimary, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = playLabel,
                            color = InkOnPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Secondary Full-Width Download / Pause / Resume CTA (when not yet completed)
                if (!isCompleted) {
                    Spacer(Modifier.height(10.dp))
                    val secondaryIcon = when {
                        isDownloading -> Icons.Rounded.Pause
                        status == DownloadStatus.FAILED -> Icons.Rounded.Refresh
                        else -> Icons.Rounded.Download
                    }
                    val secondaryTint = when {
                        status == DownloadStatus.FAILED -> ErrorCrimson
                        else -> ElectricTeal
                    }
                    val secondaryLabel = when (status) {
                        DownloadStatus.SAVED -> "Download$epSuffix"
                        DownloadStatus.DOWNLOADING -> "Pause Download"
                        DownloadStatus.QUEUED -> "Connecting..."
                        DownloadStatus.PAUSED -> "Resume Download"
                        DownloadStatus.FAILED -> "Retry Download"
                        DownloadStatus.COMPLETED -> "Offline Ready"
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCard)
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                            .clickable { onTogglePauseResume(item) },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(secondaryIcon, contentDescription = null, tint = secondaryTint, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = secondaryLabel,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val watchedFrac = if (item.durationMs > 0L) {
                    (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                // Show sleek progress bar & telemetry only when downloading, paused, failed, completed, or watched
                if (!isSaved || watchedFrac > 0f) {
                    Spacer(Modifier.height(14.dp))

                    val barFrac = if (isCompleted) watchedFrac else item.progressFraction
                    val barColor = when {
                        status == DownloadStatus.FAILED -> ErrorCrimson
                        isCompleted -> LuminousIvory
                        else -> ElectricTeal
                    }
                    if (barFrac > 0f || !isCompleted) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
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

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = when (status) {
                                DownloadStatus.SAVED -> "Link saved · Ready to download"
                                DownloadStatus.DOWNLOADING -> "Downloading $pct%  ·  ${FormatUtils.formatSpeed(item.speedBytesPerSec)}"
                                DownloadStatus.COMPLETED -> "Offline Ready"
                                DownloadStatus.PAUSED -> "Paused at $pct%"
                                DownloadStatus.QUEUED -> "Connecting..."
                                DownloadStatus.FAILED -> "Download failed · Tap ⋮ to update link"
                            },
                            color = if (isDownloading || isSaved) ElectricTeal else if (status == DownloadStatus.FAILED) ErrorCrimson else TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (item.totalBytes > 0L) {
                            Text(
                                text = "${FormatUtils.formatBytes(item.downloadedBytes)} / ${FormatUtils.formatBytes(item.totalBytes)}",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // 3. Expandable Synopsis
        if (liveOverview.isNotBlank()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandOverview = !expandOverview }
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Text(
                        text = liveOverview,
                        color = TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        maxLines = if (expandOverview) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!expandOverview && liveOverview.length > 140) {
                        Spacer(Modifier.height(5.dp))
                        Text("Read more", color = ChampagneGold, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // 4. Cast & Crew Horizontal Portrait Carousel (with REAL actor headshots!)
        if (castMembers.isNotEmpty()) {
            item {
                Text(
                    text = "Cast",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(castMembers, key = { it.name }) { member ->
                        CastPortraitItem(member)
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }

        // 5. TV Show Episodes Section with Season Tabs & 16:9 Episode Stills (works 100% offline too!)
        if (isSeries && mergedEpisodes.isNotEmpty()) {
            item {
                HorizontalDivider(color = ObsidianBorderSubtle)
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Episodes",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${seasonEpisodes.size} episodes",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }

                if (seasons.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(seasons) { s ->
                            val isSel = s == selectedSeason
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isSel) TextPrimary else ObsidianCard)
                                    .clickable { selectedSeason = s }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Season $s",
                                    color = if (isSel) ObsidianVoid else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            items(seasonEpisodes, key = { "${it.season}_${it.number}" }) { ep ->
                val matchedDownload = relatedDownloads.firstOrNull { dl ->
                    val p = MediaFilenameParser.parse(dl.fileName)
                    val s = dl.seasonNumber ?: p.season
                    val e = dl.episodeNumber ?: p.episode
                    (s == null || s == ep.season) && e == ep.number
                }
                EpisodeThumbnailRow(
                    episode = ep,
                    fallbackPoster = item.posterUri,
                    linkedDownload = matchedDownload,
                    onClick = {
                        if (matchedDownload != null) onWatchClick(matchedDownload)
                        else onAddEpisodeLink(ep.season, ep.number)
                    },
                    onDownloadClick = matchedDownload?.let { dl -> { onTogglePauseResume(dl) } },
                    onUpdateLinkClick = matchedDownload?.takeIf { it.url.isNotBlank() }?.let { dl -> { editingLinkTarget = dl } },
                    onAddLinkClick = if (matchedDownload == null) { { onAddEpisodeLink(ep.season, ep.number) } } else null
                )
            }
        }
        }

        // Smooth top status-bar gradient scrim so scrolled episodes/synopsis never collide with status bar clock!
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianVoid,
                            0.65f to ObsidianVoid.copy(alpha = 0.90f),
                            1.0f to Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .height(18.dp)
        )
    }

    if (showRematchSheet) {
        MetadataSearchSheet(
            initialQuery = title,
            metadataService = metadataService,
            tmdbApiKey = tmdbApiKey,
            onDismiss = { showRematchSheet = false },
            onSelect = { result ->
                onUpdateMetadata(result)
                showRematchSheet = false
            }
        )
    }

    editingLinkTarget?.let { target ->
        UpdateLinkDialog(
            target = target,
            onDismiss = { editingLinkTarget = null },
            onSave = { newUrl, newHeaders ->
                onUpdateLink(target, newUrl, newHeaders)
                editingLinkTarget = null
            }
        )
    }
}

@Composable
private fun UpdateLinkDialog(
    target: DownloadEntity,
    onDismiss: () -> Unit,
    onSave: (String, Map<String, String>) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val existingHeaders = remember(target.id, target.headersJson) { target.headersMap }
    var urlText by remember(target.id, target.url) { mutableStateOf(target.url) }
    var referer by remember(target.id, target.headersJson) { mutableStateOf(existingHeaders["Referer"] ?: "") }
    var cookie by remember(target.id, target.headersJson) { mutableStateOf(existingHeaders["Cookie"] ?: "") }
    var showHeaders by remember { mutableStateOf(referer.isNotBlank() || cookie.isNotBlank()) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ElectricTeal,
        unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = ElectricTeal,
        focusedContainerColor = ObsidianCard,
        unfocusedContainerColor = ObsidianCard
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = "Update Video Link",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Replace an expired download link without losing your poster, metadata, or watch progress.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    placeholder = { Text("https://...", color = TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    trailingIcon = {
                        IconButton(onClick = {
                            clipboard.getText()?.text?.trim()?.takeIf { it.isNotBlank() }?.let { urlText = it }
                        }) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = ElectricTeal, modifier = Modifier.size(18.dp))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (showHeaders) "Hide Referer / Cookie" else "+ Referer / Cookie headers",
                    color = ElectricTeal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { showHeaders = !showHeaders }
                )
                if (showHeaders) {
                    OutlinedTextField(
                        value = referer,
                        onValueChange = { referer = it },
                        placeholder = { Text("Referer (optional)", color = TextMuted, fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cookie,
                        onValueChange = { cookie = it },
                        placeholder = { Text("Cookie (optional)", color = TextMuted, fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = urlText.trim()
                    if (trimmed.isNotBlank()) {
                        val updatedHeaders = existingHeaders.toMutableMap()
                        if (referer.isNotBlank()) updatedHeaders["Referer"] = referer.trim() else updatedHeaders.remove("Referer")
                        if (cookie.isNotBlank()) updatedHeaders["Cookie"] = cookie.trim() else updatedHeaders.remove("Cookie")
                        onSave(trimmed, updatedHeaders)
                    }
                },
                enabled = urlText.isNotBlank()
            ) {
                Text("Save Link", color = ElectricTeal, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun CastPortraitItem(member: CastMember) {
    Column(
        modifier = Modifier.width(74.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(ObsidianCardElevated)
                .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (!member.photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = member.photoUrl,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val initials = remember(member.name) {
                    member.name.split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .joinToString("")
                        .ifBlank { "?" }
                }
                Text(
                    text = initials,
                    color = TextSecondary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = member.name,
            color = TextPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (member.role.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = member.role,
                color = TextMuted,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EpisodeThumbnailRow(
    episode: TvEpisodeMetadata,
    fallbackPoster: String?,
    linkedDownload: DownloadEntity?,
    onClick: () -> Unit,
    onDownloadClick: (() -> Unit)? = null,
    onUpdateLinkClick: (() -> Unit)? = null,
    onAddLinkClick: (() -> Unit)? = null
) {
    val watchedFrac = if (linkedDownload != null && linkedDownload.durationMs > 0L) {
        (linkedDownload.lastPositionMs.toFloat() / linkedDownload.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(132.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, ObsidianBorderSubtle, RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(listOf(ObsidianCardElevated, ObsidianCard))
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!episode.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = episode.thumbnailUrl,
                        contentDescription = episode.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = if (linkedDownload != null) 0.22f else 0.35f))
                    )
                } else {
                    // Sleek dark-velvet cinema placeholder for TBA / missing episode stills (zero chopped posters!)
                    Text(
                        text = episode.number.toString().padStart(2, '0'),
                        color = TextMuted.copy(alpha = 0.65f),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                if (linkedDownload != null) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
                val epBarFrac = if (linkedDownload?.downloadStatus == DownloadStatus.COMPLETED) watchedFrac else (linkedDownload?.progressFraction ?: 0f)
                val epBarColor = if (linkedDownload?.downloadStatus == DownloadStatus.COMPLETED) LuminousIvory else ElectricTeal
                if (epBarFrac > 0.02f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(epBarFrac.coerceIn(0.05f, 1f))
                                .fillMaxHeight()
                                .background(epBarColor)
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${episode.number}. ${episode.name}",
                    color = if (linkedDownload != null) TextPrimary else TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(4.dp))
                val statusLabel = when (linkedDownload?.downloadStatus) {
                    DownloadStatus.SAVED -> "Saved"
                    DownloadStatus.DOWNLOADING -> {
                        val pct = (linkedDownload.progressFraction * 100).roundToInt()
                        "$pct%"
                    }
                    DownloadStatus.QUEUED -> "Connecting"
                    DownloadStatus.PAUSED -> "Paused ${(linkedDownload.progressFraction * 100).roundToInt()}%"
                    DownloadStatus.FAILED -> "Failed"
                    DownloadStatus.COMPLETED -> "Offline"
                    null -> null
                }
                val metaLine = buildList {
                    if (episode.runtimeMin > 0) add("${episode.runtimeMin}m")
                    if (statusLabel != null) add(statusLabel)
                }.joinToString("  ·  ")
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        color = when (linkedDownload?.downloadStatus) {
                            DownloadStatus.SAVED, DownloadStatus.DOWNLOADING -> ElectricTeal
                            DownloadStatus.FAILED -> ErrorCrimson
                            else -> TextMuted
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (linkedDownload != null) {
                Spacer(Modifier.width(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onUpdateLinkClick != null) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(ObsidianCard)
                                .border(1.dp, ObsidianBorderSubtle, CircleShape)
                                .clickable(onClick = onUpdateLinkClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = "Update episode link",
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (onDownloadClick != null && linkedDownload.downloadStatus != DownloadStatus.COMPLETED) {
                        val isEpActive = linkedDownload.downloadStatus == DownloadStatus.DOWNLOADING ||
                            linkedDownload.downloadStatus == DownloadStatus.QUEUED
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(ElectricTeal.copy(alpha = 0.16f))
                                .border(1.dp, ElectricTeal.copy(alpha = 0.35f), CircleShape)
                                .clickable(onClick = onDownloadClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isEpActive -> Icons.Rounded.Pause
                                    linkedDownload.downloadStatus == DownloadStatus.FAILED -> Icons.Rounded.Refresh
                                    else -> Icons.Rounded.Download
                                },
                                contentDescription = if (isEpActive) "Pause download" else "Download episode",
                                tint = ElectricTeal,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            } else if (onAddLinkClick != null) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ObsidianCard)
                        .border(1.dp, ObsidianBorderSubtle, CircleShape)
                        .clickable(onClick = onAddLinkClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add episode link",
                        tint = TextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        if (episode.summary.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = episode.summary,
                color = TextMuted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
