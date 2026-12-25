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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ElectricTealDim
import com.velox.app.ui.theme.ErrorCrimson
import com.velox.app.ui.theme.InkOnPrimary
import com.velox.app.ui.theme.LuminousIvory
import com.velox.app.ui.theme.ObsidianBorder
import com.velox.app.ui.theme.ObsidianBorderSubtle
import com.velox.app.ui.theme.ObsidianCard
import com.velox.app.ui.theme.ObsidianSurface
import com.velox.app.ui.theme.TextMuted
import com.velox.app.ui.theme.TextPrimary
import com.velox.app.ui.theme.TextSecondary
import com.velox.app.ui.theme.VermilionPrimary
import com.velox.app.update.AppUpdateInfo
import com.velox.app.util.FormatUtils
import kotlin.math.roundToInt

/**
 * Bespoke Editorial Obsidian Update Modal — replaces generic Material AlertDialog.
 */
@Composable
fun UpdateAvailableDialog(
    currentVersion: String,
    update: AppUpdateInfo,
    isDownloading: Boolean,
    isReadyToInstall: Boolean,
    progress: Float,
    downloadedBytes: Long,
    totalBytes: Long,
    errorMessage: String?,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit
) {
    val cleanNotes = remember(update.releaseNotes) {
        update.releaseNotes
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("## ") }
            .map { line ->
                line.removePrefix("### ")
                    .replace("**", "")
                    .replace("`", "")
                    .replace(Regex("^-\\s+"), "•  ")
            }
            .joinToString("\n")
    }

    Dialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(24.dp))
                .padding(22.dp)
        ) {
            // Header with Velox Logo Emblem + Version Pill
            Row(verticalAlignment = Alignment.CenterVertically) {
                VeloxLogoMark(size = 44.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Update Available",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ElectricTealDim)
                                .border(1.dp, ElectricTeal.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "v$currentVersion  →  ${update.tagName}",
                                color = ElectricTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (update.apkSizeBytes > 0L) {
                            Text(
                                text = FormatUtils.formatBytes(update.apkSizeBytes),
                                color = TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (cleanNotes.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianCard)
                        .border(1.dp, ObsidianBorderSubtle, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Text(
                        text = cleanNotes,
                        color = TextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp
                    )
                }
            }

            // Download Progress / Ready State / Error
            if (isDownloading) {
                Spacer(Modifier.height(16.dp))
                val pct = (progress * 100f).roundToInt()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(ElectricTeal)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Downloading update  $pct%",
                        color = ElectricTeal,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val sizeLabel = if (totalBytes > 0L) {
                        "${FormatUtils.formatBytes(downloadedBytes)} / ${FormatUtils.formatBytes(totalBytes)}"
                    } else {
                        FormatUtils.formatBytes(downloadedBytes)
                    }
                    Text(text = sizeLabel, color = TextMuted, fontSize = 11.sp)
                }
            } else if (isReadyToInstall) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Update downloaded and ready to install.",
                    color = ElectricTeal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = errorMessage,
                    color = ErrorCrimson,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(18.dp))

            // Primary Full-Width Luminous Ivory CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isDownloading) ObsidianCard else LuminousIvory)
                    .clickable(enabled = !isDownloading, onClick = onPrimaryAction),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            color = ElectricTeal,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Downloading...", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = if (isReadyToInstall) Icons.Rounded.InstallMobile else Icons.Rounded.Download,
                            contentDescription = null,
                            tint = InkOnPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isReadyToInstall) "Install Update" else "Update Now",
                            color = InkOnPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!isDownloading) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Not Now",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
