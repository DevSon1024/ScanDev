package com.devson.scandev.scanner.util

import android.graphics.Rect
import androidx.compose.ui.geometry.Rect as ComposeRect
import kotlin.math.max

object BoundingBoxMapper {

    fun mapToCanvas(
        boundingBox: Rect,
        imageWidth: Int,
        imageHeight: Int,
        rotationDegrees: Int,
        canvasWidth: Float,
        canvasHeight: Float
    ): ComposeRect? {
        if (imageWidth <= 0 || imageHeight <= 0 || canvasWidth <= 0f || canvasHeight <= 0f) {
            return null
        }

        val isRotated = rotationDegrees == 90 || rotationDegrees == 270
        val srcWidth = (if (isRotated) imageHeight else imageWidth).toFloat()
        val srcHeight = (if (isRotated) imageWidth else imageHeight).toFloat()

        val scale = max(canvasWidth / srcWidth, canvasHeight / srcHeight)
        val scaledWidth = srcWidth * scale
        val scaledHeight = srcHeight * scale
        val offsetX = (canvasWidth - scaledWidth) / 2f
        val offsetY = (canvasHeight - scaledHeight) / 2f

        val left = (boundingBox.left * scale + offsetX).coerceIn(0f, canvasWidth)
        val top = (boundingBox.top * scale + offsetY).coerceIn(0f, canvasHeight)
        val right = (boundingBox.right * scale + offsetX).coerceIn(0f, canvasWidth)
        val bottom = (boundingBox.bottom * scale + offsetY).coerceIn(0f, canvasHeight)

        if (right <= left || bottom <= top) {
            return null
        }

        return ComposeRect(left = left, top = top, right = right, bottom = bottom)
    }
}
