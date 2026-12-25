package com.velox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velox.app.data.MediaMetadataResult
import com.velox.app.data.MetadataSearchService
import com.velox.app.ui.theme.CinemaAmber
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ObsidianBorder
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianSurface
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VermilionPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetadataSearchSheet(
    initialQuery: String,
    metadataService: MetadataSearchService,
    tmdbApiKey: String,
    onDismiss: () -> Unit,
    onSelect: (MediaMetadataResult) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf<List<MediaMetadataResult>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }

    fun runSearch() {
        val q = query.trim()
        if (q.length < 2) return
        scope.launch {
            isLoading = true
            hasSearched = true
            results = metadataService.search(q, tmdbApiKey)
            isLoading = false
        }
    }

    // Auto-search live as the user types (350ms debounce)
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            hasSearched = false
            return@LaunchedEffect
        }
        delay(350)
        isLoading = true
        hasSearched = true
        results = metadataService.search(q, tmdbApiKey)
        isLoading = false
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ElectricTeal,
        unfocusedBorderColor = ObsidianBorder,
        focusedContainerColor = ObsidianCard,
        unfocusedContainerColor = ObsidianCard,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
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
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Search Movie or Show",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = if (tmdbApiKey.isNotBlank()) "Searching TMDB Movies & TV Shows"
                else "Searching IMDb & TVMaze (Free, No API Key Required)",
                fontSize = 11.sp,
                color = TextSecondary
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Type movie or show name...", color = TextMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                trailingIcon = {
                    IconButton(onClick = { runSearch() }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = VermilionPrimary)
                    }
                },
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 440.dp)
            ) {
                when {
                    isLoading -> {
                        CircularProgressIndicator(
                            color = VermilionPrimary,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(34.dp)
                        )
                    }

                    results.isEmpty() && hasSearched -> {
                        Text(
                            text = "No matches found. Try a shorter title.",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    else -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(results, key = { it.id }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ObsidianCard)
                                        .clickable {
                                            scope.launch {
                                                val enriched = metadataService.enrichDetails(item, tmdbApiKey)
                                                onSelect(enriched)
                                            }
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PosterArt(
                                        posterUri = item.posterUrl,
                                        title = item.title,
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(82.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = listOfNotNull(
                                                    item.mediaType,
                                                    item.year.takeIf { it.isNotBlank() },
                                                    item.genres.takeIf { it.isNotBlank() }
                                                ).joinToString(" · "),
                                                color = ElectricTeal,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (item.rating.isNotBlank()) {
                                                Icon(
                                                    Icons.Rounded.Star,
                                                    contentDescription = null,
                                                    tint = CinemaAmber,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = item.rating,
                                                    color = CinemaAmber,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        if (item.cast.isNotBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = item.cast,
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (item.overview.isNotBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = item.overview,
                                                color = TextMuted,
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 15.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
