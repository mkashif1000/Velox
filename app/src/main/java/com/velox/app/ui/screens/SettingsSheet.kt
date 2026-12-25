package com.velox.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velox.app.data.DecoderMode
import com.velox.app.data.SubtitleColor
import com.velox.app.data.SubtitleOutline
import com.velox.app.data.SubtitlePosition
import com.velox.app.data.SubtitlePreset
import com.velox.app.data.SubtitleSize
import com.velox.app.data.VeloxSettings
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ObsidianBorderSubtle
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianCardElevated
import com.velox.app.ui.theme.ObsidianSurface
import com.velox.app.ui.theme.ObsidianVoid
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VermilionPrimary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: VeloxSettings,
    downloadPath: String,
    onDismiss: () -> Unit,
    onDecoderChange: (DecoderMode) -> Unit,
    onSubSizeChange: (SubtitleSize) -> Unit,
    onSubColorChange: (SubtitleColor) -> Unit,
    onSubBgOpacityChange: (Int) -> Unit,
    onSubBoldChange: (Boolean) -> Unit,
    onSubOutlineChange: (SubtitleOutline) -> Unit,
    onSubPositionChange: (SubtitlePosition) -> Unit,
    onSubShadowChange: (Boolean) -> Unit,
    onApplySubtitlePreset: (SubtitlePreset) -> Unit = {},
    onSeekSecChange: (Int) -> Unit,
    onDefaultSequentialChange: (Boolean) -> Unit,
    onConnectionCountChange: (Int) -> Unit,
    onTmdbApiKeyChange: (String) -> Unit,
    isUnrestrictedBackground: Boolean = true,
    onRequestUnrestrictedBackground: () -> Unit = {},
    currentVersion: String = "1.0.0",
    isCheckingForUpdate: Boolean = false,
    onCheckForUpdate: () -> Unit = {}
) {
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
                .padding(bottom = 32.dp)
        ) {
            // Clean Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Settings",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Player, subtitles, downloads & metadata",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ObsidianCard)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(20.dp))

            // ==================== SUBTITLES SECTION ====================
            SettingsSectionLabel("SUBTITLES")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianCard)
                    .padding(16.dp)
            ) {
                // Live Cinema Subtitle Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF191D28), Color(0xFF0E1017), Color(0xFF1E1926))
                            )
                        ),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 14.dp, start = 12.dp, end = 12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = settings.subtitleBgOpacity / 255f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Velox 4K Subtitle Preview",
                            color = Color(0xFF000000 or settings.subtitleColor.hexColor.toLong()),
                            fontSize = settings.subtitleSize.previewSp.sp,
                            fontWeight = if (settings.subtitleBold) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Style Presets", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SubtitlePreset.entries) { preset ->
                        val isMatch = settings.subtitleSize == preset.size &&
                            settings.subtitleColor == preset.color &&
                            settings.subtitleBgOpacity == preset.bgOpacity &&
                            settings.subtitleOutline == preset.outline &&
                            settings.subtitleBold == preset.bold
                        SettingsChip(
                            label = preset.label,
                            selected = isMatch,
                            onClick = { onApplySubtitlePreset(preset) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = ObsidianBorderSubtle)
                Spacer(Modifier.height(14.dp))

                Text("Font Size", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SubtitleSize.entries) { size ->
                        SettingsChip(
                            label = size.label,
                            selected = settings.subtitleSize == size,
                            onClick = { onSubSizeChange(size) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Text Color", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SubtitleColor.entries) { color ->
                        ColorSwatchChip(
                            label = color.label,
                            swatch = Color(0xFF000000 or color.hexColor.toLong()),
                            selected = settings.subtitleColor == color,
                            onClick = { onSubColorChange(color) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Outline Edge", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubtitleOutline.entries.forEach { outline ->
                        SettingsChip(
                            label = outline.label,
                            selected = settings.subtitleOutline == outline,
                            onClick = { onSubOutlineChange(outline) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Vertical Position", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubtitlePosition.entries.forEach { pos ->
                        SettingsChip(
                            label = pos.label,
                            selected = settings.subtitlePosition == pos,
                            onClick = { onSubPositionChange(pos) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Background Opacity", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("${(settings.subtitleBgOpacity * 100) / 255}%", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Slider(
                    value = settings.subtitleBgOpacity.toFloat(),
                    onValueChange = { onSubBgOpacityChange(it.roundToInt()) },
                    valueRange = 0f..255f,
                    colors = SliderDefaults.colors(
                        thumbColor = VermilionPrimary,
                        activeTrackColor = VermilionPrimary,
                        inactiveTrackColor = ObsidianCardElevated
                    )
                )

                HorizontalDivider(color = ObsidianBorderSubtle)
                Spacer(Modifier.height(6.dp))

                SettingsSwitchRow("Bold Text", settings.subtitleBold, onSubBoldChange)
                SettingsSwitchRow("Drop Shadow", settings.subtitleShadow, onSubShadowChange)
            }

            Spacer(Modifier.height(22.dp))

            // ==================== PLAYBACK & DECODER SECTION ====================
            SettingsSectionLabel("PLAYBACK & DECODER")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianCard)
            ) {
                DecoderMode.entries.forEachIndexed { idx, mode ->
                    val selected = settings.decoderMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDecoderChange(mode) }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(mode.description, color = TextMuted, fontSize = 11.sp)
                        }
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = VermilionPrimary, modifier = Modifier.size(19.dp))
                        }
                    }
                    if (idx < DecoderMode.entries.lastIndex) {
                        HorizontalDivider(color = ObsidianBorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }

                HorizontalDivider(color = ObsidianBorderSubtle)

                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Double-Tap Skip Duration", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(5, 10, 15, 20, 30)) { sec ->
                            SettingsChip(
                                label = "${sec}s",
                                selected = settings.doubleTapSeekSec == sec,
                                onClick = { onSeekSecChange(sec) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // ==================== DOWNLOADS & BACKGROUND SECTION ====================
            SettingsSectionLabel("DOWNLOADS & BACKGROUND")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianCard)
                    .padding(16.dp)
            ) {
                Text("Parallel Sequential Connections", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 4, 8, 16).forEach { count ->
                        SettingsChip(
                            label = "${count}x",
                            selected = settings.defaultConnectionCount == count,
                            onClick = { onConnectionCountChange(count) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = ObsidianBorderSubtle)
                Spacer(Modifier.height(6.dp))

                SettingsSwitchRow(
                    title = "Sliding Sequential Default",
                    checked = settings.defaultSequentialMode,
                    onCheckedChange = onDefaultSequentialChange
                )

                HorizontalDivider(color = ObsidianBorderSubtle)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isUnrestrictedBackground, onClick = onRequestUnrestrictedBackground),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unrestricted Background", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            if (isUnrestrictedBackground) "Allowed — full speed with screen off"
                            else "Tap to prevent Android from throttling downloads",
                            color = if (isUnrestrictedBackground) ElectricTeal else TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    if (isUnrestrictedBackground) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ElectricTeal, modifier = Modifier.size(19.dp))
                    } else {
                        Text("Allow", color = VermilionPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = ObsidianBorderSubtle)
                Spacer(Modifier.height(10.dp))

                Text("Storage Location", color = TextMuted, fontSize = 11.sp)
                Spacer(Modifier.height(2.dp))
                Text(downloadPath, color = TextSecondary, fontSize = 11.sp)
            }

            Spacer(Modifier.height(22.dp))

            // ==================== METADATA API SECTION ====================
            SettingsSectionLabel("METADATA SEARCH")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianCard)
                    .padding(16.dp)
            ) {
                Text("Optional Free TMDB API Key", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    "IMDb, TVMaze & Wikipedia work automatically with no key. Add a TMDB key if you want TMDB ratings & posters.",
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = settings.tmdbApiKey,
                    onValueChange = onTmdbApiKeyChange,
                    placeholder = { Text("Paste TMDB API key (optional)", color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VermilionPrimary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = ObsidianVoid,
                        unfocusedContainerColor = ObsidianVoid,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(22.dp))

            // ==================== APP UPDATES SECTION ====================
            SettingsSectionLabel("APP UPDATES")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianCard)
                    .clickable(enabled = !isCheckingForUpdate, onClick = onCheckForUpdate)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Velox v$currentVersion",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isCheckingForUpdate) "Checking GitHub Releases..." else "Tap to check for new versions on GitHub",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElectricTeal.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (isCheckingForUpdate) "Checking..." else "Check Now",
                        color = ElectricTeal,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        color = TextMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = VermilionPrimary,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = ObsidianCardElevated
            )
        )
    }
}

@Composable
private fun SettingsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) VermilionPrimary else ObsidianCardElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun ColorSwatchChip(
    label: String,
    swatch: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) VermilionPrimary else ObsidianCardElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(swatch)
        )
        Text(
            text = label,
            color = if (selected) Color.White else TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}
