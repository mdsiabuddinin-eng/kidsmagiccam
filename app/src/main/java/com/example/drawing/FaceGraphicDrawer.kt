package com.example.drawing

import android.graphics.Canvas
import android.graphics.PointF
import com.example.model.FilterType
import com.google.mlkit.vision.face.Face

/**
 * Facade delegating directly to FilterRenderer for clean architecture and backwards compatibility.
 */
object FaceGraphicDrawer {

    fun drawFaceFilter(
        canvas: Canvas,
        face: Face,
        filter: FilterType,
        transform: (Float, Float) -> PointF,
        scaleMultiplier: Float = 1.0f,
        animProgress: Float = 0f
    ) {
        FilterRenderer.drawFaceFilter(
            canvas = canvas,
            face = face,
            filter = filter,
            transform = transform,
            scaleMultiplier = scaleMultiplier,
            animProgress = animProgress
        )
    }

    fun drawFullScreenBackgroundEffect(
        canvas: Canvas,
        filter: FilterType,
        width: Float,
        height: Float,
        animProgress: Float
    ) {
        FilterRenderer.drawFullScreenBackgroundEffect(
            canvas = canvas,
            filter = filter,
            width = width,
            height = height,
            animProgress = animProgress
        )
    }
}
