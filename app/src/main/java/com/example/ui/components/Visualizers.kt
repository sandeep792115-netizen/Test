package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioAnalysisTelemetry
import com.example.model.VisualizerStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AudioVisualizerCanvas(
    style: VisualizerStyle,
    telemetry: AudioAnalysisTelemetry,
    isPlaying: Boolean,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier
) {
    if (style == VisualizerStyle.OFF) return
    val bins = telemetry.fftMagnitudes
    val wave = telemetry.waveformSamples
    val activeScale = if (isPlaying) 1f else 0.12f

    Canvas(modifier = modifier) {
        when (style) {
            VisualizerStyle.SPECTRUM_BARS -> {
                val count = bins.size.coerceAtLeast(1)
                val gap = 4f
                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                val brush = Brush.verticalGradient(listOf(primaryColor, secondaryColor.copy(alpha = 0.7f)))
                for (i in 0 until count) {
                    val v = (bins[i] * activeScale).coerceIn(0.03f, 1f)
                    val h = size.height * v
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(i * (barW + gap), size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
            VisualizerStyle.CIRCULAR_SPECTRUM -> {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension * 0.28f
                val maxBar = size.minDimension * 0.2f
                val count = bins.size.coerceAtLeast(1)
                drawCircle(
                    color = primaryColor.copy(alpha = 0.22f),
                    radius = baseR,
                    center = center,
                    style = Stroke(width = 2f)
                )
                for (i in 0 until count) {
                    val angle = (2.0 * PI * i / count) - PI / 2.0
                    val v = (bins[i] * activeScale).coerceIn(0.05f, 1f)
                    val r0 = baseR
                    val r1 = baseR + maxBar * v
                    val start = Offset(center.x + (cos(angle) * r0).toFloat(), center.y + (sin(angle) * r0).toFloat())
                    val end = Offset(center.x + (cos(angle) * r1).toFloat(), center.y + (sin(angle) * r1).toFloat())
                    drawLine(
                        color = if (i % 2 == 0) primaryColor else secondaryColor,
                        start = start,
                        end = end,
                        strokeWidth = 4f,
                        cap = StrokeCap.Round
                    )
                }
            }
            VisualizerStyle.WAVEFORM -> {
                val midY = size.height / 2f
                val step = if (wave.size > 1) size.width / (wave.size - 1) else size.width
                val path = Path()
                for (i in wave.indices) {
                    val x = i * step
                    val y = midY - wave[i] * activeScale * (size.height * 0.44f)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(listOf(secondaryColor, primaryColor, secondaryColor)),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            VisualizerStyle.PARTICLES -> {
                val count = bins.size
                for (i in 0 until count) {
                    val v = (bins[i] * activeScale).coerceIn(0.04f, 1f)
                    val x = (i + 0.5f) / count * size.width
                    val y = size.height * (1f - v * 0.85f) - 8f
                    val r = 3f + v * 12f
                    drawCircle(
                        color = (if (i % 3 == 0) secondaryColor else primaryColor).copy(alpha = 0.25f + v * 0.7f),
                        radius = r,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = v * 0.55f),
                        radius = r * 0.35f,
                        center = Offset(x, y)
                    )
                }
            }
            VisualizerStyle.FREQUENCY_RINGS -> {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension * 0.46f
                val low = (telemetry.lowEnergy * activeScale).coerceIn(0.1f, 1f)
                val mid = (telemetry.midEnergy * activeScale).coerceIn(0.1f, 1f)
                val high = (telemetry.highEnergy * activeScale).coerceIn(0.1f, 1f)
                val rings = listOf(
                    Triple(0.28f + low * 0.22f, primaryColor, 6f),
                    Triple(0.46f + mid * 0.24f, secondaryColor, 4f),
                    Triple(0.66f + high * 0.26f, primaryColor.copy(alpha = 0.65f), 2.5f),
                    Triple(0.82f + (low + high) * 0.08f, secondaryColor.copy(alpha = 0.35f), 1.5f)
                )
                rings.forEach { (frac, col, stroke) ->
                    drawCircle(color = col, radius = maxR * frac.coerceAtMost(1f), center = center, style = Stroke(stroke))
                }
            }
            VisualizerStyle.RETRO -> {
                val cols = 16
                val rows = 10
                val gapX = 5f
                val gapY = 3f
                val cellW = ((size.width - gapX * (cols - 1)) / cols).coerceAtLeast(3f)
                val cellH = ((size.height - gapY * (rows - 1)) / rows).coerceAtLeast(3f)
                for (c in 0 until cols) {
                    val idx = (c * bins.size) / cols
                    val v = (bins[idx.coerceIn(bins.indices)] * activeScale).coerceIn(0f, 1f)
                    val lit = (v * rows).toInt().coerceAtLeast(if (isPlaying) 1 else 0)
                    for (r in 0 until rows) {
                        val on = r < lit
                        val col = when {
                            !on -> primaryColor.copy(alpha = 0.09f)
                            r >= rows - 2 -> Color(0xFFF87171)
                            r >= rows - 4 -> Color(0xFFFBBF24)
                            else -> Color(0xFF34D399)
                        }
                        val y = size.height - (r + 1) * (cellH + gapY) + gapY
                        drawRect(color = col, topLeft = Offset(c * (cellW + gapX), y), size = Size(cellW, cellH))
                    }
                }
            }
            VisualizerStyle.OFF -> Unit
        }
    }
}

@Composable
fun FullScreenVisualizerOverlay(
    style: VisualizerStyle,
    telemetry: AudioAnalysisTelemetry,
    isPlaying: Boolean,
    trackTitle: String,
    trackArtist: String,
    onDismiss: () -> Unit
) {
    val activeStyle = if (style == VisualizerStyle.OFF) VisualizerStyle.CIRCULAR_SPECTRUM else style
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050608))
    ) {
        AudioVisualizerCanvas(
            style = activeStyle,
            telemetry = telemetry,
            isPlaying = isPlaying,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activeStyle.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
            }
        }
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 44.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(trackTitle, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
            Text(trackArtist, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
        }
    }
}
