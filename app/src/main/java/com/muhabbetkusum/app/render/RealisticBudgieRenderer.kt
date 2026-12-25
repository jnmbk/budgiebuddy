package com.muhabbetkusum.app.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.EyeType
import com.muhabbetkusum.app.model.ThroatSpotStyle
import com.muhabbetkusum.app.model.WingPattern
import com.muhabbetkusum.app.model.BudgiePose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-craft 60 FPS realistic feathered budgerigar (Melopsittacus undulatus) renderer.
 *
 * Uses procedural directional feather-barb micro-textures, volumetric 3D studio shading,
 * individual overlapping scalloped wing coverts & flight feathers, anatomical cere/beak/eye-pinning,
 * one-foot belly tucking, night head-under-wing sleep pose, and natural perch/seed/water props.
 */
class RealisticBudgieRenderer {

    private val featherShader: BitmapShader = createFeatherTextureShader()
    private val barkShader: BitmapShader = createBarkTextureShader()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val texturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = featherShader
        alpha = 46
    }
    private val barkTexturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = barkShader
        alpha = 70
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val tempPath = Path()
    private val tempPath2 = Path()
    private val tempRect = RectF()
    private val shaderMatrix = Matrix()

    /**
     * Renders the budgerigar centered in [bounds] onto [canvas].
     * Coordinates inside the canonical space are normalized to a 400 x 440 virtual studio stage.
     */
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

        // Subtle shudder when shaking feathers
        val shudderX = pose.shudderOffsetX * 5.5f
        val breathScaleX = 1f + sin(pose.breathPhase) * 0.014f + pose.fluffAmount * 0.085f
        val breathScaleY = 1f + sin(pose.breathPhase) * 0.011f + pose.fluffAmount * 0.055f

        // Forward lean when eating seeds or drinking water
        val leanAngle = when {
            pose.eatProgress > 0.01f -> -22f * sin(minOf(1f, pose.eatProgress * 2.2f) * PI.toFloat() * 0.5f) -
                7f * abs(sin(pose.timeSec * 16f)) * pose.eatProgress
            pose.drinkProgress > 0.01f -> {
                // First half: dip beak to cup; second half: tilt head UP to swallow like a real bird!
                val cycle = (pose.timeSec * 1.15f) % 1f
                if (cycle < 0.52f) -24f * sin((cycle / 0.52f) * PI.toFloat()) * pose.drinkProgress
                else 14f * sin(((cycle - 0.52f) / 0.48f) * PI.toFloat()) * pose.drinkProgress
            }
            else -> 0f
        }

        // 1. Far wing (visible when flapping energetically)
        if (pose.wingFlapAngle > 0.04f) {
            drawFarFlappingWing(canvas, appearance, pose, shudderX)
        }

        // 2. Long tapered budgie tail (behind perch & body)
        drawTail(canvas, appearance, pose, shudderX, leanAngle)

        // 3. Natural wooden perch branch
        if (drawPerch) {
            drawWoodenPerch(canvas, pose)
        }

        // 4. Feet gripping perch (with authentic one-foot belly tuck!)
        drawFeet(canvas, appearance, pose, shudderX)

        // 5. Main articulated bird body + wing + head
        canvas.save()
        canvas.translate(198f + shudderX, 304f) // pivot at perch grip
        canvas.rotate(leanAngle)
        canvas.translate(-198f, -304f)

        // Volumetric body (Upper Back/Mantle + Lower Belly/Chest smoothly blended)
        drawBody(canvas, appearance, pose, breathScaleX, breathScaleY)

        // Layered scalloped realistic wing (with stretch / flap / fluff articulation)
        drawNearWing(canvas, appearance, pose, breathScaleX, breathScaleY)

        // Head (either normal awake/napping/preening head OR tucked-under-wing night sleep pose)
        if (pose.sleepTuckAmount > 0.65f) {
            drawSleepingTuckedHead(canvas, appearance, pose)
        } else {
            drawHead(canvas, appearance, pose)
        }

        canvas.restore()

        // 6. Interactive props (Seed bowl, Water cup, Petting sparkles/hearts, Sleep Zzz, Hungry/Thirsty hint)
        if (drawProps) {
            if (pose.eatProgress > 0.02f) {
                drawSeedBowl(canvas, pose)
            }
            if (pose.drinkProgress > 0.02f) {
                drawWaterCup(canvas, pose)
            }
            if (pose.pettingIntensity > 0.05f) {
                drawPettingParticles(canvas, pose)
            }
            if (pose.sleepTuckAmount > 0.4f || pose.drowsiness > 0.75f) {
                drawSleepParticles(canvas, pose)
            }
            if ((pose.showHungryHint || pose.showThirstyHint) && pose.sleepTuckAmount < 0.3f &&
                pose.eatProgress < 0.05f && pose.drinkProgress < 0.05f
            ) {
                drawNeedBubble(canvas, pose)
            }
        }

        // Subtle warm twilight wash at night so the bird feels cozy and naturally lit
        if (pose.isNightAmbiance) {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = Color.argb(26, 20, 34, 72)
            canvas.drawRect(0f, 0f, stageW, stageH, paint)
        }

        canvas.restore()
    }

    /**
     * Renders a clean standalone bitmap snapshot (used by Home Screen Widget & preset thumbnails).
     */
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
    // TAIL
    // ---------------------------------------------------------------------------------------------

    private fun drawTail(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        shudderX: Float,
        leanAngle: Float
    ) {
        val tailBase = appearance.tailColor
        val tailDark = shadeColor(tailBase, 0.62f)
        val tailMid = shadeColor(tailBase, 0.88f)
        val tailLight = tintColor(tailBase, 0.25f)

        val breathBob = sin(pose.breathPhase - 0.5f) * 1.4f
        val wag = pose.tailWagDeg + breathBob + leanAngle * 0.55f

        canvas.save()
        canvas.translate(226f + shudderX, 276f)
        canvas.rotate(wag)

        val fanSpread = pose.tailFan * 12f

        // Outer shorter lateral rectrices (left & right stepped tail feathers)
        for (side in listOf(-1f, 1f)) {
            canvas.save()
            canvas.rotate(side * (5f + fanSpread))
            tempPath.reset()
            tempPath.moveTo(-6f, 0f)
            tempPath.cubicTo(-8f + side * 6f, 44f, 18f + side * 10f, 96f, 44f + side * 12f, 114f)
            tempPath.cubicTo(30f + side * 10f, 116f, 6f + side * 6f, 66f, 8f, 0f)
            tempPath.close()

            paint.reset()
            paint.isAntiAlias = true
            paint.shader = LinearGradient(0f, 0f, 44f, 114f, tailMid, tailLight, Shader.TileMode.CLAMP)
            canvas.drawPath(tempPath, paint)
            canvas.restore()
        }

        // Main central long budgerigar tail feather (slender tapered parakeet silhouette)
        tempPath.reset()
        tempPath.moveTo(-10f, -4f)
        tempPath.cubicTo(4f, 48f, 34f, 108f, 62f, 146f)
        tempPath.cubicTo(52f, 149f, 40f, 134f, 24f, 104f)
        tempPath.cubicTo(8f, 70f, -4f, 32f, 10f, -4f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            -4f, 0f, 62f, 146f,
            intArrayOf(tailDark, tailBase, tailLight, tailDark),
            floatArrayOf(0f, 0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        // Subtle feather micro-texture on tail
        canvas.save()
        canvas.clipPath(tempPath)
        canvas.drawRect(-16f, -8f, 74f, 154f, texturePaint)
        canvas.restore()

        // Delicate central rachis (feather shaft highlight)
        strokePaint.color = Color.argb(95, 255, 255, 255)
        strokePaint.strokeWidth = 1.4f
        canvas.drawLine(0f, 4f, 54f, 138f, strokePaint)

        // Under-tail covert fluff where tail meets rump
        paint.reset()
        paint.isAntiAlias = true
        paint.color = shadeColor(appearance.lowerBodyColor, 0.84f)
        canvas.drawOval(-16f, -12f, 18f, 24f, paint)

        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------------
    // WOODEN PERCH BRANCH
    // ---------------------------------------------------------------------------------------------

    private fun drawWoodenPerch(canvas: Canvas, pose: BudgiePose) {
        tempPath.reset()
        tempPath.moveTo(40f, 314f)
        tempPath.cubicTo(128f, 298f, 258f, 298f, 358f, 314f)
        tempPath.cubicTo(364f, 316f, 364f, 328f, 354f, 332f)
        tempPath.cubicTo(256f, 319f, 130f, 320f, 44f, 333f)
        tempPath.cubicTo(34f, 330f, 34f, 318f, 40f, 314f)
        tempPath.close()

        // Drop shadow under branch
        paint.reset()
        paint.isAntiAlias = true
        paint.color = Color.argb(38, 25, 18, 12)
        canvas.save()
        canvas.translate(0f, 6f)
        canvas.drawPath(tempPath, paint)
        canvas.restore()

        // Cylindrical wood lighting gradient
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            200f, 298f, 200f, 334f,
            intArrayOf(0xFFA77E58.toInt(), 0xFF835B3A.toInt(), 0xFF5D3E25.toInt(), 0xFF472F1B.toInt()),
            floatArrayOf(0f, 0.35f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        // Bark texture overlay
        canvas.save()
        canvas.clipPath(tempPath)
        canvas.drawRect(30f, 294f, 370f, 340f, barkTexturePaint)

        // Fine bark grain highlights & knot
        strokePaint.color = Color.argb(65, 245, 224, 195)
        strokePaint.strokeWidth = 1.3f
        canvas.drawLine(64f, 309f, 152f, 304f, strokePaint)
        canvas.drawLine(218f, 305f, 326f, 311f, strokePaint)

        strokePaint.color = Color.argb(75, 52, 32, 16)
        strokePaint.strokeWidth = 1.6f
        canvas.drawOval(RectF(276f, 310f, 294f, 319f), strokePaint)
        canvas.restore()

        // Small organic twig & two fresh leaves on right end of perch
        strokePaint.color = 0xFF6B482C.toInt()
        strokePaint.strokeWidth = 4.2f
        canvas.drawLine(328f, 310f, 352f, 292f, strokePaint)

        drawLeaf(canvas, 352f, 292f, -34f, 17f, if (pose.isNightAmbiance) 0xFF3E6B47.toInt() else 0xFF589C57.toInt())
        drawLeaf(canvas, 344f, 298f, 22f, 14f, if (pose.isNightAmbiance) 0xFF335B3C.toInt() else 0xFF468548.toInt())

        // Ambient occlusion shadow where bird's feet & belly sit on the branch
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            195f, 306f, 52f,
            Color.argb(72, 32, 20, 10),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(146f, 296f, 248f, 322f, paint)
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
        paint.shader = LinearGradient(0f, -size * 0.4f, size * 1.5f, size * 0.4f, tintColor(color, 0.2f), shadeColor(color, 0.78f), Shader.TileMode.CLAMP)
        canvas.drawPath(tempPath2, paint)
        strokePaint.color = Color.argb(90, 230, 255, 220)
        strokePaint.strokeWidth = 1f
        canvas.drawLine(2f, 0f, size * 1.25f, 0f, strokePaint)
        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------------
    // ZYGODACTYL FEET (with authentic One-Foot Tucking & Leg Stretch)
    // ---------------------------------------------------------------------------------------------

    private fun drawFeet(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        shudderX: Float
    ) {
        val isPinkFoot = appearance.eyeType == EyeType.RUBY_RED || appearance.wingPattern == WingPattern.PIED
        val footBase = if (isPinkFoot) 0xFFE3B1B5.toInt() else 0xFFA2A8B2.toInt()
        val footDark = shadeColor(footBase, 0.68f)
        val clawColor = if (isPinkFoot) 0xFFD9C7BE.toInt() else 0xFF474B52.toInt()

        // Left supporting foot (always gripping perch)
        drawSingleGrippingFoot(canvas, 174f + shudderX, 303f, footBase, footDark, clawColor)

        // Right foot: either gripping perch, tucked into belly feathers, or stretched backward with wing!
        if (pose.wingStretch > 0.15f) {
            // Classic budgie wing + leg stretch!
            val stretch = pose.wingStretch
            canvas.save()
            canvas.translate(212f + shudderX + stretch * 28f, 296f + stretch * 16f)
            canvas.rotate(-34f * stretch)
            strokePaint.color = footBase
            strokePaint.strokeWidth = 6.2f
            canvas.drawLine(0f, -14f, 18f, 16f, strokePaint)
            // Fanned stretched toes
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
            canvas.saveLayerAlpha(185f + shudderX, 270f, 250f + shudderX, 336f, alpha)
            drawSingleGrippingFoot(canvas, 212f + shudderX, 303f - liftY, footBase, footDark, clawColor)
            canvas.restore()
        }
    }

    private fun drawSingleGrippingFoot(
        canvas: Canvas,
        x: Float,
        y: Float,
        footBase: Int,
        footDark: Int,
        clawColor: Int
    ) {
        // Short ankle emerging from belly down
        strokePaint.color = footDark
        strokePaint.strokeWidth = 7.2f
        canvas.drawLine(x, y - 10f, x, y + 1f, strokePaint)
        strokePaint.color = footBase
        strokePaint.strokeWidth = 5.4f
        canvas.drawLine(x, y - 10f, x, y + 1f, strokePaint)

        // Two front zygodactyl toes wrapping smoothly around branch
        val toeOffsets = listOf(-8f, 5f)
        for (tx in toeOffsets) {
            tempPath.reset()
            tempPath.moveTo(x + tx * 0.35f, y)
            tempPath.cubicTo(x + tx - 2f, y + 6f, x + tx - 1f, y + 14f, x + tx + 2f, y + 16f)

            strokePaint.color = footDark
            strokePaint.strokeWidth = 6.2f
            canvas.drawPath(tempPath, strokePaint)

            strokePaint.color = footBase
            strokePaint.strokeWidth = 4.4f
            canvas.drawPath(tempPath, strokePaint)

            // Fine toe scale lines
            strokePaint.color = Color.argb(65, 255, 255, 255)
            strokePaint.strokeWidth = 1.1f
            canvas.drawLine(x + tx - 2f, y + 6f, x + tx + 1f, y + 6f, strokePaint)
            canvas.drawLine(x + tx - 2f, y + 11f, x + tx + 1f, y + 11f, strokePaint)

            // Curved tiny claw
            strokePaint.color = clawColor
            strokePaint.strokeWidth = 2.0f
            canvas.drawLine(x + tx + 2f, y + 16f, x + tx + 4.5f, y + 19.5f, strokePaint)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // BODY (Upper Back / Mantle + Lower Belly / Chest with organic feathered blending)
    // ---------------------------------------------------------------------------------------------

    private fun drawBody(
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

        // Realistic streamlined budgerigar torso silhouette
        tempPath.reset()
        tempPath.moveTo(156f, 140f) // throat / upper chest transition
        tempPath.cubicTo(122f, 174f, 118f, 246f, 152f, 286f) // plump rounded breast
        tempPath.cubicTo(174f, 309f, 214f, 310f, 236f, 286f) // soft lower belly above perch
        tempPath.cubicTo(260f, 260f, 268f, 206f, 250f, 162f) // smooth curved back & rump
        tempPath.cubicTo(238f, 134f, 214f, 120f, 186f, 122f) // nape / shoulder
        tempPath.cubicTo(170f, 123f, 162f, 132f, 156f, 140f)
        tempPath.close()

        val upper = appearance.upperBodyColor
        val lower = appearance.lowerBodyColor

        // Vertical + slightly angled gradient seamlessly blending Upper Body (Sırt/Üst Gövde)
        // into Lower Body (Karın/Alt Gövde)
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            188f, 130f, 188f, 304f,
            intArrayOf(
                tintColor(upper, 0.08f),
                upper,
                blendColor(upper, lower, 0.55f),
                lower,
                shadeColor(lower, 0.78f)
            ),
            floatArrayOf(0f, 0.34f, 0.52f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        canvas.save()
        canvas.clipPath(tempPath)

        // Back / Mantle rich upper color coverage along dorsal curve
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            234f, 178f, 92f,
            intArrayOf(upper, upper, Color.TRANSPARENT),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(120f, 118f, 275f, 312f, paint)

        // Subtle scalloped feather transition rows along mid-chest if upper & lower colors differ
        if (upper != lower) {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = Color.argb(115, Color.red(upper), Color.green(upper), Color.blue(upper))
            for (i in 0..8) {
                val fx = 128f + i * 16f
                val fy = 212f + sin(i * 0.9f) * 5f
                canvas.drawOval(fx - 12f, fy - 9f, fx + 12f, fy + 10f, paint)
            }
        }

        // Fine feather-barb micro-texture across entire body
        canvas.drawRect(114f, 118f, 276f, 314f, texturePaint)

        // Individual soft downy breast feather strokes (adds authentic photographic depth)
        strokePaint.color = Color.argb(32, 255, 255, 255)
        strokePaint.strokeWidth = 1.6f
        for (row in 0..6) {
            val ry = 166f + row * 19f
            for (col in 0..4) {
                val rx = 138f + col * 18f + (row % 2) * 8f
                canvas.drawArc(RectF(rx - 8f, ry - 6f, rx + 8f, ry + 8f), 25f, 130f, false, strokePaint)
            }
        }

        // 3D studio key light highlight on left/upper chest
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            152f, 198f, 88f,
            Color.argb(72, 255, 255, 250),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(115f, 120f, 275f, 312f, paint)

        // Volumetric underside & right-flank shadow (creates lush 3D roundness)
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            128f, 232f, 244f, 308f,
            intArrayOf(Color.TRANSPARENT, Color.argb(32, 16, 26, 22), Color.argb(88, 14, 20, 18)),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(115f, 120f, 275f, 312f, paint)

        // Soft cast shadow under chin/throat from the head
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            174f, 142f, 44f,
            Color.argb(62, 18, 24, 20),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(174f, 142f, 44f, paint)

        // Subtle wing-pocket shadow beneath the wing edge
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            222f, 246f, 54f,
            Color.argb(66, 12, 18, 16),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(182f, 186f, 264f, 294f, paint)

        // Fluffy belly feather cover over tucked foot when resting on one foot!
        if (pose.oneFootTuck > 0.25f) {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = tintColor(lower, 0.08f)
            val puff = pose.oneFootTuck * 10f
            canvas.drawOval(192f - puff * 0.5f, 278f - puff * 0.3f, 232f + puff * 0.5f, 306f + puff * 0.6f, paint)
        }

        canvas.restore()
        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------------
    // LAYERED SCALLOPED REALISTIC WING (7 authentic genetic patterns + Stretch & Flap articulation)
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
        tempPath.cubicTo(-48f, -22f, -94f, -10f, -118f, 22f)
        tempPath.cubicTo(-82f, 36f, -34f, 30f, 6f, 14f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            0f, 0f, -118f, 22f,
            shadeColor(appearance.wingColor, 0.85f),
            shadeColor(appearance.upperBodyColor, 0.72f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)
        canvas.restore()
    }

    private fun drawNearWing(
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
        // Pivot at shoulder joint
        canvas.translate(214f + fluffOut, 166f)
        val wingAngle = -stretch * 24f - flap * 66f
        canvas.rotate(wingAngle)
        canvas.scale(1f + stretch * 0.24f + (scaleX - 1f) * 0.6f, 1f + stretch * 0.14f + (scaleY - 1f) * 0.5f)
        canvas.translate(-214f, -166f)

        val markingColor = when (appearance.wingPattern) {
            WingPattern.NORMAL -> 0xFF1F2124.toInt()
            WingPattern.OPALINE -> shadeColor(appearance.upperBodyColor, 0.42f)
            WingPattern.SPANGLE -> 0xFF23262A.toInt()
            WingPattern.CINNAMON -> 0xFF7A4B2E.toInt()
            WingPattern.GREYWING -> 0xFF7A828C.toInt()
            WingPattern.CLEARWING -> Color.argb(38, 120, 128, 136)
            WingPattern.PIED -> 0xFF272A2E.toInt()
        }

        // Primary long flight feathers (fanned gracefully during stretch or flap)
        val primaryCount = 5
        for (i in 0 until primaryCount) {
            val fanAngle = (i - 1.5f) * (2.6f + stretch * 6.5f + flap * 5.0f)
            canvas.save()
            canvas.translate(226f, 228f)
            canvas.rotate(fanAngle)
            val len = 68f + i * 7f + stretch * 14f
            val w = 13f
            tempPath.reset()
            tempPath.moveTo(-w * 0.45f, -6f)
            tempPath.cubicTo(-w * 0.6f, len * 0.5f, 4f, len * 0.9f, 12f, len)
            tempPath.cubicTo(18f, len * 0.84f, w * 0.85f, len * 0.35f, w * 0.4f, -6f)
            tempPath.close()

            val isClear = appearance.wingPattern == WingPattern.CLEARWING ||
                (appearance.wingPattern == WingPattern.PIED && i % 2 == 0)
            val baseFill = when {
                isClear -> tintColor(appearance.wingColor, 0.12f)
                appearance.wingPattern == WingPattern.SPANGLE -> appearance.wingColor
                else -> shadeColor(markingColor, 0.92f)
            }

            paint.reset()
            paint.isAntiAlias = true
            paint.shader = LinearGradient(0f, 0f, 12f, len, baseFill, shadeColor(baseFill, 0.78f), Shader.TileMode.CLAMP)
            canvas.drawPath(tempPath, paint)

            // Crisp pale scalloped outer edge of flight feather
            strokePaint.color = if (appearance.wingPattern == WingPattern.SPANGLE) markingColor else tintColor(appearance.wingColor, 0.18f)
            strokePaint.strokeWidth = if (appearance.wingPattern == WingPattern.SPANGLE) 1.5f else 2.2f
            canvas.drawPath(tempPath, strokePaint)

            // Fine central shaft
            strokePaint.color = Color.argb(80, 255, 255, 255)
            strokePaint.strokeWidth = 0.9f
            canvas.drawLine(1f, 2f, 10f, len * 0.92f, strokePaint)
            canvas.restore()
        }

        // Main folded wing shield
        tempPath.reset()
        tempPath.moveTo(200f, 160f)
        tempPath.cubicTo(184f, 184f, 182f, 230f, 206f, 266f)
        tempPath.cubicTo(222f, 286f, 246f, 294f, 258f, 286f)
        tempPath.cubicTo(268f, 254f, 266f, 198f, 244f, 164f)
        tempPath.cubicTo(232f, 148f, 212f, 146f, 200f, 160f)
        tempPath.close()

        val wingBg = if (appearance.wingPattern == WingPattern.OPALINE) {
            blendColor(appearance.wingColor, appearance.upperBodyColor, 0.42f)
        } else {
            appearance.wingColor
        }

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            188f, 152f, 264f, 288f,
            intArrayOf(tintColor(wingBg, 0.15f), wingBg, shadeColor(wingBg, 0.80f)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        // Draw realistic layered scalloped coverts & wing markings clipped inside wing shield
        canvas.save()
        canvas.clipPath(tempPath)

        // 4 overlapping anatomical feather rows
        val rows = listOf(
            Triple(170f, 4, 15f), // shoulder lesser coverts
            Triple(190f, 4, 18f), // median coverts
            Triple(214f, 4, 21f), // greater coverts
            Triple(242f, 3, 25f)  // secondary coverts
        )

        rows.forEachIndexed { rIdx, (baseY, count, fSize) ->
            for (cIdx in 0 until count) {
                val fx = 198f + cIdx * (fSize * 0.78f) + (rIdx % 2) * 5f
                val fy = baseY + cIdx * 4.5f
                val fw = fSize * 0.92f
                val fh = fSize * 1.18f

                // Skip some scallops in PIED pattern for authentic mottled patchwork
                val piedPatchClear = appearance.wingPattern == WingPattern.PIED && ((rIdx + cIdx) % 3 == 0)

                drawScallopedWingFeather(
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
                    pattern = if (piedPatchClear) WingPattern.CLEARWING else appearance.wingPattern
                )
            }
        }

        // Directional feather-barb micro-texture overlay
        canvas.drawRect(178f, 146f, 272f, 298f, texturePaint)

        // 3D shoulder highlight & bottom crease shadow
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            210f, 174f, 54f,
            Color.argb(62, 255, 255, 248),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(178f, 146f, 272f, 298f, paint)

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            188f, 240f, 256f, 292f,
            Color.TRANSPARENT,
            Color.argb(68, 16, 20, 22),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(178f, 146f, 272f, 298f, paint)

        canvas.restore()

        // Delicate outer rim along leading wing edge
        strokePaint.color = Color.argb(55, 24, 30, 26)
        strokePaint.strokeWidth = 1.4f
        canvas.drawPath(tempPath, strokePaint)

        canvas.restore()
    }

    private fun drawScallopedWingFeather(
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

        when (pattern) {
            WingPattern.CLEARWING -> {
                // Soft pure luminous feather with delicate satin edge
                paint.reset()
                paint.isAntiAlias = true
                paint.color = tintColor(edgeColor, 0.10f)
                canvas.drawOval(tempRect, paint)
                strokePaint.color = Color.argb(42, 95, 102, 108)
                strokePaint.strokeWidth = 1.0f
                canvas.drawArc(tempRect, 15f, 150f, false, strokePaint)
            }
            WingPattern.SPANGLE -> {
                // Authentic Spangle: light center, crisp thin dark scalloped crescent outline!
                paint.reset()
                paint.isAntiAlias = true
                paint.color = tintColor(edgeColor, 0.14f)
                canvas.drawOval(tempRect, paint)
                strokePaint.color = markingColor
                strokePaint.strokeWidth = 1.75f
                canvas.drawArc(tempRect, 12f, 156f, false, strokePaint)
                strokePaint.color = tintColor(edgeColor, 0.25f)
                strokePaint.strokeWidth = 1.2f
                canvas.drawArc(
                    RectF(tempRect.left - 1.2f, tempRect.top - 1.2f, tempRect.right + 1.2f, tempRect.bottom + 1.2f),
                    15f, 150f, false, strokePaint
                )
            }
            else -> {
                // Normal, Opaline, Cinnamon, Greywing, Pied: dark scalloped center + crisp pale margin
                paint.reset()
                paint.isAntiAlias = true
                paint.color = tintColor(edgeColor, 0.12f)
                canvas.drawOval(tempRect, paint)

                val inset = if (pattern == WingPattern.OPALINE) 3.6f else 2.5f
                paint.color = markingColor
                canvas.drawOval(
                    tempRect.left + inset,
                    tempRect.top + inset * 0.7f,
                    tempRect.right - inset,
                    tempRect.bottom - inset * 1.15f,
                    paint
                )
                // Fine pale highlight arc along scallop edge
                strokePaint.color = tintColor(edgeColor, 0.24f)
                strokePaint.strokeWidth = 1.4f
                canvas.drawArc(tempRect, 18f, 144f, false, strokePaint)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // HEAD (Awake / Curious / Bobbing / Petted / Preening / Yawning / Beak Grinding / Napping)
    // ---------------------------------------------------------------------------------------------

    private fun drawHead(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose
    ) {
        val preen = pose.preenProgress
        val headX = 186f + pose.headOffsetX + preen * 34f
        val headY = 112f + pose.headOffsetY + preen * 52f
        val headRot = pose.headTiltDeg + preen * 56f
        val headFluff = 1f + pose.fluffAmount * 0.08f + pose.cheekFluff * 0.09f

        canvas.save()
        canvas.translate(headX, headY)
        canvas.rotate(headRot)
        canvas.scale(headFluff, 1f + pose.fluffAmount * 0.06f)

        // Authentic curved dome-headed budgerigar skull & mask silhouette (centered around 0,0)
        val cheekPuffPx = pose.cheekFluff * 8.5f
        tempPath.reset()
        tempPath.moveTo(-48f, -6f)  // forehead above cere
        tempPath.cubicTo(-46f, -44f, -14f, -58f, 16f, -50f) // rounded dome crown
        tempPath.cubicTo(42f, -43f, 54f, -16f, 52f, 14f)    // back of head / nape
        tempPath.cubicTo(50f, 34f, 34f, 44f, 10f, 44f)      // neck/mantle blend
        tempPath.cubicTo(-16f, 45f, -40f - cheekPuffPx, 36f, -46f - cheekPuffPx * 0.6f, 16f) // fluffed cheek/mask
        tempPath.cubicTo(-50f, 6f, -49f, 0f, -48f, -6f)
        tempPath.close()

        val headBase = appearance.headColor
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            -14f, -20f, 76f,
            intArrayOf(tintColor(headBase, 0.20f), headBase, shadeColor(headBase, 0.80f)),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        // Clipped crown bars, micro-texture, lighting
        canvas.save()
        canvas.clipPath(tempPath)

        // Fine undulating crown & nape bars (distinctive Melopsittacus undulatus hallmark!)
        if (appearance.wingPattern != WingPattern.CLEARWING) {
            val barColor = when (appearance.wingPattern) {
                WingPattern.CINNAMON -> Color.argb(175, 122, 75, 46)
                WingPattern.GREYWING -> Color.argb(150, 120, 128, 138)
                WingPattern.OPALINE -> Color.argb(85, 38, 42, 46)
                WingPattern.SPANGLE -> Color.argb(115, 40, 44, 48)
                else -> Color.argb(195, 28, 30, 34)
            }
            strokePaint.color = barColor
            val startRow = if (appearance.wingPattern == WingPattern.OPALINE) 3 else 0
            for (row in startRow..9) {
                val bx = -6f + row * 6.8f
                strokePaint.strokeWidth = 1.6f + row * 0.14f
                tempPath2.reset()
                tempPath2.moveTo(bx, -54f)
                tempPath2.cubicTo(bx + 12f, -28f, bx + 16f, 2f, bx + 6f, 44f)
                canvas.drawPath(tempPath2, strokePaint)
            }
        }

        // Feather-barb micro-texture on head
        canvas.drawRect(-60f, -60f, 60f, 52f, texturePaint)

        // Soft glossy highlight across dome crown
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            -18f, -34f, 34f,
            Color.argb(80, 255, 255, 250),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(-18f, -34f, 34f, paint)

        // Fluffed head crown feather tufts when being petted!
        if (pose.cheekFluff > 0.15f) {
            strokePaint.color = tintColor(headBase, 0.22f)
            strokePaint.strokeWidth = 2.4f
            for (k in 0..4) {
                val a = (-125f + k * 16f) * (PI.toFloat() / 180f)
                val r1 = 44f
                val r2 = 44f + pose.cheekFluff * 7f
                canvas.drawLine(cos(a) * r1, sin(a) * r1 - 4f, cos(a) * r2, sin(a) * r2 - 4f, strokePaint)
            }
        }

        canvas.restore()

        // Iridescent Cheek Patch ("Yanak Lekesi") — puffs slightly when petted!
        drawCheekPatchAndThroatSpots(canvas, appearance, pose)

        // Sculpted Fleshy Cere (above beak, with subtle nostrils)
        drawCereAndBeak(canvas, appearance, pose)

        // Expressive Realistic Eye (with dynamic Eye Pinning, Iris Ring, & Blinking Eyelids)
        drawEye(canvas, appearance, pose)

        canvas.restore()
    }

    private fun drawCheekPatchAndThroatSpots(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose
    ) {
        val cheekScale = 1f + pose.cheekFluff * 0.22f
        canvas.save()
        canvas.translate(-12f, 15f)
        canvas.rotate(-14f)
        canvas.scale(cheekScale, cheekScale)

        // Layered iridescent cheek patch
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            -10f, -6f, 12f, 8f,
            tintColor(appearance.cheekColor, 0.24f),
            shadeColor(appearance.cheekColor, 0.78f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(-11f, -6.5f, 12f, 7f, paint)

        // Fine iridescent feather wisps
        strokePaint.color = Color.argb(90, 255, 255, 255)
        strokePaint.strokeWidth = 1.0f
        canvas.drawLine(-7f, -2f, 8f, -1f, strokePaint)
        canvas.drawLine(-6f, 2f, 7f, 3f, strokePaint)
        canvas.restore()

        // Authentic Budgerigar Throat Spots ("Boğaz Benekleri")
        if (appearance.throatSpots != ThroatSpotStyle.NONE && appearance.wingPattern != WingPattern.CLEARWING) {
            val spotColor = when (appearance.wingPattern) {
                WingPattern.CINNAMON -> 0xFF6B4229.toInt()
                WingPattern.GREYWING -> 0xFF707882.toInt()
                else -> 0xFF1E2024.toInt()
            }
            val spotRadius = if (appearance.throatSpots == ThroatSpotStyle.SUBTLE) 2.5f else 3.9f
            val spots = listOf(
                Pair(-29f, 26f),
                Pair(-19f, 31f),
                Pair(-7f, 32f),
                Pair(5f, 29f)
            )
            paint.reset()
            paint.isAntiAlias = true
            paint.color = spotColor
            for ((sx, sy) in spots) {
                canvas.drawOval(sx - spotRadius, sy - spotRadius * 1.15f, sx + spotRadius, sy + spotRadius * 1.15f, paint)
                // Spangle bullseye pale dot center!
                if (appearance.wingPattern == WingPattern.SPANGLE) {
                    paint.color = appearance.headColor
                    canvas.drawCircle(sx, sy, spotRadius * 0.45f, paint)
                    paint.color = spotColor
                }
            }
        }
    }

    private fun drawCereAndBeak(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose
    ) {
        val beakOpen = pose.beakOpen
        val grind = pose.beakGrindOffset

        val beakLight = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFF2CFA0.toInt() else 0xFFE3D5A8.toInt()
        val beakMid = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFDDA86F.toInt() else 0xFFC5B482.toInt()
        val beakDark = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFB07C49.toInt() else 0xFF8C7E58.toInt()

        // Inside mouth cavity (visible when chirping or yawning)
        if (beakOpen > 0.08f) {
            paint.reset()
            paint.isAntiAlias = true
            paint.color = 0xFF8E3B46.toInt()
            canvas.drawOval(-58f, 4f, -40f, 14f + beakOpen * 11f, paint)
            // Tiny pink parrot tongue
            paint.color = 0xFFC96B78.toInt()
            canvas.drawOval(-53f, 8f + beakOpen * 3f, -43f, 14f + beakOpen * 7f, paint)
        }

        // Lower mandible (articulates downward for chirping/yawning & subtly sideways for beak grinding!)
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

        // Hooked Upper Mandible (classic curved parakeet beak)
        canvas.save()
        canvas.translate(-44f, 0f)
        canvas.rotate(beakOpen * 10f)
        tempPath.reset()
        tempPath.moveTo(4f, -6f)
        tempPath.cubicTo(-10f, -5f, -21f, 3f, -18f, 19f) // sharp curved tip
        tempPath.cubicTo(-12f, 15f, -7f, 11f, 2f, 10f)   // cutting edge
        tempPath.cubicTo(6f, 5f, 7f, -2f, 4f, -6f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(
            -18f, -5f, 5f, 18f,
            intArrayOf(beakLight, beakMid, beakDark),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        // Keratin specular ridge highlight
        strokePaint.color = Color.argb(125, 255, 252, 240)
        strokePaint.strokeWidth = 1.6f
        tempPath2.reset()
        tempPath2.moveTo(-1f, -3f)
        tempPath2.cubicTo(-10f, -1f, -15f, 5f, -15f, 13f)
        canvas.drawPath(tempPath2, strokePaint)

        strokePaint.color = Color.argb(95, 58, 48, 32)
        strokePaint.strokeWidth = 1.1f
        canvas.drawPath(tempPath, strokePaint)
        canvas.restore()

        // Fleshy Cere ("Gaga Üstü / Cere") above upper beak
        val cereBase = appearance.cereType.colorArgb
        tempPath.reset()
        tempPath.moveTo(-48f, -11f)
        tempPath.cubicTo(-43f, -16f, -35f, -13f, -34f, -5f)
        tempPath.cubicTo(-35f, 0f, -45f, 1f, -51f, -3f)
        tempPath.cubicTo(-53f, -6f, -51f, -10f, -48f, -11f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            -44f, -10f, 14f,
            intArrayOf(tintColor(cereBase, 0.34f), cereBase, shadeColor(cereBase, 0.72f)),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        // Authentic tiny dark nostril opening on cere
        paint.reset()
        paint.isAntiAlias = true
        paint.color = Color.argb(175, 24, 24, 30)
        canvas.drawOval(-44.5f, -10.2f, -41.2f, -7.4f, paint)
        // Tiny moisture sheen next to nostril
        paint.color = Color.argb(120, 255, 255, 255)
        canvas.drawCircle(-46.5f, -8.5f, 1.3f, paint)
    }

    private fun drawEye(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose
    ) {
        val ex = -21f
        val ey = -13f
        val eyeRadius = 9.2f

        // Pale scaly eye-ring skin around eye
        paint.reset()
        paint.isAntiAlias = true
        paint.color = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFEAC5C7.toInt() else 0xFFD9DDD8.toInt()
        canvas.drawCircle(ex, ey, eyeRadius + 2.1f, paint)

        val closeAmount = maxOf(pose.blinkAmount, pose.drowsiness * 0.85f).coerceIn(0f, 1f)

        if (closeAmount > 0.88f) {
            // Peacefully closed eye (serene happy curve when petted or napping)
            paint.color = shadeColor(appearance.headColor, 0.90f)
            canvas.drawCircle(ex, ey, eyeRadius + 0.6f, paint)

            strokePaint.color = Color.argb(185, 42, 42, 46)
            strokePaint.strokeWidth = 2.0f
            val smileCurve = if (pose.pettingIntensity > 0.1f) -1f else 1f
            tempPath.reset()
            tempPath.moveTo(ex - eyeRadius + 1f, ey + 1f)
            tempPath.quadTo(ex, ey + 1f + smileCurve * 4.5f, ex + eyeRadius - 1f, ey + 1f)
            canvas.drawPath(tempPath, strokePaint)
            return
        }

        // Open glossy eye
        when (appearance.eyeType) {
            EyeType.RUBY_RED -> {
                paint.shader = RadialGradient(
                    ex - 2f, ey - 2f, eyeRadius,
                    intArrayOf(0xFFDF3B4A.toInt(), 0xFF9C1622.toInt(), 0xFF520810.toInt()),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(ex, ey, eyeRadius, paint)
                // Inner deep pupil (pins when excited!)
                paint.shader = null
                paint.color = 0xFF3A040A.toInt()
                val pupilR = eyeRadius * (0.58f - pose.eyePinAmount * 0.26f)
                canvas.drawCircle(ex, ey, pupilR, paint)
            }
            EyeType.BABY_BLACK -> {
                paint.shader = RadialGradient(
                    ex - 2f, ey - 2f, eyeRadius,
                    intArrayOf(0xFF282B32.toInt(), 0xFF0E1014.toInt()),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(ex, ey, eyeRadius, paint)
            }
            EyeType.NATURAL_IRIS -> {
                // Dark outer scleral rim
                paint.shader = null
                paint.color = 0xFF1D2024.toInt()
                canvas.drawCircle(ex, ey, eyeRadius, paint)
                // Authentic adult budgerigar ivory-white iris ring!
                paint.color = 0xFFECEFE8.toInt()
                canvas.drawCircle(ex, ey, eyeRadius * 0.86f, paint)
                // Glossy black pupil — contracts sharply during EYE PINNING (excitement)!
                val pupilR = eyeRadius * (0.64f - pose.eyePinAmount * 0.28f)
                paint.shader = RadialGradient(
                    ex - 1.5f, ey - 1.5f, pupilR,
                    intArrayOf(0xFF24272D.toInt(), 0xFF0A0B0E.toInt()),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(ex, ey, pupilR, paint)
            }
        }

        // Studio specular catchlights (brings the eye vividly to life!)
        paint.shader = null
        paint.color = Color.argb(242, 255, 255, 255)
        canvas.drawCircle(ex - 2.9f, ey - 3.1f, 2.7f, paint)
        paint.color = Color.argb(130, 220, 240, 255)
        canvas.drawCircle(ex + 2.8f, ey + 2.9f, 1.15f, paint)

        // Upper & lower eyelids during blink or drowsy half-close
        if (closeAmount > 0.03f) {
            canvas.save()
            tempPath.reset()
            tempPath.addCircle(ex, ey, eyeRadius + 1.2f, Path.Direction.CW)
            canvas.clipPath(tempPath)

            val lidColor = shadeColor(appearance.headColor, 0.92f)
            paint.color = lidColor
            val topLidY = ey - eyeRadius - 1f + (eyeRadius * 1.45f) * closeAmount
            canvas.drawRect(ex - eyeRadius - 2f, ey - eyeRadius - 2f, ex + eyeRadius + 2f, topLidY, paint)

            val botLidY = ey + eyeRadius + 1f - (eyeRadius * 0.70f) * closeAmount
            canvas.drawRect(ex - eyeRadius - 2f, botLidY, ex + eyeRadius + 2f, ey + eyeRadius + 2f, paint)

            strokePaint.color = Color.argb(150, 48, 48, 52)
            strokePaint.strokeWidth = 1.4f
            canvas.drawLine(ex - eyeRadius, topLidY, ex + eyeRadius, topLidY, strokePaint)
            canvas.restore()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // NIGHT SLEEP POSE: Head turned backward & tucked snugly into upper-back / shoulder feathers
    // ---------------------------------------------------------------------------------------------

    private fun drawSleepingTuckedHead(
        canvas: Canvas,
        appearance: BudgieAppearance,
        pose: BudgiePose
    ) {
        val breathe = sin(pose.breathPhase) * 2.2f

        canvas.save()
        canvas.translate(204f, 134f + breathe)
        canvas.rotate(14f)

        // Cozy puffed dome crown nestled into back feathers (beak tucked out of sight behind wing!)
        tempPath.reset()
        tempPath.moveTo(-44f, 8f)
        tempPath.cubicTo(-44f, -34f, -12f, -48f, 22f, -38f)
        tempPath.cubicTo(48f, -30f, 54f, -2f, 44f, 22f)
        tempPath.cubicTo(24f, 36f, -24f, 36f, -44f, 8f)
        tempPath.close()

        val headBase = appearance.headColor
        paint.reset()
        paint.isAntiAlias = true
        paint.shader = RadialGradient(
            -8f, -16f, 66f,
            intArrayOf(tintColor(headBase, 0.16f), headBase, shadeColor(headBase, 0.78f)),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(tempPath, paint)

        canvas.save()
        canvas.clipPath(tempPath)
        // Soft curved crown bars running gently across the tucked back-of-head
        if (appearance.wingPattern != WingPattern.CLEARWING) {
            val barColor = when (appearance.wingPattern) {
                WingPattern.CINNAMON -> Color.argb(155, 122, 75, 46)
                WingPattern.GREYWING -> Color.argb(135, 120, 128, 138)
                else -> Color.argb(165, 32, 34, 38)
            }
            strokePaint.color = barColor
            strokePaint.strokeWidth = 1.8f
            for (row in 0..6) {
                val ry = -32f + row * 8.5f
                tempPath2.reset()
                tempPath2.moveTo(-42f, ry + 6f)
                tempPath2.quadTo(4f, ry - 8f, 48f, ry + 8f)
                canvas.drawPath(tempPath2, strokePaint)
            }
        }
        canvas.drawRect(-52f, -52f, 56f, 42f, texturePaint)
        canvas.restore()

        // Puffed upper shoulder feathers gently overlapping where the beak tucks in
        paint.reset()
        paint.isAntiAlias = true
        paint.color = tintColor(appearance.upperBodyColor, 0.06f)
        canvas.drawOval(10f, 4f, 52f, 34f, paint)

        canvas.restore()
    }

    // ---------------------------------------------------------------------------------------------
    // PROPS: Seed Dish, Water Cup, Petting Particles, Sleep Zzz, Hungry/Thirsty Bubble
    // ---------------------------------------------------------------------------------------------

    private fun drawSeedBowl(canvas: Canvas, pose: BudgiePose) {
        val alpha = (minOf(1f, pose.eatProgress * 2.5f) * 255).toInt().coerceIn(0, 255)
        canvas.saveLayerAlpha(40f, 220f, 180f, 340f, alpha)

        // Glazed terracotta seed bowl on left side of perch
        tempPath.reset()
        tempPath.moveTo(64f, 272f)
        tempPath.lineTo(140f, 272f)
        tempPath.cubicTo(136f, 304f, 120f, 314f, 102f, 314f)
        tempPath.cubicTo(84f, 314f, 68f, 304f, 64f, 272f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(64f, 272f, 140f, 314f, 0xFFD98756.toInt(), 0xFFA4542E.toInt(), Shader.TileMode.CLAMP)
        canvas.drawPath(tempPath, paint)

        // Rim & pile of golden millet seeds
        paint.shader = null
        paint.color = 0xFF8C4524.toInt()
        canvas.drawOval(64f, 264f, 140f, 281f, paint)

        val seedColors = intArrayOf(0xFFEBD075.toInt(), 0xFFD9B253.toInt(), 0xFFF4E19A.toInt(), 0xFFC89B40.toInt())
        for (i in 0..15) {
            val sx = 74f + (i * 19 % 56)
            val sy = 267f + (i * 7 % 10)
            paint.color = seedColors[i % seedColors.size]
            canvas.drawOval(sx - 4f, sy - 2.4f, sx + 4f, sy + 2.4f, paint)
        }

        // Animated flying tiny seed husks while pecking!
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

        // Ceramic sky-white water bowl
        tempPath.reset()
        tempPath.moveTo(64f, 272f)
        tempPath.lineTo(140f, 272f)
        tempPath.cubicTo(136f, 304f, 120f, 314f, 102f, 314f)
        tempPath.cubicTo(84f, 314f, 68f, 304f, 64f, 272f)
        tempPath.close()

        paint.reset()
        paint.isAntiAlias = true
        paint.shader = LinearGradient(64f, 272f, 140f, 314f, 0xFFF2F7FA.toInt(), 0xFFC5D8E6.toInt(), Shader.TileMode.CLAMP)
        canvas.drawPath(tempPath, paint)

        // Shimmering clear blue water surface
        paint.shader = RadialGradient(100f, 272f, 38f, 0xFF7FD2F5.toInt(), 0xFF3E9FD4.toInt(), Shader.TileMode.CLAMP)
        canvas.drawOval(67f, 265f, 137f, 280f, paint)

        // Animated water ripples & sparkling droplets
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
            // Crisp golden millet stalk icon
            paint.color = 0xFFDAA438.toInt()
            for (k in -1..1) {
                canvas.drawOval(bx - 8f + k * 6f, by - 9f + abs(k) * 3f, bx - 1f + k * 6f, by + 3f + abs(k) * 3f, paint)
            }
            strokePaint.color = 0xFF7B5B25.toInt()
            strokePaint.strokeWidth = 2.2f
            canvas.drawLine(bx, by + 3f, bx, by + 13f, strokePaint)
        } else if (pose.showThirstyHint) {
            // Crisp clean water droplet icon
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

    // ---------------------------------------------------------------------------------------------
    // PROCEDURAL FEATHER BARB & WOOD BARK MICRO-TEXTURES + COLOR MATH
    // ---------------------------------------------------------------------------------------------

    private fun createFeatherTextureShader(): BitmapShader {
        val w = 96
        val h = 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(2026)

        // Subtle fine diagonal feather barbules giving organic soft plumage tactility
        for (i in 0 until 420) {
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            val len = 6f + rng.nextFloat() * 14f
            val bright = rng.nextBoolean()
            p.color = if (bright) Color.argb(54, 255, 255, 252) else Color.argb(46, 18, 22, 20)
            p.strokeWidth = 0.9f + rng.nextFloat() * 0.8f
            c.drawLine(x, y, x + 2.4f, y + len, p)
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun createBarkTextureShader(): BitmapShader {
        val w = 96
        val h = 48
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(888)
        for (i in 0 until 150) {
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            val len = 10f + rng.nextFloat() * 24f
            p.color = if (rng.nextBoolean()) Color.argb(60, 42, 24, 12) else Color.argb(45, 225, 195, 160)
            p.strokeWidth = 1.2f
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
