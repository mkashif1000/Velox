package com.velox.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.velox.app.ui.theme.ElectricTeal
import com.velox.app.ui.theme.ObsidianBorder
import com.velox.app.ui.theme.VermilionGlow
import com.velox.app.ui.theme.VermilionPrimary

/**
 * Crisp geometric Velox brand emblem matching the adaptive launcher icon.
 * Used consistently in the Home header, Settings update card, Update modal, and empty states.
 */
@Composable
fun VeloxLogoMark(
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val corner = size * 0.28f
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1D1D28), Color(0xFF0E0E14))
                )
            )
            .border(1.dp, ObsidianBorder, RoundedCornerShape(corner))
            .padding(size * 0.18f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            // Glacier Ice kinetic stream tail
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFF38BDF8), ElectricTeal)),
                topLeft = Offset(w * 0.04f, h * 0.72f),
                size = Size(w * 0.56f, h * 0.20f),
                cornerRadius = CornerRadius(h * 0.10f, h * 0.10f)
            )

            // Sculpted Cinema Vermilion Play Prism
            val playPath = Path().apply {
                moveTo(w * 0.18f, h * 0.10f)
                lineTo(w * 0.94f, h * 0.48f)
                lineTo(w * 0.18f, h * 0.86f)
                close()
            }
            drawPath(
                path = playPath,
                brush = Brush.linearGradient(
                    colors = listOf(VermilionPrimary, VermilionGlow),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // Top specular highlight facet
            val highlightPath = Path().apply {
                moveTo(w * 0.22f, h * 0.16f)
                lineTo(w * 0.84f, h * 0.48f)
                lineTo(w * 0.22f, h * 0.48f)
                close()
            }
            drawPath(
                path = highlightPath,
                color = Color.White.copy(alpha = 0.20f)
            )
        }
    }
}
