package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.HistogramData
import com.example.engine.HorizonTelemetry
import com.example.model.GridOverlayMode
import com.example.ui.theme.FilmAmber
import com.example.ui.theme.LevelEmerald
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StarlightCyan
import com.example.ui.theme.TelemetryMonoStyle
import com.example.ui.theme.WarmIvory
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CameraGridOverlay(
    mode: GridOverlayMode,
    modifier: Modifier = Modifier,
) {
    if (mode == GridOverlayMode.NONE) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineColor = Color.White.copy(alpha = 0.28f)
        val stroke = 1.dp.toPx()

        when (mode) {
            GridOverlayMode.RULE_OF_THIRDS -> {
                drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
                drawLine(lineColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), stroke)
                drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
                drawLine(lineColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), stroke)
            }
            GridOverlayMode.GOLDEN_RATIO -> {
                val phi1 = 0.382f
                val phi2 = 0.618f
                val gold = FilmAmber.copy(alpha = 0.38f)
                drawLine(gold, Offset(w * phi1, 0f), Offset(w * phi1, h), stroke)
                drawLine(gold, Offset(w * phi2, 0f), Offset(w * phi2, h), stroke)
                drawLine(gold, Offset(0f, h * phi1), Offset(w, h * phi1), stroke)
                drawLine(gold, Offset(0f, h * phi2), Offset(w, h * phi2), stroke)
            }
            GridOverlayMode.CROSSHAIR -> {
                val cx = w / 2f
                val cy = h / 2f
                val len = 22.dp.toPx()
                drawLine(lineColor, Offset(cx - len, cy), Offset(cx + len, cy), stroke * 1.4f)
                drawLine(lineColor, Offset(cx, cy - len), Offset(cx, cy + len), stroke * 1.4f)
                drawCircle(lineColor, radius = 14.dp.toPx(), center = Offset(cx, cy), style = Stroke(stroke))
            }
            GridOverlayMode.NONE -> Unit
        }
    }
}

@Composable
fun HorizonLevelOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val telemetry = com.example.engine.rememberHorizonTelemetry(enabled = true).value
    if (!telemetry.isSensorAvailable) return
    val angle = telemetry.rollDegrees.coerceIn(-45f, 45f)
    val accent = if (telemetry.isLevel) LevelEmerald else FilmAmber.copy(alpha = 0.85f)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(width = 148.dp, height = 32.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outer = size.width * 0.42f
            val inner = 14.dp.toPx()

            drawLine(Color.White.copy(alpha = 0.38f), Offset(cx - outer, cy), Offset(cx - inner - 12.dp.toPx(), cy), 1.2.dp.toPx())
            drawLine(Color.White.copy(alpha = 0.38f), Offset(cx + inner + 12.dp.toPx(), cy), Offset(cx + outer, cy), 1.2.dp.toPx())

            rotate(degrees = -angle, pivot = Offset(cx, cy)) {
                drawLine(
                    color = accent,
                    start = Offset(cx - inner - 8.dp.toPx(), cy),
                    end = Offset(cx + inner + 8.dp.toPx(), cy),
                    strokeWidth = if (telemetry.isLevel) 2.2.dp.toPx() else 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Text(
            text = "${if (abs(angle) < 0.5f) "0.0" else String.format(java.util.Locale.US, "%.1f", angle)}°",
            style = TelemetryMonoStyle.copy(color = accent, fontSize = 10.sp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 8.dp),
        )
    }
}

@Composable
fun FocusReticleOverlay(
    tapOffset: Offset?,
    locked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (tapOffset == null) return
    val scale by animateFloatAsState(
        targetValue = if (locked) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "reticleScale",
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val half = 34.dp.toPx() * scale
        val corner = 11.dp.toPx()
        val x = tapOffset.x
        val y = tapOffset.y
        val stroke = if (locked) 2.5.dp.toPx() else 1.8.dp.toPx()
        val c = if (locked) FilmAmber else FilmAmber.copy(alpha = 0.92f)

        // Four corner brackets
        drawLine(c, Offset(x - half, y - half), Offset(x - half + corner, y - half), stroke)
        drawLine(c, Offset(x - half, y - half), Offset(x - half, y - half + corner), stroke)

        drawLine(c, Offset(x + half, y - half), Offset(x + half - corner, y - half), stroke)
        drawLine(c, Offset(x + half, y - half), Offset(x + half, y - half + corner), stroke)

        drawLine(c, Offset(x - half, y + half), Offset(x - half + corner, y + half), stroke)
        drawLine(c, Offset(x - half, y + half), Offset(x - half, y + half - corner), stroke)

        drawLine(c, Offset(x + half, y + half), Offset(x + half - corner, y + half), stroke)
        drawLine(c, Offset(x + half, y + half), Offset(x + half, y + half - corner), stroke)

        if (locked) {
            drawRect(
                color = c.copy(alpha = 0.3f),
                topLeft = Offset(x - half, y - half),
                size = Size(half * 2f, half * 2f),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(c, radius = 4.dp.toPx(), center = Offset(x, y))
        } else {
            drawCircle(c.copy(alpha = 0.7f), radius = 3.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
fun AspectRatioFrameOverlay(
    targetPortraitRatio: Float,
    modifier: Modifier = Modifier,
) {
    // Only draw subtle framing guides when the target aspect differs noticeably from container
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val containerRatio = w / h
        val maskColor = Color.Black.copy(alpha = 0.42f)
        val borderColor = Color.White.copy(alpha = 0.24f)
        val stroke = 0.8.dp.toPx()

        if (targetPortraitRatio > containerRatio + 0.03f) {
            // Target is wider/shorter than tall screen -> top & bottom subtle matte bars
            val frameH = (w / targetPortraitRatio).coerceAtMost(h)
            val barH = (h - frameH) / 2f
            drawRect(maskColor, topLeft = Offset.Zero, size = Size(w, barH))
            drawRect(maskColor, topLeft = Offset(0f, h - barH), size = Size(w, barH))
            drawLine(borderColor, Offset(0f, barH), Offset(w, barH), stroke)
            drawLine(borderColor, Offset(0f, h - barH), Offset(w, h - barH), stroke)
        } else if (targetPortraitRatio < containerRatio - 0.03f) {
            val frameW = (h * targetPortraitRatio).coerceAtMost(w)
            val barW = (w - frameW) / 2f
            drawRect(maskColor, topLeft = Offset.Zero, size = Size(barW, h))
            drawRect(maskColor, topLeft = Offset(w - barW, 0f), size = Size(barW, h))
            drawLine(borderColor, Offset(barW, 0f), Offset(barW, h), stroke)
            drawLine(borderColor, Offset(w - barW, 0f), Offset(w - barW, h), stroke)
        }
    }
}

@Composable
fun LightroomHistogram(
    data: HistogramData,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg.copy(alpha = 0.78f))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            fun drawChannel(bins: FloatArray, fill: Color, stroke: Color) {
                val path = Path().apply {
                    moveTo(0f, h)
                    val step = w / (bins.size - 1).coerceAtLeast(1)
                    bins.forEachIndexed { idx, v ->
                        val x = idx * step
                        val y = h - (v.coerceIn(0f, 1f) * h * 0.92f)
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(path, fill)
                drawPath(path, stroke, style = Stroke(width = 1.dp.toPx()))
            }

            // Faint grid lines
            for (i in 1..3) {
                val gx = w * i / 4f
                drawLine(Color.White.copy(alpha = 0.08f), Offset(gx, 0f), Offset(gx, h), 0.7.dp.toPx())
            }

            drawChannel(data.blue, StarlightCyan.copy(alpha = 0.22f), StarlightCyan.copy(alpha = 0.65f))
            drawChannel(data.green, LevelEmerald.copy(alpha = 0.20f), LevelEmerald.copy(alpha = 0.6f))
            drawChannel(data.red, LiveCoral.copy(alpha = 0.22f), LiveCoral.copy(alpha = 0.65f))
            drawChannel(data.luminance, WarmIvory.copy(alpha = 0.16f), WarmIvory.copy(alpha = 0.75f))
        }
    }
}

/**
 * Interactive Before/After split slider for Studio & Astro result comparison.
 */
@Composable
fun BeforeAfterImageView(
    beforeBitmap: Bitmap?,
    afterBitmap: Bitmap,
    beforeLabel: String,
    afterLabel: String,
    modifier: Modifier = Modifier,
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    var containerWidth by remember { mutableFloatStateOf(1f) }
    val showSlider = beforeBitmap != null

    Box(
        modifier = modifier
            .onSizeChanged { containerWidth = it.width.toFloat().coerceAtLeast(1f) }
            .then(
                if (showSlider) {
                    Modifier.pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            splitFraction = (change.position.x / containerWidth).coerceIn(0.05f, 0.95f)
                        }
                    }
                } else {
                    Modifier
                }
            ),
    ) {
        // After image (full background)
        Image(
            bitmap = afterBitmap.asImageBitmap(),
            contentDescription = afterLabel,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )

        if (beforeBitmap != null) {
            // Before image clipped to left of splitFraction
            Image(
                bitmap = beforeBitmap.asImageBitmap(),
                contentDescription = beforeLabel,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        clipRect(left = 0f, top = 0f, right = size.width * splitFraction, bottom = size.height) {
                            this@drawWithContent.drawContent()
                        }
                    },
            )

            // Vertical divider line & draggable knob
            val dividerX = (containerWidth * splitFraction).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(dividerX - 2, 0) }
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(FilmAmber.copy(alpha = 0.9f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(dividerX - 24, 0) }
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg.copy(alpha = 0.9f))
                    .border(1.5.dp, FilmAmber, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = "مقارنة قبل وبعد",
                    tint = FilmAmber,
                    modifier = Modifier.size(18.dp),
                )
            }

            // Corner badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianBg.copy(alpha = 0.7f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(beforeLabel, style = MaterialTheme.typography.labelMedium.copy(color = WarmIvory))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(FilmAmber.copy(alpha = 0.9f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(afterLabel, style = MaterialTheme.typography.labelMedium.copy(color = ObsidianBg))
                }
            }
        }
    }
}
