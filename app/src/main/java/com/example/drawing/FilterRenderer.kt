package com.example.drawing

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.FilterType
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object FilterRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    fun drawFaceFilter(
        canvas: Canvas,
        face: Face,
        filter: FilterType,
        transform: (Float, Float) -> PointF,
        scaleMultiplier: Float = 1.0f,
        animProgress: Float = 0f
    ) {
        if (filter == FilterType.NONE) return

        val box = face.boundingBox

        // Extract key landmarks from ML Kit
        val leftEyeLm = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val rightEyeLm = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val noseLm = face.getLandmark(FaceLandmark.NOSE_BASE)?.position
        val mouthBottomLm = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position
        val mouthLeftLm = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
        val mouthRightLm = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position
        val leftCheekLm = face.getLandmark(FaceLandmark.LEFT_CHEEK)?.position
        val rightCheekLm = face.getLandmark(FaceLandmark.RIGHT_CHEEK)?.position

        // Map landmarks to canvas coordinates
        val tLeftEye = if (leftEyeLm != null) {
            transform(leftEyeLm.x, leftEyeLm.y)
        } else {
            transform(box.left + box.width() * 0.35f, box.top + box.height() * 0.38f)
        }

        val tRightEye = if (rightEyeLm != null) {
            transform(rightEyeLm.x, rightEyeLm.y)
        } else {
            transform(box.left + box.width() * 0.65f, box.top + box.height() * 0.38f)
        }

        // Determine canvas screen-left eye (smaller X) and screen-right eye (larger X)
        val (screenLeftEye, screenRightEye) = if (tLeftEye.x <= tRightEye.x) {
            tLeftEye to tRightEye
        } else {
            tRightEye to tLeftEye
        }

        val eyeDx = screenRightEye.x - screenLeftEye.x
        val eyeDy = screenRightEye.y - screenLeftEye.y
        val eyeDistance = sqrt(eyeDx * eyeDx + eyeDy * eyeDy).coerceAtLeast(30f)
        
        // Strict upright tilt clamp: [-35, 35] degrees to ensure hats/crowns NEVER invert or flip upside down
        val rawAngleDeg = Math.toDegrees(atan2(eyeDy.toDouble(), eyeDx.toDouble())).toFloat()
        val faceAngleDeg = rawAngleDeg.coerceIn(-35f, 35f)

        val midEyes = PointF(
            (screenLeftEye.x + screenRightEye.x) / 2f,
            (screenLeftEye.y + screenRightEye.y) / 2f
        )

        // Strict Landmark Alignments
        val transformedNose = if (noseLm != null) {
            transform(noseLm.x, noseLm.y)
        } else {
            PointF(midEyes.x, midEyes.y + eyeDistance * 0.52f)
        }

        val rawMouthBottom = if (mouthBottomLm != null) {
            transform(mouthBottomLm.x, mouthBottomLm.y)
        } else {
            PointF(midEyes.x, midEyes.y + eyeDistance * 1.12f)
        }

        val transformedMouthLeft = if (mouthLeftLm != null) {
            transform(mouthLeftLm.x, mouthLeftLm.y)
        } else {
            PointF(midEyes.x - eyeDistance * 0.38f, transformedNose.y + eyeDistance * 0.55f)
        }

        val transformedMouthRight = if (mouthRightLm != null) {
            transform(mouthRightLm.x, mouthRightLm.y)
        } else {
            PointF(midEyes.x + eyeDistance * 0.38f, transformedNose.y + eyeDistance * 0.55f)
        }

        val (screenLeftMouth, screenRightMouth) = if (transformedMouthLeft.x <= transformedMouthRight.x) {
            transformedMouthLeft to transformedMouthRight
        } else {
            transformedMouthRight to transformedMouthLeft
        }

        // True mouth center strictly located between left and right corners and nose base (NEVER on chin)
        val mouthCenterY = ((screenLeftMouth.y + screenRightMouth.y) / 2f).coerceAtMost(rawMouthBottom.y - 4f)
        val mouthCenter = PointF(
            (screenLeftMouth.x + screenRightMouth.x) / 2f,
            mouthCenterY
        )

        val transformedLeftCheek = if (leftCheekLm != null) {
            transform(leftCheekLm.x, leftCheekLm.y)
        } else {
            PointF(screenLeftEye.x - eyeDistance * 0.20f, transformedNose.y + eyeDistance * 0.08f)
        }

        val transformedRightCheek = if (rightCheekLm != null) {
            transform(rightCheekLm.x, rightCheekLm.y)
        } else {
            PointF(screenRightEye.x + eyeDistance * 0.20f, transformedNose.y + eyeDistance * 0.08f)
        }

        val (screenLeftCheek, screenRightCheek) = if (transformedLeftCheek.x <= transformedRightCheek.x) {
            transformedLeftCheek to transformedRightCheek
        } else {
            transformedRightCheek to transformedLeftCheek
        }

        // Head Top strictly upright above forehead
        val foreheadY = midEyes.y - eyeDistance * 0.95f

        when (filter) {
            FilterType.ASTRONAUT -> drawAstronautFilter(
                canvas, midEyes, faceAngleDeg, eyeDistance, animProgress
            )
            FilterType.UNICORN -> drawUnicornFilter(
                canvas, midEyes, foreheadY, faceAngleDeg, eyeDistance, animProgress
            )
            FilterType.PANDA -> drawPandaFilter(
                canvas, midEyes, foreheadY, screenLeftEye, screenRightEye, transformedNose,
                screenLeftMouth, faceAngleDeg, eyeDistance
            )
            FilterType.ROBOT -> drawRobotFilter(
                canvas, midEyes, foreheadY, screenLeftEye, screenRightEye, faceAngleDeg, eyeDistance, animProgress
            )
            FilterType.WIZARD -> drawWizardFilter(
                canvas, midEyes, foreheadY, faceAngleDeg, eyeDistance, animProgress
            )
            FilterType.FLOWER_FAIRY -> drawFlowerFairyFilter(
                canvas, midEyes, foreheadY, screenLeftCheek, screenRightCheek, faceAngleDeg, eyeDistance, animProgress
            )
            FilterType.PRINCESS -> drawPrincessFilter(
                canvas, midEyes, foreheadY, screenLeftCheek, screenRightCheek, mouthCenter,
                screenLeftMouth, screenRightMouth, faceAngleDeg, eyeDistance
            )
            FilterType.PUPPY -> drawPuppyFilter(
                canvas, midEyes, foreheadY, transformedNose, mouthCenter, rawMouthBottom, faceAngleDeg, eyeDistance
            )
            FilterType.FOOD_PARTY -> drawFoodPartyFilter(
                canvas, midEyes, faceAngleDeg, eyeDistance, animProgress
            )
            FilterType.RAIN_CLOUD -> drawRainCloudFilter(
                canvas, midEyes, foreheadY, faceAngleDeg, eyeDistance, animProgress
            )
            FilterType.SUNGLASSES -> drawCoolSunglassesFilter(
                canvas, midEyes, screenLeftEye, screenRightEye, faceAngleDeg, eyeDistance
            )
            FilterType.GLAM -> drawKidsGlamFilter(
                canvas, midEyes, screenLeftCheek, screenRightCheek,
                mouthCenter, screenLeftMouth, screenRightMouth,
                transformedNose, faceAngleDeg, eyeDistance
            )
            FilterType.CROWN -> drawRoyalCrownFilter(
                canvas, midEyes, foreheadY, faceAngleDeg, eyeDistance
            )
            FilterType.BUNNY -> drawFluffyBunnyFilter(
                canvas, midEyes, foreheadY, transformedNose, faceAngleDeg, eyeDistance
            )
            FilterType.PARTY_HAT -> drawPartyHatFilter(
                canvas, midEyes, foreheadY, faceAngleDeg, eyeDistance
            )
            FilterType.SUPERHERO -> drawSuperheroMaskFilter(
                canvas, midEyes, screenLeftEye, screenRightEye, faceAngleDeg, eyeDistance
            )
            FilterType.TIGER -> drawTigerFilter(
                canvas, midEyes, foreheadY, transformedNose, screenLeftCheek, screenRightCheek, faceAngleDeg, eyeDistance
            )
            FilterType.ALIEN -> drawAlienFilter(
                canvas, midEyes, foreheadY, screenLeftEye, screenRightEye, faceAngleDeg, eyeDistance
            )
            FilterType.CLOWN -> drawClownFilter(
                canvas, midEyes, foreheadY, screenLeftEye, screenRightEye, transformedNose,
                mouthCenter, screenLeftMouth, screenRightMouth, faceAngleDeg, eyeDistance
            )
            FilterType.KITTY -> drawKittyFilter(
                canvas, midEyes, foreheadY, transformedNose, screenLeftCheek, screenRightCheek, faceAngleDeg, eyeDistance
            )
            FilterType.STAR_HEART_SHADES -> drawStarHeartShadesFilter(
                canvas, midEyes, screenLeftEye, screenRightEye, faceAngleDeg, eyeDistance
            )
            FilterType.DISGUISE -> drawDisguiseFilter(
                canvas, midEyes, screenLeftEye, screenRightEye, transformedNose,
                mouthCenter, faceAngleDeg, eyeDistance
            )
            FilterType.TWINKLE_STARS, FilterType.BUBBLES, FilterType.NONE -> {
                // Background effects render independently in drawFullScreenBackgroundEffect
            }
        }
    }

    // ==========================================
    // 1. 🚀 SPACE ASTRONAUT HELMET & PLANETS
    // ==========================================
    private fun drawAstronautFilter(
        canvas: Canvas,
        midEyes: PointF,
        angle: Float,
        eyeDist: Float,
        anim: Float
    ) {
        canvas.save()
        val helmetCenterY = midEyes.y + eyeDist * 0.12f
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val helmetW = eyeDist * 2.8f
        val helmetH = eyeDist * 2.9f
        val helmetRect = RectF(
            midEyes.x - helmetW / 2f,
            helmetCenterY - helmetH / 2f,
            midEyes.x + helmetW / 2f,
            helmetCenterY + helmetH / 2f
        )

        // Outer Space Helmet Ring
        strokePaint.color = Color.rgb(226, 232, 240)
        strokePaint.strokeWidth = eyeDist * 0.26f
        canvas.drawRoundRect(helmetRect, helmetW * 0.48f, helmetH * 0.48f, strokePaint)

        // Neon Cyan Outer Gasket Trim
        strokePaint.color = Color.rgb(56, 189, 248)
        strokePaint.strokeWidth = 5f
        canvas.drawRoundRect(helmetRect, helmetW * 0.48f, helmetH * 0.48f, strokePaint)

        // Comms Mic on side
        fillPaint.color = Color.rgb(234, 179, 8)
        canvas.drawCircle(helmetRect.left + eyeDist * 0.15f, helmetCenterY + eyeDist * 0.35f, eyeDist * 0.15f, fillPaint)
        strokePaint.color = Color.rgb(71, 85, 105)
        strokePaint.strokeWidth = 6f
        val micArm = Path().apply {
            moveTo(helmetRect.left + eyeDist * 0.15f, helmetCenterY + eyeDist * 0.35f)
            quadTo(helmetRect.left + eyeDist * 0.4f, helmetCenterY + eyeDist * 0.65f, midEyes.x - eyeDist * 0.4f, helmetCenterY + eyeDist * 0.62f)
        }
        canvas.drawPath(micArm, strokePaint)
        fillPaint.color = Color.rgb(244, 63, 94)
        canvas.drawCircle(midEyes.x - eyeDist * 0.4f, helmetCenterY + eyeDist * 0.62f, eyeDist * 0.08f, fillPaint)

        // Visor Glare Arc
        val visorGlintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(160, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = eyeDist * 0.09f
            strokeCap = Paint.Cap.ROUND
        }
        val glintPath = Path().apply {
            moveTo(helmetRect.left + eyeDist * 0.35f, helmetRect.top + eyeDist * 0.6f)
            quadTo(helmetRect.left + eyeDist * 0.5f, helmetRect.top + eyeDist * 0.35f, helmetRect.left + eyeDist * 0.9f, helmetRect.top + eyeDist * 0.25f)
        }
        canvas.drawPath(glintPath, visorGlintPaint)

        // Orbiting Mini Planets
        val planet1Angle = anim * 2f
        val p1Dist = eyeDist * 1.65f
        val p1X = midEyes.x + cos(planet1Angle) * p1Dist
        val p1Y = helmetCenterY - eyeDist * 0.8f + sin(planet1Angle) * eyeDist * 0.35f

        // Saturn
        fillPaint.color = Color.rgb(251, 191, 36)
        canvas.drawCircle(p1X, p1Y, eyeDist * 0.22f, fillPaint)
        strokePaint.color = Color.rgb(244, 114, 182)
        strokePaint.strokeWidth = 4f
        val saturnRing = RectF(p1X - eyeDist * 0.38f, p1Y - eyeDist * 0.1f, p1X + eyeDist * 0.38f, p1Y + eyeDist * 0.1f)
        canvas.drawOval(saturnRing, strokePaint)

        // Earth
        val planet2Angle = anim * 2f + Math.PI.toFloat()
        val p2X = midEyes.x + cos(planet2Angle) * (p1Dist * 1.05f)
        val p2Y = helmetCenterY - eyeDist * 0.8f + sin(planet2Angle) * eyeDist * 0.35f
        fillPaint.color = Color.rgb(56, 189, 248)
        canvas.drawCircle(p2X, p2Y, eyeDist * 0.18f, fillPaint)
        fillPaint.color = Color.rgb(34, 197, 94)
        canvas.drawCircle(p2X - 2f, p2Y - 2f, eyeDist * 0.08f, fillPaint)

        drawSparkleStar(canvas, p1X + eyeDist * 0.25f, p1Y - eyeDist * 0.2f, eyeDist * 0.15f, Color.WHITE)

        canvas.restore()
    }

    // ==========================================
    // 2. 🦄 MAGICAL UNICORN HORN & MANE
    // ==========================================
    private fun drawUnicornFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        angle: Float,
        eyeDist: Float,
        anim: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val hornBaseY = foreheadY - eyeDist * 0.15f
        val hornW = eyeDist * 0.50f
        val hornH = eyeDist * 1.95f
        val tipX = midEyes.x
        val tipY = hornBaseY - hornH

        // Rainbow Gradient Horn
        val hornShader = LinearGradient(
            tipX, tipY, tipX, hornBaseY,
            intArrayOf(
                Color.rgb(254, 240, 138),
                Color.rgb(244, 114, 182),
                Color.rgb(192, 132, 252),
                Color.rgb(56, 189, 248)
            ),
            floatArrayOf(0f, 0.35f, 0.7f, 1f),
            Shader.TileMode.CLAMP
        )
        fillPaint.shader = hornShader
        val hornPath = Path().apply {
            moveTo(midEyes.x - hornW / 2f, hornBaseY)
            lineTo(tipX, tipY)
            lineTo(midEyes.x + hornW / 2f, hornBaseY)
            close()
        }
        canvas.drawPath(hornPath, fillPaint)
        fillPaint.shader = null

        // Spiral Ridge Rings
        strokePaint.color = Color.argb(200, 255, 255, 255)
        strokePaint.strokeWidth = 4f
        for (i in 1..4) {
            val ratio = i / 5f
            val y = hornBaseY - hornH * ratio
            val w = hornW * (1f - ratio * 0.8f)
            canvas.drawLine(midEyes.x - w / 2f, y + 4f, midEyes.x + w / 2f, y - 4f, strokePaint)
        }

        // Fluffy Mane Waves
        val maneColors = listOf(Color.rgb(244, 114, 182), Color.rgb(192, 132, 252), Color.rgb(56, 189, 248))
        for ((idx, col) in maneColors.withIndex()) {
            fillPaint.color = col
            val offset = (idx - 1) * eyeDist * 0.30f
            val wavePath = Path().apply {
                moveTo(midEyes.x + offset - eyeDist * 0.2f, hornBaseY + eyeDist * 0.1f)
                cubicTo(
                    midEyes.x + offset + eyeDist * 0.3f, hornBaseY - eyeDist * 0.2f,
                    midEyes.x + offset + eyeDist * 0.5f, hornBaseY + eyeDist * 0.4f,
                    midEyes.x + offset + eyeDist * 0.7f, hornBaseY + eyeDist * 0.75f
                )
                cubicTo(
                    midEyes.x + offset + eyeDist * 0.4f, hornBaseY + eyeDist * 0.55f,
                    midEyes.x + offset, hornBaseY + eyeDist * 0.3f,
                    midEyes.x + offset - eyeDist * 0.2f, hornBaseY + eyeDist * 0.1f
                )
                close()
            }
            canvas.drawPath(wavePath, fillPaint)
        }

        val starSize = eyeDist * 0.30f * (0.85f + 0.25f * sin((anim * 6f).toDouble()).toFloat())
        drawSparkleStar(canvas, tipX, tipY, starSize, Color.WHITE)

        canvas.restore()
    }

    // ==========================================
    // 3. 🐼 CUTE PANDA
    // ==========================================
    private fun drawPandaFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        leftEye: PointF,
        rightEye: PointF,
        nose: PointF,
        leftMouth: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        // Panda Ears strictly on top of head
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val earBaseY = foreheadY - eyeDist * 0.35f
        val earRadius = eyeDist * 0.45f
        val earSpacing = eyeDist * 0.90f

        fillPaint.color = Color.rgb(30, 41, 59)
        canvas.drawCircle(midEyes.x - earSpacing, earBaseY, earRadius, fillPaint)
        canvas.drawCircle(midEyes.x + earSpacing, earBaseY, earRadius, fillPaint)

        fillPaint.color = Color.rgb(71, 85, 105)
        canvas.drawCircle(midEyes.x - earSpacing, earBaseY, earRadius * 0.55f, fillPaint)
        canvas.drawCircle(midEyes.x + earSpacing, earBaseY, earRadius * 0.55f, fillPaint)
        canvas.restore()

        // Eye Patches centered strictly on eyes
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val patchW = eyeDist * 0.65f
        val patchH = eyeDist * 0.50f

        val drawEyePatch: (PointF, Boolean) -> Unit = { eyePt, isLeft ->
            canvas.save()
            val patchAngle = if (isLeft) -16f else 16f
            canvas.rotate(patchAngle, eyePt.x, eyePt.y)
            val pRect = RectF(eyePt.x - patchW / 2f, eyePt.y - patchH / 2f, eyePt.x + patchW / 2f, eyePt.y + patchH / 2f)

            fillPaint.color = Color.argb(220, 30, 41, 59)
            canvas.drawOval(pRect, fillPaint)

            fillPaint.color = Color.WHITE
            canvas.drawCircle(eyePt.x - patchW * 0.18f, eyePt.y - patchH * 0.18f, eyeDist * 0.09f, fillPaint)
            canvas.drawCircle(eyePt.x + patchW * 0.12f, eyePt.y + patchH * 0.12f, eyeDist * 0.045f, fillPaint)
            canvas.restore()
        }

        drawEyePatch(leftEye, true)
        drawEyePatch(rightEye, false)

        // Panda Nose centered on nose tip
        val noseRadius = eyeDist * 0.20f
        fillPaint.color = Color.rgb(30, 41, 59)
        val noseRect = RectF(nose.x - noseRadius * 1.2f, nose.y - noseRadius * 0.8f, nose.x + noseRadius * 1.2f, nose.y + noseRadius * 0.8f)
        canvas.drawRoundRect(noseRect, noseRadius, noseRadius, fillPaint)
        fillPaint.color = Color.WHITE
        canvas.drawCircle(nose.x - noseRadius * 0.35f, nose.y - noseRadius * 0.25f, noseRadius * 0.28f, fillPaint)

        // Bamboo Stick at mouth corner
        val bambooPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 197, 94)
            style = Paint.Style.STROKE
            strokeWidth = eyeDist * 0.12f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(leftMouth.x - eyeDist * 0.05f, leftMouth.y + eyeDist * 0.05f, leftMouth.x - eyeDist * 0.70f, leftMouth.y + eyeDist * 0.50f, bambooPaint)

        canvas.restore()
    }

    // ==========================================
    // 4. 🤖 FUNKY ROBOT
    // ==========================================
    private fun drawRobotFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        leftEye: PointF,
        rightEye: PointF,
        angle: Float,
        eyeDist: Float,
        anim: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        // Antenna strictly upright on head
        val antBaseY = foreheadY - eyeDist * 0.25f
        val antH = eyeDist * 1.4f
        strokePaint.color = Color.rgb(148, 163, 184)
        strokePaint.strokeWidth = eyeDist * 0.1f
        canvas.drawLine(midEyes.x, antBaseY, midEyes.x, antBaseY - antH, strokePaint)

        val lightBlink = (anim * 4f).toInt() % 3
        val lightColor = when (lightBlink) {
            0 -> Color.rgb(239, 68, 68)
            1 -> Color.rgb(34, 197, 94)
            else -> Color.rgb(59, 130, 246)
        }
        fillPaint.color = lightColor
        canvas.drawCircle(midEyes.x, antBaseY - antH, eyeDist * 0.24f, fillPaint)
        fillPaint.color = Color.WHITE
        canvas.drawCircle(midEyes.x - 3f, antBaseY - antH - 3f, eyeDist * 0.08f, fillPaint)

        // Cyber Visor strictly centered on eyes
        val visorW = eyeDist * 2.35f
        val visorH = eyeDist * 0.80f
        val visorRect = RectF(midEyes.x - visorW / 2f, midEyes.y - visorH / 2f, midEyes.x + visorW / 2f, midEyes.y + visorH / 2f)

        val cyberShader = LinearGradient(
            visorRect.left, visorRect.top, visorRect.right, visorRect.bottom,
            intArrayOf(Color.argb(190, 6, 182, 212), Color.argb(190, 59, 130, 246)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        fillPaint.shader = cyberShader
        canvas.drawRoundRect(visorRect, 14f, 14f, fillPaint)
        fillPaint.shader = null

        strokePaint.color = Color.rgb(34, 211, 238)
        strokePaint.strokeWidth = 5f
        canvas.drawRoundRect(visorRect, 14f, 14f, strokePaint)

        fillPaint.color = Color.rgb(250, 204, 21)
        canvas.drawCircle(leftEye.x, leftEye.y, 6f, fillPaint)
        canvas.drawCircle(rightEye.x, rightEye.y, 6f, fillPaint)

        canvas.restore()
    }

    // ==========================================
    // 5. 🧙 MAGIC WIZARD / WITCH
    // ==========================================
    private fun drawWizardFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        angle: Float,
        eyeDist: Float,
        anim: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val hatBaseY = foreheadY - eyeDist * 0.20f
        val hatW = eyeDist * 2.45f
        val hatH = eyeDist * 2.5f
        val left = midEyes.x - hatW / 2f
        val right = midEyes.x + hatW / 2f
        val tipX = midEyes.x + eyeDist * 0.35f
        val tipY = hatBaseY - hatH

        val brimRect = RectF(left, hatBaseY - eyeDist * 0.20f, right, hatBaseY + eyeDist * 0.20f)
        fillPaint.color = Color.rgb(30, 27, 75)
        canvas.drawOval(brimRect, fillPaint)
        strokePaint.color = Color.rgb(234, 179, 8)
        strokePaint.strokeWidth = 4f
        canvas.drawOval(brimRect, strokePaint)

        val conePath = Path().apply {
            moveTo(left + eyeDist * 0.45f, hatBaseY)
            cubicTo(
                left + eyeDist * 0.5f, hatBaseY - hatH * 0.5f,
                tipX - eyeDist * 0.2f, tipY + eyeDist * 0.6f,
                tipX, tipY
            )
            cubicTo(
                tipX + eyeDist * 0.1f, tipY + eyeDist * 0.8f,
                right - eyeDist * 0.45f, hatBaseY - hatH * 0.4f,
                right - eyeDist * 0.45f, hatBaseY
            )
            close()
        }
        fillPaint.color = Color.rgb(49, 46, 129)
        canvas.drawPath(conePath, fillPaint)

        // Moon Crest
        fillPaint.color = Color.rgb(253, 224, 71)
        val moonCenter = PointF(midEyes.x - eyeDist * 0.1f, hatBaseY - hatH * 0.45f)
        val moonRadius = eyeDist * 0.24f
        val moonPath = Path().apply {
            moveTo(moonCenter.x, moonCenter.y - moonRadius)
            cubicTo(
                moonCenter.x + moonRadius * 1.1f, moonCenter.y - moonRadius * 0.5f,
                moonCenter.x + moonRadius * 1.1f, moonCenter.y + moonRadius * 0.5f,
                moonCenter.x, moonCenter.y + moonRadius
            )
            cubicTo(
                moonCenter.x + moonRadius * 0.4f, moonCenter.y + moonRadius * 0.5f,
                moonCenter.x + moonRadius * 0.4f, moonCenter.y - moonRadius * 0.5f,
                moonCenter.x, moonCenter.y - moonRadius
            )
            close()
        }
        canvas.drawPath(moonPath, fillPaint)

        val wandOrbAngle = anim * 3f
        val wandX = right + cos(wandOrbAngle) * eyeDist * 0.35f
        val wandY = hatBaseY - eyeDist * 0.3f + sin(wandOrbAngle) * eyeDist * 0.35f
        drawSparkleStar(canvas, wandX, wandY, eyeDist * 0.28f, Color.rgb(253, 224, 71))

        canvas.restore()
    }

    // ==========================================
    // 6. 🌸 FLOWER GARDEN FAIRY
    // ==========================================
    private fun drawFlowerFairyFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        leftCheek: PointF,
        rightCheek: PointF,
        angle: Float,
        eyeDist: Float,
        anim: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val crownY = foreheadY - eyeDist * 0.15f
        val flowerColors = listOf(
            Color.rgb(244, 63, 94),
            Color.rgb(250, 204, 21),
            Color.rgb(236, 72, 153),
            Color.rgb(168, 85, 247),
            Color.rgb(6, 182, 212)
        )

        strokePaint.color = Color.rgb(34, 197, 94)
        strokePaint.strokeWidth = 6f
        val archRect = RectF(midEyes.x - eyeDist * 1.2f, crownY - eyeDist * 0.22f, midEyes.x + eyeDist * 1.2f, crownY + eyeDist * 0.22f)
        canvas.drawArc(archRect, 180f, 180f, false, strokePaint)

        val numFlowers = 5
        val spacing = eyeDist * 0.50f
        for (i in 0 until numFlowers) {
            val fx = midEyes.x - (numFlowers - 1) * spacing / 2f + i * spacing
            val fy = crownY - eyeDist * 0.12f * sin((i.toFloat() / (numFlowers - 1)) * Math.PI).toFloat()

            val petalRadius = eyeDist * 0.13f
            fillPaint.color = flowerColors[i % flowerColors.size]
            for (p in 0..4) {
                val pAngle = p * (2 * Math.PI / 5)
                val px = fx + (cos(pAngle) * petalRadius * 0.9f).toFloat()
                val py = fy + (sin(pAngle) * petalRadius * 0.9f).toFloat()
                canvas.drawCircle(px, py, petalRadius * 0.75f, fillPaint)
            }
            fillPaint.color = Color.rgb(254, 240, 138)
            canvas.drawCircle(fx, fy, petalRadius * 0.6f, fillPaint)
        }

        canvas.restore()

        // Petals strictly around cheeks
        for (i in 0..3) {
            val petalX = if (i % 2 == 0) leftCheek.x - eyeDist * (0.25f + i * 0.08f) else rightCheek.x + eyeDist * (0.25f + i * 0.08f)
            val petalY = leftCheek.y + eyeDist * 0.15f * sin((anim * 3f + i).toDouble()).toFloat()
            fillPaint.color = Color.argb(190, 244, 114, 182)
            canvas.drawOval(RectF(petalX - 10f, petalY - 5f, petalX + 10f, petalY + 5f), fillPaint)
        }
    }

    // ==========================================
    // 7. 👑 DIAMOND PRINCESS TIARA
    // ==========================================
    private fun drawPrincessFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        leftCheek: PointF,
        rightCheek: PointF,
        mouthCenter: PointF,
        leftMouth: PointF,
        rightMouth: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val tiaraY = foreheadY - eyeDist * 0.20f
        val tiaraW = eyeDist * 2.05f
        val tiaraH = eyeDist * 1.10f
        val left = midEyes.x - tiaraW / 2f
        val right = midEyes.x + tiaraW / 2f

        strokePaint.color = Color.rgb(226, 232, 240)
        strokePaint.strokeWidth = 6f
        val tiaraPath = Path().apply {
            moveTo(left, tiaraY)
            quadTo(midEyes.x, tiaraY - tiaraH * 1.15f, right, tiaraY)
        }
        canvas.drawPath(tiaraPath, strokePaint)

        fillPaint.color = Color.rgb(236, 72, 153)
        val gemPath = Path().apply {
            moveTo(midEyes.x, tiaraY - tiaraH)
            lineTo(midEyes.x + eyeDist * 0.16f, tiaraY - tiaraH * 0.6f)
            lineTo(midEyes.x, tiaraY - tiaraH * 0.2f)
            lineTo(midEyes.x - eyeDist * 0.16f, tiaraY - tiaraH * 0.6f)
            close()
        }
        canvas.drawPath(gemPath, fillPaint)
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 3f
        canvas.drawPath(gemPath, strokePaint)

        drawSparkleStar(canvas, midEyes.x, tiaraY - tiaraH * 1.05f, eyeDist * 0.24f, Color.WHITE)
        canvas.restore()

        // Blush centered strictly on cheeks
        val blushRadius = eyeDist * 0.40f
        val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                leftCheek.x, leftCheek.y, blushRadius,
                intArrayOf(Color.argb(130, 244, 114, 182), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(leftCheek.x, leftCheek.y, blushRadius, blushPaint)
        canvas.drawCircle(rightCheek.x, rightCheek.y, blushRadius, blushPaint)

        // Gloss on lips
        drawLipstick(canvas, mouthCenter, leftMouth, rightMouth, eyeDist, angle, Color.argb(160, 244, 63, 94))
    }

    // ==========================================
    // 8. 🐶 HAPPY PUPPY
    // ==========================================
    private fun drawPuppyFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        nose: PointF,
        mouthCenter: PointF,
        mouthBottom: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        // Ears upright on top of head
        val earBaseY = foreheadY - eyeDist * 0.30f
        val earW = eyeDist * 0.72f
        val earH = eyeDist * 1.70f
        val earSpacing = eyeDist * 1.0f

        fillPaint.color = Color.rgb(180, 83, 9)

        val leftEar = Path().apply {
            moveTo(midEyes.x - earSpacing, earBaseY)
            cubicTo(
                midEyes.x - earSpacing - earW, earBaseY + earH * 0.3f,
                midEyes.x - earSpacing - earW * 0.8f, earBaseY + earH,
                midEyes.x - earSpacing + earW * 0.1f, earBaseY + earH * 0.9f
            )
            cubicTo(
                midEyes.x - earSpacing + earW * 0.4f, earBaseY + earH * 0.4f,
                midEyes.x - earSpacing + earW * 0.2f, earBaseY,
                midEyes.x - earSpacing, earBaseY
            )
            close()
        }
        canvas.drawPath(leftEar, fillPaint)

        val rightEar = Path().apply {
            moveTo(midEyes.x + earSpacing, earBaseY)
            cubicTo(
                midEyes.x + earSpacing + earW, earBaseY + earH * 0.3f,
                midEyes.x + earSpacing + earW * 0.8f, earBaseY + earH,
                midEyes.x + earSpacing - earW * 0.1f, earBaseY + earH * 0.9f
            )
            cubicTo(
                midEyes.x + earSpacing - earW * 0.4f, earBaseY + earH * 0.4f,
                midEyes.x + earSpacing - earW * 0.2f, earBaseY,
                midEyes.x + earSpacing, earBaseY
            )
            close()
        }
        canvas.drawPath(rightEar, fillPaint)

        // Black Puppy Nose on nose tip
        val noseW = eyeDist * 0.42f
        val noseH = eyeDist * 0.30f
        val noseRect = RectF(nose.x - noseW / 2f, nose.y - noseH / 2f, nose.x + noseW / 2f, nose.y + noseH / 2f)
        fillPaint.color = Color.rgb(24, 24, 27)
        canvas.drawRoundRect(noseRect, 16f, 16f, fillPaint)
        fillPaint.color = Color.WHITE
        canvas.drawCircle(nose.x - noseW * 0.25f, nose.y - noseH * 0.2f, eyeDist * 0.06f, fillPaint)

        // Tongue below lower lip extending downward
        val tongueW = eyeDist * 0.40f
        val tongueH = eyeDist * 0.55f
        val tongueTop = mouthCenter.y + eyeDist * 0.08f
        val tongueRect = RectF(mouthCenter.x - tongueW / 2f, tongueTop, mouthCenter.x + tongueW / 2f, tongueTop + tongueH)
        fillPaint.color = Color.rgb(244, 114, 182)
        canvas.drawRoundRect(tongueRect, tongueW / 2f, tongueW / 2f, fillPaint)

        strokePaint.color = Color.rgb(225, 29, 72)
        strokePaint.strokeWidth = 3.5f
        canvas.drawLine(mouthCenter.x, tongueTop + 4f, mouthCenter.x, tongueTop + tongueH * 0.7f, strokePaint)

        canvas.restore()
    }

    // ==========================================
    // 9. 🍕 YUMMY FOOD FAN
    // ==========================================
    private fun drawFoodPartyFilter(
        canvas: Canvas,
        midEyes: PointF,
        angle: Float,
        eyeDist: Float,
        anim: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val foods = listOf("DONUT", "PIZZA", "ICECREAM", "CANDY")
        for ((idx, food) in foods.withIndex()) {
            val fAngle = anim * 2.2f + idx * (2 * Math.PI / foods.size)
            val orbitRadius = eyeDist * 1.50f
            val fx = midEyes.x + (cos(fAngle) * orbitRadius).toFloat()
            val fy = (midEyes.y - eyeDist * 0.6f) + (sin(fAngle) * orbitRadius * 0.45f).toFloat()

            when (food) {
                "DONUT" -> {
                    val dRadius = eyeDist * 0.26f
                    fillPaint.color = Color.rgb(245, 158, 11)
                    canvas.drawCircle(fx, fy, dRadius, fillPaint)
                    fillPaint.color = Color.rgb(244, 114, 182)
                    canvas.drawCircle(fx, fy, dRadius * 0.75f, fillPaint)
                    fillPaint.color = Color.rgb(30, 41, 59)
                    canvas.drawCircle(fx, fy, dRadius * 0.28f, fillPaint)
                }
                "PIZZA" -> {
                    val pSize = eyeDist * 0.32f
                    val pPath = Path().apply {
                        moveTo(fx, fy - pSize * 0.6f)
                        lineTo(fx + pSize * 0.5f, fy + pSize * 0.6f)
                        lineTo(fx - pSize * 0.5f, fy + pSize * 0.6f)
                        close()
                    }
                    fillPaint.color = Color.rgb(250, 204, 21)
                    canvas.drawPath(pPath, fillPaint)
                    fillPaint.color = Color.rgb(239, 68, 68)
                    canvas.drawCircle(fx, fy + 4f, 5f, fillPaint)
                }
                "ICECREAM" -> {
                    val cSize = eyeDist * 0.28f
                    val conePath = Path().apply {
                        moveTo(fx - cSize * 0.4f, fy)
                        lineTo(fx + cSize * 0.4f, fy)
                        lineTo(fx, fy + cSize * 0.7f)
                        close()
                    }
                    fillPaint.color = Color.rgb(217, 119, 6)
                    canvas.drawPath(conePath, fillPaint)
                    fillPaint.color = Color.rgb(56, 189, 248)
                    canvas.drawCircle(fx, fy - 6f, cSize * 0.4f, fillPaint)
                }
                "CANDY" -> {
                    val lRadius = eyeDist * 0.24f
                    fillPaint.color = Color.rgb(236, 72, 153)
                    canvas.drawCircle(fx, fy, lRadius, fillPaint)
                    strokePaint.color = Color.WHITE
                    strokePaint.strokeWidth = 3f
                    canvas.drawCircle(fx, fy, lRadius * 0.55f, strokePaint)
                }
            }
        }

        canvas.restore()
    }

    // ==========================================
    // 10. 🌧️ FUNNY RAIN CLOUD
    // ==========================================
    private fun drawRainCloudFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        angle: Float,
        eyeDist: Float,
        anim: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val cloudBaseY = foreheadY - eyeDist * 0.45f
        val cloudW = eyeDist * 2.1f

        fillPaint.color = Color.rgb(203, 213, 225)
        canvas.drawCircle(midEyes.x - cloudW * 0.28f, cloudBaseY, eyeDist * 0.42f, fillPaint)
        canvas.drawCircle(midEyes.x + cloudW * 0.28f, cloudBaseY, eyeDist * 0.42f, fillPaint)
        canvas.drawCircle(midEyes.x, cloudBaseY - eyeDist * 0.20f, eyeDist * 0.55f, fillPaint)

        fillPaint.color = Color.rgb(15, 23, 42)
        canvas.drawCircle(midEyes.x - eyeDist * 0.20f, cloudBaseY - eyeDist * 0.08f, 5f, fillPaint)
        canvas.drawCircle(midEyes.x + eyeDist * 0.20f, cloudBaseY - eyeDist * 0.08f, 5f, fillPaint)

        val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(56, 189, 248)
            style = Paint.Style.STROKE
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
        }

        for (i in 0..4) {
            val dx = midEyes.x - eyeDist * 0.75f + i * (eyeDist * 0.38f)
            val dropProgress = ((anim * 3f + i * 0.25f) % 1f)
            val dyStart = cloudBaseY + eyeDist * 0.35f + dropProgress * eyeDist * 0.75f
            canvas.drawLine(dx, dyStart, dx, dyStart + eyeDist * 0.18f, dropPaint)
        }

        drawSparkleStar(canvas, midEyes.x + cloudW * 0.42f, cloudBaseY + eyeDist * 0.32f, eyeDist * 0.20f, Color.rgb(250, 204, 21))

        canvas.restore()
    }

    // ==========================================
    // 11. 🕶️ COOL SUNGLASSES
    // ==========================================
    private fun drawCoolSunglassesFilter(
        canvas: Canvas,
        midEyes: PointF,
        leftEye: PointF,
        rightEye: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val lensRadiusW = eyeDist * 0.56f
        val lensRadiusH = eyeDist * 0.45f

        val bridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 24, 27)
            style = Paint.Style.STROKE
            strokeWidth = eyeDist * 0.12f
            strokeCap = Paint.Cap.ROUND
        }
        val bridgeTop = midEyes.y - lensRadiusH * 0.22f
        canvas.drawLine(leftEye.x + lensRadiusW * 0.6f, bridgeTop, rightEye.x - lensRadiusW * 0.6f, bridgeTop, bridgePaint)

        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 24, 27)
            style = Paint.Style.FILL
        }

        val frameThickness = eyeDist * 0.10f
        val leftFrameRect = RectF(leftEye.x - lensRadiusW - frameThickness, leftEye.y - lensRadiusH - frameThickness, leftEye.x + lensRadiusW + frameThickness, leftEye.y + lensRadiusH + frameThickness)
        val rightFrameRect = RectF(rightEye.x - lensRadiusW - frameThickness, rightEye.y - lensRadiusH - frameThickness, rightEye.x + lensRadiusW + frameThickness, rightEye.y + lensRadiusH + frameThickness)

        canvas.drawRoundRect(leftFrameRect, 20f, 20f, framePaint)
        canvas.drawRoundRect(rightFrameRect, 20f, 20f, framePaint)

        val gradientShader = LinearGradient(
            leftEye.x, leftEye.y - lensRadiusH,
            leftEye.x, leftEye.y + lensRadiusH,
            intArrayOf(Color.rgb(99, 102, 241), Color.rgb(236, 72, 153), Color.rgb(251, 146, 60)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        fillPaint.shader = gradientShader
        val leftLensRect = RectF(leftEye.x - lensRadiusW, leftEye.y - lensRadiusH, leftEye.x + lensRadiusW, leftEye.y + lensRadiusH)
        val rightLensRect = RectF(rightEye.x - lensRadiusW, rightEye.y - lensRadiusH, rightEye.x + lensRadiusW, rightEye.y + lensRadiusH)
        canvas.drawRoundRect(leftLensRect, 14f, 14f, fillPaint)
        canvas.drawRoundRect(rightLensRect, 14f, 14f, fillPaint)
        fillPaint.shader = null

        val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(leftLensRect.left + lensRadiusW * 0.35f, leftLensRect.top + lensRadiusH * 0.25f, leftLensRect.left + lensRadiusW * 0.75f, leftLensRect.top + lensRadiusH * 0.65f, glintPaint)
        canvas.drawLine(rightLensRect.left + lensRadiusW * 0.35f, rightLensRect.top + lensRadiusH * 0.25f, rightLensRect.left + lensRadiusW * 0.75f, rightLensRect.top + lensRadiusH * 0.65f, glintPaint)

        canvas.restore()
    }

    // ==========================================
    // 12. 💄 KIDS GLAM
    // ==========================================
    private fun drawKidsGlamFilter(
        canvas: Canvas,
        midEyes: PointF,
        leftCheek: PointF,
        rightCheek: PointF,
        mouthCenter: PointF,
        leftMouth: PointF,
        rightMouth: PointF,
        nose: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        val blushRadius = eyeDist * 0.50f
        val leftBlushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                leftCheek.x, leftCheek.y, blushRadius,
                intArrayOf(Color.argb(160, 244, 63, 94), Color.argb(70, 251, 113, 133), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(leftCheek.x, leftCheek.y, blushRadius, leftBlushPaint)
        canvas.drawCircle(rightCheek.x, rightCheek.y, blushRadius, leftBlushPaint)

        drawSparkleStar(canvas, leftCheek.x - eyeDist * 0.20f, leftCheek.y - eyeDist * 0.10f, eyeDist * 0.15f, Color.rgb(253, 224, 71))
        drawSparkleStar(canvas, rightCheek.x + eyeDist * 0.20f, rightCheek.y - eyeDist * 0.10f, eyeDist * 0.15f, Color.rgb(253, 224, 71))

        // Strict Lipstick on Lips
        drawLipstick(canvas, mouthCenter, leftMouth, rightMouth, eyeDist, angle, Color.argb(215, 236, 72, 153))
    }

    private fun drawLipstick(
        canvas: Canvas,
        mouthCenter: PointF,
        leftMouth: PointF,
        rightMouth: PointF,
        eyeDist: Float,
        angle: Float,
        lipColor: Int
    ) {
        canvas.save()
        canvas.rotate(angle, mouthCenter.x, mouthCenter.y)

        val lipHalfWidth = ((rightMouth.x - leftMouth.x) / 2f).coerceAtLeast(eyeDist * 0.38f)
        val upperLipHeight = eyeDist * 0.18f
        val lowerLipHeight = eyeDist * 0.22f

        val upperLipPath = Path().apply {
            moveTo(mouthCenter.x - lipHalfWidth, mouthCenter.y)
            cubicTo(
                mouthCenter.x - lipHalfWidth * 0.5f, mouthCenter.y - upperLipHeight * 1.1f,
                mouthCenter.x - lipHalfWidth * 0.15f, mouthCenter.y - upperLipHeight * 1.0f,
                mouthCenter.x, mouthCenter.y - upperLipHeight * 0.45f
            )
            cubicTo(
                mouthCenter.x + lipHalfWidth * 0.15f, mouthCenter.y - upperLipHeight * 1.0f,
                mouthCenter.x + lipHalfWidth * 0.5f, mouthCenter.y - upperLipHeight * 1.1f,
                mouthCenter.x + lipHalfWidth, mouthCenter.y
            )
            quadTo(mouthCenter.x, mouthCenter.y + upperLipHeight * 0.15f, mouthCenter.x - lipHalfWidth, mouthCenter.y)
            close()
        }

        val lowerLipPath = Path().apply {
            moveTo(mouthCenter.x - lipHalfWidth, mouthCenter.y)
            quadTo(mouthCenter.x, mouthCenter.y + lowerLipHeight * 1.25f, mouthCenter.x + lipHalfWidth, mouthCenter.y)
            quadTo(mouthCenter.x, mouthCenter.y + lowerLipHeight * 0.15f, mouthCenter.x - lipHalfWidth, mouthCenter.y)
            close()
        }

        fillPaint.color = lipColor
        canvas.drawPath(upperLipPath, fillPaint)
        canvas.drawPath(lowerLipPath, fillPaint)

        // Lip Glint
        val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            mouthCenter.x - lipHalfWidth * 0.35f, mouthCenter.y + lowerLipHeight * 0.5f,
            mouthCenter.x + lipHalfWidth * 0.35f, mouthCenter.y + lowerLipHeight * 0.5f,
            glossPaint
        )

        canvas.restore()
    }

    // ==========================================
    // 13. 👑 ROYAL CROWN
    // ==========================================
    private fun drawRoyalCrownFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val crownBaseY = foreheadY - eyeDist * 0.15f
        val crownW = eyeDist * 1.95f
        val crownH = eyeDist * 1.35f
        val left = midEyes.x - crownW / 2f
        val right = midEyes.x + crownW / 2f

        val crownPath = Path().apply {
            moveTo(left, crownBaseY)
            lineTo(left, crownBaseY - crownH * 0.65f)
            lineTo(left + crownW * 0.25f, crownBaseY - crownH * 0.35f)
            lineTo(midEyes.x, crownBaseY - crownH)
            lineTo(right - crownW * 0.25f, crownBaseY - crownH * 0.35f)
            lineTo(right, crownBaseY - crownH * 0.65f)
            lineTo(right, crownBaseY)
            close()
        }

        fillPaint.color = Color.rgb(234, 179, 8)
        canvas.drawPath(crownPath, fillPaint)
        strokePaint.color = Color.rgb(253, 224, 71)
        strokePaint.strokeWidth = 4f
        canvas.drawPath(crownPath, strokePaint)

        val rubyRadius = eyeDist * 0.11f
        fillPaint.color = Color.rgb(225, 29, 72)
        canvas.drawCircle(left, crownBaseY - crownH * 0.65f, rubyRadius, fillPaint)
        canvas.drawCircle(midEyes.x, crownBaseY - crownH, rubyRadius * 1.25f, fillPaint)
        canvas.drawCircle(right, crownBaseY - crownH * 0.65f, rubyRadius, fillPaint)

        drawSparkleStar(canvas, midEyes.x, crownBaseY - crownH, eyeDist * 0.22f, Color.WHITE)

        canvas.restore()
    }

    // ==========================================
    // 14. 🐰 BUNNY EARS & NOSE
    // ==========================================
    private fun drawFluffyBunnyFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        nose: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val earBaseY = foreheadY - eyeDist * 0.25f
        val earW = eyeDist * 0.52f
        val earH = eyeDist * 2.2f
        val earSpacing = eyeDist * 0.70f

        val drawBunnyEar: (Float) -> Unit = { cx ->
            val outerRect = RectF(cx - earW / 2f, earBaseY - earH, cx + earW / 2f, earBaseY)
            fillPaint.color = Color.WHITE
            canvas.drawRoundRect(outerRect, earW / 2f, earW / 2f, fillPaint)

            strokePaint.color = Color.rgb(241, 245, 249)
            strokePaint.strokeWidth = 3f
            canvas.drawRoundRect(outerRect, earW / 2f, earW / 2f, strokePaint)

            val innerW = earW * 0.55f
            val innerH = earH * 0.75f
            val innerRect = RectF(cx - innerW / 2f, earBaseY - innerH - eyeDist * 0.1f, cx + innerW / 2f, earBaseY - eyeDist * 0.1f)
            fillPaint.color = Color.rgb(244, 114, 182)
            canvas.drawRoundRect(innerRect, innerW / 2f, innerW / 2f, fillPaint)
        }

        drawBunnyEar(midEyes.x - earSpacing)
        drawBunnyEar(midEyes.x + earSpacing)

        // Pink nose & whiskers on nose tip
        fillPaint.color = Color.rgb(244, 63, 94)
        val nosePath = Path().apply {
            moveTo(nose.x - eyeDist * 0.16f, nose.y - eyeDist * 0.08f)
            lineTo(nose.x + eyeDist * 0.16f, nose.y - eyeDist * 0.08f)
            lineTo(nose.x, nose.y + eyeDist * 0.10f)
            close()
        }
        canvas.drawPath(nosePath, fillPaint)

        strokePaint.color = Color.rgb(15, 23, 42)
        strokePaint.strokeWidth = 3f
        canvas.drawLine(nose.x - eyeDist * 0.2f, nose.y, nose.x - eyeDist * 0.85f, nose.y - eyeDist * 0.15f, strokePaint)
        canvas.drawLine(nose.x - eyeDist * 0.2f, nose.y + eyeDist * 0.05f, nose.x - eyeDist * 0.85f, nose.y + eyeDist * 0.1f, strokePaint)
        canvas.drawLine(nose.x + eyeDist * 0.2f, nose.y, nose.x + eyeDist * 0.85f, nose.y - eyeDist * 0.15f, strokePaint)
        canvas.drawLine(nose.x + eyeDist * 0.2f, nose.y + eyeDist * 0.05f, nose.x + eyeDist * 0.85f, nose.y + eyeDist * 0.1f, strokePaint)

        canvas.restore()
    }

    // ==========================================
    // 15. 🥳 PARTY HAT
    // ==========================================
    private fun drawPartyHatFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val hatBaseY = foreheadY - eyeDist * 0.15f
        val hatW = eyeDist * 1.55f
        val hatH = eyeDist * 1.95f
        val left = midEyes.x - hatW / 2f
        val right = midEyes.x + hatW / 2f
        val tipX = midEyes.x
        val tipY = hatBaseY - hatH

        val hatPath = Path().apply {
            moveTo(left, hatBaseY)
            lineTo(tipX, tipY)
            lineTo(right, hatBaseY)
            close()
        }

        fillPaint.color = Color.rgb(6, 182, 212)
        canvas.drawPath(hatPath, fillPaint)

        strokePaint.color = Color.rgb(251, 191, 36)
        strokePaint.strokeWidth = 6f
        canvas.drawLine(left + hatW * 0.15f, hatBaseY - hatH * 0.3f, right - hatW * 0.15f, hatBaseY - hatH * 0.3f, strokePaint)
        canvas.drawLine(left + hatW * 0.30f, hatBaseY - hatH * 0.6f, right - hatW * 0.30f, hatBaseY - hatH * 0.6f, strokePaint)

        fillPaint.color = Color.rgb(244, 63, 94)
        canvas.drawCircle(tipX, tipY, eyeDist * 0.18f, fillPaint)

        canvas.restore()
    }

    // ==========================================
    // 16. 🦸 SUPERHERO MASK
    // ==========================================
    private fun drawSuperheroMaskFilter(
        canvas: Canvas,
        midEyes: PointF,
        leftEye: PointF,
        rightEye: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        val maskW = eyeDist * 2.5f
        val maskH = eyeDist * 1.05f
        val left = midEyes.x - maskW / 2f
        val right = midEyes.x + maskW / 2f

        val maskPath = Path().apply {
            moveTo(left, midEyes.y)
            cubicTo(left, midEyes.y - maskH * 0.8f, midEyes.x - eyeDist * 0.3f, midEyes.y - maskH * 0.9f, midEyes.x, midEyes.y - maskH * 0.5f)
            cubicTo(midEyes.x + eyeDist * 0.3f, midEyes.y - maskH * 0.9f, right, midEyes.y - maskH * 0.8f, right, midEyes.y)
            cubicTo(right, midEyes.y + maskH * 0.7f, midEyes.x + eyeDist * 0.3f, midEyes.y + maskH * 0.6f, midEyes.x, midEyes.y + maskH * 0.2f)
            cubicTo(midEyes.x - eyeDist * 0.3f, midEyes.y + maskH * 0.6f, left, midEyes.y + maskH * 0.7f, left, midEyes.y)
            close()
        }

        fillPaint.color = Color.rgb(220, 38, 38)
        canvas.drawPath(maskPath, fillPaint)
        strokePaint.color = Color.rgb(250, 204, 21)
        strokePaint.strokeWidth = 4f
        canvas.drawPath(maskPath, strokePaint)

        // Eye Cutouts centered on eyes
        fillPaint.color = Color.rgb(30, 41, 59)
        canvas.drawOval(RectF(leftEye.x - eyeDist * 0.28f, leftEye.y - eyeDist * 0.18f, leftEye.x + eyeDist * 0.28f, leftEye.y + eyeDist * 0.18f), fillPaint)
        canvas.drawOval(RectF(rightEye.x - eyeDist * 0.28f, rightEye.y - eyeDist * 0.18f, rightEye.x + eyeDist * 0.28f, rightEye.y + eyeDist * 0.18f), fillPaint)

        canvas.restore()
    }

    // ==========================================
    // 17. 🐯 TIGER CUB
    // ==========================================
    private fun drawTigerFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        nose: PointF,
        leftCheek: PointF,
        rightCheek: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        // Tiger Ears on head top
        val earBaseY = foreheadY - eyeDist * 0.25f
        val earRadius = eyeDist * 0.40f
        val earSpacing = eyeDist * 0.85f

        fillPaint.color = Color.rgb(249, 115, 22)
        canvas.drawCircle(midEyes.x - earSpacing, earBaseY, earRadius, fillPaint)
        canvas.drawCircle(midEyes.x + earSpacing, earBaseY, earRadius, fillPaint)
        fillPaint.color = Color.rgb(254, 215, 170)
        canvas.drawCircle(midEyes.x - earSpacing, earBaseY, earRadius * 0.55f, fillPaint)
        canvas.drawCircle(midEyes.x + earSpacing, earBaseY, earRadius * 0.55f, fillPaint)

        // Forehead tiger stripes
        strokePaint.color = Color.rgb(24, 24, 27)
        strokePaint.strokeWidth = 6f
        strokePaint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(midEyes.x, foreheadY - eyeDist * 0.1f, midEyes.x, foreheadY + eyeDist * 0.2f, strokePaint)
        canvas.drawLine(midEyes.x - eyeDist * 0.3f, foreheadY + eyeDist * 0.05f, midEyes.x - eyeDist * 0.1f, foreheadY + eyeDist * 0.15f, strokePaint)
        canvas.drawLine(midEyes.x + eyeDist * 0.3f, foreheadY + eyeDist * 0.05f, midEyes.x + eyeDist * 0.1f, foreheadY + eyeDist * 0.15f, strokePaint)

        // Tiger nose on nose tip
        fillPaint.color = Color.rgb(24, 24, 27)
        val tNose = Path().apply {
            moveTo(nose.x - eyeDist * 0.18f, nose.y - eyeDist * 0.08f)
            lineTo(nose.x + eyeDist * 0.18f, nose.y - eyeDist * 0.08f)
            lineTo(nose.x, nose.y + eyeDist * 0.10f)
            close()
        }
        canvas.drawPath(tNose, fillPaint)

        canvas.restore()
    }

    // ==========================================
    // 18. 👽 FUNNY ALIEN
    // ==========================================
    private fun drawAlienFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        leftEye: PointF,
        rightEye: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        // Antennas on head
        val antBaseY = foreheadY - eyeDist * 0.20f
        strokePaint.color = Color.rgb(34, 197, 94)
        strokePaint.strokeWidth = 6f
        val antL = Path().apply {
            moveTo(midEyes.x - eyeDist * 0.4f, antBaseY)
            quadTo(midEyes.x - eyeDist * 0.7f, antBaseY - eyeDist * 0.8f, midEyes.x - eyeDist * 0.85f, antBaseY - eyeDist * 1.2f)
        }
        val antR = Path().apply {
            moveTo(midEyes.x + eyeDist * 0.4f, antBaseY)
            quadTo(midEyes.x + eyeDist * 0.7f, antBaseY - eyeDist * 0.8f, midEyes.x + eyeDist * 0.85f, antBaseY - eyeDist * 1.2f)
        }
        canvas.drawPath(antL, strokePaint)
        canvas.drawPath(antR, strokePaint)

        fillPaint.color = Color.rgb(74, 222, 128)
        canvas.drawCircle(midEyes.x - eyeDist * 0.85f, antBaseY - eyeDist * 1.2f, eyeDist * 0.18f, fillPaint)
        canvas.drawCircle(midEyes.x + eyeDist * 0.85f, antBaseY - eyeDist * 1.2f, eyeDist * 0.18f, fillPaint)

        // Giant almond alien eyes
        fillPaint.color = Color.rgb(15, 23, 42)
        val eyeW = eyeDist * 0.65f
        val eyeH = eyeDist * 0.48f
        canvas.drawOval(RectF(leftEye.x - eyeW / 2f, leftEye.y - eyeH / 2f, leftEye.x + eyeW / 2f, leftEye.y + eyeH / 2f), fillPaint)
        canvas.drawOval(RectF(rightEye.x - eyeW / 2f, rightEye.y - eyeH / 2f, rightEye.x + eyeW / 2f, rightEye.y + eyeH / 2f), fillPaint)

        fillPaint.color = Color.WHITE
        canvas.drawCircle(leftEye.x - eyeW * 0.18f, leftEye.y - eyeH * 0.18f, 6f, fillPaint)
        canvas.drawCircle(rightEye.x - eyeW * 0.18f, rightEye.y - eyeH * 0.18f, 6f, fillPaint)

        canvas.restore()
    }

    // ==========================================
    // 19. 🤡 SILLY CLOWN
    // ==========================================
    private fun drawClownFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        leftEye: PointF,
        rightEye: PointF,
        nose: PointF,
        mouthCenter: PointF,
        leftMouth: PointF,
        rightMouth: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        // Red 3D Clown Nose on nose tip
        val noseRadius = eyeDist * 0.32f
        val nosePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                nose.x - noseRadius * 0.3f, nose.y - noseRadius * 0.3f, noseRadius * 1.2f,
                intArrayOf(Color.rgb(255, 100, 100), Color.rgb(220, 38, 38), Color.rgb(153, 27, 27)),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(nose.x, nose.y, noseRadius, nosePaint)
        fillPaint.color = Color.argb(220, 255, 255, 255)
        canvas.drawCircle(nose.x - noseRadius * 0.35f, nose.y - noseRadius * 0.35f, noseRadius * 0.24f, fillPaint)

        // Clown Smile Paint strictly around mouth
        strokePaint.color = Color.rgb(220, 38, 38)
        strokePaint.strokeWidth = 7f
        strokePaint.strokeCap = Paint.Cap.ROUND
        val smileRect = RectF(leftMouth.x - 10f, mouthCenter.y - eyeDist * 0.1f, rightMouth.x + 10f, mouthCenter.y + eyeDist * 0.35f)
        canvas.drawArc(smileRect, 10f, 160f, false, strokePaint)

        canvas.restore()
    }

    // ==========================================
    // 20. 🎀 CUTE KITTY
    // ==========================================
    private fun drawKittyFilter(
        canvas: Canvas,
        midEyes: PointF,
        foreheadY: Float,
        nose: PointF,
        leftCheek: PointF,
        rightCheek: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        // Kitty ears on head top
        val earBaseY = foreheadY - eyeDist * 0.20f
        val earW = eyeDist * 0.55f
        val earH = eyeDist * 1.35f
        val earSpacing = eyeDist * 0.85f

        val drawEar: (Float) -> Unit = { cx ->
            val ePath = Path().apply {
                moveTo(cx - earW / 2f, earBaseY)
                lineTo(cx, earBaseY - earH)
                lineTo(cx + earW / 2f, earBaseY)
                close()
            }
            fillPaint.color = Color.WHITE
            canvas.drawPath(ePath, fillPaint)
            strokePaint.color = Color.rgb(226, 232, 240)
            strokePaint.strokeWidth = 3f
            canvas.drawPath(ePath, strokePaint)

            val innerPath = Path().apply {
                moveTo(cx - earW * 0.32f, earBaseY - 4f)
                lineTo(cx, earBaseY - earH * 0.7f)
                lineTo(cx + earW * 0.32f, earBaseY - 4f)
                close()
            }
            fillPaint.color = Color.rgb(244, 114, 182)
            canvas.drawPath(innerPath, fillPaint)
        }

        drawEar(midEyes.x - earSpacing)
        drawEar(midEyes.x + earSpacing)

        // Pink Cat Nose on nose tip
        fillPaint.color = Color.rgb(244, 63, 94)
        val nosePath = Path().apply {
            moveTo(nose.x - eyeDist * 0.15f, nose.y - eyeDist * 0.06f)
            lineTo(nose.x + eyeDist * 0.15f, nose.y - eyeDist * 0.06f)
            lineTo(nose.x, nose.y + eyeDist * 0.08f)
            close()
        }
        canvas.drawPath(nosePath, fillPaint)

        // Whiskers
        strokePaint.color = Color.rgb(30, 41, 59)
        strokePaint.strokeWidth = 3f
        canvas.drawLine(nose.x - eyeDist * 0.2f, nose.y, leftCheek.x - eyeDist * 0.4f, leftCheek.y - eyeDist * 0.05f, strokePaint)
        canvas.drawLine(nose.x - eyeDist * 0.2f, nose.y + eyeDist * 0.05f, leftCheek.x - eyeDist * 0.4f, leftCheek.y + eyeDist * 0.15f, strokePaint)
        canvas.drawLine(nose.x + eyeDist * 0.2f, nose.y, rightCheek.x + eyeDist * 0.4f, rightCheek.y - eyeDist * 0.05f, strokePaint)
        canvas.drawLine(nose.x + eyeDist * 0.2f, nose.y + eyeDist * 0.05f, rightCheek.x + eyeDist * 0.4f, rightCheek.y + eyeDist * 0.15f, strokePaint)

        canvas.restore()
    }

    // ==========================================
    // 21. 💖 STAR & HEART GOGGLES
    // ==========================================
    private fun drawStarHeartShadesFilter(
        canvas: Canvas,
        midEyes: PointF,
        leftEye: PointF,
        rightEye: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        strokePaint.color = Color.rgb(250, 204, 21)
        strokePaint.strokeWidth = 6f
        canvas.drawLine(leftEye.x + eyeDist * 0.35f, midEyes.y, rightEye.x - eyeDist * 0.35f, midEyes.y, strokePaint)

        // Star lens on left eye
        drawSparkleStar(canvas, leftEye.x, leftEye.y, eyeDist * 0.55f, Color.rgb(234, 179, 8))
        drawSparkleStar(canvas, leftEye.x, leftEye.y, eyeDist * 0.42f, Color.rgb(217, 70, 239))

        // Heart lens on right eye
        val heartW = eyeDist * 0.85f
        val heartH = eyeDist * 0.75f
        val heartPath = Path().apply {
            moveTo(rightEye.x, rightEye.y + heartH * 0.45f)
            cubicTo(
                rightEye.x - heartW * 0.55f, rightEye.y + heartH * 0.1f,
                rightEye.x - heartW * 0.55f, rightEye.y - heartH * 0.45f,
                rightEye.x, rightEye.y - heartH * 0.25f
            )
            cubicTo(
                rightEye.x + heartW * 0.55f, rightEye.y - heartH * 0.45f,
                rightEye.x + heartW * 0.55f, rightEye.y + heartH * 0.1f,
                rightEye.x, rightEye.y + heartH * 0.45f
            )
            close()
        }
        fillPaint.color = Color.rgb(244, 63, 94)
        canvas.drawPath(heartPath, fillPaint)
        strokePaint.color = Color.rgb(250, 204, 21)
        strokePaint.strokeWidth = 4f
        canvas.drawPath(heartPath, strokePaint)

        canvas.restore()
    }

    // ==========================================
    // 22. 🥸 MUSTACHE & BROWS DISGUISE
    // ==========================================
    private fun drawDisguiseFilter(
        canvas: Canvas,
        midEyes: PointF,
        leftEye: PointF,
        rightEye: PointF,
        nose: PointF,
        mouthCenter: PointF,
        angle: Float,
        eyeDist: Float
    ) {
        canvas.save()
        canvas.rotate(angle, midEyes.x, midEyes.y)

        // Eyeglasses centered on eyes
        val glassRadius = eyeDist * 0.42f
        strokePaint.color = Color.rgb(24, 24, 27)
        strokePaint.strokeWidth = 7f
        canvas.drawCircle(leftEye.x, leftEye.y, glassRadius, strokePaint)
        canvas.drawCircle(rightEye.x, rightEye.y, glassRadius, strokePaint)
        canvas.drawLine(leftEye.x + glassRadius, midEyes.y, rightEye.x - glassRadius, midEyes.y, strokePaint)

        // Bushy Eyebrows above glasses
        fillPaint.color = Color.rgb(24, 24, 27)
        val browW = eyeDist * 0.65f
        val browH = eyeDist * 0.24f
        val lBrow = RectF(leftEye.x - browW / 2f, leftEye.y - glassRadius - browH * 0.9f, leftEye.x + browW / 2f, leftEye.y - glassRadius + browH * 0.1f)
        val rBrow = RectF(rightEye.x - browW / 2f, rightEye.y - glassRadius - browH * 0.9f, rightEye.x + browW / 2f, rightEye.y - glassRadius + browH * 0.1f)
        canvas.drawRoundRect(lBrow, 12f, 12f, fillPaint)
        canvas.drawRoundRect(rBrow, 12f, 12f, fillPaint)

        // Big fake nose on nose tip
        val noseW = eyeDist * 0.52f
        val noseH = eyeDist * 0.44f
        fillPaint.color = Color.rgb(254, 205, 165)
        canvas.drawOval(RectF(nose.x - noseW / 2f, nose.y - noseH / 2f, nose.x + noseW / 2f, nose.y + noseH / 2f), fillPaint)

        // Handlebar Mustache strictly between nose and mouth (above lip)
        val mustacheY = nose.y + (mouthCenter.y - nose.y) * 0.45f
        val mustacheW = eyeDist * 1.25f
        val mustacheH = eyeDist * 0.38f

        val mustPath = Path().apply {
            moveTo(midEyes.x, mustacheY - mustacheH * 0.2f)
            cubicTo(
                midEyes.x - mustacheW * 0.3f, mustacheY - mustacheH * 0.6f,
                midEyes.x - mustacheW * 0.5f, mustacheY + mustacheH * 0.4f,
                midEyes.x - mustacheW * 0.5f, mustacheY - mustacheH * 0.2f
            )
            cubicTo(
                midEyes.x - mustacheW * 0.3f, mustacheY + mustacheH * 0.8f,
                midEyes.x - mustacheW * 0.1f, mustacheY + mustacheH * 0.2f,
                midEyes.x, mustacheY + mustacheH * 0.4f
            )
            cubicTo(
                midEyes.x + mustacheW * 0.1f, mustacheY + mustacheH * 0.2f,
                midEyes.x + mustacheW * 0.3f, mustacheY + mustacheH * 0.8f,
                midEyes.x + mustacheW * 0.5f, mustacheY - mustacheH * 0.2f
            )
            cubicTo(
                midEyes.x + mustacheW * 0.5f, mustacheY + mustacheH * 0.4f,
                midEyes.x + mustacheW * 0.3f, mustacheY - mustacheH * 0.6f,
                midEyes.x, mustacheY - mustacheH * 0.2f
            )
            close()
        }
        fillPaint.color = Color.rgb(24, 24, 27)
        canvas.drawPath(mustPath, fillPaint)

        canvas.restore()
    }

    // ==========================================
    // FULL-SCREEN INDEPENDENT FLOATING BACKGROUND EFFECTS
    // ==========================================
    fun drawFullScreenBackgroundEffect(
        canvas: Canvas,
        filter: FilterType,
        width: Float,
        height: Float,
        animProgress: Float
    ) {
        if (width <= 0f || height <= 0f) return

        when (filter) {
            FilterType.TWINKLE_STARS -> {
                val starColors = listOf(
                    Color.rgb(253, 224, 71),
                    Color.rgb(244, 114, 182),
                    Color.rgb(56, 189, 248),
                    Color.rgb(192, 132, 252),
                    Color.WHITE
                )
                val numStars = 22
                for (i in 0 until numStars) {
                    val speed = 0.08f + (i % 5) * 0.03f
                    val posX = ((i * 137.5f) % width)
                    val basePosY = (i * 93.3f) % height
                    val driftY = (basePosY - (animProgress * speed * height)) % height
                    val finalY = if (driftY < 0) driftY + height else driftY

                    val pulse = 0.7f + 0.3f * sin((animProgress * 4f + i).toDouble()).toFloat()
                    val starSize = (14f + (i % 4) * 8f) * pulse
                    drawSparkleStar(canvas, posX, finalY, starSize, starColors[i % starColors.size])
                }
            }
            FilterType.BUBBLES -> {
                val numBubbles = 18
                for (i in 0 until numBubbles) {
                    val speed = 0.06f + (i % 4) * 0.025f
                    val basePosX = (i * 153.7f) % width
                    val sway = sin((animProgress * 2f + i).toDouble()).toFloat() * 25f
                    val posX = (basePosX + sway).coerceIn(20f, width - 20f)

                    val basePosY = (i * 117.1f) % height
                    val riseY = (basePosY - (animProgress * speed * height)) % height
                    val finalY = if (riseY < 0) riseY + height else riseY

                    val radius = 22f + (i % 5) * 12f

                    val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            posX - radius * 0.3f, finalY - radius * 0.3f, radius * 1.1f,
                            intArrayOf(Color.argb(80, 255, 255, 255), Color.argb(40, 56, 189, 248), Color.argb(120, 192, 132, 252)),
                            floatArrayOf(0f, 0.7f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawCircle(posX, finalY, radius, bubblePaint)

                    strokePaint.color = Color.argb(140, 255, 255, 255)
                    strokePaint.strokeWidth = 2.5f
                    canvas.drawCircle(posX, finalY, radius, strokePaint)

                    fillPaint.color = Color.argb(200, 255, 255, 255)
                    canvas.drawCircle(posX - radius * 0.35f, finalY - radius * 0.35f, radius * 0.22f, fillPaint)
                }
            }
            else -> {}
        }
    }

    private fun drawSparkleStar(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val starPath = Path().apply {
            moveTo(cx, cy - size)
            quadTo(cx, cy, cx + size, cy)
            quadTo(cx, cy, cx, cy + size)
            quadTo(cx, cy, cx - size, cy)
            quadTo(cx, cy, cx, cy - size)
            close()
        }
        fillPaint.color = color
        canvas.drawPath(starPath, fillPaint)
    }
}
