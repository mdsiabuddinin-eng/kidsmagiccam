package com.example.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.PointF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import com.example.drawing.FilterRenderer
import com.example.model.FilterType
import com.google.mlkit.vision.face.Face

class CameraOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val lock = Any()
    private var detectedFaces: List<Face> = emptyList()
    private var imageWidth: Int = 0
    private var imageHeight: Int = 0
    private var isFrontCamera: Boolean = true
    private var activeFilter: FilterType = FilterType.ASTRONAUT
    private var startAnimTime: Long = SystemClock.uptimeMillis()

    fun updateFaces(
        faces: List<Face>,
        sourceWidth: Int,
        sourceHeight: Int,
        isFront: Boolean
    ) {
        synchronized(lock) {
            detectedFaces = faces
            imageWidth = sourceWidth
            imageHeight = sourceHeight
            isFrontCamera = isFront
        }
        postInvalidate()
    }

    fun setFilter(filter: FilterType) {
        synchronized(lock) {
            activeFilter = filter
        }
        postInvalidate()
    }

    fun clear() {
        synchronized(lock) {
            detectedFaces = emptyList()
        }
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val facesToDraw: List<Face>
        val currentFilter: FilterType
        val srcW: Int
        val srcH: Int
        val isFront: Boolean

        synchronized(lock) {
            facesToDraw = detectedFaces
            currentFilter = activeFilter
            srcW = imageWidth
            srcH = imageHeight
            isFront = isFrontCamera
        }

        if (currentFilter == FilterType.NONE) {
            return
        }

        val viewW = width.toFloat()
        val viewH = height.toFloat()

        val elapsed = (SystemClock.uptimeMillis() - startAnimTime) / 1000f

        // Full screen independent floating particles (Stars, Bubbles) - never glued to face
        if (currentFilter.isFullScreenEffect) {
            FilterRenderer.drawFullScreenBackgroundEffect(
                canvas = canvas,
                filter = currentFilter,
                width = viewW,
                height = viewH,
                animProgress = elapsed
            )
        }

        if (facesToDraw.isEmpty() || srcW <= 0 || srcH <= 0) {
            if (currentFilter.isFullScreenEffect) {
                postInvalidateOnAnimation()
            }
            return
        }

        val scale = maxOf(viewW / srcW.toFloat(), viewH / srcH.toFloat())
        val scaledWidth = srcW * scale
        val scaledHeight = srcH * scale
        val offsetX = (viewW - scaledWidth) / 2f
        val offsetY = (viewH - scaledHeight) / 2f

        val transform: (Float, Float) -> PointF = { x, y ->
            val mappedX = if (isFront) {
                // Mirror horizontally for front camera preview
                viewW - (x * scale + offsetX)
            } else {
                x * scale + offsetX
            }
            val mappedY = y * scale + offsetY
            PointF(mappedX, mappedY)
        }

        for (face in facesToDraw) {
            FilterRenderer.drawFaceFilter(
                canvas = canvas,
                face = face,
                filter = currentFilter,
                transform = transform,
                scaleMultiplier = scale,
                animProgress = elapsed
            )
        }

        // Live smooth 60fps animation
        postInvalidateOnAnimation()
    }
}
