package com.muhabbetkusum.app.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgiePose
import com.muhabbetkusum.app.model.EyeType
import com.muhabbetkusum.app.model.ThroatSpotStyle
import com.muhabbetkusum.app.model.WingPattern
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Volumetric 3D-shaded, multi-layered feathered budgerigar (Melopsittacus undulatus) renderer.
 *
 * Key visual architecture:
 * - Zero flat dark paper outlines; silhouettes are defined by 3D spherical/cylindrical lighting,
 *   Fresnel rim light, warm subsurface scatter, deep contact ambient occlusion, and soft feather fringes.
 * - Continuous articulated feathered S-neck dynamically bridging torso and skull in every pose
 *   (preening, head-bobbing, eating, drinking, and night head-tuck) so the head never detaches.
 * - Authentic slanted, curved horizontal-oblique undulating crown & nape ripples following the skull contour.
 * - 5-tier overlapping 3D scalloped wing feathers with per-feather drop shadows and satin vane highlights.
 * - Photorealistic wet-cornea 3D eye with radial iris detail, eye-pinning, and volumetric eyelids.
 */
class RealisticBudgieRenderer {

    private val featherShader: BitmapShader = createFeatherMicroShader()
    private val barkShader: BitmapShader = createBarkMicroShader()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val texturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = featherShader
        alpha = 52
    }
    private val barkTexturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = barkShader
        alpha = 88
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val tempPath = Path()
    private val tempPath2 = Path()
    private val tempRect = RectF()

    fun draw(
        canvas: Canvas,
        bounds: RectF,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        drawPerch: Boolean = true,
        drawProps: Boolean = true
    ) {
        val stageW = 400f
        val stageH = 440f
        val scale = minOf(bounds.width() / stageW, bounds.height() / stageH)
        val dx = bounds.left + (bounds.width() - stageW * scale) * 0.5f
        val dy = bounds.top + (bounds.height() - stageH * scale) * 0.5f

        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)

        val shudderX = pose.shudderOffsetX * 5.0f
        val breathScaleX = 1f + sin(pose.breathPhase) * 0.014f + pose.fluffAmount * 0.09f
        val breathScaleY = 1f + sin(pose.breathPhase) * 0.011f + pose.fluffAmount * 0.055f

        val leanAngle = when {
            pose.eatProgress > 0.01f -> -20f * sin(minOf(1f, pose.eatProgress * 2.2f) * PI.toFloat() * 0.5f) -
                6.5f * abs(sin(pose.timeSec * 16f)) * pose.eatProgress
            pose.drinkProgress > 0.01f -> {
                val cycle = (pose.timeSec * 1.15f) % 1f
                if (cycle < 0.52f) -22f * sin((cycle / 0.52f) * PI.toFloat()) * pose.drinkProgress
                else 13f * sin(((cycle - 0.52f) / 0.48f) * PI.toFloat()) * pose.drinkProgress
            }
            else -> 0f
        }

        // 1. Far wing behind body when flapping
        if (pose.wingFlapAngle > 0.04f) {
            drawFarFlappingWing(canvas, appearance, pose, shudderX)
        }

        // 2. 3D layered tapered tail behind perch & body
        drawTail(canvas, appearance, pose, shudderX, leanAngle)

        // 3. 3D natural bark wooden perch branch
        if (drawPerch) {
            drawWoodenPerch(canvas, pose)
        }

        // 4. Sculpted 3D scaly zygodactyl feet
        drawFeet(canvas, appearance, pose, shudderX)

        // 5. Main articulated volumetric 3D bird (Body + Continuous Feathered Neck + Wing + Head)
        canvas.save()
        canvas.translate(196f + shudderX, 304f)
        canvas.rotate(leanAngle)
        canvas.translate(-196f, -304f)

        // Compute continuous head anchor position (stays anatomically attached to neck in ALL poses)
        val preen = pose.preenProgress
        val sleepTuck = pose.sleepTuckAmount
        val breathe = sin(pose.breathPhase) * 1.8f

        val headX = 186f + pose.headOffsetX * (1f - sleepTuck) + preen * 18f + sleepTuck * 20f
        val headY = 114f + pose.headOffsetY * (1f - sleepTuck) + preen * 24f + sleepTuck * 24f + breathe * sleepTuck
        val headRot = pose.headTiltDeg * (1f - sleepTuck) + preen * 40f + sleepTuck * 16f

        // 5a. Volumetric 3D feathered torso (Upper Back/Mantle smoothly feather-blended to Lower Belly)
        drawVolumetricBody(canvas, appearance, pose, breathScaleX, breathScaleY)

        // 5b. Continuous sculpted feathered neck bridge connecting shoulders/chest to head skull!
        drawArticulatedFeatheredNeck(canvas, appearance, pose, headX, headY, breathScaleX, breathScaleY)

        // 5c. 5-tier overlapping 3D scalloped wing (drawn BEFORE head when preening or sleeping so beak/crown nestles naturally!)
        if (preen < 0.25f && sleepTuck < 0.35f) {
            drawVolumetricNearWing(canvas, appearance, pose, breathScaleX, breathScaleY)
            drawVolumetricHead(canvas, appearance, pose, headX, headY, headRot, sleepTuck)
        } else {
            drawVolumetricNearWing(canvas, appearance, pose, breathScaleX, breathScaleY)
            drawVolumetricHead(canvas, appearance, pose, headX, headY, headRot, sleepTuck)
            // Soft raised shoulder mantle feathers overlapping tucked beak during sleep
            if (sleepTuck > 0.35f) {
                drawSleepShoulderOverlap(canvas, appearance, sleepTuck, breathe)
            }
        }

        canvas.restore()

        // 6. 3D interactive props (Millet dish, Ceramic water cup, Hearts, Sleep Zzz, Need bubble)
        if (drawProps) {
            if (pose.eatProgress > 0.02f) drawSeedBowl(canvas, pose)
            if (pose.drinkProgress > 0.02f) drawWaterCup(canvas, pose)
            if (pose.pettingIntensity > 0.05f) drawPettingParticles(canvas, pose)
            if (pose.sleepTuckAmount > 0.4f || pose.drowsiness > 0.78f) drawSleepParticles(canvas, pose)
            if ((pose.showHungryHint || pose.showThirstyHint) && pose.sleepTuckAmount < 0.3f &&
                pose.eatProgress < 0.05f && pose.drinkProgress < 0.05f
            ) {
                drawNeedBubble(canvas, pose)
            }
        }

        if (pose.isNightAmbiance) {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = Color.argb(24, 18, 32, 70)
            canvas.drawRect(0f, 0f, stageW, stageH, paint)
        }

        canvas.restore()
    }

    fun renderSnapshotBitmap(
        width: Int,
        height: Int,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        drawPerch: Boolean = true,
        drawProps: Boolean = true
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        draw(c, RectF(0f, 0f, width.toFloat(), height.toFloat()), appearance, pose, drawPerch, drawProps)
        return bmp
    }

    // ---------------------------------------------------------------------------------------------
    // 3D LAYERED TAIL
    // ---------------------------------------------------------------------------------------------

    private fun drawTail(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        shudderX: Float,
        leanAngle: Float
    ) {
        val tailBase = appearance.tailColor
        val tailDeep = shadeColor(tailBase, 0.48f)
        val tailMid = shadeColor(tailBase, 0.85f)
        val tailSheen = tintColor(tailBase, 0.30f)

        val breathBob = sin(pose.breathPhase - 0.5f) * 1.3f
        val wag = pose.tailWagDeg + breathBob + leanAngle * 0.55f

        canvas.save()
        canvas.translate(226f + shudderX, 276f)
        canvas.rotate(wag)

        val fanSpread = pose.tailFan * 12f

        // Stepped lateral rectrices with soft cast shadows
        for (side in listOf(-1f, 1f)) {
            canvas.save()
            canvas.rotate(side * (5.5f + fanSpread))
            tempPath.reset()
            tempPath.moveTo(-6f, 0f)
            tempPath.cubicTo(-8f + side * 6f, 44f, 18f + side * 10f, 94f, 42f + side * 12f, 114f)
            tempPath.cubicTo(29f + side * 10f, 116f, 6f + side * 6f, 66f, 8f, 0f)
            tempPath.close()

            paint.reset()
            paint.isAntiAlias = true
            paint.shader = LinearGradient(
                -4f, 0f, 42f, 114f,
                intArrayOf(tailDeep, tailMid, tailSheen),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(tempPath, paint)
            canvas.restore()
        }

        // Main central long parakeet tail feather with 3D cylindrical barb shading
        tempPath.reset()
        tempPath.moveTo(-11f, -4f)
        tempPath.cubicTo(4f, 48f, 34f, 108f, 62f, 147f)
        tempPath.cubicTo(51f, 150f, 39f, 134f, 23f, 104f)
        tempPath.cubicTo(7f, 70f, -5f, 32f, 10f, -4f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            -6f, 0f, 62f, 147f,
            intArrayOf(tailDeep, tailBase, tailSheen, tailDeep),
            floatArrayOf(0f, 0.34f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        canvas.save()
        canvas.clipPath(tempPath)
        canvas.drawRect(-16f, -8f, 74f, 156f, texturePaint)
        // Cross-vane cylindrical highlight (makes tail feather feel 3D, not flat paper)
        paint.shader = LinearGradient(
            12f, 54f, 36f, 44f,
            intArrayOf(Color.argb(65, 0, 0, 0), Color.argb(55, 255, 255, 255), Color.argb(48, 0, 0, 0)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(-16f, -8f, 74f, 156f, paint)
        canvas.restore()

        // Luminous feather shaft (rachis)
        strokePaint.color = Color.argb(120, 255, 255, 255)
        strokePaint.strokeWidth = 1.4f
        canvas.drawLine(0f, 4f, 54f, 139f, strokePaint)

        // Soft fluffy under-tail covert cushion
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            0f, 4f, 22f,
            shadeColor(appearance.lowerBodyColor, 0.90f),
            shadeColor(appearance.lowerBodyColor, 0.62f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(-18f, -12f, 20f, 24f, paint)

        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------------
    // 3D NATURAL WOODEN PERCH BRANCH
    // ---------------------------------------------------------------------------------------------

    private fun drawWoodenPerch(canvas: Canvas, pose: BudgiePose) {
        tempPath.reset()
        tempPath.moveTo(38f, 314f)
        tempPath.cubicTo(128f, 297f, 260f, 297f, 360f, 314f)
        tempPath.cubicTo(367f, 317f, 366f, 330f, 355f, 334f)
        tempPath.cubicTo(256f, 320f, 130f, 321f, 43f, 335f)
        tempPath.cubicTo(32f, 332f, 32f, 319f, 38f, 314f)
        tempPath.close()

        // Soft ambient drop shadow below branch
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            200f, 324f, 200f, 344f,
            Color.argb(56, 20, 14, 8),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.save()
        canvas.translate(0f, 7f)
        canvas.drawPath(tempPath, paint)
        canvas.restore()

        // Cylindrical 3D wood gradient (sunlit top ridge -> rich mid-bark -> deep shadow underside -> warm bounce)
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            200f, 297f, 200f, 335f,
            intArrayOf(
                0xFFC09872.toInt(),
                0xFF936A47.toInt(),
                0xFF5D3E24.toInt(),
                0xFF3E2816.toInt(),
                0xFF563B26.toInt()
            ),
            floatArrayOf(0f, 0.28f, 0.65f, 0.88f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        canvas.save()
        canvas.clipPath(tempPath)
        canvas.drawRect(30f, 294f, 372f, 340f, barkTexturePaint)

        // Sculpted bark ridges & wood knot
        strokePaint.color = Color.argb(85, 248, 228, 200)
        strokePaint.strokeWidth = 1.6f
        canvas.drawLine(58f, 308f, 160f, 303f, strokePaint)
        canvas.drawLine(226f, 304f, 332f, 310f, strokePaint)

        strokePaint.color = Color.argb(95, 38, 22, 10)
        strokePaint.strokeWidth = 1.8f
        canvas.drawOval(RectF(274f, 311f, 294f, 321f), strokePaint)
        canvas.drawLine(82f, 322f, 144f, 319f, strokePaint)
        canvas.restore()

        // Organic side twig + 3D shaded leaves
        strokePaint.color = 0xFF6B472B.toInt()
        strokePaint.strokeWidth = 4.4f
        canvas.drawLine(328f, 310f, 353f, 291f, strokePaint)

        drawLeaf(canvas, 353f, 291f, -34f, 17f, if (pose.isNightAmbiance) 0xFF3B6644.toInt() else 0xFF5BA156.toInt())
        drawLeaf(canvas, 344f, 298f, 22f, 14f, if (pose.isNightAmbiance) 0xFF2F5538.toInt() else 0xFF478846.toInt())

        // Deep contact ambient occlusion shadow beneath bird belly and feet
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            194f, 307f, 56f,
            Color.argb(115, 22, 13, 6),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(140f, 296f, 250f, 326f, paint)
    }

    private fun drawLeaf(canvas: Canvas, x: Float, y: Float, angleDeg: Float, size: Float, color: Int) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angleDeg)
        tempPath2.reset()
        tempPath2.moveTo(0f, 0f)
        tempPath2.cubicTo(size * 0.45f, -size * 0.55f, size * 1.15f, -size * 0.35f, size * 1.55f, 0f)
        tempPath2.cubicTo(size * 1.15f, size * 0.38f, size * 0.45f, size * 0.55f, 0f, 0f)
        tempPath2.close()
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            0f, -size * 0.45f, size * 1.5f, size * 0.45f,
            tintColor(color, 0.25f),
            shadeColor(color, 0.68f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath2, paint)
        strokePaint.color = Color.argb(105, 232, 255, 224)
        strokePaint.strokeWidth = 1.0f
        canvas.drawLine(2f, 0f, size * 1.25f, 0f, strokePaint)
        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------------
    // 3D SCALY ZYGODACTYL FEET
    // ---------------------------------------------------------------------------------------------

    private fun drawFeet(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        shudderX: Float
    ) {
        val isPinkFoot = appearance.eyeType == EyeType.RUBY_RED || appearance.wingPattern == WingPattern.PIED
        val footBase = if (isPinkFoot) 0xFFE6B4B8.toInt() else 0xFFA3AAB5.toInt()
        val footHighlight = tintColor(footBase, 0.34f)
        val footDark = shadeColor(footBase, 0.55f)
        val clawColor = if (isPinkFoot) 0xFFD9C5BC.toInt() else 0xFF3E424A.toInt()

        val standFootCenter = (pose.oneFootTuck / 0.85f).coerceIn(0f, 1f)
        drawSingleGrippingFoot(canvas, 174f + standFootCenter * 19f + shudderX, 303f, footHighlight, footBase, footDark, clawColor)

        if (pose.wingStretch > 0.15f) {
            val stretch = pose.wingStretch
            canvas.save()
            canvas.translate(212f + shudderX + stretch * 28f, 296f + stretch * 16f)
            canvas.rotate(-34f * stretch)
            strokePaint.color = footDark
            strokePaint.strokeWidth = 7.4f
            canvas.drawLine(0f, -14f, 18f, 16f, strokePaint)
            strokePaint.color = footBase
            strokePaint.strokeWidth = 5.4f
            canvas.drawLine(0f, -14f, 18f, 16f, strokePaint)

            strokePaint.strokeWidth = 4.2f
            canvas.drawLine(18f, 16f, 34f, 24f, strokePaint)
            canvas.drawLine(18f, 16f, 28f, 30f, strokePaint)
            canvas.drawLine(18f, 16f, 8f, 28f, strokePaint)
            strokePaint.color = clawColor
            strokePaint.strokeWidth = 2.0f
            canvas.drawLine(34f, 24f, 38f, 27f, strokePaint)
            canvas.drawLine(28f, 30f, 31f, 34f, strokePaint)
            canvas.restore()
        } else if (pose.oneFootTuck < 0.85f) {
            val liftY = pose.oneFootTuck * 22f
            val alpha = ((1f - pose.oneFootTuck * 0.9f) * 255).toInt().coerceIn(0, 255)
            canvas.saveLayerAlpha(184f + shudderX, 270f, 252f + shudderX, 338f, alpha)
            drawSingleGrippingFoot(canvas, 212f + shudderX, 303f - liftY, footHighlight, footBase, footDark, clawColor)
            canvas.restore()
        }
    }

    private fun drawSingleGrippingFoot(
        canvas: Canvas,
        x: Float,
        y: Float,
        footLight: Int,
        footBase: Int,
        footDark: Int,
        clawColor: Int
    ) {
        // Soft contact shadow around gripping toes
        paint.reset()
        paint.isAntiAlias = true
        paint.color = Color.argb(64, 18, 12, 6)
        canvas.drawOval(x - 14f, y + 6f, x + 14f, y + 20f, paint)

        // Ankle emerging from fluffy belly down
        strokePaint.color = footDark
        strokePaint.strokeWidth = 7.4f
        canvas.drawLine(x, y - 10f, x, y + 2f, strokePaint)
        strokePaint.color = footBase
        strokePaint.strokeWidth = 5.4f
        canvas.drawLine(x, y - 10f, x, y + 2f, strokePaint)

        for (tx in listOf(-8f, 5f)) {
            tempPath.reset()
            tempPath.moveTo(x + tx * 0.35f, y)
            tempPath.cubicTo(x + tx - 2.5f, y + 6f, x + tx - 1.5f, y + 14f, x + tx + 2.5f, y + 16.5f)

            strokePaint.color = footDark
            strokePaint.strokeWidth = 6.6f
            canvas.drawPath(tempPath, strokePaint)

            strokePaint.color = footBase
            strokePaint.strokeWidth = 4.6f
            canvas.drawPath(tempPath, strokePaint)

            // 3D top knuckle highlight on toe
            strokePaint.color = footLight
            strokePaint.strokeWidth = 1.8f
            canvas.drawLine(x + tx - 1.5f, y + 4.5f, x + tx - 0.5f, y + 11.5f, strokePaint)

            // Fine transverse scale rings
            strokePaint.color = Color.argb(72, 255, 255, 255)
            strokePaint.strokeWidth = 1.0f
            canvas.drawLine(x + tx - 3f, y + 6.5f, x + tx + 1f, y + 6.5f, strokePaint)
            canvas.drawLine(x + tx - 3f, y + 11.5f, x + tx + 1f, y + 11.5f, strokePaint)

            // Curved glossy claw
            strokePaint.color = clawColor
            strokePaint.strokeWidth = 2.1f
            canvas.drawLine(x + tx + 2.5f, y + 16.5f, x + tx + 5.0f, y + 20.5f, strokePaint)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // VOLUMETRIC 3D FEATHERED TORSO (No paper outline — layered feathers + Blinn-Phong 3D lighting)
    // ---------------------------------------------------------------------------------------------

    private fun drawVolumetricBody(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        scaleX: Float,
        scaleY: Float
    ) {
        canvas.save()
        canvas.translate(196f, 224f)
        canvas.scale(scaleX, scaleY)
        canvas.translate(-196f, -224f)

        tempPath.reset()
        tempPath.moveTo(156f, 138f)
        tempPath.cubicTo(118f, 174f, 114f, 248f, 150f, 288f)
        tempPath.cubicTo(174f, 312f, 216f, 312f, 238f, 288f)
        tempPath.cubicTo(264f, 260f, 271f, 204f, 252f, 158f)
        tempPath.cubicTo(240f, 130f, 214f, 118f, 186f, 120f)
        tempPath.cubicTo(168f, 121f, 162f, 130f, 156f, 138f)
        tempPath.close()

        val upper = appearance.upperBodyColor
        val lower = appearance.lowerBodyColor

        // Base 3D shaded plumage fill
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            188f, 126f, 188f, 308f,
            intArrayOf(
                tintColor(upper, 0.14f),
                upper,
                blendColor(upper, lower, 0.50f),
                lower,
                shadeColor(lower, 0.68f)
            ),
            floatArrayOf(0f, 0.30f, 0.52f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        canvas.save()
        canvas.clipPath(tempPath)

        // Dorsal mantle richness along back curve
        paint.shader = RadialGradient(
            234f, 174f, 96f,
            intArrayOf(upper, upper, Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(114f, 116f, 276f, 314f, paint)

        // Layered individual 3D contour feathers across breast & belly (organic plumage depth!)
        for (row in 0..8) {
            val ry = 148f + row * 18.5f
            val rowMix = ((ry - 178f) / 68f).coerceIn(0f, 1f)
            val rowBase = blendColor(upper, lower, rowMix)
            val rowLight = tintColor(rowBase, 0.16f)
            val rowShadow = shadeColor(rowBase, 0.76f)

            for (col in 0..6) {
                val rx = 126f + col * 21f + (row % 2) * 10f
                val fw = 23f
                val fh = 22f
                // Soft lower shadow cast by this feather onto the feather beneath it
                paint.shader = null
                paint.color = Color.argb(38, Color.red(rowShadow), Color.green(rowShadow), Color.blue(rowShadow))
                canvas.drawOval(rx - fw * 0.48f, ry - fh * 0.32f + 3f, rx + fw * 0.48f, ry + fh * 0.58f + 3f, paint)

                // Individual contoured feather with curved vertical highlight
                paint.shader = LinearGradient(
                    rx, ry - fh * 0.45f, rx, ry + fh * 0.55f,
                    Color.argb(120, Color.red(rowLight), Color.green(rowLight), Color.blue(rowLight)),
                    Color.argb(95, Color.red(rowBase), Color.green(rowBase), Color.blue(rowBase)),
                    Shader.TileMode.CLAMP
                )
                canvas.drawOval(rx - fw * 0.48f, ry - fh * 0.42f, rx + fw * 0.48f, ry + fh * 0.52f, paint)
            }
        }

        // Fine directional feather-barb micro-texture
        canvas.drawRect(114f, 118f, 276f, 314f, texturePaint)

        // 3D Spherical Studio Key Light (top-left warm sunlit volume!)
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            148f, 192f, 98f,
            intArrayOf(Color.argb(105, 255, 254, 244), Color.argb(42, 255, 252, 236), Color.TRANSPARENT),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(114f, 118f, 276f, 314f, paint)

        // 3D Core Shadow & Cool Ambient Bounce along lower-right flank (gives real round volume!)
        paint.shader = RadialGradient(
            234f, 282f, 130f,
            intArrayOf(Color.argb(125, 14, 24, 34), Color.argb(56, 16, 26, 36), Color.TRANSPARENT),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(114f, 118f, 276f, 314f, paint)

        // Warm Fresnel Rim-Light along front-left sunlit breast curve
        strokePaint.color = Color.argb(95, 255, 253, 238)
        strokePaint.strokeWidth = 4.5f
        tempPath2.reset()
        tempPath2.moveTo(154f, 144f)
        tempPath2.cubicTo(122f, 180f, 118f, 242f, 148f, 282f)
        canvas.drawPath(tempPath2, strokePaint)

        // Deep contact ambient occlusion shadow beneath wing pocket
        paint.shader = RadialGradient(
            222f, 248f, 58f,
            Color.argb(108, 12, 18, 22),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(176f, 184f, 268f, 298f, paint)

        // Soft cast shadow under chin/throat onto upper chest
        paint.shader = RadialGradient(
            178f, 142f, 48f,
            Color.argb(85, 16, 22, 24),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(178f, 142f, 48f, paint)

        // Cozy fluffed belly down pillow covering tucked foot when on one foot
        if (pose.oneFootTuck > 0.25f) {
            paint.shader = RadialGradient(
                210f, 288f, 28f,
                tintColor(lower, 0.14f),
                shadeColor(lower, 0.72f),
                Shader.TileMode.CLAMP
            )
            val puff = pose.oneFootTuck * 10f
            canvas.drawOval(190f - puff * 0.5f, 276f - puff * 0.3f, 234f + puff * 0.5f, 308f + puff * 0.6f, paint)
        }

        canvas.restore()

        // Soft downy feather fringe tufts along breast contour (breaks up paper-cutout edge!)
        drawSoftFeatherFringe(canvas, 134f, 206f, 142f, 276f, tintColor(lower, 0.10f), -1f)

        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------------
    // CONTINUOUS ARTICULATED FEATHERED NECK (Eliminates head detachment in ALL poses!)
    // ---------------------------------------------------------------------------------------------

    private fun drawArticulatedFeatheredNeck(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        headX: Float,
        headY: Float,
        scaleX: Float,
        scaleY: Float
    ) {
        val fluff = pose.fluffAmount * 7f
        val torsoFrontX = 152f - fluff
        val torsoFrontY = 154f
        val torsoBackX = 238f + fluff
        val torsoBackY = 156f

        val neckTopFrontX = headX - 30f - fluff * 0.4f
        val neckTopFrontY = headY + 18f
        val neckTopBackX = headX + 38f + fluff * 0.4f
        val neckTopBackY = headY + 10f

        tempPath.reset()
        tempPath.moveTo(torsoFrontX, torsoFrontY)
        tempPath.cubicTo(
            (torsoFrontX + neckTopFrontX) * 0.5f - 8f,
            (torsoFrontY + neckTopFrontY) * 0.5f,
            neckTopFrontX - 4f,
            neckTopFrontY + 10f,
            neckTopFrontX,
            neckTopFrontY
        )
        tempPath.lineTo(neckTopBackX, neckTopBackY)
        tempPath.cubicTo(
            neckTopBackX + 6f,
            neckTopBackY + 12f,
            (torsoBackX + neckTopBackX) * 0.5f + 10f,
            (torsoBackY + neckTopBackY) * 0.5f,
            torsoBackX,
            torsoBackY
        )
        tempPath.cubicTo(212f, 172f, 178f, 172f, torsoFrontX, torsoFrontY)
        tempPath.close()

        val headCol = appearance.headColor
        val upperCol = appearance.upperBodyColor

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            headX, headY + 8f, 196f, 168f,
            intArrayOf(headCol, blendColor(headCol, upperCol, 0.55f), upperCol),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        canvas.save()
        canvas.clipPath(tempPath)

        // Subtle curved nape ripples continuing seamlessly down the back of the neck
        if (appearance.wingPattern != WingPattern.CLEARWING && appearance.wingPattern != WingPattern.OPALINE) {
            val barColor = when (appearance.wingPattern) {
                WingPattern.CINNAMON -> Color.argb(145, 118, 72, 42)
                WingPattern.GREYWING -> Color.argb(120, 118, 125, 134)
                WingPattern.SPANGLE -> Color.argb(95, 36, 40, 44)
                else -> Color.argb(165, 26, 28, 32)
            }
            strokePaint.color = barColor
            strokePaint.strokeWidth = 2.0f
            for (i in 0..4) {
                val t = i / 4f
                val ny = (neckTopBackY + 4f) + t * (torsoBackY - neckTopBackY - 4f)
                val nxStart = headX + 2f + t * 8f
                val nxEnd = torsoBackX + 4f
                tempPath2.reset()
                tempPath2.moveTo(nxStart, ny - 6f)
                tempPath2.quadTo((nxStart + nxEnd) * 0.5f, ny + 4f, nxEnd, ny + 10f)
                canvas.drawPath(tempPath2, strokePaint)
            }
        }

        // Feather texture + 3D cylindrical neck shading
        canvas.drawRect(120f, 80f, 280f, 190f, texturePaint)
        paint.shader = LinearGradient(
            torsoFrontX, 146f, torsoBackX, 146f,
            intArrayOf(Color.argb(58, 255, 254, 245), Color.TRANSPARENT, Color.argb(72, 16, 22, 28)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)
        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------------
    // 5-TIER VOLUMETRIC 3D SCALLOPED WING
    // ---------------------------------------------------------------------------------------------

    private fun drawFarFlappingWing(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        shudderX: Float
    ) {
        val flap = pose.wingFlapAngle
        canvas.save()
        canvas.translate(166f + shudderX, 166f)
        canvas.rotate(-52f - flap * 58f)
        tempPath.reset()
        tempPath.moveTo(0f, 0f)
        tempPath.cubicTo(-48f, -24f, -96f, -10f, -120f, 22f)
        tempPath.cubicTo(-82f, 38f, -34f, 30f, 6f, 14f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            0f, 0f, -120f, 22f,
            shadeColor(appearance.wingColor, 0.85f),
            shadeColor(appearance.upperBodyColor, 0.65f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)
        canvas.restore()
    }

    private fun drawVolumetricNearWing(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        scaleX: Float,
        scaleY: Float
    ) {
        val stretch = pose.wingStretch
        val flap = pose.wingFlapAngle
        val fluffOut = pose.fluffAmount * 5f

        canvas.save()
        canvas.translate(214f + fluffOut, 166f)
        val wingAngle = -stretch * 24f - flap * 66f
        canvas.rotate(wingAngle)
        canvas.scale(1f + stretch * 0.24f + (scaleX - 1f) * 0.58f, 1f + stretch * 0.14f + (scaleY - 1f) * 0.48f)
        canvas.translate(-214f, -166f)

        val markingColor = when (appearance.wingPattern) {
            WingPattern.NORMAL -> 0xFF1A1D21.toInt()
            WingPattern.OPALINE -> shadeColor(appearance.upperBodyColor, 0.40f)
            WingPattern.SPANGLE -> 0xFF202429.toInt()
            WingPattern.CINNAMON -> 0xFF78492C.toInt()
            WingPattern.GREYWING -> 0xFF79828D.toInt()
            WingPattern.CLEARWING -> Color.argb(34, 118, 126, 134)
            WingPattern.PIED -> 0xFF23272C.toInt()
        }

        // Tier 5: Primary long flight feathers (remiges) with individual 3D shadows & luminous margins
        for (i in 0 until 5) {
            val fanAngle = (i - 1.5f) * (2.6f + stretch * 6.5f + flap * 5.0f)
            canvas.save()
            canvas.translate(226f, 228f)
            canvas.rotate(fanAngle)
            val len = 68f + i * 7.2f + stretch * 14f
            val w = 13.5f
            tempPath.reset()
            tempPath.moveTo(-w * 0.45f, -6f)
            tempPath.cubicTo(-w * 0.62f, len * 0.5f, 4f, len * 0.9f, 12f, len)
            tempPath.cubicTo(18.5f, len * 0.84f, w * 0.86f, len * 0.35f, w * 0.4f, -6f)
            tempPath.close()

            val isClear = appearance.wingPattern == WingPattern.CLEARWING ||
                (appearance.wingPattern == WingPattern.PIED && i % 2 == 0)
            val baseFill = when {
                isClear -> tintColor(appearance.wingColor, 0.14f)
                appearance.wingPattern == WingPattern.SPANGLE -> appearance.wingColor
                else -> shadeColor(markingColor, 0.92f)
            }

            // Soft drop shadow cast by primary feather onto layer beneath
            paint.reset()
            paint.isAntiAlias = true
            paint.color = Color.argb(56, 10, 14, 18)
            canvas.save()
            canvas.translate(-2f, 3f)
            canvas.drawPath(tempPath, paint)
            canvas.restore()

            paint.shader = LinearGradient(
                0f, 0f, 14f, len,
                tintColor(baseFill, 0.14f),
                shadeColor(baseFill, 0.72f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(tempPath, paint)

            // Crisp luminous flight feather margin
            strokePaint.color = if (appearance.wingPattern == WingPattern.SPANGLE) markingColor
            else tintColor(appearance.wingColor, 0.24f)
            strokePaint.strokeWidth = if (appearance.wingPattern == WingPattern.SPANGLE) 1.5f else 2.2f
            canvas.drawPath(tempPath, strokePaint)

            // Fine bright rachis shaft
            strokePaint.color = Color.argb(95, 255, 255, 255)
            strokePaint.strokeWidth = 0.95f
            canvas.drawLine(1f, 2f, 10f, len * 0.92f, strokePaint)
            canvas.restore()
        }

        // Main folded wing shell (3D sculpted pillowy shoulder tapering cleanly)
        tempPath.reset()
        tempPath.moveTo(199f, 158f)
        tempPath.cubicTo(182f, 184f, 180f, 232f, 205f, 268f)
        tempPath.cubicTo(222f, 289f, 248f, 296f, 260f, 286f)
        tempPath.cubicTo(270f, 252f, 268f, 196f, 246f, 162f)
        tempPath.cubicTo(234f, 146f, 212f, 144f, 199f, 158f)
        tempPath.close()

        // Cast shadow from wing onto body flank
        paint.reset()
        paint.isAntiAlias = true
        paint.color = Color.argb(72, 12, 18, 22)
        canvas.save()
        canvas.translate(-4f, 5f)
        canvas.drawPath(tempPath, paint)
        canvas.restore()

        val wingBg = if (appearance.wingPattern == WingPattern.OPALINE) {
            blendColor(appearance.wingColor, appearance.upperBodyColor, 0.42f)
        } else {
            appearance.wingColor
        }

        paint.shader = LinearGradient(
            188f, 150f, 266f, 290f,
            intArrayOf(tintColor(wingBg, 0.18f), wingBg, shadeColor(wingBg, 0.72f)),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        canvas.save()
        canvas.clipPath(tempPath)

        // Tiers 1–4: Sculpted overlapping scalloped coverts with individual drop shadows
        val tiers = listOf(
            Triple(164f, 5, 13.5f), // Shoulder lesser coverts
            Triple(182f, 4, 16.5f), // Median upper coverts
            Triple(204f, 4, 19.5f), // Median lower coverts
            Triple(230f, 4, 22.5f), // Greater coverts
            Triple(258f, 3, 25.0f)  // Secondary coverts
        )

        tiers.forEachIndexed { rIdx, (baseY, count, fSize) ->
            for (cIdx in 0 until count) {
                val fx = 194f + cIdx * (fSize * 0.76f) + (rIdx % 2) * 4.5f
                val fy = baseY + cIdx * 4.2f
                val fw = fSize * 0.94f
                val fh = fSize * 1.22f
                val piedClear = appearance.wingPattern == WingPattern.PIED && ((rIdx + cIdx) % 3 == 0)

                draw3DScallopedFeather(
                    canvas = canvas,
                    cx = fx,
                    cy = fy,
                    w = fw,
                    h = fh,
                    edgeColor = if (appearance.wingPattern == WingPattern.OPALINE && rIdx < 2) {
                        blendColor(appearance.upperBodyColor, appearance.wingColor, 0.35f)
                    } else {
                        appearance.wingColor
                    },
                    markingColor = markingColor,
                    pattern = if (piedClear) WingPattern.CLEARWING else appearance.wingPattern
                )
            }
        }

        // Feather-barb micro-texture
        canvas.drawRect(178f, 144f, 274f, 300f, texturePaint)

        // 3D Shoulder specular cushion light + lower rim shadow (true 3D pillowiness!)
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            208f, 174f, 64f,
            intArrayOf(Color.argb(88, 255, 255, 246), Color.argb(30, 255, 254, 240), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(178f, 144f, 274f, 300f, paint)

        paint.shader = LinearGradient(
            188f, 222f, 260f, 294f,
            intArrayOf(Color.TRANSPARENT, Color.argb(42, 14, 20, 26), Color.argb(110, 10, 14, 20)),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(178f, 144f, 274f, 300f, paint)

        // Soft top-front Fresnel rim light on wing shoulder (NO dark cartoon outline!)
        strokePaint.color = Color.argb(90, 255, 255, 248)
        strokePaint.strokeWidth = 2.6f
        tempPath2.reset()
        tempPath2.moveTo(202f, 158f)
        tempPath2.cubicTo(186f, 184f, 184f, 226f, 202f, 258f)
        canvas.drawPath(tempPath2, strokePaint)

        canvas.restore()
        canvas.restore()
    }

    private fun draw3DScallopedFeather(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        edgeColor: Int,
        markingColor: Int,
        pattern: WingPattern
    ) {
        tempRect.set(cx - w * 0.5f, cy - h * 0.45f, cx + w * 0.5f, cy + h * 0.55f)

        // Subtle drop shadow cast onto underlying feather row (creates tactile 3D relief!)
        paint.reset()
        paint.isAntiAlias = true
        paint.color = Color.argb(58, 12, 16, 20)
        canvas.drawOval(tempRect.left - 1f, tempRect.top + 2.2f, tempRect.right + 1f, tempRect.bottom + 2.6f, paint)

        when (pattern) {
            WingPattern.CLEARWING -> {
                paint.shader = LinearGradient(
                    cx, tempRect.top, cx, tempRect.bottom,
                    tintColor(edgeColor, 0.22f),
                    shadeColor(edgeColor, 0.88f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawOval(tempRect, paint)
                strokePaint.color = Color.argb(54, 110, 118, 126)
                strokePaint.strokeWidth = 0.9f
                canvas.drawArc(tempRect, 14f, 152f, false, strokePaint)
            }
            WingPattern.SPANGLE -> {
                paint.shader = LinearGradient(
                    cx, tempRect.top, cx, tempRect.bottom,
                    tintColor(edgeColor, 0.20f),
                    shadeColor(edgeColor, 0.90f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawOval(tempRect, paint)
                strokePaint.color = markingColor
                strokePaint.strokeWidth = 1.7f
                canvas.drawArc(tempRect, 12f, 156f, false, strokePaint)
                strokePaint.color = tintColor(edgeColor, 0.30f)
                strokePaint.strokeWidth = 1.2f
                canvas.drawArc(
                    RectF(tempRect.left - 1.3f, tempRect.top - 1.3f, tempRect.right + 1.3f, tempRect.bottom + 1.3f),
                    14f, 152f, false, strokePaint
                )
            }
            else -> {
                paint.shader = LinearGradient(
                    cx, tempRect.top, cx, tempRect.bottom,
                    tintColor(edgeColor, 0.22f),
                    shadeColor(edgeColor, 0.88f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawOval(tempRect, paint)

                val inset = if (pattern == WingPattern.OPALINE) 3.6f else 2.5f
                paint.shader = LinearGradient(
                    cx, tempRect.top + inset, cx, tempRect.bottom - inset,
                    tintColor(markingColor, 0.12f),
                    shadeColor(markingColor, 0.78f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawOval(
                    tempRect.left + inset,
                    tempRect.top + inset * 0.65f,
                    tempRect.right - inset,
                    tempRect.bottom - inset * 1.15f,
                    paint
                )
                // Satin highlight crescent along scalloped tip
                strokePaint.color = tintColor(edgeColor, 0.30f)
                strokePaint.strokeWidth = 1.4f
                canvas.drawArc(tempRect, 18f, 144f, false, strokePaint)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // VOLUMETRIC 3D HEAD (with authentic slanted curved crown/nape stripes & smooth sleep tuck!)
    // ---------------------------------------------------------------------------------------------

    private fun drawVolumetricHead(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        headX: Float,
        headY: Float,
        headRot: Float,
        sleepTuck: Float
    ) {
        val headFluff = 1f + pose.fluffAmount * 0.085f + pose.cheekFluff * 0.09f

        canvas.save()
        canvas.translate(headX, headY)
        canvas.rotate(headRot)
        canvas.scale(headFluff, 1f + pose.fluffAmount * 0.06f)

        val cheekPuffPx = pose.cheekFluff * 9.0f

        // Smoothly morph skull silhouette slightly rounder when tucked into night sleep
        tempPath.reset()
        tempPath.moveTo(-48f, -6f)
        tempPath.cubicTo(-46f, -45f, -14f, -59f, 17f, -50f)
        tempPath.cubicTo(44f, -42f, 55f, -14f, 52f, 15f)
        tempPath.cubicTo(49f, 36f, 32f, 45f, 8f, 45f)
        tempPath.cubicTo(-18f, 46f, -41f - cheekPuffPx, 36f, -47f - cheekPuffPx * 0.6f, 16f)
        tempPath.cubicTo(-51f, 6f, -49f, 0f, -48f, -6f)
        tempPath.close()

        val headBase = appearance.headColor
        paint.reset()
        paint.isAntiAlias = true
        // Rich 3D spherical lighting across skull dome
        paint.shader = RadialGradient(
            -16f, -24f, 78f,
            intArrayOf(
                tintColor(headBase, 0.28f),
                headBase,
                shadeColor(headBase, 0.84f),
                shadeColor(headBase, 0.66f)
            ),
            floatArrayOf(0f, 0.44f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        canvas.save()
        canvas.clipPath(tempPath)

        // AUTHENTIC SLANTED CURVED UNDULATING CROWN & NAPE STRIPES
        // On a real budgerigar, forehead/mask is clear, and fine undulating ripples wrap
        // horizontally-diagonally backward-downward across the crown dome and nape (~25–38° slant)!
        if (appearance.wingPattern != WingPattern.CLEARWING) {
            val barColor = when (appearance.wingPattern) {
                WingPattern.CINNAMON -> Color.argb(185, 122, 74, 44)
                WingPattern.GREYWING -> Color.argb(155, 118, 126, 136)
                WingPattern.OPALINE -> Color.argb(95, 36, 40, 44)
                WingPattern.SPANGLE -> Color.argb(120, 38, 42, 46)
                else -> Color.argb(205, 24, 26, 30)
            }
            val paleEdgeColor = Color.argb(115, 255, 255, 248)

            // When tucked in sleep, show more of the striped occiput/back-of-crown
            val startRow = when {
                sleepTuck > 0.45f -> 0
                appearance.wingPattern == WingPattern.OPALINE -> 4
                else -> 1
            }

            for (row in startRow..10) {
                val u = row / 10f
                // Each stripe curves backward & downward along the spherical skull dome!
                val startX = (-14f - sleepTuck * 26f) + u * 22f
                val startY = -54f + u * 52f
                val ctrlX = startX + 26f
                val ctrlY = startY - 6f + u * 10f
                val endX = 56f
                val endY = startY + 26f + u * 12f

                // Delicate pale feather rim immediately above dark ripple
                strokePaint.color = paleEdgeColor
                strokePaint.strokeWidth = 1.2f
                tempPath2.reset()
                tempPath2.moveTo(startX, startY - 1.8f)
                tempPath2.quadTo(ctrlX, ctrlY - 1.8f, endX, endY - 1.8f)
                canvas.drawPath(tempPath2, strokePaint)

                // Crisp wavy slanted budgie undulation bar
                strokePaint.color = barColor
                strokePaint.strokeWidth = 1.55f + u * 0.95f
                tempPath2.reset()
                tempPath2.moveTo(startX, startY)
                tempPath2.quadTo(ctrlX, ctrlY, endX, endY)
                canvas.drawPath(tempPath2, strokePaint)
            }
        }

        // Fine micro-feather texture on skull & cheeks
        canvas.drawRect(-62f, -62f, 62f, 54f, texturePaint)

        // 3D Crown top specular bloom (gives soft plush 3D sphere depth)
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            -18f, -34f, 36f,
            Color.argb(95, 255, 255, 248),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(-18f, -34f, 36f, paint)

        // Soft 3D lower-back head shadow & cool ambient bounce
        paint.shader = RadialGradient(
            34f, 28f, 56f,
            Color.argb(82, 16, 24, 34),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(34f, 28f, 56f, paint)

        // Warm Fresnel rim light curving along forehead & top crown
        strokePaint.color = Color.argb(105, 255, 254, 242)
        strokePaint.strokeWidth = 3.2f
        tempPath2.reset()
        tempPath2.moveTo(-46f, -10f)
        tempPath2.cubicTo(-44f, -42f, -14f, -55f, 14f, -48f)
        canvas.drawPath(tempPath2, strokePaint)

        // Fluffed crown feather tufts when enjoying head scritches
        if (pose.cheekFluff > 0.15f) {
            strokePaint.color = tintColor(headBase, 0.24f)
            strokePaint.strokeWidth = 2.4f
            for (k in 0..5) {
                val a = (-130f + k * 15f) * (PI.toFloat() / 180f)
                val r1 = 43f
                val r2 = 43f + pose.cheekFluff * 8f
                canvas.drawLine(cos(a) * r1, sin(a) * r1 - 4f, cos(a) * r2, sin(a) * r2 - 4f, strokePaint)
            }
        }

        canvas.restore()

        // Smoothly fade facial features away as head turns backward into wing during night sleep
        val faceAlpha = ((1f - sleepTuck * 1.45f) * 255).toInt().coerceIn(0, 255)
        if (faceAlpha > 8) {
            canvas.saveLayerAlpha(-72f, -54f, 44f, 54f, faceAlpha)
            drawCheekPatchAndThroatSpots(canvas, appearance, pose)
            draw3DCereAndBeak(canvas, appearance, pose)
            draw3DGlossyEye(canvas, appearance, pose)
            canvas.restore()
        }

        canvas.restore()
    }

    private fun drawSleepShoulderOverlap(
        canvas: Canvas,
        appearance: BudgieAppearance,
        sleepTuck: Float,
        breathe: Float
    ) {
        val alpha = (((sleepTuck - 0.35f) / 0.65f) * 255).toInt().coerceIn(0, 255)
        canvas.saveLayerAlpha(186f, 126f, 276f, 204f, alpha)
        val col = appearance.upperBodyColor
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            234f, 162f + breathe, 34f,
            tintColor(col, 0.16f),
            shadeColor(col, 0.78f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(206f, 138f + breathe, 260f, 182f + breathe, paint)
        canvas.restore()
    }

    private fun drawCheekPatchAndThroatSpots(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose
    ) {
        val cheekScale = 1f + pose.cheekFluff * 0.24f
        canvas.save()
        canvas.translate(-12f, 15f)
        canvas.rotate(-14f)
        canvas.scale(cheekScale, cheekScale)

        // Soft ambient shadow under cheek tuft
        paint.reset()
        paint.isAntiAlias = true
        paint.color = Color.argb(44, 14, 18, 30)
        canvas.drawOval(-11f, -5f, 12.5f, 8.5f, paint)

        // Iridescent 3D cheek patch
        paint.shader = LinearGradient(
            -11f, -6f, 12f, 8f,
            intArrayOf(tintColor(appearance.cheekColor, 0.32f), appearance.cheekColor, shadeColor(appearance.cheekColor, 0.72f)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(-11.5f, -6.5f, 12f, 7f, paint)

        // Silky iridescent feather wisps
        strokePaint.color = Color.argb(110, 255, 255, 255)
        strokePaint.strokeWidth = 1.0f
        canvas.drawLine(-7f, -2.5f, 8f, -1.5f, strokePaint)
        canvas.drawLine(-6f, 1.8f, 7f, 2.8f, strokePaint)
        canvas.restore()

        if (appearance.throatSpots != ThroatSpotStyle.NONE && appearance.wingPattern != WingPattern.CLEARWING) {
            val spotColor = when (appearance.wingPattern) {
                WingPattern.CINNAMON -> 0xFF6B4229.toInt()
                WingPattern.GREYWING -> 0xFF707882.toInt()
                else -> 0xFF1B1E22.toInt()
            }
            val spotRadius = if (appearance.throatSpots == ThroatSpotStyle.SUBTLE) 2.5f else 3.8f
            val spots = listOf(Pair(-29f, 26f), Pair(-19f, 31f), Pair(-7f, 32f), Pair(5f, 29f))
            paint.reset()
            paint.isAntiAlias = true
            paint.color = spotColor
            for ((sx, sy) in spots) {
                canvas.drawOval(sx - spotRadius, sy - spotRadius * 1.15f, sx + spotRadius, sy + spotRadius * 1.15f, paint)
                if (appearance.wingPattern == WingPattern.SPANGLE) {
                    paint.color = appearance.headColor
                    canvas.drawCircle(sx, sy, spotRadius * 0.45f, paint)
                    paint.color = spotColor
                }
            }
        }
    }

    private fun draw3DCereAndBeak(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose
    ) {
        val beakOpen = pose.beakOpen
        val grind = pose.beakGrindOffset

        val beakLight = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFF7D8AA.toInt() else 0xFFEFE2B6.toInt()
        val beakMid = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFE0AC72.toInt() else 0xFFC7B583.toInt()
        val beakDark = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFA67240.toInt() else 0xFF7A6D4A.toInt()

        if (beakOpen > 0.08f) {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = 0xFF7D2E39.toInt()
            canvas.drawOval(-58f, 4f, -40f, 14f + beakOpen * 11f, paint)
            paint.color = 0xFFC96876.toInt()
            canvas.drawOval(-53f, 8f + beakOpen * 3f, -43f, 14f + beakOpen * 7f, paint)
        }

        // Lower mandible with 3D cylindrical shadow
        canvas.save()
        canvas.translate(-42f + grind * 1.8f, 12f + beakOpen * 4f)
        canvas.rotate(-beakOpen * 32f)
        tempPath.reset()
        tempPath.moveTo(2f, -3f)
        tempPath.cubicTo(-8f, -2f, -15f, 3f, -12f, 9f)
        tempPath.cubicTo(-6f, 12f, 4f, 8f, 6f, 1f)
        tempPath.close()
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(-14f, -2f, 4f, 11f, beakMid, beakDark, Shader.TileMode.CLAMP)
        canvas.drawPath(tempPath, paint)
        canvas.restore()

        // Sculpted 3D Hooked Upper Mandible
        canvas.save()
        canvas.translate(-44f, 0f)
        canvas.rotate(beakOpen * 10f)
        tempPath.reset()
        tempPath.moveTo(4f, -6f)
        tempPath.cubicTo(-10f, -5f, -22f, 3f, -18.5f, 19.5f)
        tempPath.cubicTo(-12f, 15.5f, -7f, 11f, 2f, 10f)
        tempPath.cubicTo(6f, 5f, 7f, -2f, 4f, -6f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            -19f, -5f, 5f, 18f,
            intArrayOf(beakLight, beakMid, beakDark),
            floatArrayOf(0f, 0.50f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        // Shadow cast by fleshy cere onto top of beak
        canvas.save()
        canvas.clipPath(tempPath)
        paint.shader = LinearGradient(0f, -7f, 0f, 2f, Color.argb(95, 24, 18, 12), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(-22f, -8f, 8f, 4f, paint)
        canvas.restore()

        // Glossy keratin specular ridge highlight
        strokePaint.color = Color.argb(165, 255, 253, 244)
        strokePaint.strokeWidth = 2.0f
        tempPath2.reset()
        tempPath2.moveTo(-1f, -3f)
        tempPath2.cubicTo(-10f, -1f, -15.5f, 5f, -15.5f, 13.5f)
        canvas.drawPath(tempPath2, strokePaint)
        canvas.restore()

        // Plump 3D Fleshy Cere with glossy cushion lighting & realistic nostril
        val cereBase = appearance.cereType.colorArgb
        tempPath.reset()
        tempPath.moveTo(-48.5f, -11.5f)
        tempPath.cubicTo(-43f, -17f, -34.5f, -13.5f, -33.5f, -5f)
        tempPath.cubicTo(-35f, 0.5f, -45.5f, 1.5f, -51.5f, -3f)
        tempPath.cubicTo(-53.5f, -6.5f, -51.5f, -10.5f, -48.5f, -11.5f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            -44.5f, -10.5f, 15f,
            intArrayOf(tintColor(cereBase, 0.44f), cereBase, shadeColor(cereBase, 0.62f)),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        // Recessed oval nostril opening with subtle inner shadow
        paint.shader = null
        paint.color = Color.argb(195, 20, 20, 28)
        canvas.drawOval(-44.6f, -10.3f, -41.0f, -7.2f, paint)
        // Specular wet sheen on cere cushion
        paint.color = Color.argb(150, 255, 255, 255)
        canvas.drawOval(-47.8f, -9.8f, -45.2f, -7.8f, paint)
    }

    private fun draw3DGlossyEye(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose
    ) {
        val ex = -21f
        val ey = -13f
        val eyeRadius = 9.4f

        // Recessed orbital socket shadow (gives authentic 3D eye depth in skull!)
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            ex + 1f, ey + 1f, eyeRadius + 5.5f,
            Color.argb(72, 22, 24, 28),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(ex + 1f, ey + 1f, eyeRadius + 5.5f, paint)

        // Textured pale scaly orbital eye-ring
        paint.shader = RadialGradient(
            ex - 2f, ey - 2f, eyeRadius + 2.4f,
            if (appearance.eyeType == EyeType.RUBY_RED) 0xFFF3D4D6.toInt() else 0xFFE6EAE4.toInt(),
            if (appearance.eyeType == EyeType.RUBY_RED) 0xFFD2A4A8.toInt() else 0xFFB8BEB8.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(ex, ey, eyeRadius + 2.2f, paint)

        val closeAmount = maxOf(pose.blinkAmount, pose.drowsiness * 0.85f).coerceIn(0f, 1f)

        if (closeAmount > 0.88f) {
            paint.shader = RadialGradient(
                ex - 2f, ey - 3f, eyeRadius + 1f,
                tintColor(appearance.headColor, 0.12f),
                shadeColor(appearance.headColor, 0.80f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(ex, ey, eyeRadius + 0.8f, paint)

            strokePaint.color = Color.argb(190, 38, 38, 44)
            strokePaint.strokeWidth = 2.0f
            val smileCurve = if (pose.pettingIntensity > 0.1f) -1f else 1f
            tempPath.reset()
            tempPath.moveTo(ex - eyeRadius + 1f, ey + 1f)
            tempPath.quadTo(ex, ey + 1f + smileCurve * 4.5f, ex + eyeRadius - 1f, ey + 1f)
            canvas.drawPath(tempPath, strokePaint)
            return
        }

        // 3D Glossy Eyeball
        when (appearance.eyeType) {
            EyeType.RUBY_RED -> {
                paint.shader = RadialGradient(
                    ex - 2.2f, ey - 2.4f, eyeRadius,
                    intArrayOf(0xFFE84352.toInt(), 0xFFA41724.toInt(), 0xFF47060D.toInt()),
                    floatArrayOf(0f, 0.56f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(ex, ey, eyeRadius, paint)
                paint.shader = null
                paint.color = 0xFF330308.toInt()
                val pupilR = eyeRadius * (0.58f - pose.eyePinAmount * 0.26f)
                canvas.drawCircle(ex, ey, pupilR, paint)
            }
            EyeType.BABY_BLACK -> {
                paint.shader = RadialGradient(
                    ex - 2.2f, ey - 2.2f, eyeRadius,
                    intArrayOf(0xFF323742.toInt(), 0xFF101318.toInt(), 0xFF06070A.toInt()),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(ex, ey, eyeRadius, paint)
            }
            EyeType.NATURAL_IRIS -> {
                paint.shader = null
                paint.color = 0xFF191C21.toInt()
                canvas.drawCircle(ex, ey, eyeRadius, paint)
                // Adult ivory iris with subtle 3D inner-outer tonal ring
                paint.shader = RadialGradient(
                    ex, ey, eyeRadius * 0.87f,
                    intArrayOf(0xFFD5DAD2.toInt(), 0xFFF2F4EC.toInt(), 0xFFC5CBC3.toInt()),
                    floatArrayOf(0.55f, 0.82f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(ex, ey, eyeRadius * 0.87f, paint)
                // Dynamic pinning glossy pupil
                val pupilR = eyeRadius * (0.63f - pose.eyePinAmount * 0.28f)
                paint.shader = RadialGradient(
                    ex - 1.5f, ey - 1.8f, pupilR,
                    intArrayOf(0xFF2B303A.toInt(), 0xFF07080B.toInt()),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(ex, ey, pupilR, paint)
            }
        }

        // Moist curved sky reflection arc along lower cornea (signature photorealistic 3D eye cue!)
        strokePaint.color = Color.argb(88, 178, 222, 255)
        strokePaint.strokeWidth = 1.6f
        canvas.drawArc(
            RectF(ex - eyeRadius * 0.7f, ey - eyeRadius * 0.7f, ex + eyeRadius * 0.7f, ey + eyeRadius * 0.7f),
            24f, 115f, false, strokePaint
        )

        // Primary curved studio window catchlight + crisp pinpoint sparkle
        paint.shader = null
        paint.color = Color.argb(246, 255, 255, 255)
        canvas.drawOval(ex - 5.2f, ey - 5.4f, ex - 0.6f, ey - 1.2f, paint)
        paint.color = Color.argb(165, 232, 246, 255)
        canvas.drawCircle(ex + 3.0f, ey + 3.0f, 1.25f, paint)

        // Volumetric 3D upper & lower eyelids during blink / drowsy state
        if (closeAmount > 0.03f) {
            canvas.save()
            tempPath.reset()
            tempPath.addCircle(ex, ey, eyeRadius + 1.3f, Path.Direction.CW)
            canvas.clipPath(tempPath)

            val topLidY = ey - eyeRadius - 1f + (eyeRadius * 1.48f) * closeAmount
            paint.shader = LinearGradient(
                ex, ey - eyeRadius, ex, topLidY,
                tintColor(appearance.headColor, 0.14f),
                shadeColor(appearance.headColor, 0.78f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(ex - eyeRadius - 2f, ey - eyeRadius - 2f, ex + eyeRadius + 2f, topLidY, paint)

            val botLidY = ey + eyeRadius + 1f - (eyeRadius * 0.68f) * closeAmount
            paint.shader = null
            paint.color = shadeColor(appearance.headColor, 0.85f)
            canvas.drawRect(ex - eyeRadius - 2f, botLidY, ex + eyeRadius + 2f, ey + eyeRadius + 2f, paint)

            strokePaint.color = Color.argb(155, 42, 42, 48)
            strokePaint.strokeWidth = 1.4f
            canvas.drawLine(ex - eyeRadius, topLidY, ex + eyeRadius, topLidY, strokePaint)
            canvas.restore()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // PROPS: 3D Seed Bowl, Water Cup, Petting Particles, Sleep Zzz, Hungry/Thirsty Bubble
    // ---------------------------------------------------------------------------------------------

    private fun drawSeedBowl(canvas: Canvas, pose: BudgiePose) {
        val alpha = (minOf(1f, pose.eatProgress * 2.5f) * 255).toInt().coerceIn(0, 255)
        canvas.saveLayerAlpha(40f, 220f, 180f, 340f, alpha)

        tempPath.reset()
        tempPath.moveTo(64f, 272f)
        tempPath.lineTo(140f, 272f)
        tempPath.cubicTo(136f, 304f, 120f, 314f, 102f, 314f)
        tempPath.cubicTo(84f, 314f, 68f, 304f, 64f, 272f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            64f, 272f, 140f, 314f,
            intArrayOf(0xFFE39868.toInt(), 0xFFC36D3E.toInt(), 0xFF8C4522.toInt()),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        paint.shader = null
        paint.color = 0xFF7D3C1D.toInt()
        canvas.drawOval(64f, 264f, 140f, 281f, paint)

        val seedColors = intArrayOf(0xFFF0D57A.toInt(), 0xFFD9B253.toInt(), 0xFFF7E5A2.toInt(), 0xFFC5963C.toInt())
        for (i in 0..16) {
            val sx = 74f + (i * 19 % 56)
            val sy = 267f + (i * 7 % 10)
            paint.color = seedColors[i % seedColors.size]
            canvas.drawOval(sx - 4f, sy - 2.4f, sx + 4f, sy + 2.4f, paint)
        }

        val t = (pose.timeSec * 2.6f) % 1f
        for (h in 0..3) {
            val ht = (t + h * 0.25f) % 1f
            val hx = 104f + (h - 1.5f) * 26f * ht
            val hy = 264f - sin(ht * PI.toFloat()) * 34f
            paint.color = Color.argb(((1f - ht) * 220).toInt(), 238, 206, 118)
            canvas.drawOval(hx - 3f, hy - 1.5f, hx + 3f, hy + 1.5f, paint)
        }
        canvas.restore()
    }

    private fun drawWaterCup(canvas: Canvas, pose: BudgiePose) {
        val alpha = (minOf(1f, pose.drinkProgress * 2.5f) * 255).toInt().coerceIn(0, 255)
        canvas.saveLayerAlpha(40f, 210f, 180f, 340f, alpha)

        tempPath.reset()
        tempPath.moveTo(64f, 272f)
        tempPath.lineTo(140f, 272f)
        tempPath.cubicTo(136f, 304f, 120f, 314f, 102f, 314f)
        tempPath.cubicTo(84f, 314f, 68f, 304f, 64f, 272f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            64f, 272f, 140f, 314f,
            intArrayOf(0xFFFFFFFF.toInt(), 0xFFDCE9F2.toInt(), 0xFFAEC5D6.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        paint.shader = RadialGradient(100f, 272f, 38f, 0xFF88D9F8.toInt(), 0xFF399AD1.toInt(), Shader.TileMode.CLAMP)
        canvas.drawOval(67f, 265f, 137f, 280f, paint)

        val rPhase = (pose.timeSec * 1.9f) % 1f
        strokePaint.color = Color.argb(((1f - rPhase) * 210).toInt(), 255, 255, 255)
        strokePaint.strokeWidth = 1.6f
        val rx = 6f + rPhase * 26f
        val ry = 2f + rPhase * 5.5f
        canvas.drawOval(102f - rx, 272f - ry, 102f + rx, 272f + ry, strokePaint)

        for (d in 0..2) {
            val dt = (rPhase + d * 0.33f) % 1f
            val dx = 102f + (d - 1) * 18f * dt
            val dy = 262f - sin(dt * PI.toFloat()) * 28f
            paint.shader = null
            paint.color = Color.argb(((1f - dt) * 210).toInt(), 132, 214, 248)
            canvas.drawCircle(dx, dy, 2.8f, paint)
        }
        canvas.restore()
    }

    private fun drawPettingParticles(canvas: Canvas, pose: BudgiePose) {
        val intensity = pose.pettingIntensity
        for (i in 0..3) {
            val phase = (pose.timeSec * 0.9f + i * 0.25f) % 1f
            val px = 152f + i * 24f + sin(phase * 6f + i) * 10f
            val py = 82f - phase * 58f
            val a = ((1f - phase) * intensity * 215).toInt().coerceIn(0, 255)
            drawMiniHeart(canvas, px, py, 6.5f + (i % 2) * 2f, Color.argb(a, 240, 114, 136))
        }
    }

    private fun drawMiniHeart(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        tempPath2.reset()
        tempPath2.moveTo(cx, cy + size * 0.6f)
        tempPath2.cubicTo(cx - size, cy, cx - size * 0.95f, cy - size * 0.9f, cx, cy - size * 0.3f)
        tempPath2.cubicTo(cx + size * 0.95f, cy - size * 0.9f, cx + size, cy, cx, cy + size * 0.6f)
        tempPath2.close()
        paint.reset()
        paint.isAntiAlias = true
        paint.color = color
        canvas.drawPath(tempPath2, paint)
    }

    private fun drawSleepParticles(canvas: Canvas, pose: BudgiePose) {
        paint.reset()
        paint.isAntiAlias = true
        paint.textAlign = Paint.Align.CENTER
        paint.isFakeBoldText = true
        for (i in 0..2) {
            val p = (pose.timeSec * 0.38f + i * 0.33f) % 1f
            val zx = 248f + p * 34f + sin(p * 4f) * 6f
            val zy = 104f - p * 64f
            val alpha = (sin(p * PI.toFloat()) * 190).toInt().coerceIn(0, 255)
            paint.color = if (pose.isNightAmbiance) Color.argb(alpha, 210, 226, 255) else Color.argb(alpha, 96, 118, 146)
            paint.textSize = 15f + i * 4f
            canvas.drawText("z", zx, zy, paint)
        }
    }

    private fun drawNeedBubble(canvas: Canvas, pose: BudgiePose) {
        val bob = sin(pose.timeSec * 3.2f) * 3.5f
        val bx = 94f
        val by = 82f + bob

        paint.reset()
        paint.isAntiAlias = true
        paint.color = Color.argb(236, 255, 255, 255)
        canvas.drawCircle(bx, by, 26f, paint)
        canvas.drawCircle(bx + 26f, by + 20f, 6.5f, paint)
        canvas.drawCircle(bx + 36f, by + 29f, 3.8f, paint)

        strokePaint.color = Color.argb(70, 50, 90, 62)
        strokePaint.strokeWidth = 1.6f
        canvas.drawCircle(bx, by, 26f, strokePaint)

        if (pose.showHungryHint) {
            paint.color = 0xFFDAA438.toInt()
            for (k in -1..1) {
                canvas.drawOval(bx - 8f + k * 6f, by - 9f + abs(k) * 3f, bx - 1f + k * 6f, by + 3f + abs(k) * 3f, paint)
            }
            strokePaint.color = 0xFF7B5B25.toInt()
            strokePaint.strokeWidth = 2.2f
            canvas.drawLine(bx, by + 3f, bx, by + 13f, strokePaint)
        } else if (pose.showThirstyHint) {
            tempPath2.reset()
            tempPath2.moveTo(bx, by - 13f)
            tempPath2.cubicTo(bx + 12f, by + 2f, bx + 11f, by + 13f, bx, by + 13f)
            tempPath2.cubicTo(bx - 11f, by + 13f, bx - 12f, by + 2f, bx, by - 13f)
            tempPath2.close()
            paint.color = 0xFF39A3E0.toInt()
            canvas.drawPath(tempPath2, paint)
            paint.color = Color.argb(175, 255, 255, 255)
            canvas.drawCircle(bx - 3.5f, by + 2f, 2.4f, paint)
        }
    }

    private fun drawSoftFeatherFringe(
        canvas: Canvas,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        color: Int,
        dirX: Float
    ) {
        strokePaint.color = Color.argb(85, Color.red(color), Color.green(color), Color.blue(color))
        strokePaint.strokeWidth = 2.2f
        for (i in 0..8) {
            val t = i / 8f
            val x = x0 + (x1 - x0) * t - sin(t * PI.toFloat()) * 10f
            val y = y0 + (y1 - y0) * t
            canvas.drawLine(x, y, x + dirX * 4.5f, y + 4f, strokePaint)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // MICRO-TEXTURES & COLOR MATH
    // ---------------------------------------------------------------------------------------------

    private fun createFeatherMicroShader(): BitmapShader {
        val w = 96
        val h = 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(2026)

        for (i in 0 until 520) {
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            val len = 6f + rng.nextFloat() * 14f
            val bright = rng.nextBoolean()
            p.color = if (bright) Color.argb(58, 255, 255, 252) else Color.argb(52, 16, 20, 22)
            p.strokeWidth = 0.85f + rng.nextFloat() * 0.85f
            c.drawLine(x, y, x + 2.2f, y + len, p)
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun createBarkMicroShader(): BitmapShader {
        val w = 96
        val h = 48
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(888)
        for (i in 0 until 180) {
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            val len = 10f + rng.nextFloat() * 24f
            p.color = if (rng.nextBoolean()) Color.argb(66, 36, 20, 10) else Color.argb(48, 232, 200, 164)
            p.strokeWidth = 1.25f
            c.drawLine(x, y, x + len, y + rng.nextFloat() * 2f - 1f, p)
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun shadeColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private fun tintColor(color: Int, amount: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * amount).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * amount).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), r, g, b)
    }

    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val r = (Color.red(c1) * (1f - t) + Color.red(c2) * t).toInt()
        val g = (Color.green(c1) * (1f - t) + Color.green(c2) * t).toInt()
        val b = (Color.blue(c1) * (1f - t) + Color.blue(c2) * t).toInt()
        return Color.argb(255, r, g, b)
    }
}
