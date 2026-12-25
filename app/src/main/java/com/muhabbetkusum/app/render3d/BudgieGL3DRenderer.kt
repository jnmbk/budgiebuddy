package com.muhabbetkusum.app.render3d

import android.graphics.Color
import android.opengl.GLES20
import android.opengl.Matrix
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgiePose
import com.muhabbetkusum.app.model.EyeType
import com.muhabbetkusum.app.model.ThroatSpotStyle
import com.muhabbetkusum.app.model.WingPattern
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Real-time OpenGL ES 2.0 3D PBR/Anisotropic Feather Budgerigar Renderer.
 *
 * Features:
 * - True 3D perspective camera with real depth buffering (GL_DEPTH_TEST)
 * - Per-pixel anisotropic feather-barb normal perturbation & scalloped wing feather normal relief
 * - 3-point volumetric lighting (warm sun key + cool sky hemisphere + subsurface feather wrap + Fresnel rim glow)
 * - Authentic slanted curved undulating 3D skull/nape stripes (NO vertical lines!)
 * - 3 BodyBuild presets (SLIM / CLASSIC / JUMBO) with sleek slender wild-budgie default
 * - Smooth 3D head/neck/wing/beak/eye/foot articulation across all 15 researched budgerigar behaviors
 * - Premultiplied alpha output for razor-sharp transparent WindowManager overlays & Compose cards
 */
class BudgieGL3DRenderer {

    private var program = 0
    private var bgProgram = 0

    // Attribute & uniform handles
    private var aPos = 0
    private var aNormal = 0
    private var aUv = 0

    private var uMvp = 0
    private var uModel = 0
    private var uNormalMat = 0
    private var uCameraPos = 0
    private var uPartType = 0
    private var uPrimaryColor = 0
    private var uSecondaryColor = 0
    private var uAccentColor = 0
    private var uMarkingColor = 0
    private var uWingPattern = 0
    private var uEyeType = 0
    private var uEyePin = 0
    private var uThroatSpots = 0
    private var uTime = 0
    private var uNightMix = 0

    // Background shader handles
    private var bgAPos = 0
    private var bgUTop = 0
    private var bgUMid = 0
    private var bgUBot = 0
    private var bgUNight = 0
    private var bgUTime = 0
    private lateinit var fullScreenQuad: FloatBuffer

    // 3D Meshes
    private lateinit var torsoMesh: MeshData
    private lateinit var headMesh: MeshData
    private lateinit var upperBeakMesh: MeshData
    private lateinit var lowerBeakMesh: MeshData
    private lateinit var cereMesh: MeshData
    private lateinit var sphereMesh: MeshData
    private lateinit var leftWingMesh: MeshData
    private lateinit var rightWingMesh: MeshData
    private lateinit var tailMesh: MeshData
    private lateinit var perchMesh: MeshData
    private lateinit var toeMesh: MeshData
    private lateinit var bowlMesh: MeshData

    // Reusable matrices (zero per-frame allocations)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val rootMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val headMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMat3 = FloatArray(9)

    private var initialized = false
    private var viewportW = 1
    private var viewportH = 1

    fun initGL() {
        program = linkProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        bgProgram = linkProgram(BG_VERTEX_SHADER, BG_FRAGMENT_SHADER)

        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        aUv = GLES20.glGetAttribLocation(program, "aUv")

        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uNormalMat = GLES20.glGetUniformLocation(program, "uNormalMat")
        uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
        uPartType = GLES20.glGetUniformLocation(program, "uPartType")
        uPrimaryColor = GLES20.glGetUniformLocation(program, "uPrimaryColor")
        uSecondaryColor = GLES20.glGetUniformLocation(program, "uSecondaryColor")
        uAccentColor = GLES20.glGetUniformLocation(program, "uAccentColor")
        uMarkingColor = GLES20.glGetUniformLocation(program, "uMarkingColor")
        uWingPattern = GLES20.glGetUniformLocation(program, "uWingPattern")
        uEyeType = GLES20.glGetUniformLocation(program, "uEyeType")
        uEyePin = GLES20.glGetUniformLocation(program, "uEyePin")
        uThroatSpots = GLES20.glGetUniformLocation(program, "uThroatSpots")
        uTime = GLES20.glGetUniformLocation(program, "uTime")
        uNightMix = GLES20.glGetUniformLocation(program, "uNightMix")

        bgAPos = GLES20.glGetAttribLocation(bgProgram, "aPos")
        bgUTop = GLES20.glGetUniformLocation(bgProgram, "uTop")
        bgUMid = GLES20.glGetUniformLocation(bgProgram, "uMid")
        bgUBot = GLES20.glGetUniformLocation(bgProgram, "uBot")
        bgUNight = GLES20.glGetUniformLocation(bgProgram, "uNight")
        bgUTime = GLES20.glGetUniformLocation(bgProgram, "uTime")

        val quad = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        fullScreenQuad = ByteBuffer.allocateDirect(quad.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fullScreenQuad.put(quad).position(0)

        torsoMesh = BudgieMesh3D.createTorsoAndNeckMesh()
        headMesh = BudgieMesh3D.createHeadMesh()
        upperBeakMesh = BudgieMesh3D.createUpperBeakMesh()
        lowerBeakMesh = BudgieMesh3D.createLowerBeakMesh()
        cereMesh = BudgieMesh3D.createCereMesh()
        sphereMesh = BudgieMesh3D.createSphereMesh(18, 22, 1f)
        leftWingMesh = BudgieMesh3D.createWingMesh(+1f)
        rightWingMesh = BudgieMesh3D.createWingMesh(-1f)
        tailMesh = BudgieMesh3D.createTailMesh()
        perchMesh = BudgieMesh3D.createPerchMesh()
        toeMesh = BudgieMesh3D.createCurvedToeMesh()
        bowlMesh = BudgieMesh3D.createBowlMesh()

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        initialized = true
    }

    fun resize(width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 32f, aspect, 0.5f, 20f)
    }

    fun renderFrame(
        appearance: BudgieAppearance,
        pose: BudgiePose,
        companionAppearance: BudgieAppearance? = null,
        companionPose: BudgiePose? = null,
        drawPerch: Boolean = true,
        drawProps: Boolean = true,
        drawSkyBackdrop: Boolean = false,
        skyHour: Int = 12,
        verticalOffset: Float = 0f
    ) {
        if (!initialized) return

        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (drawSkyBackdrop) {
            drawSkyShader(skyHour, pose.isNightAmbiance, pose.timeSec)
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        }

        val hasCompanion = companionAppearance != null && companionPose != null
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val baseDist = if (aspect < 0.72f) 4.25f else 3.65f
        val camDist = if (hasCompanion) baseDist * 1.18f else baseDist
        val camYawOrbit = sin(pose.timeSec * 0.28f) * 0.08f
        val camX = -1.62f * (camDist / 3.65f) + camYawOrbit
        val camY = 0.26f + verticalOffset
        val camZ = 3.16f * (camDist / 3.65f)

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            if (hasCompanion) 0.08f else 0.06f, 0.02f + verticalOffset, -0.04f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uCameraPos, camX, camY, camZ)
        GLES20.glUniform1f(uTime, pose.timeSec)
        GLES20.glUniform1f(uNightMix, if (pose.isNightAmbiance) 1f else 0f)

        // 1. Main lower 3D wooden perch + upper side 3D wooden branch (for branch-to-branch flying!)
        if (drawPerch) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, -0.58f, -0.02f)
            Matrix.rotateM(modelMatrix, 0, -8f, 0f, 1f, 0f)
            setColorUniform(uPrimaryColor, 0xFF8B6240.toInt())
            setColorUniform(uSecondaryColor, 0xFF4B311C.toInt())
            drawMesh(perchMesh, PART_WOOD)

            // Second upper-right natural branch so bird flies between branches!
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0.62f, -0.18f, -0.20f)
            Matrix.rotateM(modelMatrix, 0, -14f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 8f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.52f, 0.82f, 0.82f)
            drawMesh(perchMesh, PART_WOOD)

            drawLeaf3D(0.92f, -0.52f, 0.10f, 22f, -24f, if (pose.isNightAmbiance) 0xFF3A6443.toInt() else 0xFF569D52.toInt())
            drawLeaf3D(0.84f, -0.56f, 0.16f, -18f, 28f, if (pose.isNightAmbiance) 0xFF2E5438.toInt() else 0xFF448444.toInt())
            drawLeaf3D(1.06f, -0.10f, -0.10f, 26f, -18f, if (pose.isNightAmbiance) 0xFF3A6443.toInt() else 0xFF59A355.toInt())
        }

        // 2. Primary 3D Budgerigar
        if (!pose.isHidden) {
            val baseOffsetX = if (hasCompanion) -0.32f else 0f
            drawSingleBudgie3D(
                appearance = appearance,
                pose = pose,
                worldOffsetX = baseOffsetX + pose.perchPosX,
                worldOffsetY = pose.perchPosY,
                worldOffsetZ = pose.perchPosZ,
                facingYawDeg = if (hasCompanion) 10f else 0f,
                drawProps = drawProps
            )
        }

        // 3. Optional 2nd Companion 3D Friend Budgerigar!
        if (hasCompanion && !companionPose!!.isHidden) {
            drawSingleBudgie3D(
                appearance = companionAppearance!!,
                pose = companionPose,
                worldOffsetX = 0.36f + companionPose.perchPosX * 0.65f,
                worldOffsetY = companionPose.perchPosY * 0.65f,
                worldOffsetZ = -0.05f + companionPose.perchPosZ * 0.65f,
                facingYawDeg = -26f,
                drawProps = false
            )
        }
    }

    private fun drawSingleBudgie3D(
        appearance: BudgieAppearance,
        pose: BudgiePose,
        worldOffsetX: Float,
        worldOffsetY: Float,
        worldOffsetZ: Float,
        facingYawDeg: Float,
        drawProps: Boolean
    ) {
        GLES20.glUniform1i(uWingPattern, appearance.wingPattern.ordinal)
        GLES20.glUniform1i(uEyeType, appearance.eyeType.ordinal)
        GLES20.glUniform1f(uEyePin, pose.eyePinAmount)
        GLES20.glUniform1i(
            uThroatSpots,
            when (appearance.throatSpots) {
                ThroatSpotStyle.CLASSIC -> 2
                ThroatSpotStyle.SUBTLE -> 1
                ThroatSpotStyle.NONE -> 0
            }
        )

        val markingColor = when (appearance.wingPattern) {
            WingPattern.NORMAL -> 0xFF181B1F.toInt()
            WingPattern.OPALINE -> shadeColor(appearance.upperBodyColor, 0.36f)
            WingPattern.SPANGLE -> 0xFF1E2228.toInt()
            WingPattern.CINNAMON -> 0xFF7B4A2D.toInt()
            WingPattern.GREYWING -> 0xFF78828E.toInt()
            WingPattern.CLEARWING -> 0xFFCED4DA.toInt()
            WingPattern.PIED -> 0xFF22262B.toInt()
        }
        setColorUniform(uMarkingColor, markingColor)

        val build = appearance.bodyBuild
        val breathX = 1f + sin(pose.breathPhase) * 0.016f + pose.fluffAmount * 0.11f
        val breathY = 1f + sin(pose.breathPhase) * 0.012f + pose.fluffAmount * 0.055f
        val breathZ = 1f + sin(pose.breathPhase) * 0.018f + pose.fluffAmount * 0.12f

        val shudderX = pose.shudderOffsetX * 0.024f

        val bodyPitch = when {
            pose.eatProgress > 0.01f -> 24f * sin(minOf(1f, pose.eatProgress * 2.2f) * PI.toFloat() * 0.5f) +
                8f * abs(sin(pose.timeSec * 16f)) * pose.eatProgress
            pose.drinkProgress > 0.01f -> {
                val cycle = (pose.timeSec * 1.15f) % 1f
                if (cycle < 0.52f) 26f * sin((cycle / 0.52f) * PI.toFloat()) * pose.drinkProgress
                else -12f * sin(((cycle - 0.52f) / 0.48f) * PI.toFloat()) * pose.drinkProgress
            }
            pose.behavior == com.muhabbetkusum.app.model.BudgieBehavior.FLY_TO_BRANCH ||
                pose.behavior == com.muhabbetkusum.app.model.BudgieBehavior.FLY_AWAY -> 22f
            else -> 0f
        }

        // Root pivot at bird's perch contact in 3D space
        Matrix.setIdentityM(rootMatrix, 0)
        Matrix.translateM(rootMatrix, 0, worldOffsetX + shudderX, worldOffsetY - 0.56f, worldOffsetZ)
        Matrix.rotateM(rootMatrix, 0, facingYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(rootMatrix, 0, bodyPitch, 1f, 0f, 0f)
        Matrix.translateM(rootMatrix, 0, 0f, 0.56f, 0f)

        // Feet relative to bird root
        drawFeet3D(appearance, pose)

        // 3D Sculpted Torso + Continuous Neck
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.scaleM(
            tempMatrix, 0,
            build.bodyWidthScale * breathX,
            breathY,
            build.chestDepthScale * breathZ
        )
        Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
        setColorUniform(uPrimaryColor, appearance.upperBodyColor)
        setColorUniform(uSecondaryColor, appearance.lowerBodyColor)
        setColorUniform(uAccentColor, appearance.headColor)
        drawMesh(torsoMesh, PART_BODY)

        // 3D Long Tapered Tail
        val tailWag = pose.tailWagDeg + sin(pose.breathPhase - 0.5f) * 1.6f
        drawTail3D(appearance, pose, tailWag)

        // Left & Right 3D Sculpted Wings
        drawWing3D(leftWingMesh, +1f, appearance, pose, build.bodyWidthScale * breathX, build.chestDepthScale * breathZ)
        drawWing3D(rightWingMesh, -1f, appearance, pose, build.bodyWidthScale * breathX, build.chestDepthScale * breathZ)

        // Articulated 3D Head + Beak + Cere + Glossy Eyeballs + Eyelids
        val preen = pose.preenProgress
        val sleepTuck = pose.sleepTuckAmount
        val bobY = pose.headOffsetY * 0.0055f * (1f - sleepTuck)
        val bobZ = -pose.headOffsetX * 0.0045f * (1f - sleepTuck)

        val headYaw = -16f * (1f - sleepTuck) * (1f - preen) -
            preen * 96f +
            sleepTuck * 155f +
            sin(pose.timeSec * 0.65f) * 6f * (1f - sleepTuck)
        val headPitch = preen * 36f +
            sleepTuck * 22f +
            (if (pose.drinkProgress > 0.05f && ((pose.timeSec * 1.15f) % 1f) >= 0.52f) -26f * pose.drinkProgress else 0f)
        val headRoll = -pose.headTiltDeg * 0.9f * (1f - sleepTuck)

        val headScale = build.headScale * (1f + pose.fluffAmount * 0.07f)
        val cheekInflate = 1f + pose.cheekFluff * 0.14f

        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(
            tempMatrix, 0,
            preen * -0.05f + sleepTuck * 0.03f,
            0.54f + bobY - preen * 0.08f - sleepTuck * 0.07f,
            0.055f + bobZ - preen * 0.04f - sleepTuck * 0.08f
        )
        Matrix.rotateM(tempMatrix, 0, headYaw, 0f, 1f, 0f)
        Matrix.rotateM(tempMatrix, 0, headPitch, 1f, 0f, 0f)
        Matrix.rotateM(tempMatrix, 0, headRoll, 0f, 0f, 1f)
        Matrix.scaleM(tempMatrix, 0, headScale * cheekInflate, headScale, headScale)
        Matrix.multiplyMM(headMatrix, 0, rootMatrix, 0, tempMatrix, 0)

        System.arraycopy(headMatrix, 0, modelMatrix, 0, 16)
        setColorUniform(uPrimaryColor, appearance.headColor)
        setColorUniform(uSecondaryColor, appearance.cheekColor)
        setColorUniform(uAccentColor, appearance.upperBodyColor)
        drawMesh(headMesh, PART_HEAD)

        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, 0f, 0.025f, 0.228f)
        Matrix.multiplyMM(modelMatrix, 0, headMatrix, 0, tempMatrix, 0)
        setColorUniform(uPrimaryColor, appearance.cereType.colorArgb)
        setColorUniform(uSecondaryColor, shadeColor(appearance.cereType.colorArgb, 0.55f))
        drawMesh(cereMesh, PART_CERE)

        val beakColor = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFE5B47C.toInt() else 0xFFD2C18E.toInt()
        val beakTip = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFB07845.toInt() else 0xFF7A6D4A.toInt()
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, 0f, 0.008f, 0.225f)
        Matrix.rotateM(tempMatrix, 0, -pose.beakOpen * 10f, 1f, 0f, 0f)
        Matrix.multiplyMM(modelMatrix, 0, headMatrix, 0, tempMatrix, 0)
        setColorUniform(uPrimaryColor, beakColor)
        setColorUniform(uSecondaryColor, beakTip)
        drawMesh(upperBeakMesh, PART_BEAK)

        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, pose.beakGrindOffset * 0.009f, 0.002f, 0.215f)
        Matrix.rotateM(tempMatrix, 0, pose.beakOpen * 34f, 1f, 0f, 0f)
        Matrix.multiplyMM(modelMatrix, 0, headMatrix, 0, tempMatrix, 0)
        setColorUniform(uPrimaryColor, shadeColor(beakColor, 0.86f))
        setColorUniform(uSecondaryColor, beakTip)
        drawMesh(lowerBeakMesh, PART_BEAK)

        val closeAmt = maxOf(pose.blinkAmount, pose.drowsiness * 0.88f).coerceIn(0f, 1f)
        for (side in listOf(-1f, +1f)) {
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.translateM(tempMatrix, 0, side * 0.165f, 0.056f, 0.118f)
            Matrix.rotateM(tempMatrix, 0, side * 66f, 0f, 1f, 0f)
            Matrix.scaleM(tempMatrix, 0, 0.054f, 0.054f, 0.054f)
            Matrix.multiplyMM(modelMatrix, 0, headMatrix, 0, tempMatrix, 0)
            setColorUniform(uPrimaryColor, 0xFFF2F4EC.toInt())
            setColorUniform(uSecondaryColor, 0xFF0B0D11.toInt())
            drawMesh(sphereMesh, PART_EYE)

            if (closeAmt > 0.05f) {
                Matrix.setIdentityM(tempMatrix, 0)
                Matrix.translateM(tempMatrix, 0, side * 0.166f, 0.056f + (1f - closeAmt) * 0.036f, 0.119f)
                Matrix.scaleM(tempMatrix, 0, 0.059f, 0.059f * closeAmt.coerceAtLeast(0.25f), 0.059f)
                Matrix.multiplyMM(modelMatrix, 0, headMatrix, 0, tempMatrix, 0)
                setColorUniform(uPrimaryColor, shadeColor(appearance.headColor, 0.90f))
                setColorUniform(uSecondaryColor, shadeColor(appearance.headColor, 0.72f))
                drawMesh(sphereMesh, PART_SOLID_FEATHER)
            }
        }

        if (drawProps) {
            if (pose.eatProgress > 0.04f) {
                drawPropBowl3D(isWater = false, progress = pose.eatProgress, timeSec = pose.timeSec)
            }
            if (pose.drinkProgress > 0.04f) {
                drawPropBowl3D(isWater = true, progress = pose.drinkProgress, timeSec = pose.timeSec)
            }
            if (pose.pettingIntensity > 0.08f) {
                drawFloatingLoveOrbs3D(pose)
            }
        }
    }

    private fun drawTail3D(appearance: BudgieAppearance, pose: BudgiePose, wagDeg: Float) {
        val tailColor = appearance.tailColor
        val tailTip = shadeColor(tailColor, 0.62f)
        val fan = pose.tailFan * 10f

        // Central long tail feather
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, 0f, -0.46f, -0.24f)
        Matrix.rotateM(tempMatrix, 0, wagDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
        setColorUniform(uPrimaryColor, tailColor)
        setColorUniform(uSecondaryColor, tailTip)
        drawMesh(tailMesh, PART_TAIL)

        // Left & right stepped shorter outer rectrices
        for (side in listOf(-1f, +1f)) {
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.translateM(tempMatrix, 0, side * 0.035f, -0.45f, -0.23f)
            Matrix.rotateM(tempMatrix, 0, wagDeg + side * (6f + fan), 0f, 0f, 1f)
            Matrix.scaleM(tempMatrix, 0, 0.85f, 0.76f, 0.85f)
            Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
            setColorUniform(uPrimaryColor, tintColor(tailColor, 0.12f))
            setColorUniform(uSecondaryColor, tailColor)
            drawMesh(tailMesh, PART_TAIL)
        }
    }

    private fun drawWing3D(
        mesh: MeshData,
        side: Float,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        scaleX: Float,
        scaleZ: Float
    ) {
        // Right wing (viewer-facing side = -1f) performs the iconic budgerigar wing stretch!
        val isStretchWing = side < 0f
        val stretch = if (isStretchWing) pose.wingStretch else 0f
        val flap = pose.wingFlapAngle

        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(
            tempMatrix, 0,
            side * (0.205f * scaleX + pose.fluffAmount * 0.025f),
            0.22f,
            0.02f * scaleZ
        )
        // Real 3D wing flapping lifts outward around Z-axis; stretching extends backward & slightly out!
        Matrix.rotateM(tempMatrix, 0, side * (flap * 68f + stretch * 16f), 0f, 0f, 1f)
        Matrix.rotateM(tempMatrix, 0, -stretch * 24f - flap * 14f, 1f, 0f, 0f)
        Matrix.rotateM(tempMatrix, 0, side * stretch * 18f, 0f, 1f, 0f)
        Matrix.scaleM(tempMatrix, 0, 1f, 1f + stretch * 0.24f, 1f + stretch * 0.16f)
        Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)

        setColorUniform(uPrimaryColor, appearance.wingColor)
        setColorUniform(uSecondaryColor, appearance.upperBodyColor)
        drawMesh(mesh, PART_WING)
    }

    private fun drawFeet3D(appearance: BudgieAppearance, pose: BudgiePose) {
        val isPink = appearance.eyeType == EyeType.RUBY_RED || appearance.wingPattern == WingPattern.PIED
        val footColor = if (isPink) 0xFFE5B3B7.toInt() else 0xFFA2AAB5.toInt()
        val footDark = shadeColor(footColor, 0.62f)
        setColorUniform(uPrimaryColor, footColor)
        setColorUniform(uSecondaryColor, footDark)

        drawSingleFoot3D(x = 0.095f, y = -0.52f, z = 0.02f, stretch = 0f)

        val tuckLift = pose.oneFootTuck * 0.15f
        if (pose.oneFootTuck < 0.85f || pose.wingStretch > 0.15f) {
            drawSingleFoot3D(
                x = -0.095f - pose.wingStretch * 0.08f,
                y = -0.52f + tuckLift - pose.wingStretch * 0.08f,
                z = 0.02f - pose.wingStretch * 0.18f,
                stretch = pose.wingStretch
            )
        }
    }

    private fun drawSingleFoot3D(x: Float, y: Float, z: Float, stretch: Float) {
        for (toeOffset in listOf(-0.024f, 0.022f)) {
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.translateM(tempMatrix, 0, x + toeOffset, y, z)
            Matrix.rotateM(tempMatrix, 0, -stretch * 42f, 1f, 0f, 0f)
            Matrix.rotateM(tempMatrix, 0, toeOffset * 260f, 0f, 1f, 0f)
            Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
            drawMesh(toeMesh, PART_FOOT)
        }
    }

    private fun drawLeaf3D(x: Float, y: Float, z: Float, rotZ: Float, rotY: Float, color: Int) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, 0.14f, 0.048f, 0.018f)
        setColorUniform(uPrimaryColor, color)
        setColorUniform(uSecondaryColor, shadeColor(color, 0.65f))
        drawMesh(sphereMesh, PART_SOLID_FEATHER)
    }

    private fun drawPropBowl3D(isWater: Boolean, progress: Float, timeSec: Float) {
        val s = minOf(1f, progress * 2.4f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.34f, -0.45f, 0.36f)
        Matrix.scaleM(modelMatrix, 0, s, s, s)
        if (isWater) {
            setColorUniform(uPrimaryColor, 0xFFF2F7FA.toInt())
            setColorUniform(uSecondaryColor, 0xFFBCD2E3.toInt())
        } else {
            setColorUniform(uPrimaryColor, 0xFFD98756.toInt())
            setColorUniform(uSecondaryColor, 0xFF944722.toInt())
        }
        drawMesh(bowlMesh, PART_CERAMIC)

        // Bowl contents (glistening water disc or mound of golden millet seeds)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.34f, -0.46f, 0.36f)
        Matrix.scaleM(modelMatrix, 0, 0.155f * s, 0.025f * s, 0.155f * s)
        if (isWater) {
            setColorUniform(uPrimaryColor, 0xFF5FC5EE.toInt())
            setColorUniform(uSecondaryColor, 0xFF2E8CC4.toInt())
            drawMesh(sphereMesh, PART_WATER)
        } else {
            setColorUniform(uPrimaryColor, 0xFFEBD075.toInt())
            setColorUniform(uSecondaryColor, 0xFFC2953B.toInt())
            drawMesh(sphereMesh, PART_WOOD)
        }
    }

    private fun drawFloatingLoveOrbs3D(pose: BudgiePose) {
        for (i in 0..2) {
            val p = (pose.timeSec * 0.85f + i * 0.33f) % 1f
            val ox = -0.18f + i * 0.18f + sin(p * 6f + i) * 0.05f
            val oy = 0.72f + p * 0.34f
            val oz = 0.22f
            val r = (0.032f * sin(p * PI.toFloat())).coerceAtLeast(0.004f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, ox, oy, oz)
            Matrix.scaleM(modelMatrix, 0, r, r, r)
            setColorUniform(uPrimaryColor, 0xFFF27991.toInt())
            setColorUniform(uSecondaryColor, 0xFFD94A6B.toInt())
            drawMesh(sphereMesh, PART_CERAMIC)
        }
    }

    private fun drawMesh(mesh: MeshData, partType: Int) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        extractNormalMatrix3(modelMatrix, normalMat3)

        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix3fv(uNormalMat, 1, false, normalMat3, 0)
        GLES20.glUniform1i(uPartType, partType)

        val strideBytes = 8 * 4
        mesh.vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, strideBytes, mesh.vertexBuffer)

        mesh.vertexBuffer.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, strideBytes, mesh.vertexBuffer)

        mesh.vertexBuffer.position(6)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, strideBytes, mesh.vertexBuffer)

        mesh.indexBuffer.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.indexCount, GLES20.GL_UNSIGNED_SHORT, mesh.indexBuffer)
    }

    private fun drawSkyShader(hour: Int, isNight: Boolean, timeSec: Float) {
        val (top, mid, bot) = when {
            isNight || hour >= 21 || hour < 6 -> Triple(0xFF0E1B33.toInt(), 0xFF1A2F52.toInt(), 0xFF253C54.toInt())
            hour in 6..9 -> Triple(0xFFCDE7F5.toInt(), 0xFFF8E8CE.toInt(), 0xFFDAEBD3.toInt())
            hour in 17..20 -> Triple(0xFF6B85B3.toInt(), 0xFFE5AE89.toInt(), 0xFFC2CEAD.toInt())
            else -> Triple(0xFFD7EFFB.toInt(), 0xFFECF7EC.toInt(), 0xFFD4E8D0.toInt())
        }

        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(bgProgram)
        setColorUniform(bgUTop, top)
        setColorUniform(bgUMid, mid)
        setColorUniform(bgUBot, bot)
        GLES20.glUniform1f(bgUNight, if (isNight || hour >= 21 || hour < 6) 1f else 0f)
        GLES20.glUniform1f(bgUTime, timeSec)

        fullScreenQuad.position(0)
        GLES20.glEnableVertexAttribArray(bgAPos)
        GLES20.glVertexAttribPointer(bgAPos, 2, GLES20.GL_FLOAT, false, 0, fullScreenQuad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun setColorUniform(location: Int, argb: Int) {
        GLES20.glUniform3f(
            location,
            Color.red(argb) / 255f,
            Color.green(argb) / 255f,
            Color.blue(argb) / 255f
        )
    }

    private fun extractNormalMatrix3(m: FloatArray, out: FloatArray) {
        // Upper-left 3x3 inverse-transpose for accurate non-uniform scaled 3D normals
        val a00 = m[0]; val a01 = m[1]; val a02 = m[2]
        val a10 = m[4]; val a11 = m[5]; val a12 = m[6]
        val a20 = m[8]; val a21 = m[9]; val a22 = m[10]

        val c00 = a11 * a22 - a12 * a21
        val c01 = -(a10 * a22 - a12 * a20)
        val c02 = a10 * a21 - a11 * a20
        val c10 = -(a01 * a22 - a02 * a21)
        val c11 = a00 * a22 - a02 * a20
        val c12 = -(a00 * a21 - a01 * a20)
        val c20 = a01 * a12 - a02 * a11
        val c21 = -(a00 * a12 - a02 * a10)
        val c22 = a00 * a11 - a01 * a10

        val det = a00 * c00 + a01 * c01 + a02 * c02
        val invDet = if (abs(det) > 1e-6f) 1f / det else 1f
        // Column-major 3x3 for OpenGL
        out[0] = c00 * invDet; out[1] = c01 * invDet; out[2] = c02 * invDet
        out[3] = c10 * invDet; out[4] = c11 * invDet; out[5] = c12 * invDet
        out[6] = c20 * invDet; out[7] = c21 * invDet; out[8] = c22 * invDet
    }

    private fun linkProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun shadeColor(color: Int, factor: Float): Int {
        return Color.rgb(
            (Color.red(color) * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        )
    }

    private fun tintColor(color: Int, amount: Float): Int {
        return Color.rgb(
            (Color.red(color) + (255 - Color.red(color)) * amount).toInt().coerceIn(0, 255),
            (Color.green(color) + (255 - Color.green(color)) * amount).toInt().coerceIn(0, 255),
            (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt().coerceIn(0, 255)
        )
    }

    fun release() {
        if (program != 0) GLES20.glDeleteProgram(program)
        if (bgProgram != 0) GLES20.glDeleteProgram(bgProgram)
        program = 0
        bgProgram = 0
        initialized = false
    }

    companion object {
        private const val PART_BODY = 0
        private const val PART_HEAD = 1
        private const val PART_WING = 2
        private const val PART_TAIL = 3
        private const val PART_BEAK = 4
        private const val PART_CERE = 5
        private const val PART_EYE = 6
        private const val PART_WOOD = 7
        private const val PART_FOOT = 8
        private const val PART_SOLID_FEATHER = 9
        private const val PART_CERAMIC = 10
        private const val PART_WATER = 11

        private const val VERTEX_SHADER = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;

            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform mat3 uNormalMat;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec3 vLocalPos;
            varying vec2 vUv;

            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize(uNormalMat * aNormal);
                vLocalPos = aPos;
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec3 vLocalPos;
            varying vec2 vUv;

            uniform vec3 uCameraPos;
            uniform int uPartType;
            uniform vec3 uPrimaryColor;
            uniform vec3 uSecondaryColor;
            uniform vec3 uAccentColor;
            uniform vec3 uMarkingColor;
            uniform int uWingPattern;
            uniform int uEyeType;
            uniform float uEyePin;
            uniform int uThroatSpots;
            uniform float uTime;
            uniform float uNightMix;

            float hash21(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }

            void main() {
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 albedo = uPrimaryColor;
                float specStrength = 0.14;
                float specPower = 24.0;
                float featherBump = 0.0;
                float ao = 1.0;

                // Fine directional feather barb noise
                float barbNoise = vnoise(vec2(vUv.x * 75.0, vUv.y * 22.0));
                float microBarb = sin(vUv.x * 240.0 + barbNoise * 3.0) * 0.5 + 0.5;

                if (uPartType == 0) {
                    // 3D TORSO + NECK: Organic feathered blend between Upper Body (back/chest),
                    // Lower Body (belly), and Head collar at top of neck
                    float bellyMask = smoothstep(0.58, 0.28, vUv.y + (barbNoise - 0.5) * 0.07);
                    float backBias = smoothstep(0.15, -0.35, vLocalPos.z);
                    float lowerFactor = bellyMask * (1.0 - backBias * 0.65);
                    albedo = mix(uPrimaryColor, uSecondaryColor, lowerFactor);

                    // Seamless neck-to-head plumage transition at top of neck
                    float neckBlend = smoothstep(0.78, 0.96, vUv.y + (barbNoise - 0.5) * 0.05);
                    albedo = mix(albedo, uAccentColor, neckBlend);

                    // Overlapping contour feather rows relief (gives lush 3D plushness!)
                    vec2 fGrid = vec2(vUv.x * 16.0, vUv.y * 14.0);
                    fGrid.x += mod(floor(fGrid.y), 2.0) * 0.5;
                    vec2 fCell = fract(fGrid) - vec2(0.5, 0.45);
                    float fDist = length(fCell * vec2(1.0, 1.15));
                    float fEdge = smoothstep(0.52, 0.36, fDist);
                    featherBump = (fEdge - 0.5) * 0.22 + (microBarb - 0.5) * 0.10;
                    ao *= 0.88 + 0.12 * fEdge;
                    albedo *= 0.94 + 0.09 * barbNoise;
                    // Subtle chest ambient occlusion under chin
                    ao *= 0.82 + 0.18 * smoothstep(0.86, 0.68, vUv.y);
                } else if (uPartType == 1) {
                    // 3D HEAD: Clear adult forehead/mask + AUTHENTIC SLANTED CURVED CROWN & NAPE STRIPES!
                    vec3 lp = normalize(vLocalPos);
                    albedo = uPrimaryColor * (0.95 + 0.08 * barbNoise);

                    // Slanted curved undulating ripples wrapping backward-downward across crown & nape
                    // Forehead (lp.z > 0.42 && lp.y > -0.15) stays completely clean and bright!
                    if (uWingPattern != 5) { // Not CLEARWING
                        float barCoord = lp.y * 15.5 + lp.z * 9.5; // ~31 degree natural backward slant!
                        float wave = sin(barCoord * 3.14159 + sin(lp.x * 10.0) * 0.45);
                        float stripe = smoothstep(0.28, 0.72, wave);

                        float crownStart = (uWingPattern == 1) ? -0.05 : 0.34; // Opaline clears more crown
                        float backMask = smoothstep(crownStart, crownStart - 0.36, lp.z - lp.y * 0.32);
                        float aboveThroat = smoothstep(-0.55, -0.15, lp.y);
                        float stripeStrength = (uWingPattern == 1 || uWingPattern == 2) ? 0.52 : 0.88;
                        albedo = mix(albedo, uMarkingColor, stripe * backMask * aboveThroat * stripeStrength);
                        featherBump += stripe * backMask * 0.12;
                    }

                    // Iridescent 3D Cheek Patches on BOTH left & right cheeks
                    vec2 cheekPos = vec2(abs(lp.x) - 0.62, lp.y + 0.34);
                    float cheekD = length(vec2(cheekPos.x * 1.4, cheekPos.y * 2.1));
                    float cheekMask = smoothstep(0.38, 0.18, cheekD) * smoothstep(0.12, 0.48, lp.z);
                    albedo = mix(albedo, uSecondaryColor, cheekMask * 0.92);
                    specStrength += cheekMask * 0.22;

                    // Authentic Oval Throat Spots ("Boğaz Benekleri")
                    if (uThroatSpots > 0 && uWingPattern != 5) {
                        float spotR = (uThroatSpots == 1) ? 0.055 : 0.082;
                        float s1 = smoothstep(spotR, spotR * 0.45, length(vec2(abs(lp.x) - 0.20, lp.y + 0.62)));
                        float s2 = smoothstep(spotR, spotR * 0.45, length(vec2(abs(lp.x) - 0.46, lp.y + 0.56)));
                        float spotMask = max(s1, s2) * smoothstep(0.35, 0.68, lp.z);
                        albedo = mix(albedo, uMarkingColor, spotMask * 0.94);
                    }

                    featherBump += (microBarb - 0.5) * 0.12;
                } else if (uPartType == 2) {
                    // 3D SCULPTED WING: 5-tier overlapping scalloped covert & flight feather normal relief!
                    vec2 wg = vec2(vUv.x * 9.0, vUv.y * 8.0);
                    wg.x += mod(floor(wg.y), 2.0) * 0.5;
                    vec2 wc = fract(wg) - vec2(0.5, 0.42);
                    float scallop = length(vec2(wc.x * 1.05, wc.y * 1.25));

                    vec3 wingBase = (uWingPattern == 1) ? mix(uPrimaryColor, uSecondaryColor, 0.45) : uPrimaryColor;
                    float isPiedClear = (uWingPattern == 6 && hash21(floor(wg)) < 0.35) ? 1.0 : 0.0;

                    if (uWingPattern == 5 || isPiedClear > 0.5) {
                        // CLEARWING / Pied clear patch
                        albedo = wingBase * (0.94 + 0.08 * smoothstep(0.55, 0.2, scallop));
                    } else if (uWingPattern == 2) {
                        // SPANGLE: Luminous pale center + crisp thin dark crescent outline!
                        float ring = smoothstep(0.30, 0.39, scallop) * smoothstep(0.52, 0.44, scallop);
                        albedo = mix(wingBase * 1.05, uMarkingColor, ring * 0.92);
                    } else {
                        // NORMAL / OPALINE / CINNAMON / GREYWING: Bold dark scalloped center + bright pale margin
                        float centerR = (uWingPattern == 1) ? 0.30 : 0.38;
                        float darkCore = smoothstep(centerR + 0.08, centerR - 0.04, scallop);
                        albedo = mix(wingBase * 1.06, uMarkingColor, darkCore * 0.94);
                    }

                    // 3D scalloped feather overlap shadow & normal bump
                    float tileEdge = smoothstep(0.54, 0.36, scallop);
                    ao *= 0.80 + 0.20 * tileEdge;
                    featherBump = (tileEdge - 0.5) * 0.34 + (microBarb - 0.5) * 0.14;
                    specStrength = 0.20;
                    specPower = 32.0;
                } else if (uPartType == 3) {
                    // 3D TAIL: Tapered gradient + central feather rachis highlight
                    albedo = mix(uPrimaryColor, uSecondaryColor, vUv.y);
                    float shaft = smoothstep(0.08, 0.0, abs(vUv.x - 0.5));
                    albedo = mix(albedo, vec3(0.95, 0.97, 1.0), shaft * 0.22);
                    featherBump = (microBarb - 0.5) * 0.16 + shaft * 0.25;
                    specStrength = 0.24;
                    specPower = 36.0;
                } else if (uPartType == 4) {
                    // 3D HOOKED KERATIN BEAK
                    albedo = mix(uPrimaryColor, uSecondaryColor, smoothstep(0.25, 0.95, vUv.y));
                    specStrength = 0.55;
                    specPower = 64.0;
                    ao *= 0.84 + 0.16 * smoothstep(0.0, 0.22, vUv.y); // Cere shadow at top of beak
                } else if (uPartType == 5) {
                    // 3D FLESHY BI-LOBED CERE with realistic dark oval nostrils
                    vec3 lp = normalize(vLocalPos);
                    albedo = mix(uPrimaryColor, uSecondaryColor, smoothstep(0.3, -0.6, lp.y));
                    float nostrilDist = length(vec2(abs(lp.x) - 0.50, lp.y - 0.22) * vec2(1.4, 1.8));
                    float nostril = smoothstep(0.28, 0.14, nostrilDist) * smoothstep(0.15, 0.55, lp.z);
                    albedo = mix(albedo, vec3(0.07, 0.07, 0.10), nostril);
                    specStrength = 0.42 * (1.0 - nostril);
                    specPower = 48.0;
                } else if (uPartType == 6) {
                    // PHOTOREALISTIC 3D GLOSSY WET EYE (with radial iris & dynamic Eye Pinning!)
                    vec3 lp = normalize(vLocalPos);
                    float frontR = length(lp.xy);
                    float facingFront = smoothstep(0.0, 0.25, lp.z);

                    if (uEyeType == 2) {
                        // RUBY_RED (Albino / Lutino)
                        float pupilR = 0.44 - uEyePin * 0.18;
                        vec3 rubyIris = mix(vec3(0.82, 0.16, 0.22), vec3(0.45, 0.04, 0.08), frontR);
                        albedo = mix(rubyIris, vec3(0.18, 0.01, 0.03), smoothstep(pupilR + 0.05, pupilR - 0.03, frontR));
                    } else if (uEyeType == 1) {
                        // BABY_BLACK (full glossy dark doe eye)
                        albedo = vec3(0.04, 0.05, 0.07);
                    } else {
                        // NATURAL_IRIS (adult budgie ivory iris ring + dynamic pinning pupil!)
                        float pupilR = 0.50 - uEyePin * 0.22;
                        float irisRing = smoothstep(0.84, 0.72, frontR);
                        float pupilMask = smoothstep(pupilR + 0.05, pupilR - 0.03, frontR);
                        vec3 irisCol = vec3(0.92, 0.94, 0.89) * (0.90 + 0.12 * sin(atan(lp.y, lp.x) * 24.0));
                        albedo = mix(vec3(0.10, 0.12, 0.14), irisCol, irisRing * facingFront);
                        albedo = mix(albedo, vec3(0.02, 0.025, 0.035), pupilMask * facingFront);
                    }
                    // Wet glossy cornea studio window reflection!
                    specStrength = 1.15;
                    specPower = 128.0;
                } else if (uPartType == 7) {
                    // 3D NATURAL WOOD BARK PERCH
                    float grain = vnoise(vec2(vUv.y * 32.0, vUv.x * 10.0));
                    float ridge = vnoise(vec2(vUv.y * 64.0, vUv.x * 22.0));
                    albedo = mix(uSecondaryColor, uPrimaryColor, grain * 0.75 + ridge * 0.25);
                    featherBump = (ridge - 0.5) * 0.35;
                    specStrength = 0.08;
                    specPower = 16.0;
                } else if (uPartType == 8) {
                    // 3D SCALY ZYGODACTYL FEET
                    float scaleRing = sin(vUv.y * 36.0) * 0.5 + 0.5;
                    albedo = mix(uSecondaryColor, uPrimaryColor, 0.45 + 0.55 * scaleRing);
                    featherBump = (scaleRing - 0.5) * 0.18;
                    specStrength = 0.18;
                } else if (uPartType == 11) {
                    // SHIMMERING 3D WATER SURFACE
                    float ripple = sin(length(vLocalPos.xz) * 48.0 - uTime * 8.0) * 0.5 + 0.5;
                    albedo = mix(uSecondaryColor, uPrimaryColor, 0.55 + 0.45 * ripple);
                    specStrength = 0.95;
                    specPower = 96.0;
                } else {
                    // CERAMIC / SOLID FEATHER / LEAVES / ORBS
                    albedo = mix(uSecondaryColor, uPrimaryColor, 0.55 + 0.45 * clamp(N.y * 0.5 + 0.5, 0.0, 1.0));
                    specStrength = (uPartType == 10) ? 0.55 : 0.16;
                    specPower = (uPartType == 10) ? 64.0 : 24.0;
                }

                // Perturb surface normal subtly with feather/bark micro-relief
                vec3 perturbedN = normalize(N + vec3(featherBump * 0.35, featherBump * 0.28, featherBump * 0.20));

                // 3-POINT VOLUMETRIC 3D STUDIO LIGHTING
                vec3 keyDir = normalize(vec3(-0.55, 0.74, 0.68));
                vec3 fillDir = normalize(vec3(0.65, 0.20, 0.40));

                // Soft subsurface wrap diffuse (gives lush, velvety 3D plush feathers!)
                float wrap = (uPartType == 6 || uPartType == 4 || uPartType == 10) ? 0.08 : 0.38;
                float keyDiff = clamp((dot(perturbedN, keyDir) + wrap) / (1.0 + wrap), 0.0, 1.0);
                float fillDiff = clamp(dot(perturbedN, fillDir), 0.0, 1.0) * 0.26;

                // Hemisphere sky + warm ground bounce ambient
                float hemi = perturbedN.y * 0.5 + 0.5;
                vec3 skyAmb = mix(vec3(0.24, 0.22, 0.20), vec3(0.36, 0.42, 0.48), hemi);

                // Blinn-Phong + Satin Specular highlight
                vec3 H = normalize(keyDir + V);
                float spec = pow(max(dot(perturbedN, H), 0.0), specPower) * specStrength;

                // Crisp 3D Fresnel Rim Light along silhouette (eliminates flat paper look completely!)
                float fresnel = pow(1.0 - max(dot(perturbedN, V), 0.0), 3.0);
                vec3 rimCol = mix(vec3(1.0, 0.98, 0.90), vec3(0.55, 0.68, 0.95), uNightMix);
                float rimStrength = (uPartType == 7) ? 0.14 : 0.34;

                vec3 keyColor = mix(vec3(1.04, 1.00, 0.93), vec3(0.55, 0.65, 0.88), uNightMix);
                vec3 color = albedo * (skyAmb + keyDiff * keyColor * 0.88 + fillDiff * vec3(0.76, 0.86, 1.0)) * ao;
                color += vec3(1.0, 0.99, 0.95) * spec;
                color += rimCol * fresnel * rimStrength * (0.45 + 0.55 * keyDiff);

                // Gentle warm twilight wash at night
                color = mix(color, color * vec3(0.70, 0.78, 0.96), uNightMix * 0.48);

                // Filmic tone-curve soft shoulder for lush natural color
                color = color / (color + vec3(0.18)) * 1.12;
                color = clamp(color, 0.0, 1.0);

                // Premultiplied alpha (a = 1.0 for opaque 3D geometry)
                gl_FragColor = vec4(color, 1.0);
            }
        """

        private const val BG_VERTEX_SHADER = """
            attribute vec2 aPos;
            varying vec2 vUv;
            void main() {
                vUv = aPos * 0.5 + 0.5;
                gl_Position = vec4(aPos, 0.999, 1.0);
            }
        """

        private const val BG_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vUv;
            uniform vec3 uTop;
            uniform vec3 uMid;
            uniform vec3 uBot;
            uniform float uNight;
            uniform float uTime;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            void main() {
                vec3 col = (vUv.y > 0.45)
                    ? mix(uMid, uTop, (vUv.y - 0.45) / 0.55)
                    : mix(uBot, uMid, vUv.y / 0.45);

                if (uNight > 0.5) {
                    vec2 g = floor(vUv * vec2(28.0, 50.0));
                    float rnd = hash(g);
                    if (rnd > 0.965 && vUv.y > 0.45) {
                        vec2 f = fract(vUv * vec2(28.0, 50.0)) - 0.5;
                        float star = smoothstep(0.22, 0.02, length(f));
                        float twinkle = 0.55 + 0.45 * sin(uTime * 1.8 + rnd * 40.0);
                        col += vec3(0.88, 0.92, 1.0) * star * twinkle * 0.85;
                    }
                    // Soft moon halo
                    float moonD = length((vUv - vec2(0.78, 0.84)) * vec2(1.0, 1.8));
                    col += vec3(0.75, 0.85, 1.0) * smoothstep(0.28, 0.0, moonD) * 0.22;
                } else {
                    // Warm sunlit foliage bokeh glow
                    float sunD = length((vUv - vec2(0.22, 0.82)) * vec2(1.0, 1.6));
                    col += vec3(1.0, 0.97, 0.84) * smoothstep(0.55, 0.0, sunD) * 0.20;
                }
                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
