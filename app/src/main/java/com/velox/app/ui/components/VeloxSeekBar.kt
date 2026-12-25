package com.velox.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.VermilionGlow
import com.velox.app.ui.theme.VermilionPrimary

/**
 * Dual-layer cinema seek bar:
 * - Track background: subtle translucent obsidian
 * - Downloaded / buffered progress: Electric Teal (#00D2B8)
 * - Current playback progress: Cinematic Vermilion (#FF4D2E)
 */
@Composable
fun VeloxSeekBar(
    playbackFraction: Float,
    downloadFraction: Float,
    onSeekPreview: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(playbackFraction) }

    val displayFraction = if (isDragging) dragFraction else playbackFraction.coerceIn(0f, 1f)
    val safeDownload = downloadFraction.coerceIn(0f, 1f)

    val trackHeight by animateDpAsState(if (isDragging) 6.dp else 4.dp, label = "trackHeight")
    val thumbRadius by animateDpAsState(if (isDragging) 9.dp else 6.dp, label = "thumbRadius")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                    onSeekFinished(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        onSeekPreview(dragFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        onSeekPreview(dragFraction)
                    },
                    onDragEnd = {
                        isDragging = false
                        onSeekFinished(dragFraction)
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
        ) {
            val h = trackHeight.toPx()
            val y = (size.height - h) / 2f
            val corner = CornerRadius(h / 2f, h / 2f)

            // 1. Unbuffered base track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.20f),
                topLeft = Offset(0f, y),
                size = Size(size.width, h),
                cornerRadius = corner
            )

            // 2. Live Download Progress layer (Electric Teal)
            if (safeDownload > 0f) {
                drawRoundRect(
                    color = ElectricTeal.copy(alpha = 0.72f),
                    topLeft = Offset(0f, y),
                    size = Size(size.width * safeDownload, h),
                    cornerRadius = corner
                )
            }

            // 3. Playback Progress layer (Cinematic Vermilion)
            val playedWidth = size.width * displayFraction
            if (playedWidth > 0f) {
                drawRoundRect(
                    color = VermilionPrimary,
                    topLeft = Offset(0f, y),
                    size = Size(playedWidth, h),
                    cornerRadius = corner
                )
            }

            // 4. Thumb with soft glow
            val thumbX = playedWidth.coerceIn(0f, size.width)
            val centerY = size.height / 2f
            drawCircle(
                color = VermilionGlow.copy(alpha = if (isDragging) 0.35f else 0.18f),
                radius = thumbRadius.toPx() * 1.85f,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius.toPx(),
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = VermilionPrimary,
                radius = thumbRadius.toPx() * 0.55f,
                center = Offset(thumbX, centerY)
            )
        }
    }
}
