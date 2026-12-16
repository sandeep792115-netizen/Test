package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.ArtworkStyle
import com.example.ui.theme.LocalAuralisExtended

@Composable
fun artworkShapeFor(style: ArtworkStyle, baseRadius: Dp): Shape = when (style) {
    ArtworkStyle.SQUARE -> RectangleShape
    ArtworkStyle.ROUNDED -> RoundedCornerShape(baseRadius)
    ArtworkStyle.SOFT -> RoundedCornerShape(baseRadius + 10.dp)
    ArtworkStyle.CIRCLE, ArtworkStyle.VINYL -> CircleShape
}

@Composable
fun ArtworkImage(
    uri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    style: ArtworkStyle = LocalAuralisExtended.current.config.artworkStyle,
    cornerRadius: Dp = LocalAuralisExtended.current.cornerRadius,
    isSpinning: Boolean = false,
    decodeSizePx: Int = 512
) {
    val ext = LocalAuralisExtended.current
    val animations = ext.config.animationsEnabled
    val isVinyl = style == ArtworkStyle.VINYL

    val rotation = if ((isVinyl || style == ArtworkStyle.CIRCLE) && isSpinning && animations) {
        val transition = rememberInfiniteTransition(label = "vinyl_spin")
        val deg by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vinyl_deg"
        )
        deg
    } else 0f

    if (isVinyl) {
        val accent = MaterialTheme.colorScheme.primary
        Box(
            modifier = modifier
                .aspectRatio(1f)
                .rotate(rotation)
                .clip(CircleShape)
                .background(Color(0xFF0A0A0D))
                .border(1.dp, accent.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Subtle vinyl grooves and specular sheen
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color(0xFF090A0D),
                            Color(0xFF232630),
                            Color(0xFF0B0C10),
                            Color(0xFF1F222C),
                            Color(0xFF090A0D)
                        ),
                        center = c
                    ),
                    radius = maxR
                )
                for (i in 1..11) {
                    val frac = 0.44f + i * 0.045f
                    drawCircle(
                        color = Color.White.copy(alpha = if (i % 3 == 0) 0.07f else 0.03f),
                        radius = maxR * frac,
                        style = Stroke(width = 1f)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize(0.56f)
                    .clip(CircleShape)
                    .border(1.5.dp, accent.copy(alpha = 0.55f), CircleShape)
            ) {
                RawArtworkBitmap(uri, contentDescription, decodeSizePx)
            }
            // Center brass spindle
            Box(
                modifier = Modifier
                    .fillMaxSize(0.11f)
                    .clip(CircleShape)
                    .background(accent)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0B0E))
            )
        }
        return
    }

    val shape = artworkShapeFor(style, cornerRadius)
    Box(
        modifier = modifier
            .rotate(rotation)
            .clip(shape)
            .background(ext.surfaceElevated)
    ) {
        RawArtworkBitmap(uri, contentDescription, decodeSizePx)
    }
}

@Composable
private fun RawArtworkBitmap(
    uri: String?,
    contentDescription: String?,
    decodeSizePx: Int
) {
    if (uri.isNullOrBlank()) {
        Image(
            painter = painterResource(R.drawable.img_default_artwork_1797422625662),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        val context = LocalContext.current
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(uri)
                .size(decodeSizePx)
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = {
                Image(
                    painter = painterResource(R.drawable.img_default_artwork_1797422625662),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            },
            error = {
                Image(
                    painter = painterResource(R.drawable.img_default_artwork_1797422625662),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    }
}
