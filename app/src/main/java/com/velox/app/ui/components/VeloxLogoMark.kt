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
import com.velox.app.ui.theme.ChampagneGold
import com.velox.app.ui.theme.LuminousIvory
import com.velox.app.ui.theme.ObsidianBorder

/**
 * Flagship Velox v2.0 Brand Emblem — Midnight Velvet + Luminous Ivory Prism + Champagne Gold ribbon.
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
                    listOf(Color(0xFF1A1E2B), Color(0xFF0A0C12))
                )
            )
            .border(1.dp, ObsidianBorder, RoundedCornerShape(corner))
            .padding(size * 0.18f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            // Champagne Gold kinetic stream ribbon
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFFC89B54), ChampagneGold)),
                topLeft = Offset(w * 0.04f, h * 0.72f),
                size = Size(w * 0.56f, h * 0.20f),
                cornerRadius = CornerRadius(h * 0.10f, h * 0.10f)
            )

            // Luminous Ivory sculpted Play Prism
            val playPath = Path().apply {
                moveTo(w * 0.18f, h * 0.10f)
                lineTo(w * 0.94f, h * 0.48f)
                lineTo(w * 0.18f, h * 0.86f)
                close()
            }
            drawPath(
                path = playPath,
                brush = Brush.linearGradient(
                    colors = listOf(LuminousIvory, Color(0xFFD5DAE6)),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )
        }
    }
}
