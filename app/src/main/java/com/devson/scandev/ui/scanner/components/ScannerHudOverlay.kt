package com.devson.scandev.ui.scanner.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.devson.scandev.scanner.model.DetectedBarcode
import com.devson.scandev.scanner.util.BoundingBoxMapper
import kotlin.math.min

@Composable
fun ScannerHudOverlay(
    latestScan: DetectedBarcode?,
    focusPoint: Offset?,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val infiniteTransition = rememberInfiniteTransition(label = "scanner_sweep")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line_progress"
    )

    val focusAnim = remember { Animatable(0f) }
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            focusAnim.snapTo(0f)
            focusAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 850)
            )
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        val cutoutSize = min(size.width, size.height) * 0.66f
        val left = (size.width - cutoutSize) / 2f
        val top = (size.height - cutoutSize) / 2f
        val right = left + cutoutSize
        val bottom = top + cutoutSize
        val cornerRadiusPx = 24.dp.toPx()

        drawRect(color = Color.Black.copy(alpha = 0.55f))

        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(cutoutSize, cutoutSize),
            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
            blendMode = BlendMode.Clear
        )

        val bracketLen = 28.dp.toPx()
        val bracketStroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        val bracketPath = Path().apply {
            moveTo(left, top + bracketLen)
            lineTo(left, top + cornerRadiusPx)
            quadraticTo(left, top, left + cornerRadiusPx, top)
            lineTo(left + bracketLen, top)

            moveTo(right - bracketLen, top)
            lineTo(right - cornerRadiusPx, top)
            quadraticTo(right, top, right, top + cornerRadiusPx)
            lineTo(right, top + bracketLen)

            moveTo(right, bottom - bracketLen)
            lineTo(right, bottom - cornerRadiusPx)
            quadraticTo(right, bottom, right - cornerRadiusPx, bottom)
            lineTo(right - bracketLen, bottom)

            moveTo(left + bracketLen, bottom)
            lineTo(left + cornerRadiusPx, bottom)
            quadraticTo(left, bottom, left, bottom - cornerRadiusPx)
            lineTo(left, bottom - bracketLen)
        }
        drawPath(
            path = bracketPath,
            color = primaryColor,
            style = bracketStroke
        )

        val lineInset = 12.dp.toPx()
        val scanMinY = top + cornerRadiusPx
        val scanMaxY = bottom - cornerRadiusPx
        val scanY = scanMinY + (scanMaxY - scanMinY) * scanProgress
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, primaryColor, Color.Transparent),
                startX = left + lineInset,
                endX = right - lineInset
            ),
            start = Offset(left + lineInset, scanY),
            end = Offset(right - lineInset, scanY),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        val boundingBox = latestScan?.boundingBox
        if (boundingBox != null) {
            val mapped = BoundingBoxMapper.mapToCanvas(
                boundingBox = boundingBox,
                imageWidth = latestScan.imageWidth,
                imageHeight = latestScan.imageHeight,
                rotationDegrees = latestScan.rotationDegrees,
                canvasWidth = size.width,
                canvasHeight = size.height
            )
            if (mapped != null) {
                val boxRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                drawRoundRect(
                    color = primaryColor.copy(alpha = 0.35f),
                    topLeft = mapped.topLeft,
                    size = mapped.size,
                    cornerRadius = boxRadius,
                    style = Stroke(width = 8.dp.toPx())
                )
                drawRoundRect(
                    color = primaryColor,
                    topLeft = mapped.topLeft,
                    size = mapped.size,
                    cornerRadius = boxRadius,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        if (focusPoint != null) {
            val progress = focusAnim.value
            val radius = (42.dp.toPx() - 18.dp.toPx() * progress)
            val alpha = (1f - progress * 0.75f).coerceIn(0f, 1f)
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = radius,
                center = focusPoint,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}
