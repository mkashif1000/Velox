package com.velox.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.velox.app.data.DownloadEntity
import com.velox.app.data.LinkCollectionEntity
import com.velox.app.data.MediaMetadataResult
import com.velox.app.data.MetadataSearchService
import com.velox.app.data.SavedLinkEntity
import com.velox.app.download.DownloadManagerEngine
import com.velox.app.util.MediaFilenameParser
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ObsidianBorder
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianCardElevated
import com.velox.app.ui.theme.ObsidianSurface
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VermilionPrimary

/**
 * Renders a poster image from either a remote URL or local gallery URI,
 * with a sleek Obsidian Cinema monogram fallback when no poster is set.
 */
@Composable
fun PosterArt(
    posterUri: String?,
    title: String,
    modifier: Modifier = Modifier
) {
    val accentGradient = remember(title) {
        val hash = title.hashCode()
        val palettes = listOf(
            listOf(Color(0xFF28151B), Color(0xFF12151F)),
            listOf(Color(0xFF102829), Color(0xFF111420)),
            listOf(Color(0xFF251F12), Color(0xFF12151F)),
            listOf(Color(0xFF1A192E), Color(0xFF10131C))
        )
        palettes[(hash and Int.MAX_VALUE) % palettes.size]
    }

    Box(
        modifier = modifier.background(Brush.linearGradient(accentGradient)),
        contentAlignment = Alignment.Center
    ) {
        if (!posterUri.isNullOrBlank()) {
            AsyncImage(
                model = posterUri,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.size(28.dp)
                )
                val initials = title.trim()
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                    .ifBlank { "VX" }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = initials,
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionSheet(
    metadataService: MetadataSearchService,
    tmdbApiKey: String = "",
    existing: LinkCollectionEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String,
        posterUri: String?,
        overview: String,
        cast: String,
        year: String,
        rating: String,
        genres: String
    ) -> Unit
) {
    val context = LocalContext.current
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var posterUri by remember(existing) { mutableStateOf(existing?.posterUri ?: "") }
    var overview by remember(existing) { mutableStateOf(existing?.overview ?: "") }
    var cast by remember(existing) { mutableStateOf(existing?.cast ?: "") }
    var year by remember(existing) { mutableStateOf(existing?.year ?: "") }
    var rating by remember(existing) { mutableStateOf(existing?.rating ?: "") }
    var genres by remember(existing) { mutableStateOf(existing?.genres ?: "") }
    var showMetadataSearch by remember { mutableStateOf(false) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            posterUri = uri.toString()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VermilionPrimary,
        unfocusedBorderColor = Color.Transparent,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (existing == null) "New Collection" else "Edit Collection",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "Group all episodes of a show or movies into one poster collection",
                fontSize = 12.sp,
                color = TextSecondary
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PosterArt(
                    posterUri = posterUri.ifBlank { null },
                    title = name.ifBlank { "Collection" },
                    modifier = Modifier
                        .width(74.dp)
                        .height(106.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Collection Name") },
                        placeholder = { Text("e.g. Severance — Season 1", color = TextMuted) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Subtitle / Note (Optional)") },
                        placeholder = { Text("e.g. 4K HDR • Dolby Atmos", color = TextMuted) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCardElevated)
                    .clickable { showMetadataSearch = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = VermilionPrimary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Match Movie or TV Show", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Tap to search & auto-fill poster, cast, and info", color = TextSecondary, fontSize = 11.sp)
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = posterUri,
                onValueChange = { posterUri = it },
                label = { Text("Poster Image URL or Pick from Gallery") },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { galleryPicker.launch(arrayOf("image/*")) }) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = "Pick Poster",
                            tint = ElectricTeal
                        )
                    }
                },
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            val canSave = name.isNotBlank()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (canSave) VermilionPrimary else VermilionPrimary.copy(alpha = 0.35f))
                    .clickable(enabled = canSave) {
                        onSave(
                            name.trim(),
                            description.trim(),
                            posterUri.trim().ifBlank { null },
                            overview.trim(),
                            cast.trim(),
                            year.trim(),
                            rating.trim(),
                            genres.trim()
                        )
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (existing == null) "Create Collection" else "Save Changes",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showMetadataSearch) {
        MetadataSearchSheet(
            initialQuery = name,
            metadataService = metadataService,
            tmdbApiKey = tmdbApiKey,
            onDismiss = { showMetadataSearch = false },
            onSelect = { result ->
                name = result.title
                if (!result.posterUrl.isNullOrBlank()) posterUri = result.posterUrl
                overview = result.overview
                cast = result.cast
                year = result.year
                rating = result.rating
                genres = result.genres
                if (description.isBlank()) {
                    description = listOfNotNull(
                        result.year.takeIf { it.isNotBlank() },
                        result.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                        result.genres.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                }
                showMetadataSearch = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SavedLinkSheet(
    collections: List<LinkCollectionEntity>,
    metadataService: MetadataSearchService,
    downloadEngine: DownloadManagerEngine,
    tmdbApiKey: String = "",
    existing: SavedLinkEntity? = null,
    preselectedCollectionId: Long? = null,
    nextEpisodeNumber: Int = 1,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        url: String,
        posterUri: String?,
        collectionId: Long?,
        episodeOrder: Int,
        headers: Map<String, String>,
        overview: String,
        cast: String,
        year: String,
        rating: String,
        genres: String
    ) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var url by remember(existing) { mutableStateOf(existing?.url ?: "") }
    var posterUri by remember(existing) { mutableStateOf(existing?.posterUri ?: "") }
    var overview by remember(existing) { mutableStateOf(existing?.overview ?: "") }
    var cast by remember(existing) { mutableStateOf(existing?.cast ?: "") }
    var year by remember(existing) { mutableStateOf(existing?.year ?: "") }
    var rating by remember(existing) { mutableStateOf(existing?.rating ?: "") }
    var genres by remember(existing) { mutableStateOf(existing?.genres ?: "") }
    var showMetadataSearch by remember { mutableStateOf(false) }
    var selectedCollectionId by remember(existing, preselectedCollectionId) {
        mutableStateOf(existing?.collectionId ?: preselectedCollectionId)
    }
    var episodeOrderText by remember(existing, nextEpisodeNumber) {
        mutableStateOf((existing?.episodeOrder ?: nextEpisodeNumber).toString())
    }
    var detectedFileName by remember { mutableStateOf("") }

    // Auto-detect real filename, clean title, and Season/Episode when pasting a URL!
    LaunchedEffect(url) {
        val trimmed = url.trim()
        if (existing == null && (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true))) {
            val probed = downloadEngine.probeFileName(trimmed)
            if (!probed.isNullOrBlank()) {
                detectedFileName = probed
                val parsed = MediaFilenameParser.parse(probed)
                if (name.isBlank()) {
                    name = if (parsed.seasonEpisodeTag != null) {
                        "${parsed.cleanTitle} ${parsed.seasonEpisodeTag}"
                    } else {
                        parsed.cleanTitle
                    }
                }
                if (parsed.episode != null) {
                    episodeOrderText = parsed.episode.toString()
                }
            }
        }
    }
    val initialHeaders = remember(existing) { existing?.headersMap ?: emptyMap() }
    var showHeaders by remember { mutableStateOf(initialHeaders.isNotEmpty()) }
    var referer by remember { mutableStateOf(initialHeaders["Referer"] ?: "") }
    var cookie by remember { mutableStateOf(initialHeaders["Cookie"] ?: "") }
    var userAgent by remember { mutableStateOf(initialHeaders["User-Agent"] ?: "") }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            posterUri = uri.toString()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VermilionPrimary,
        unfocusedBorderColor = Color.Transparent,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (existing == null) "Save Video Link" else "Edit Saved Link",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "Save with a title & poster so you can watch anytime in one tap",
                fontSize = 12.sp,
                color = TextSecondary
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Title / Episode Name") },
                placeholder = { Text("e.g. Episode 01 — Pilot", color = TextMuted) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianCardElevated)
                    .clickable { showMetadataSearch = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = VermilionPrimary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Match Movie or TV Show", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Tap to search & auto-fill poster, cast, and info", color = TextSecondary, fontSize = 11.sp)
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Direct Video URL (HTTP / HTTPS)") },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = {
                        val clip = clipboard.getText()?.text?.trim()
                        if (!clip.isNullOrBlank()) url = clip
                    }) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = ElectricTeal)
                    }
                },
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = posterUri,
                onValueChange = { posterUri = it },
                label = { Text("Poster Image URL or Pick from Gallery (Optional)") },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { galleryPicker.launch(arrayOf("image/*")) }) {
                        Icon(Icons.Rounded.Image, contentDescription = "Pick Poster", tint = ElectricTeal)
                    }
                },
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            // Collection Selector Chips
            Text("Collection", color = TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CollectionChoiceChip(
                    label = "Standalone",
                    selected = selectedCollectionId == null,
                    onClick = { selectedCollectionId = null }
                )
                collections.forEach { col ->
                    CollectionChoiceChip(
                        label = col.name,
                        selected = selectedCollectionId == col.id,
                        onClick = { selectedCollectionId = col.id }
                    )
                }
            }

            if (selectedCollectionId != null) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = episodeOrderText,
                    onValueChange = { episodeOrderText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Episode Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showHeaders = !showHeaders }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Custom Headers (Referer, Cookie, User-Agent)", color = TextSecondary, fontSize = 13.sp)
                Icon(
                    imageVector = if (showHeaders) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = TextSecondary
                )
            }

            AnimatedVisibility(visible = showHeaders) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = referer,
                        onValueChange = { referer = it },
                        label = { Text("Referer") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cookie,
                        onValueChange = { cookie = it },
                        label = { Text("Cookie") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = userAgent,
                        onValueChange = { userAgent = it },
                        label = { Text("User-Agent") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            val isValid = name.isNotBlank() &&
                (url.trim().startsWith("http://", true) || url.trim().startsWith("https://", true))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isValid) VermilionPrimary else VermilionPrimary.copy(alpha = 0.35f))
                    .clickable(enabled = isValid) {
                        val headers = buildMap {
                            if (referer.isNotBlank()) put("Referer", referer.trim())
                            if (cookie.isNotBlank()) put("Cookie", cookie.trim())
                            if (userAgent.isNotBlank()) put("User-Agent", userAgent.trim())
                        }
                        onSave(
                            name.trim(),
                            url.trim(),
                            posterUri.trim().ifBlank { null },
                            selectedCollectionId,
                            episodeOrderText.toIntOrNull() ?: 1,
                            headers,
                            overview.trim(),
                            cast.trim(),
                            year.trim(),
                            rating.trim(),
                            genres.trim()
                        )
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (existing == null) "Save to Vault" else "Update Saved Link",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showMetadataSearch) {
        val searchSeed = MediaFilenameParser.parse(detectedFileName.ifBlank { name.ifBlank { url } }).cleanTitle
        MetadataSearchSheet(
            initialQuery = searchSeed,
            metadataService = metadataService,
            tmdbApiKey = tmdbApiKey,
            onDismiss = { showMetadataSearch = false },
            onSelect = { result ->
                val parsed = MediaFilenameParser.parse(detectedFileName.ifBlank { name })
                name = if (parsed.seasonEpisodeTag != null) {
                    "${result.title} ${parsed.seasonEpisodeTag}"
                } else {
                    result.title
                }
                if (!result.posterUrl.isNullOrBlank()) posterUri = result.posterUrl
                overview = result.overview
                cast = result.cast
                year = result.year
                rating = result.rating
                genres = result.genres
                showMetadataSearch = false
            }
        )
    }
}

@Composable
private fun CollectionChoiceChip(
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
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF08090C) else TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
