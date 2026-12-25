package com.velox.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velox.app.data.LinkCollectionEntity
import com.velox.app.data.MediaMetadataResult
import com.velox.app.data.MetadataSearchService
import com.velox.app.download.DownloadManagerEngine
import com.velox.app.util.MediaFilenameParser
import com.velox.app.ui.theme.ChampagneGold
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.InkOnPrimary
import com.velox.app.ui.theme.LuminousIvory
import com.velox.app.ui.theme.ObsidianBorder
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianCardElevated
import com.velox.app.ui.theme.ObsidianSurface
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VermilionPrimary
import com.velox.app.util.FormatUtils

enum class AddLinkAction {
    DOWNLOAD_AND_WATCH,
    DOWNLOAD_ONLY,
    SAVE_LINK_ONLY
}

data class EpisodeLinkPreset(
    val showTitle: String,
    val season: Int,
    val episode: Int,
    val metadata: MediaMetadataResult
) {
    val episodeTag: String
        get() = "S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddDownloadSheet(
    metadataService: MetadataSearchService,
    downloadEngine: DownloadManagerEngine,
    tmdbApiKey: String = "",
    initialUrl: String = "",
    initialHeaders: Map<String, String> = emptyMap(),
    defaultSequential: Boolean = true,
    episodePreset: EpisodeLinkPreset? = null,
    onDismiss: () -> Unit,
    onSubmit: (
        url: String,
        fileName: String,
        headers: Map<String, String>,
        sequential: Boolean,
        action: AddLinkAction,
        metadata: MediaMetadataResult?
    ) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var fileName by remember(initialUrl) {
        val inferred = if (initialUrl.isNotBlank()) FormatUtils.inferFileNameFromUrl(initialUrl) else ""
        mutableStateOf(if (inferred.startsWith("velox_video_")) "" else inferred)
    }
    var userEditedFileName by remember(initialUrl) { mutableStateOf(false) }
    var isDetectingName by remember { mutableStateOf(false) }
    var isAutoMatching by remember { mutableStateOf(false) }
    var userManuallyPickedMeta by remember(initialUrl, episodePreset) { mutableStateOf(episodePreset != null) }
    var sequentialMode by remember { mutableStateOf(defaultSequential) }
    var matchedMetadata by remember(episodePreset) { mutableStateOf<MediaMetadataResult?>(episodePreset?.metadata) }
    var showMetadataSearch by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(initialHeaders.isNotEmpty()) }
    var referer by remember { mutableStateOf(initialHeaders["Referer"] ?: "") }
    var cookie by remember { mutableStateOf(initialHeaders["Cookie"] ?: "") }
    var userAgent by remember { mutableStateOf(initialHeaders["User-Agent"] ?: "") }

    // Automatically probe the real Content-Disposition filename from the server!
    LaunchedEffect(url) {
        val trimmed = url.trim()
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            if (!userEditedFileName) {
                val urlName = FormatUtils.inferFileNameFromUrl(trimmed)
                if (!urlName.startsWith("velox_video_")) {
                    fileName = urlName
                }
                isDetectingName = true
                val detected = downloadEngine.probeFileName(trimmed, initialHeaders)
                isDetectingName = false
                if (!userEditedFileName) {
                    if (!detected.isNullOrBlank()) {
                        fileName = detected
                    } else if (fileName.isBlank()) {
                        fileName = urlName
                    }
                }
            }
        }
    }

    val parsedMedia = remember(fileName) {
        if (fileName.isNotBlank() && !fileName.startsWith("velox_video_")) {
            MediaFilenameParser.parse(fileName)
        } else null
    }

    // Automatically search & pre-fill the #1 Movie/Show match as soon as the filename is known!
    LaunchedEffect(parsedMedia?.cleanTitle) {
        val clean = parsedMedia?.cleanTitle?.trim() ?: return@LaunchedEffect
        if (clean.length < 2 || userManuallyPickedMeta) return@LaunchedEffect
        isAutoMatching = true
        val results = metadataService.search(clean, tmdbApiKey)
        val preferred = if (parsedMedia.isSeries) {
            results.firstOrNull { it.mediaType == "TV Show" } ?: results.firstOrNull()
        } else {
            results.firstOrNull { it.mediaType == "Movie" && (parsedMedia.year == null || it.year == parsedMedia.year) }
                ?: results.firstOrNull()
        }
        if (preferred != null && !userManuallyPickedMeta) {
            matchedMetadata = metadataService.enrichDetails(preferred, tmdbApiKey)
        }
        isAutoMatching = false
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ChampagneGold,
        unfocusedBorderColor = ObsidianBorder,
        focusedContainerColor = ObsidianCard,
        unfocusedContainerColor = ObsidianCard,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = TextSecondary,
        unfocusedLabelColor = TextMuted
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ObsidianSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // Sticky Standardized Sheet Header with Close (×) button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = if (episodePreset != null) "Add Link · ${episodePreset.episodeTag}" else "Add Video Link",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (episodePreset != null) "Paste link for ${episodePreset.showTitle} (${episodePreset.episodeTag})"
                        else "Paste a direct link or send from Firefox",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(ObsidianCard)
                        .border(1.dp, ObsidianBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(17.dp))
                }
            }

            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {

            Text(
                text = "VIDEO URL",
                color = TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
            OutlinedTextField(
                value = url,
                onValueChange = {
                    url = it
                    userEditedFileName = false
                },
                placeholder = { Text("https://...", color = TextMuted) },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = {
                        val clip = clipboard.getText()?.text?.trim()
                        if (!clip.isNullOrBlank()) {
                            userEditedFileName = false
                            url = clip
                        }
                    }) {
                        Icon(
                            Icons.Rounded.ContentPaste,
                            contentDescription = "Paste",
                            tint = ChampagneGold
                        )
                    }
                },
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = if (isDetectingName) "FILE NAME · DETECTING..." else "FILE NAME",
                color = if (isDetectingName) ElectricTeal else TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
            OutlinedTextField(
                value = fileName,
                onValueChange = {
                    userEditedFileName = true
                    fileName = it
                },
                placeholder = { Text(if (isDetectingName) "Fetching from server..." else "e.g. Movie.2024.mkv", color = TextMuted) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (parsedMedia != null && parsedMedia.cleanTitle.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                val detectedParts = listOfNotNull(
                    parsedMedia.cleanTitle,
                    parsedMedia.year,
                    parsedMedia.seasonEpisodeTag
                ).joinToString("  ·  ")
                Text(
                    text = "Detected: $detectedParts",
                    color = ElectricTeal,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            // Metadata Search Button / Matched Preview Card
            if (matchedMetadata != null) {
                val meta = matchedMetadata!!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianCard)
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                        .clickable { showMetadataSearch = true }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PosterArt(
                        posterUri = meta.posterUrl,
                        title = meta.title,
                        modifier = Modifier
                            .width(46.dp)
                            .height(66.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val titleWithEp = listOfNotNull(
                            meta.title,
                            parsedMedia?.seasonEpisodeTag
                        ).joinToString("  ·  ")
                        Text(titleWithEp, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(
                            listOfNotNull(
                                meta.year.takeIf { it.isNotBlank() },
                                meta.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                                meta.genres.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            color = ElectricTeal,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                        if (meta.cast.isNotBlank()) {
                            Text(meta.cast, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    Text("Change", color = ChampagneGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianCardElevated)
                        .clickable { showMetadataSearch = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAutoMatching) "Matching Movie or TV Show..." else "Match Movie or TV Show",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isAutoMatching) "Fetching poster, cast & synopsis..." else "Tap to search & auto-fill poster, cast, and info",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(14.dp))

            // Clean Sequential Stream Toggle Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianCard)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sliding Sequential Stream",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Fast multi-connection sequential playback",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = sequentialMode,
                    onCheckedChange = { sequentialMode = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = InkOnPrimary,
                        checkedTrackColor = ChampagneGold,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = ObsidianCardElevated
                    )
                )
            }

            Spacer(Modifier.height(12.dp))

            // Expandable Headers (Cookie / Referer / User-Agent)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Custom Headers (Referer, Cookie, User-Agent)",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TextSecondary
                )
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = referer,
                        onValueChange = { referer = it },
                        label = { Text("Referer (Optional)") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cookie,
                        onValueChange = { cookie = it },
                        label = { Text("Cookie (Optional)") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = userAgent,
                        onValueChange = { userAgent = it },
                        label = { Text("User-Agent (Optional)") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            val isValid = url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true)
            val buildHeaders = {
                buildMap {
                    if (referer.isNotBlank()) put("Referer", referer.trim())
                    if (cookie.isNotBlank()) put("Cookie", cookie.trim())
                    if (userAgent.isNotBlank()) put("User-Agent", userAgent.trim())
                }
            }

            // Primary CTA: Download & Watch Immediately (Luminous Ivory — keeps clear hierarchy even when disabled!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isValid) LuminousIvory else LuminousIvory.copy(alpha = 0.14f))
                    .border(
                        1.dp,
                        if (isValid) LuminousIvory else LuminousIvory.copy(alpha = 0.22f),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable(enabled = isValid) {
                        onSubmit(
                            url.trim(),
                            fileName.trim(),
                            buildHeaders(),
                            sequentialMode,
                            AddLinkAction.DOWNLOAD_AND_WATCH,
                            matchedMetadata
                        )
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = if (isValid) InkOnPrimary else LuminousIvory.copy(alpha = 0.65f),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Download & Watch",
                        color = if (isValid) InkOnPrimary else LuminousIvory.copy(alpha = 0.65f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Secondary Row: Download Only | Save Link Only
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianCardElevated)
                        .clickable(enabled = isValid) {
                            onSubmit(
                                url.trim(),
                                fileName.trim(),
                                buildHeaders(),
                                sequentialMode,
                                AddLinkAction.DOWNLOAD_ONLY,
                                matchedMetadata
                            )
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = null,
                            tint = if (isValid) TextPrimary else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Download",
                            color = if (isValid) TextPrimary else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianCardElevated)
                        .clickable(enabled = isValid) {
                            onSubmit(
                                url.trim(),
                                fileName.trim(),
                                buildHeaders(),
                                sequentialMode,
                                AddLinkAction.SAVE_LINK_ONLY,
                                matchedMetadata
                            )
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            tint = if (isValid) ElectricTeal else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Save Link",
                            color = if (isValid) ElectricTeal else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            }
        }
    }

    if (showMetadataSearch) {
        val searchSeed = parsedMedia?.cleanTitle?.takeIf { it.isNotBlank() }
            ?: MediaFilenameParser.parse(fileName.ifBlank { url }).cleanTitle
        MetadataSearchSheet(
            initialQuery = searchSeed,
            metadataService = metadataService,
            tmdbApiKey = tmdbApiKey,
            onDismiss = { showMetadataSearch = false },
            onSelect = { result ->
                userManuallyPickedMeta = true
                matchedMetadata = result
                showMetadataSearch = false
            }
        )
    }
}

@Composable
private fun VaultQuickChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ElectricTeal else ObsidianCardElevated)
            .border(1.dp, if (selected) ElectricTeal else ObsidianBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF08090C) else TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
