package com.muhabbetkusum.app.render3d

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.Matrix
import android.util.Log
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgieBehavior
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
 * Real-time OpenGL ES 2.0 3D Budgerigar Renderer.
 *
 * Uses the user's photorealistic sculpted 3D GLB budgerigar asset (`budgie_model.bm3d` +
 * `budgie_color.jpg`, 21.5k triangles, GPU VBOs + mipmapped 1024px feather texture) with:
 * - Smooth GPU vertex skinning across Neck/Head, Left/Right Wings, Tail, Right Foot, and BodyBuild
 * - Photorealistic 5-zone + 7-wing-pattern + Cere/Cheek/Eye pigment recoloring preserving 100%
 *   of original sculpted feather shading, crown/nape stripes, and scalloped covert markings
 * - Dynamic eye-pinning iris, glossy cornea catchlight, and blinking/drowsy feathered eyelids
 * - 3D natural wooden branches (main + upper flight branch), leaves, ceramic seed/water bowls,
 *   floating love orbs, and optional 2nd companion friend budgerigar
 * - Graceful fallback to procedural 3D meshes if assets are unavailable
 */
class BudgieGL3DRenderer {

    // Procedural / Props shader program
    private var program = 0
    private var bgProgram = 0

    // Photorealistic GLB Skinned Textured shader program
    private var glbProgram = 0
    private val assetModel = BudgieAssetModel()

    // Procedural shader handles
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

    // GLB Skinned shader handles
    private var glbAPos = 0
    private var glbANormal = 0
    private var glbAUv = 0
    private var glbAZoneA = 0
    private var glbAZoneB = 0
    private var glbARig = 0

    private var glbUMvp = 0
    private var glbUModel = 0
    private var glbUNormalMat = 0
    private var glbUCameraPos = 0
    private var glbUTexture = 0
    private var glbUHeadEuler = 0
    private var glbUHeadTrans = 0
    private var glbUWingLRot = 0
    private var glbUWingRRot = 0
    private var glbUTailRot = 0
    private var glbUBodyScale = 0
    private var glbUHeadScale = 0
    private var glbUFluff = 0
    private var glbUCheekFluff = 0
    private var glbUTailFan = 0
    private var glbUOneFootTuck = 0
    private var glbUStandFootCenter = 0
    private var glbUWingStretch = 0
    private var glbUBeakOpen = 0

    private var glbUHeadColor = 0
    private var glbUUpperColor = 0
    private var glbULowerColor = 0
    private var glbUWingColor = 0
    private var glbUTailColor = 0
    private var glbUCheekColor = 0
    private var glbUCereColor = 0
    private var glbUMarkingColor = 0
    private var glbUFootColor = 0
    private var glbUWingPattern = 0
    private var glbUEyeType = 0
    private var glbUEyePin = 0
    private var glbUEyeClose = 0
    private var glbUThroatSpots = 0
    private var glbUNightMix = 0

    // Background shader handles
    private var bgAPos = 0
    private var bgUTop = 0
    private var bgUMid = 0
    private var bgUBot = 0
    private var bgUNight = 0
    private var bgUTime = 0
    private lateinit var fullScreenQuad: FloatBuffer

    // 3D Meshes (props + procedural fallback)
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
    private val rotMat4 = FloatArray(16)
    private val rotMat3 = FloatArray(9)

    private var initialized = false
    private var viewportW = 1
    private var viewportH = 1

    fun initGL(context: Context? = null) {
        program = linkProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        bgProgram = linkProgram(BG_VERTEX_SHADER, BG_FRAGMENT_SHADER)
        glbProgram = linkProgram(GLB_VERTEX_SHADER, GLB_FRAGMENT_SHADER)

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

        // GLB skinned shader locations
        glbAPos = GLES20.glGetAttribLocation(glbProgram, "aPos")
        glbANormal = GLES20.glGetAttribLocation(glbProgram, "aNormal")
        glbAUv = GLES20.glGetAttribLocation(glbProgram, "aUv")
        glbAZoneA = GLES20.glGetAttribLocation(glbProgram, "aZoneA")
        glbAZoneB = GLES20.glGetAttribLocation(glbProgram, "aZoneB")
        glbARig = GLES20.glGetAttribLocation(glbProgram, "aRig")

        glbUMvp = GLES20.glGetUniformLocation(glbProgram, "uMvp")
        glbUModel = GLES20.glGetUniformLocation(glbProgram, "uModel")
        glbUNormalMat = GLES20.glGetUniformLocation(glbProgram, "uNormalMat")
        glbUCameraPos = GLES20.glGetUniformLocation(glbProgram, "uCameraPos")
        glbUTexture = GLES20.glGetUniformLocation(glbProgram, "uTexture")
        glbUHeadEuler = GLES20.glGetUniformLocation(glbProgram, "uHeadEuler")
        glbUHeadTrans = GLES20.glGetUniformLocation(glbProgram, "uHeadTrans")
        glbUWingLRot = GLES20.glGetUniformLocation(glbProgram, "uWingLRot")
        glbUWingRRot = GLES20.glGetUniformLocation(glbProgram, "uWingRRot")
        glbUTailRot = GLES20.glGetUniformLocation(glbProgram, "uTailRot")
        glbUBodyScale = GLES20.glGetUniformLocation(glbProgram, "uBodyScale")
        glbUHeadScale = GLES20.glGetUniformLocation(glbProgram, "uHeadScale")
        glbUFluff = GLES20.glGetUniformLocation(glbProgram, "uFluff")
        glbUCheekFluff = GLES20.glGetUniformLocation(glbProgram, "uCheekFluff")
        glbUTailFan = GLES20.glGetUniformLocation(glbProgram, "uTailFan")
        glbUOneFootTuck = GLES20.glGetUniformLocation(glbProgram, "uOneFootTuck")
        glbUStandFootCenter = GLES20.glGetUniformLocation(glbProgram, "uStandFootCenter")
        glbUWingStretch = GLES20.glGetUniformLocation(glbProgram, "uWingStretch")
        glbUBeakOpen = GLES20.glGetUniformLocation(glbProgram, "uBeakOpen")

        glbUHeadColor = GLES20.glGetUniformLocation(glbProgram, "uHeadColor")
        glbUUpperColor = GLES20.glGetUniformLocation(glbProgram, "uUpperColor")
        glbULowerColor = GLES20.glGetUniformLocation(glbProgram, "uLowerColor")
        glbUWingColor = GLES20.glGetUniformLocation(glbProgram, "uWingColor")
        glbUTailColor = GLES20.glGetUniformLocation(glbProgram, "uTailColor")
        glbUCheekColor = GLES20.glGetUniformLocation(glbProgram, "uCheekColor")
        glbUCereColor = GLES20.glGetUniformLocation(glbProgram, "uCereColor")
        glbUMarkingColor = GLES20.glGetUniformLocation(glbProgram, "uMarkingColor")
        glbUFootColor = GLES20.glGetUniformLocation(glbProgram, "uFootColor")
        glbUWingPattern = GLES20.glGetUniformLocation(glbProgram, "uWingPattern")
        glbUEyeType = GLES20.glGetUniformLocation(glbProgram, "uEyeType")
        glbUEyePin = GLES20.glGetUniformLocation(glbProgram, "uEyePin")
        glbUEyeClose = GLES20.glGetUniformLocation(glbProgram, "uEyeClose")
        glbUThroatSpots = GLES20.glGetUniformLocation(glbProgram, "uThroatSpots")
        glbUNightMix = GLES20.glGetUniformLocation(glbProgram, "uNightMix")

        bgAPos = GLES20.glGetAttribLocation(bgProgram, "aPos")
        bgUTop = GLES20.glGetUniformLocation(bgProgram, "uTop")
        bgUMid = GLES20.glGetUniformLocation(bgProgram, "uMid")
        bgUBot = GLES20.glGetUniformLocation(bgProgram, "uBot")
        bgUNight = GLES20.glGetUniformLocation(bgProgram, "uNight")
        bgUTime = GLES20.glGetUniformLocation(bgProgram, "uTime")

        val quad = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        fullScreenQuad = ByteBuffer.allocateDirect(quad.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fullScreenQuad.put(quad).position(0)

        // Load real photorealistic 3D GLB model if Context is provided
        if (context != null) {
            assetModel.loadGL(context)
        }

        // Always create prop & detail meshes (branches, bowls, lower mandible/tongue, scratching foot/toes)
        perchMesh = BudgieMesh3D.createPerchMesh()
        bowlMesh = BudgieMesh3D.createBowlMesh()
        sphereMesh = BudgieMesh3D.createSphereMesh(18, 22, 1f)
        lowerBeakMesh = BudgieMesh3D.createLowerBeakMesh()
        toeMesh = BudgieMesh3D.createCurvedToeMesh()
        if (!assetModel.isLoaded) {
            torsoMesh = BudgieMesh3D.createTorsoAndNeckMesh()
            headMesh = BudgieMesh3D.createHeadMesh()
            upperBeakMesh = BudgieMesh3D.createUpperBeakMesh()
            cereMesh = BudgieMesh3D.createCereMesh()
            leftWingMesh = BudgieMesh3D.createWingMesh(+1f)
            rightWingMesh = BudgieMesh3D.createWingMesh(-1f)
            tailMesh = BudgieMesh3D.createTailMesh()
        }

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
        val bird1Elev = if (!pose.isHidden && pose.behavior != BudgieBehavior.FLY_AWAY) pose.perchPosY else 0f
        val bird2Elev = if (hasCompanion && !companionPose!!.isHidden && companionPose.behavior != BudgieBehavior.FLY_AWAY) {
            companionPose.perchPosY
        } else 0f
        val maxBirdY = maxOf(0f, maxOf(bird1Elev, bird2Elev)).coerceAtMost(0.45f)

        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val baseDist = if (aspect < 0.72f) 4.35f else 3.90f
        val camDist = (if (hasCompanion) baseDist * 1.16f else baseDist) + maxBirdY * 0.65f
        val camYawOrbit = sin(pose.timeSec * 0.28f) * 0.08f
        val camX = -1.62f * (camDist / 3.55f) + camYawOrbit
        val camY = 0.24f + maxBirdY * 0.48f + verticalOffset
        val camZ = 3.12f * (camDist / 3.55f)
        val targetX = (if (hasCompanion) 0.06f else 0.02f) + maxBirdY * 0.25f
        val targetY = -0.04f + maxBirdY * 0.52f + verticalOffset

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            targetX, targetY, -0.08f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uCameraPos, camX, camY, camZ)
        GLES20.glUniform1f(uTime, pose.timeSec)
        GLES20.glUniform1f(uNightMix, if (pose.isNightAmbiance) 1f else 0f)

        // 1. Main lower 3D wooden perch + upper/back 3D wooden branch (wide enough for both birds!)
        if (drawPerch) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, -0.58f, -0.02f)
            Matrix.rotateM(modelMatrix, 0, -6f, 0f, 1f, 0f)
            setColorUniform(uPrimaryColor, 0xFF8B6240.toInt())
            setColorUniform(uSecondaryColor, 0xFF4B311C.toInt())
            drawMesh(perchMesh, PART_WOOD)

            // Second upper/back natural branch positioned clearly behind both birds' tails (+0.25 Y, -0.86 Z)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0.34f, -0.32f, -0.88f)
            Matrix.rotateM(modelMatrix, 0, -8f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 3f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.74f, 0.84f, 0.84f)
            drawMesh(perchMesh, PART_WOOD)

            drawLeaf3D(0.92f, -0.52f, 0.10f, 22f, -24f, if (pose.isNightAmbiance) 0xFF3A6443.toInt() else 0xFF569D52.toInt())
            drawLeaf3D(0.84f, -0.56f, 0.16f, -18f, 28f, if (pose.isNightAmbiance) 0xFF2E5438.toInt() else 0xFF448444.toInt())
            drawLeaf3D(1.06f, -0.24f, -0.76f, 26f, -18f, if (pose.isNightAmbiance) 0xFF3A6443.toInt() else 0xFF59A355.toInt())
        }

        // 2. Primary 3D Budgerigar
        if (!pose.isHidden) {
            val baseOffsetX = if (hasCompanion) -0.34f else 0f
            drawSingleBudgie3D(
                appearance = appearance,
                pose = pose,
                worldOffsetX = baseOffsetX + pose.perchPosX,
                worldOffsetY = pose.perchPosY,
                worldOffsetZ = pose.perchPosZ,
                facingYawDeg = if (hasCompanion) 10f else 0f,
                drawProps = drawProps,
                camX = camX,
                camY = camY,
                camZ = camZ
            )
        }

        // 3. Optional 2nd Companion 3D Friend Budgerigar!
        if (hasCompanion && !companionPose!!.isHidden) {
            drawSingleBudgie3D(
                appearance = companionAppearance!!,
                pose = companionPose,
                worldOffsetX = 0.36f + companionPose.perchPosX * 0.55f,
                worldOffsetY = companionPose.perchPosY,
                worldOffsetZ = -0.05f + companionPose.perchPosZ,
                facingYawDeg = -28f,
                drawProps = drawProps && (companionPose.eatProgress > 0.04f || companionPose.drinkProgress > 0.04f),
                camX = camX,
                camY = camY,
                camZ = camZ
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
        drawProps: Boolean,
        camX: Float,
        camY: Float,
        camZ: Float
    ) {
        val markingColor = when (appearance.wingPattern) {
            WingPattern.NORMAL -> 0xFF181B1F.toInt()
            WingPattern.OPALINE -> shadeColor(appearance.upperBodyColor, 0.36f)
            WingPattern.SPANGLE -> 0xFF1E2228.toInt()
            WingPattern.CINNAMON -> 0xFF7B4A2D.toInt()
            WingPattern.GREYWING -> 0xFF78828E.toInt()
            WingPattern.CLEARWING -> 0xFFCED4DA.toInt()
            WingPattern.PIED -> 0xFF22262B.toInt()
        }

        val build = appearance.bodyBuild
        val breathX = 1f + sin(pose.breathPhase) * 0.015f + pose.fluffAmount * 0.08f
        val breathY = 1f + sin(pose.breathPhase) * 0.010f + pose.fluffAmount * 0.04f
        val breathZ = 1f + sin(pose.breathPhase) * 0.016f + pose.fluffAmount * 0.09f

        val shudderX = pose.shudderOffsetX * 0.024f

        val eatEase = sin(minOf(1f, pose.eatProgress * 2.2f) * PI.toFloat() * 0.5f)
        val peckPulse = abs(sin(pose.timeSec * 14f))
        val drinkCycle = (pose.timeSec * 1.15f) % 1f
        val drinkSip = if (drinkCycle < 0.50f) sin((drinkCycle / 0.50f) * PI.toFloat()) else 0f
        val drinkSwallow = if (drinkCycle >= 0.50f) sin(((drinkCycle - 0.50f) / 0.50f) * PI.toFloat()) else 0f

        val bodyPitch = when {
            pose.eatProgress > 0.01f -> (25f + 6f * peckPulse) * eatEase
            pose.drinkProgress > 0.01f -> (30f * drinkSip - 6f * drinkSwallow) * pose.drinkProgress
            pose.scratchNeckProgress > 0.01f -> 10f * pose.scratchNeckProgress
            pose.behavior == BudgieBehavior.FLY_TO_BRANCH ||
                pose.behavior == BudgieBehavior.FLY_AWAY -> 22f
            else -> 0f
        }

        // Root pivot at bird's perch contact in 3D space (matches GLB grip center y = -0.52)
        Matrix.setIdentityM(rootMatrix, 0)
        Matrix.translateM(rootMatrix, 0, worldOffsetX + shudderX, worldOffsetY - 0.52f, worldOffsetZ)
        Matrix.rotateM(rootMatrix, 0, facingYawDeg, 0f, 1f, 0f)
        Matrix.rotateM(rootMatrix, 0, bodyPitch, 1f, 0f, 0f)
        Matrix.translateM(rootMatrix, 0, 0f, 0.52f, 0f)

        val usedGlb = assetModel.isLoaded && glbProgram != 0
        if (usedGlb) {
            drawGlbBudgie3D(
                appearance = appearance,
                pose = pose,
                markingColor = markingColor,
                breathX = breathX,
                breathY = breathY,
                breathZ = breathZ,
                camX = camX,
                camY = camY,
                camZ = camZ
            )
        } else {
            drawProceduralBudgie3D(appearance, pose, markingColor, breathX, breathY, breathZ)
        }

        // Procedural shader for GLB open-mouth/tongue, scratching foot/leg, 3D bowls, and love orbs
        val needsGlbDetail = usedGlb && (pose.beakOpen > 0.14f || pose.scratchNeckProgress > 0.02f)
        val needsProps = drawProps && (pose.eatProgress > 0.04f || pose.drinkProgress > 0.04f || pose.pettingIntensity > 0.08f)
        if (needsGlbDetail || needsProps) {
            GLES20.glUseProgram(program)
            GLES20.glUniform3f(uCameraPos, camX, camY, camZ)
            GLES20.glUniform1f(uTime, pose.timeSec)
            GLES20.glUniform1f(uNightMix, if (pose.isNightAmbiance) 1f else 0f)

            if (usedGlb && pose.beakOpen > 0.14f) {
                drawGlbOpenMouthAndTongue3D(appearance, pose)
            }
            if (usedGlb && pose.scratchNeckProgress > 0.02f) {
                drawGlbScratchingFootAndLeg3D(appearance, pose)
            }

            if (drawProps) {
                if (pose.eatProgress > 0.04f) {
                    drawPropBowl3D(
                        isWater = false,
                        progress = pose.eatProgress,
                        worldOffsetX = worldOffsetX,
                        worldOffsetY = worldOffsetY,
                        worldOffsetZ = worldOffsetZ,
                        facingYawDeg = facingYawDeg
                    )
                }
                if (pose.drinkProgress > 0.04f) {
                    drawPropBowl3D(
                        isWater = true,
                        progress = pose.drinkProgress,
                        worldOffsetX = worldOffsetX,
                        worldOffsetY = worldOffsetY,
                        worldOffsetZ = worldOffsetZ,
                        facingYawDeg = facingYawDeg
                    )
                }
                if (pose.pettingIntensity > 0.08f) {
                    drawFloatingLoveOrbs3D(pose, worldOffsetX, worldOffsetY, worldOffsetZ)
                }
            }
        }
    }

    /**
     * Renders the real photorealistic sculpted 3D GLB budgerigar with smooth GPU skeletal
     * deformation (neck/head, left/right wings, tail, right foot tuck, body build morph)
     * and 5-zone + 7-wing-pattern pigment recoloring.
     */
    private fun drawGlbBudgie3D(
        appearance: BudgieAppearance,
        pose: BudgiePose,
        markingColor: Int,
        breathX: Float,
        breathY: Float,
        breathZ: Float,
        camX: Float,
        camY: Float,
        camZ: Float
    ) {
        GLES20.glUseProgram(glbProgram)

        System.arraycopy(rootMatrix, 0, modelMatrix, 0, 16)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        extractNormalMatrix3(modelMatrix, normalMat3)

        GLES20.glUniformMatrix4fv(glbUMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(glbUModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix3fv(glbUNormalMat, 1, false, normalMat3, 0)
        GLES20.glUniform3f(glbUCameraPos, camX, camY, camZ)
        GLES20.glUniform1f(glbUNightMix, if (pose.isNightAmbiance) 1f else 0f)

        // Bind photorealistic 1024x1024 budgerigar feather texture
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, assetModel.textureId)
        GLES20.glUniform1i(glbUTexture, 0)

        // --- Skeletal Animation Matrices ---
        val build = appearance.bodyBuild
        // Normalize BodyBuild relative to SLIM baseline (GLB itself is already a sleek natural budgie!)
        val buildW = (build.bodyWidthScale / 0.88f).coerceIn(0.92f, 1.24f)
        val buildD = (build.chestDepthScale / 0.86f).coerceIn(0.92f, 1.24f)
        val headS = (build.headScale / 0.96f).coerceIn(0.94f, 1.16f)
        val effectiveHeadScale = headS * (1f + pose.fluffAmount * 0.04f)
        GLES20.glUniform3f(glbUBodyScale, buildW * breathX, breathY, buildD * breathZ)
        GLES20.glUniform1f(glbUHeadScale, effectiveHeadScale)
        GLES20.glUniform1f(glbUFluff, pose.fluffAmount)
        GLES20.glUniform1f(glbUCheekFluff, pose.cheekFluff)
        GLES20.glUniform1f(glbUTailFan, pose.tailFan)
        // Smoothly tuck welded GLB -X foot inside belly (one-foot rest/sleep OR neck scratch),
        // and center the standing +X foot directly beneath the body midline during one-foot sleep/rest!
        GLES20.glUniform1f(glbUOneFootTuck, computeRightFootTuck(pose.oneFootTuck, pose.scratchNeckProgress))
        GLES20.glUniform1f(glbUStandFootCenter, computeStandingFootCenter(pose.oneFootTuck))
        GLES20.glUniform1f(glbUWingStretch, pose.wingStretch)
        GLES20.glUniform1f(glbUBeakOpen, pose.beakOpen)

        // Head / Neck Articulation (per-vertex SLERP angle rotation -> zero neck twist or collapse!)
        val preen = pose.preenProgress
        val sleepTuck = pose.sleepTuckAmount
        val scratch = pose.scratchNeckProgress
        val scratchWiggle = ((scratch - 0.85f) / 0.15f).coerceIn(0f, 1f)
        val scratchRub = sin(pose.timeSec * 38f) * scratchWiggle
        val yawnAmt = if (pose.behavior == BudgieBehavior.YAWNING) pose.beakOpen else 0f
        val eatEase = sin(minOf(1f, pose.eatProgress * 2.2f) * PI.toFloat() * 0.5f)
        val peckPulse = abs(sin(pose.timeSec * 14f))
        val drinkCycle = (pose.timeSec * 1.15f) % 1f
        val drinkSip = if (drinkCycle < 0.50f) sin((drinkCycle / 0.50f) * PI.toFloat()) else 0f
        val drinkSwallow = if (drinkCycle >= 0.50f) sin(((drinkCycle - 0.50f) / 0.50f) * PI.toFloat()) else 0f
        val activeFeed = maxOf(pose.eatProgress, pose.drinkProgress)
        val idleMask = (1f - sleepTuck) * (1f - activeFeed) * (1f - scratch)

        val bobY = pose.headOffsetY * 0.0045f * idleMask
        val bobZ = -pose.headOffsetX * 0.0038f * idleMask

        // Note: GLB rest pose already looks naturally ~14° toward viewer (-X), so rest yaw is 0°!
        val headYaw = -preen * 70f +
            sleepTuck * 108f -
            scratch * 22f +
            sin(pose.timeSec * 0.65f) * 6.0f * idleMask
        val headPitch = preen * 28f +
            sleepTuck * 14f -
            yawnAmt * 15f +
            scratch * 24f + scratchRub * 2.2f +
            (16f + 8f * peckPulse) * eatEase +
            (22f * drinkSip - 24f * drinkSwallow) * pose.drinkProgress +
            pose.beakOpen * 2.5f * idleMask * (1f - yawnAmt)
        val headRoll = -pose.headTiltDeg * 0.85f * idleMask -
            sleepTuck * 6f +
            yawnAmt * 6f +
            scratch * 28f + scratchRub * 2.5f

        val headTx = preen * -0.04f + sleepTuck * 0.022f - scratch * 0.055f
        val headTy = bobY - preen * 0.055f - sleepTuck * 0.062f + yawnAmt * 0.024f - scratch * 0.095f -
            eatEase * 0.015f - drinkSip * pose.drinkProgress * 0.015f
        val headTz = bobZ - preen * 0.030f - sleepTuck * 0.072f + yawnAmt * 0.015f + scratch * 0.025f +
            eatEase * 0.020f + drinkSip * pose.drinkProgress * 0.020f

        val degToRad = (PI / 180.0).toFloat()
        GLES20.glUniform3f(glbUHeadEuler, headPitch * degToRad, headYaw * degToRad, headRoll * degToRad)
        GLES20.glUniform3f(glbUHeadTrans, headTx, headTy, headTz)

        // Store exact world transform of GLB head (rw = 1.0) so open mouth & pink tongue track seamlessly!
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, -0.015f + headTx, 0.17f + headTy, 0.14f + headTz)
        Matrix.rotateM(tempMatrix, 0, headYaw, 0f, 1f, 0f)
        Matrix.rotateM(tempMatrix, 0, headPitch, 1f, 0f, 0f)
        Matrix.rotateM(tempMatrix, 0, headRoll, 0f, 0f, 1f)
        Matrix.scaleM(tempMatrix, 0, effectiveHeadScale, effectiveHeadScale, effectiveHeadScale)
        Matrix.translateM(tempMatrix, 0, 0.015f, -0.17f, -0.14f)
        Matrix.multiplyMM(headMatrix, 0, rootMatrix, 0, tempMatrix, 0)

        // Left (+X) & Right (-X) 3D Wing Flapping + Iconic Viewer-Side Wing Stretch
        val flap = pose.wingFlapAngle
        val stretch = pose.wingStretch
        setEulerMat3(glbUWingLRot, yawDeg = flap * 12f, pitchDeg = -flap * 14f, rollDeg = flap * 62f)
        setEulerMat3(
            glbUWingRRot,
            yawDeg = -flap * 12f - stretch * 16f,
            pitchDeg = -flap * 14f - stretch * 22f,
            rollDeg = -flap * 62f - stretch * 18f
        )

        // Tail Wag & Breathing Bob
        val tailWag = pose.tailWagDeg + sin(pose.breathPhase - 0.5f) * 1.6f
        val tailBobPitch = sin(pose.breathPhase - 0.4f) * 2.2f
        setEulerMat3(glbUTailRot, yawDeg = tailWag * 0.4f, pitchDeg = tailBobPitch, rollDeg = tailWag)

        // --- Multi-Zone Color & Mutation Uniforms ---
        setColorUniform(glbUHeadColor, appearance.headColor)
        setColorUniform(glbUUpperColor, appearance.upperBodyColor)
        setColorUniform(glbULowerColor, appearance.lowerBodyColor)
        setColorUniform(glbUWingColor, appearance.wingColor)
        setColorUniform(glbUTailColor, appearance.tailColor)
        setColorUniform(glbUCheekColor, appearance.cheekColor)
        setColorUniform(glbUCereColor, appearance.cereType.colorArgb)
        setColorUniform(glbUMarkingColor, markingColor)

        val isPinkFeet = appearance.eyeType == EyeType.RUBY_RED || appearance.wingPattern == WingPattern.PIED
        val footTint = if (isPinkFeet) 0xFFE8B4BA.toInt() else 0xFFB8C0C9.toInt()
        setColorUniform(glbUFootColor, footTint)

        GLES20.glUniform1i(glbUWingPattern, appearance.wingPattern.ordinal)
        GLES20.glUniform1i(glbUEyeType, appearance.eyeType.ordinal)
        GLES20.glUniform1f(glbUEyePin, pose.eyePinAmount)
        val eyeClose = maxOf(pose.blinkAmount, pose.drowsiness * 0.92f).coerceIn(0f, 1f)
        GLES20.glUniform1f(glbUEyeClose, eyeClose)
        GLES20.glUniform1i(
            glbUThroatSpots,
            when (appearance.throatSpots) {
                ThroatSpotStyle.CLASSIC -> 2
                ThroatSpotStyle.SUBTLE -> 1
                ThroatSpotStyle.NONE -> 0
            }
        )

        // --- Bind GPU VBO / IBO and Draw 21,577 Triangles ---
        val stride = BudgieAssetModel.STRIDE_BYTES
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, assetModel.vertexVbo)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, assetModel.indexVbo)

        GLES20.glEnableVertexAttribArray(glbAPos)
        GLES20.glVertexAttribPointer(glbAPos, 3, GLES20.GL_FLOAT, false, stride, 0)

        GLES20.glEnableVertexAttribArray(glbANormal)
        GLES20.glVertexAttribPointer(glbANormal, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)

        GLES20.glEnableVertexAttribArray(glbAUv)
        GLES20.glVertexAttribPointer(glbAUv, 2, GLES20.GL_FLOAT, false, stride, 6 * 4)

        GLES20.glEnableVertexAttribArray(glbAZoneA)
        GLES20.glVertexAttribPointer(glbAZoneA, 4, GLES20.GL_FLOAT, false, stride, 8 * 4)

        GLES20.glEnableVertexAttribArray(glbAZoneB)
        GLES20.glVertexAttribPointer(glbAZoneB, 4, GLES20.GL_FLOAT, false, stride, 12 * 4)

        GLES20.glEnableVertexAttribArray(glbARig)
        GLES20.glVertexAttribPointer(glbARig, 4, GLES20.GL_FLOAT, false, stride, 16 * 4)

        GLES20.glDrawElements(GLES20.GL_TRIANGLES, assetModel.indexCount, GLES20.GL_UNSIGNED_SHORT, 0)

        // Cleanly disable extra attributes & unbind VBOs so procedural prop draws never collide
        GLES20.glDisableVertexAttribArray(glbAPos)
        GLES20.glDisableVertexAttribArray(glbANormal)
        GLES20.glDisableVertexAttribArray(glbAUv)
        GLES20.glDisableVertexAttribArray(glbAZoneA)
        GLES20.glDisableVertexAttribArray(glbAZoneB)
        GLES20.glDisableVertexAttribArray(glbARig)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    private fun setEulerMat3(location: Int, yawDeg: Float, pitchDeg: Float, rollDeg: Float) {
        Matrix.setIdentityM(rotMat4, 0)
        Matrix.rotateM(rotMat4, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(rotMat4, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(rotMat4, 0, rollDeg, 0f, 0f, 1f)
        rotMat3[0] = rotMat4[0]; rotMat3[1] = rotMat4[1]; rotMat3[2] = rotMat4[2]
        rotMat3[3] = rotMat4[4]; rotMat3[4] = rotMat4[5]; rotMat3[5] = rotMat4[6]
        rotMat3[6] = rotMat4[8]; rotMat3[7] = rotMat4[9]; rotMat3[8] = rotMat4[10]
        GLES20.glUniformMatrix3fv(location, 1, false, rotMat3, 0)
    }

    /**
     * Fallback procedural 3D budgerigar renderer (only invoked if Context was not supplied or assets failed).
     */
    private fun drawProceduralBudgie3D(
        appearance: BudgieAppearance,
        pose: BudgiePose,
        markingColor: Int,
        breathX: Float,
        breathY: Float,
        breathZ: Float
    ) {
        GLES20.glUseProgram(program)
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
        setColorUniform(uMarkingColor, markingColor)

        val build = appearance.bodyBuild
        drawFeet3D(appearance, pose)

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

        val tailWag = pose.tailWagDeg + sin(pose.breathPhase - 0.5f) * 1.6f
        drawTail3D(appearance, pose, tailWag)

        drawWing3D(leftWingMesh, +1f, appearance, pose, build.bodyWidthScale * breathX, build.chestDepthScale * breathZ)
        drawWing3D(rightWingMesh, -1f, appearance, pose, build.bodyWidthScale * breathX, build.chestDepthScale * breathZ)

        val preen = pose.preenProgress
        val sleepTuck = pose.sleepTuckAmount
        val bobY = pose.headOffsetY * 0.0055f * (1f - sleepTuck)
        val bobZ = -pose.headOffsetX * 0.0045f * (1f - sleepTuck)
        val headYaw = -16f * (1f - sleepTuck) * (1f - preen) - preen * 96f + sleepTuck * 155f + sin(pose.timeSec * 0.65f) * 6f * (1f - sleepTuck)
        val headPitch = preen * 36f + sleepTuck * 22f +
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
    }

    private fun drawTail3D(appearance: BudgieAppearance, pose: BudgiePose, wagDeg: Float) {
        val tailColor = appearance.tailColor
        val tailTip = shadeColor(tailColor, 0.62f)
        val fan = pose.tailFan * 10f

        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, 0f, -0.46f, -0.24f)
        Matrix.rotateM(tempMatrix, 0, wagDeg, 0f, 0f, 1f)
        Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
        setColorUniform(uPrimaryColor, tailColor)
        setColorUniform(uSecondaryColor, tailTip)
        drawMesh(tailMesh, PART_TAIL)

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

        val standFootX = 0.095f * (1f - computeStandingFootCenter(pose.oneFootTuck))
        drawSingleFoot3D(x = standFootX, y = -0.52f, z = 0.02f, stretch = 0f)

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

    /**
     * Renders the articulated 3D open mouth cavity, glossy fleshy pink parrot tongue, and hinged
     * lower mandible in exact GLB head space whenever the bird yawns wide or chirps!
     */
    private fun drawGlbOpenMouthAndTongue3D(appearance: BudgieAppearance, pose: BudgiePose) {
        val open = pose.beakOpen.coerceIn(0f, 1f)
        val isYawn = pose.behavior == BudgieBehavior.YAWNING
        val tongueVis = if (isYawn) open else (open * 0.72f)
        val tongueBob = sin(pose.timeSec * 8.5f) * 0.005f * open

        // 1. Warm dark oral cavity right beneath the lifted upper beak
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, -0.068f, 0.282f - open * 0.010f, 0.416f)
        Matrix.rotateM(tempMatrix, 0, -14f, 0f, 1f, 0f)
        Matrix.scaleM(tempMatrix, 0, 0.036f, 0.018f + open * 0.036f, 0.040f)
        Matrix.multiplyMM(modelMatrix, 0, headMatrix, 0, tempMatrix, 0)
        setColorUniform(uPrimaryColor, 0xFF6B2030.toInt())
        setColorUniform(uSecondaryColor, 0xFF3A0E18.toInt())
        drawMesh(sphereMesh, PART_SOLID_FEATHER)

        // 2. Iconic fleshy rounded pink budgerigar tongue clearly visible inside open beak!
        if (tongueVis > 0.16f) {
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.translateM(
                tempMatrix, 0,
                -0.071f,
                0.272f - open * 0.008f + tongueBob,
                0.428f + open * 0.016f
            )
            Matrix.rotateM(tempMatrix, 0, -14f, 0f, 1f, 0f)
            Matrix.rotateM(tempMatrix, 0, -16f + sin(pose.timeSec * 7f) * 7f, 1f, 0f, 0f)
            val tScale = 0.65f + 0.35f * tongueVis
            Matrix.scaleM(tempMatrix, 0, 0.024f * tScale, 0.016f * tScale, 0.044f * tScale)
            Matrix.multiplyMM(modelMatrix, 0, headMatrix, 0, tempMatrix, 0)
            setColorUniform(uPrimaryColor, 0xFFF58CA4.toInt())
            setColorUniform(uSecondaryColor, 0xFFCA5A76.toInt())
            drawMesh(sphereMesh, PART_CERAMIC)
        }

        // 3. Articulated 3D lower horn-yellow mandible swinging wide open below the pink tongue
        val beakColor = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFE5B47C.toInt() else 0xFFD0B660.toInt()
        val beakTip = if (appearance.eyeType == EyeType.RUBY_RED) 0xFFB07845.toInt() else 0xFF836F3A.toInt()
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, -0.068f, 0.304f - open * 0.014f, 0.398f)
        Matrix.rotateM(tempMatrix, 0, -14f, 0f, 1f, 0f)
        Matrix.rotateM(tempMatrix, 0, 8f + open * 38f, 1f, 0f, 0f)
        Matrix.scaleM(tempMatrix, 0, 0.80f, 0.82f, 0.82f)
        Matrix.multiplyMM(modelMatrix, 0, headMatrix, 0, tempMatrix, 0)
        setColorUniform(uPrimaryColor, shadeColor(beakColor, 0.90f))
        setColorUniform(uSecondaryColor, beakTip)
        drawMesh(lowerBeakMesh, PART_BEAK)
    }

    /**
     * Renders a constant-length 2-bone bent bird leg (feathered thigh + slender scaly tarsus)
     * with compact curved zygodactyl toes that slowly lift off the perch toward the tilted neck
     * and wiggle rapidly (~6 Hz) right against the cheek/neck feathers once arrived!
     */
    private fun drawGlbScratchingFootAndLeg3D(appearance: BudgieAppearance, pose: BudgiePose) {
        val reach = pose.scratchNeckProgress.coerceIn(0f, 1f)
        // Zero wiggling during the slow approach; fast crisp wiggling once foot reaches the neck!
        val wiggle = ((reach - 0.85f) / 0.15f).coerceIn(0f, 1f)
        val rubPhase = pose.timeSec * 38f
        val rubX = kotlin.math.cos(rubPhase) * 0.007f * wiggle
        val rubY = sin(rubPhase) * 0.024f * wiggle
        val rubZ = kotlin.math.cos(rubPhase) * 0.018f * wiggle

        // Hip tucked cleanly inside lower belly; target ankle arcs slowly outward past flank to tilted cheek/neck
        val hipX = -0.175f; val hipY = -0.310f; val hipZ = 0.020f
        val arcOutX = -sin(reach * PI.toFloat()) * 0.068f
        val arcOutZ = sin(reach * PI.toFloat()) * 0.042f
        val targetX = -0.180f - 0.115f * reach + arcOutX + rubX
        val targetY = -0.490f + 0.480f * reach + rubY
        val targetZ = 0.020f + 0.225f * reach + arcOutZ + rubZ

        // Analytical 2-bone IK with CONSTANT bone lengths (thigh L1=0.175, tarsus L2=0.255 -> never stretches!)
        val l1 = 0.175f
        val l2 = 0.255f
        val dx = targetX - hipX
        val dy = targetY - hipY
        val dz = targetZ - hipZ
        val rawDist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
        val dist = rawDist.coerceIn(abs(l1 - l2) + 0.02f, l1 + l2 - 0.006f)
        val ux = dx / rawDist; val uy = dy / rawDist; val uz = dz / rawDist

        // Intertarsal joint (bird knee) bends naturally backward (-Z) and slightly outward (-X)
        val bx = -0.22f - 0.30f * reach; val by = -0.25f; val bz = -0.92f
        val dotBU = bx * ux + by * uy + bz * uz
        var px = bx - dotBU * ux; var py = by - dotBU * uy; var pz = bz - dotBU * uz
        val pLen = kotlin.math.sqrt(px * px + py * py + pz * pz).coerceAtLeast(1e-4f)
        px /= pLen; py /= pLen; pz /= pLen

        val along = (l1 * l1 - l2 * l2 + dist * dist) / (2f * dist)
        val perp = kotlin.math.sqrt((l1 * l1 - along * along).coerceAtLeast(0f))
        val kneeX = hipX + ux * along + px * perp
        val kneeY = hipY + uy * along + py * perp
        val kneeZ = hipZ + uz * along + pz * perp

        val ankleX = hipX + ux * dist
        val ankleY = hipY + uy * dist
        val ankleZ = hipZ + uz * dist

        // 1. Short feathered thigh segment (blends seamlessly with the bird's lower belly plumage)
        setColorUniform(uPrimaryColor, appearance.lowerBodyColor)
        setColorUniform(uSecondaryColor, shadeColor(appearance.lowerBodyColor, 0.72f))
        drawBoneSegment3D(hipX, hipY, hipZ, kneeX, kneeY, kneeZ, radius = 0.021f, partType = PART_SOLID_FEATHER)

        // 2. Slender scaly tarsus + compact ankle knuckle pad
        val isPink = appearance.eyeType == EyeType.RUBY_RED || appearance.wingPattern == WingPattern.PIED
        val footColor = if (isPink) 0xFFE8B4BA.toInt() else 0xFFB8C0C9.toInt()
        val footDark = shadeColor(footColor, 0.62f)
        setColorUniform(uPrimaryColor, footColor)
        setColorUniform(uSecondaryColor, footDark)
        drawBoneSegment3D(kneeX, kneeY, kneeZ, ankleX, ankleY, ankleZ, radius = 0.0125f, partType = PART_FOOT)

        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, ankleX, ankleY, ankleZ)
        Matrix.scaleM(tempMatrix, 0, 0.016f, 0.016f, 0.016f)
        Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
        drawMesh(sphereMesh, PART_FOOT)

        // 3. Compact realistic zygodactyl toes (scale 0.50 -> exact size of real GLB toes!)
        //    Transition smoothly from gripping down on perch (reach=0) to curling inward onto cheek (reach=1)
        //    and flex rapidly during the wiggle phase!
        for ((idx, spread) in listOf(-24f, 0f, 24f).withIndex()) {
            val toeFlex = sin(rubPhase + idx * 0.9f) * 18f * wiggle
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.translateM(tempMatrix, 0, ankleX, ankleY, ankleZ)
            Matrix.rotateM(tempMatrix, 0, 82f * reach + spread * 0.65f, 0f, 1f, 0f)
            Matrix.rotateM(tempMatrix, 0, -28f * reach + toeFlex, 1f, 0f, 0f)
            Matrix.rotateM(tempMatrix, 0, -52f * reach + spread * 0.55f, 0f, 0f, 1f)
            Matrix.scaleM(tempMatrix, 0, 0.50f, 0.50f, 0.50f)
            Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
            drawMesh(toeMesh, PART_FOOT)
        }
        // Small opposing rear toe
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, ankleX, ankleY, ankleZ)
        Matrix.rotateM(tempMatrix, 0, 180f + 40f * reach, 0f, 1f, 0f)
        Matrix.rotateM(tempMatrix, 0, 22f * reach - sin(rubPhase) * 12f * wiggle, 1f, 0f, 0f)
        Matrix.scaleM(tempMatrix, 0, 0.40f, 0.40f, 0.40f)
        Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
        drawMesh(toeMesh, PART_FOOT)
    }

    private fun drawBoneSegment3D(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        radius: Float,
        partType: Int
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.005f)
        val yawDeg = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), dz.toDouble())).toFloat()
        val horiz = kotlin.math.sqrt(dx * dx + dz * dz)
        val tiltFromUpDeg = Math.toDegrees(kotlin.math.atan2(horiz.toDouble(), dy.toDouble())).toFloat()

        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.translateM(tempMatrix, 0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f, (z0 + z1) * 0.5f)
        Matrix.rotateM(tempMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(tempMatrix, 0, tiltFromUpDeg, 1f, 0f, 0f)
        Matrix.scaleM(tempMatrix, 0, radius, len * 0.52f, radius)
        Matrix.multiplyMM(modelMatrix, 0, rootMatrix, 0, tempMatrix, 0)
        drawMesh(sphereMesh, partType)
    }

    private fun drawPropBowl3D(
        isWater: Boolean,
        progress: Float,
        worldOffsetX: Float,
        worldOffsetY: Float,
        worldOffsetZ: Float,
        facingYawDeg: Float
    ) {
        val s = minOf(1f, progress * 2.4f)
        // Positioned directly beneath the GLB bird's dipping beak tip (-0.078, -0.19, +0.69)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, worldOffsetX, worldOffsetY, worldOffsetZ)
        Matrix.rotateM(modelMatrix, 0, facingYawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, -0.078f, -0.19f, 0.69f)
        Matrix.scaleM(modelMatrix, 0, s, s, s)
        if (isWater) {
            setColorUniform(uPrimaryColor, 0xFFF2F7FA.toInt())
            setColorUniform(uSecondaryColor, 0xFFBCD2E3.toInt())
        } else {
            setColorUniform(uPrimaryColor, 0xFFD98756.toInt())
            setColorUniform(uSecondaryColor, 0xFF944722.toInt())
        }
        drawMesh(bowlMesh, PART_CERAMIC)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, worldOffsetX, worldOffsetY, worldOffsetZ)
        Matrix.rotateM(modelMatrix, 0, facingYawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, -0.078f, -0.205f, 0.69f)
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

    private fun drawFloatingLoveOrbs3D(
        pose: BudgiePose,
        worldOffsetX: Float,
        worldOffsetY: Float,
        worldOffsetZ: Float
    ) {
        for (i in 0..2) {
            val p = (pose.timeSec * 0.85f + i * 0.33f) % 1f
            val ox = worldOffsetX - 0.18f + i * 0.18f + sin(p * 6f + i) * 0.05f
            val oy = worldOffsetY + 0.56f + p * 0.34f
            val oz = worldOffsetZ + 0.24f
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
        GLES20.glDisableVertexAttribArray(bgAPos)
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
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES20.glGetProgramInfoLog(prog)}")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error ($type): ${GLES20.glGetShaderInfoLog(shader)}")
        }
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
        assetModel.release()
        if (program != 0) GLES20.glDeleteProgram(program)
        if (bgProgram != 0) GLES20.glDeleteProgram(bgProgram)
        if (glbProgram != 0) GLES20.glDeleteProgram(glbProgram)
        program = 0
        bgProgram = 0
        glbProgram = 0
        initialized = false
    }

    companion object {
        private const val TAG = "BudgieGL3DRenderer"

        internal fun computeStandingFootCenter(oneFootTuck: Float): Float {
            // Reach full centering by 0.85 so BEAK_GRINDING (0.85), ONE_FOOT_REST (1.0),
            // DAY_NAP (1.0), and NIGHT_SLEEP (1.0) all center the standing foot directly under the body.
            return (oneFootTuck / 0.85f).coerceIn(0f, 1f)
        }

        internal fun computeRightFootTuck(oneFootTuck: Float, scratchNeckProgress: Float): Float {
            val sleepFootTuck = computeStandingFootCenter(oneFootTuck)
            val scratchFootHide = (scratchNeckProgress / 0.10f).coerceIn(0f, 1f)
            return maxOf(sleepFootTuck, scratchFootHide)
        }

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

        /**
         * GPU-skinned vertex shader for the photorealistic 3D GLB budgerigar (`budgie_model.bm3d`).
         * Smoothly articulates Neck/Head, Left/Right Wings, Tail, Right Foot, BodyBuild, and Fluff.
         */
        private const val GLB_VERTEX_SHADER = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            attribute vec4 aZoneA;
            attribute vec4 aZoneB;
            attribute vec4 aRig;

            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform mat3 uNormalMat;

            uniform vec3 uHeadEuler;
            uniform vec3 uHeadTrans;
            uniform mat3 uWingLRot;
            uniform mat3 uWingRRot;
            uniform mat3 uTailRot;

            uniform vec3 uBodyScale;
            uniform float uHeadScale;
            uniform float uFluff;
            uniform float uCheekFluff;
            uniform float uTailFan;
            uniform float uOneFootTuck;
            uniform float uStandFootCenter;
            uniform float uWingStretch;
            uniform float uBeakOpen;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec3 vLocalPos;
            varying vec2 vUv;
            varying vec4 vZoneA;
            varying vec4 vZoneB;

            vec3 rotX(vec3 v, float a) {
                float c = cos(a);
                float s = sin(a);
                return vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c);
            }

            vec3 rotY(vec3 v, float a) {
                float c = cos(a);
                float s = sin(a);
                return vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
            }

            vec3 rotZ(vec3 v, float a) {
                float c = cos(a);
                float s = sin(a);
                return vec3(v.x * c - v.y * s, v.x * s + v.y * c, v.z);
            }

            void main() {
                vec3 pos = aPos;
                vec3 nrm = normalize(aNormal);

                float wFoot = max(0.0, -aZoneB.x);
                float wCere = max(0.0, aZoneB.x);
                float wBeak = aZoneB.y;
                float wCheek = aZoneB.w;
                float wHard = clamp(wFoot + wBeak + wCere + aZoneB.z, 0.0, 1.0);

                // 0. Open upper beak upward during YAWNING / chirping to reveal dark mouth & pink tongue!
                if (uBeakOpen > 0.01 && wBeak > 0.01) {
                    vec3 beakPivot = vec3(-0.068, 0.345, 0.392);
                    float liftAngle = -uBeakOpen * 0.42 * wBeak;
                    pos = rotX(pos - beakPivot, liftAngle) + beakPivot;
                    nrm = normalize(rotX(nrm, liftAngle));
                }

                // 1. BodyBuild (SLIM / CLASSIC / JUMBO) & breathing morph on torso
                float wTorso = clamp(1.0 - aRig.x * 0.85 - aRig.w - wFoot, 0.0, 1.0);
                vec3 chestCenter = vec3(0.0, -0.08, 0.04);
                vec3 relChest = pos - chestCenter;
                vec3 scaledChest = vec3(
                    relChest.x * mix(1.0, uBodyScale.x, wTorso),
                    relChest.y * mix(1.0, uBodyScale.y, wTorso),
                    relChest.z * mix(1.0, uBodyScale.z, wTorso)
                ) + chestCenter;
                pos = scaledChest;

                // Head size morph & gentle feather fluff / petting cheek puff
                vec3 headPivot = vec3(-0.015, 0.17, 0.14);
                pos = mix(pos, (pos - headPivot) * uHeadScale + headPivot, aRig.x);

                float fluffPush = uFluff * 0.026 * (1.0 - wHard) * (1.0 - aRig.w * 0.7);
                float cheekPush = uCheekFluff * 0.024 * clamp(wCheek + aRig.x * 0.35 * (1.0 - wHard), 0.0, 1.0);
                pos += nrm * (fluffPush + cheekPush);

                // 2. Smooth 3D Wing Flapping (+X Left Wing, -X Right Wing) & Viewer-Side Wing Stretch
                if (aRig.y > 0.001) {
                    vec3 wlPivot = vec3(0.16, 0.14, 0.02);
                    vec3 wlPos = uWingLRot * (pos - wlPivot) + wlPivot;
                    pos = mix(pos, wlPos, aRig.y);
                    nrm = normalize(mix(nrm, uWingLRot * nrm, aRig.y));
                }
                if (aRig.z > 0.001) {
                    vec3 wrPivot = vec3(-0.16, 0.14, 0.02);
                    vec3 relR = pos - wrPivot;
                    // Stretch lengthens the wing gracefully backward & slightly down
                    relR *= vec3(1.0, 1.0 + uWingStretch * 0.14, 1.0 + uWingStretch * 0.16);
                    vec3 wrPos = uWingRRot * relR + wrPivot;
                    pos = mix(pos, wrPos, aRig.z);
                    nrm = normalize(mix(nrm, uWingRRot * nrm, aRig.z));
                }

                // 3. Smooth 3D Tail Wag, Breathing Bob & Fanning
                if (aRig.w > 0.001) {
                    vec3 tailPivot = vec3(0.0, -0.34, -0.30);
                    vec3 relT = pos - tailPivot;
                    relT.x *= 1.0 + uTailFan * 0.24 * aRig.w;
                    vec3 tPos = uTailRot * relT + tailPivot;
                    pos = mix(pos, tPos, aRig.w);
                    nrm = normalize(mix(nrm, uTailRot * nrm, aRig.w));
                }

                // 4. Per-Vertex SLERP Angle Head/Neck Rotation (preserves full round neck volume at 108° sleep tuck!)
                if (aRig.x > 0.001) {
                    float rw = aRig.x;
                    vec3 relH = pos - headPivot;
                    relH = rotZ(relH, uHeadEuler.z * rw);
                    relH = rotX(relH, uHeadEuler.x * rw);
                    relH = rotY(relH, uHeadEuler.y * rw);
                    pos = relH + headPivot + uHeadTrans * rw;

                    nrm = rotZ(nrm, uHeadEuler.z * rw);
                    nrm = rotX(nrm, uHeadEuler.x * rw);
                    nrm = normalize(rotY(nrm, uHeadEuler.y * rw));
                }

                // 5. Right (-X) Foot Tuck & Leg Stretch + Standing Left (+X) Foot Centering
                float wRightFoot = wFoot * step(aPos.x, 0.0);
                float wLeftFoot = wFoot * (1.0 - step(aPos.x, 0.0));
                if (wRightFoot > 0.001) {
                    vec3 tuckTarget = vec3(-0.140, -0.260, -0.080);
                    float rMask = smoothstep(0.0, 0.45, wRightFoot);
                    pos = mix(pos, tuckTarget, uOneFootTuck * 0.98 * rMask);
                    pos += vec3(-0.06, -0.08, -0.22) * uWingStretch * wRightFoot;
                }
                if (uStandFootCenter > 0.001 && wLeftFoot > 0.001) {
                    float lMask = smoothstep(0.0, 0.45, wLeftFoot);
                    float cAmt = uStandFootCenter * lMask;
                    // Straighten slight outward foot splay around perch grip so leg stands vertically centered
                    vec3 gripPivot = vec3(0.174, -0.520, 0.004);
                    vec3 relF = pos - gripPivot;
                    relF = rotZ(relF, -0.14 * cAmt);
                    relF = rotY(relF, 0.07 * cAmt);
                    pos = relF + gripPivot;
                    nrm = rotZ(nrm, -0.14 * cAmt);
                    nrm = normalize(rotY(nrm, 0.07 * cAmt));
                    // Shift standing foot horizontally to body midline (X ~= 0) following perch curvature
                    pos += vec3(-0.174, 0.011, -0.008) * cAmt;
                    // Tuck upper tarsus bridge ring cleanly inside belly interior so tarsus rises from center
                    float topRing = smoothstep(-0.458, -0.422, aPos.y);
                    float backBridge = 1.0 - smoothstep(-0.068, -0.035, aPos.z);
                    pos.y += (0.075 * topRing + 0.035 * topRing * backBridge) * cAmt;
                }
                if (wFoot < 0.01 && aRig.w < 0.15 && aPos.y < -0.34 && aPos.z > -0.19 && aPos.z < 0.03) {
                    float rimY = 1.0 - smoothstep(-0.402, -0.345, aPos.y);
                    // Drawstring-close right (-X) leg socket when right foot is tucked inside belly
                    if (uOneFootTuck > 0.001 && aPos.x < -0.05) {
                        float dXZ = length(aPos.xz - vec2(-0.145, -0.085));
                        float pinch = (1.0 - smoothstep(0.042, 0.082, dXZ)) * rimY * uOneFootTuck;
                        float targetX = -0.145 * uBodyScale.x;
                        float targetZ = (-0.085 - 0.04) * uBodyScale.z + 0.04;
                        pos.x = mix(pos.x, targetX, pinch * 0.96);
                        pos.z = mix(pos.z, targetZ, pinch * 0.96);
                        pos.y += 0.034 * pinch;
                    }
                    // Drawstring-close vacated left (+X) leg socket as standing foot centers to midline
                    if (uStandFootCenter > 0.001 && aPos.x > 0.05) {
                        float dXZ = length(aPos.xz - vec2(0.141, -0.085));
                        float pinch = (1.0 - smoothstep(0.042, 0.082, dXZ)) * rimY * uStandFootCenter;
                        float targetX = 0.141 * uBodyScale.x;
                        float targetZ = (-0.085 - 0.04) * uBodyScale.z + 0.04;
                        pos.x = mix(pos.x, targetX, pinch * 0.96);
                        pos.z = mix(pos.z, targetZ, pinch * 0.96);
                        pos.y += 0.042 * pinch;
                    }
                    // Gently puff central lower belly feathers into a cozy pillow around the centered leg
                    if (uStandFootCenter > 0.001) {
                        float lowerY = (1.0 - smoothstep(-0.395, -0.340, aPos.y)) * smoothstep(-0.180, -0.060, aPos.z);
                        float centerMask = 1.0 - smoothstep(0.0, 0.120, abs(aPos.x));
                        pos.y -= 0.015 * lowerY * centerMask * uStandFootCenter;
                    }
                }

                vec4 worldPos = uModel * vec4(pos, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize(uNormalMat * nrm);
                vLocalPos = aPos;
                vUv = aUv;
                vZoneA = aZoneA;
                vZoneB = aZoneB;
                gl_Position = uMvp * vec4(pos, 1.0);
            }
        """

        /**
         * Photorealistic textured + 5-zone recolored + 7-wing-pattern + animated-eye fragment shader.
         * Preserves 100% of original sculpted feather shading, crown/nape stripes, and covert scallops
         * from `budgie_color.jpg` while seamlessly applying every user color & mutation preset.
         */
        private const val GLB_FRAGMENT_SHADER = """
            precision mediump float;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec3 vLocalPos;
            varying vec2 vUv;
            varying vec4 vZoneA;
            varying vec4 vZoneB;

            uniform sampler2D uTexture;
            uniform vec3 uCameraPos;

            uniform vec3 uHeadColor;
            uniform vec3 uUpperColor;
            uniform vec3 uLowerColor;
            uniform vec3 uWingColor;
            uniform vec3 uTailColor;
            uniform vec3 uCheekColor;
            uniform vec3 uCereColor;
            uniform vec3 uMarkingColor;
            uniform vec3 uFootColor;

            uniform int uWingPattern;
            uniform int uEyeType;
            uniform float uEyePin;
            uniform float uEyeClose;
            uniform int uThroatSpots;
            uniform float uNightMix;

            float hash31(vec3 p) {
                p = fract(p * 0.1031);
                p += dot(p, p.yzx + 33.33);
                return fract((p.x + p.y) * p.z);
            }

            float smoothNoise3(vec3 p) {
                vec3 i = floor(p);
                vec3 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float n000 = hash31(i);
                float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
                float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
                float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
                float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
                float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
                float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
                float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
                return mix(
                    mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y),
                    mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y),
                    f.z
                );
            }

            void main() {
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);

                vec3 tex = texture2D(uTexture, vUv).rgb;
                float texLum = dot(tex, vec3(0.299, 0.587, 0.114));
                float texMax = max(tex.r, max(tex.g, tex.b));
                // Base lightness that keeps bright whites/yellows luminous on originally-skyblue body feathers
                float baseShade = clamp(mix(texLum, texMax, 0.58) * 1.18, 0.0, 1.12);

                // Dark feather markings mask (crown stripes, nape ripples, throat spots, wing scallops, dark tail tips)
                float markMask = smoothstep(0.56, 0.22, texMax);

                float wHead = vZoneA.x;
                float wLower = vZoneA.y;
                float wWing = vZoneA.z;
                float wTail = vZoneA.w;
                float wUpper = clamp(1.0 - wHead - wLower - wWing - wTail, 0.0, 1.0);

                float wCere = max(0.0, vZoneB.x);
                float wFoot = max(0.0, -vZoneB.x);
                float wBeak = vZoneB.y;
                float wEye = vZoneB.z;
                float wCheek = vZoneB.w;

                // Pixel-accurate cere vs beak refinement (ensures 100% of bi-lobed blue cere recolors cleanly!)
                if (vLocalPos.z > 0.355 && vLocalPos.y >= 0.312 && vLocalPos.y <= 0.428 &&
                    vLocalPos.x >= -0.148 && vLocalPos.x <= 0.015) {
                    float cereBlue = tex.b - tex.r;
                    if (cereBlue > 0.032) {
                        wCere = max(wCere, smoothstep(0.032, 0.092, cereBlue));
                        wBeak *= smoothstep(0.085, 0.025, cereBlue);
                    }
                }

                // 1. HEAD / MASK / CROWN / NAPE STRIPES
                float headMarkFactor = markMask;
                if (uWingPattern == 5) {
                    // CLEARWING / Lutino / Albino: gently clear crown stripes & throat spots
                    headMarkFactor *= 0.07;
                } else if (uWingPattern == 1) {
                    // OPALINE: lighter crown barring
                    headMarkFactor *= 0.55;
                }
                if (uThroatSpots == 0 && vLocalPos.y < 0.30 && vLocalPos.z > 0.22) {
                    headMarkFactor *= 0.08;
                } else if (uThroatSpots == 1 && vLocalPos.y < 0.30 && vLocalPos.z > 0.22) {
                    headMarkFactor *= 0.48;
                }
                vec3 headLight = uHeadColor * clamp(baseShade * 1.04, 0.38, 1.12);
                vec3 headDark = uMarkingColor * (0.55 + 0.65 * texLum);
                vec3 colHead = mix(headLight, headDark, headMarkFactor * 0.92);

                // 2. UPPER BODY & LOWER BODY (smooth feather pigment recoloring preserving real shading)
                vec3 colUpper = uUpperColor * clamp(baseShade, 0.28, 1.12);
                vec3 colLower = uLowerColor * clamp(baseShade, 0.28, 1.12);

                // 3. WINGS (all 7 authentic WingPattern mutations over real scalloped feathers!)
                vec3 wingBase = (uWingPattern == 1) ? mix(uWingColor, uUpperColor, 0.42) : uWingColor;
                vec3 wingLight = wingBase * clamp(baseShade * 1.05, 0.42, 1.12);
                vec3 wingDark = uMarkingColor * (0.52 + 0.72 * texLum);
                vec3 colWing;
                if (uWingPattern == 5) {
                    // CLEARWING: luminous clear wing feathers with delicate ghost edge
                    colWing = mix(wingLight, wingDark, markMask * 0.14);
                } else if (uWingPattern == 2) {
                    // SPANGLE: bright pale covert center + crisp dark crescent rim!
                    float spangleRim = smoothstep(0.16, 0.46, markMask) * smoothstep(0.92, 0.46, markMask);
                    colWing = mix(wingLight * 1.04, wingDark, spangleRim * 1.35);
                } else if (uWingPattern == 6) {
                    // PIED: organic clear patches breaking up dark wing markings
                    float piedPatch = smoothstep(0.42, 0.58, smoothNoise3(vLocalPos * 7.5 + vec3(1.3, 0.7, 2.1)));
                    colWing = mix(wingLight, wingDark, markMask * (1.0 - piedPatch * 0.88) * 0.92);
                } else {
                    // NORMAL / OPALINE / CINNAMON / GREYWING
                    float str = (uWingPattern == 1) ? 0.68 : 0.94;
                    colWing = mix(wingLight, wingDark, markMask * str);
                }

                // 4. TAIL (preserving dark tip shading & longitudinal feather sheen)
                vec3 colTail = mix(uTailColor * clamp(baseShade, 0.35, 1.10), uTailColor * 0.34, markMask * 0.82);

                // Combine 5 main plumage zones seamlessly
                vec3 albedo = colHead * wHead + colUpper * wUpper + colLower * wLower + colWing * wWing + colTail * wTail;
                float specStrength = 0.12 + 0.08 * wWing + 0.10 * wTail;
                float specPower = 24.0;

                // 5. CHEEK PATCHES (iridescent violet/blue/white cheeks)
                if (wCheek > 0.02) {
                    vec3 cheekCol = uCheekColor * clamp(baseShade * 1.08, 0.35, 1.15);
                    albedo = mix(albedo, cheekCol, clamp(wCheek, 0.0, 1.0));
                    specStrength = mix(specStrength, 0.24, wCheek);
                }

                // 6. FLESHY CERE (gender/age indicator above beak — full bi-lobed coverage!)
                if (wCere > 0.02) {
                    float cereBlend = clamp(wCere * 1.28, 0.0, 1.0);
                    vec3 cereCol = uCereColor * clamp(baseShade * 1.04, 0.26, 1.12);
                    albedo = mix(albedo, cereCol, cereBlend);
                    specStrength = mix(specStrength, 0.38, cereBlend);
                    specPower = mix(specPower, 44.0, cereBlend);
                }

                // 7. HOOKED KERATIN BEAK
                if (wBeak > 0.02) {
                    vec3 beakCol = (uEyeType == 2)
                        ? mix(tex, vec3(0.92, 0.72, 0.52) * clamp(baseShade, 0.4, 1.1), 0.55)
                        : tex * 1.06;
                    albedo = mix(albedo, beakCol, clamp(wBeak, 0.0, 1.0));
                    specStrength = mix(specStrength, 0.52, wBeak);
                    specPower = mix(specPower, 60.0, wBeak);
                }

                // 8. SCALY ZYGODACTYL FEET
                if (wFoot > 0.02) {
                    vec3 footCol = mix(tex, uFootColor * clamp(texLum * 1.38, 0.35, 1.12), 0.72);
                    albedo = mix(albedo, footCol, clamp(wFoot, 0.0, 1.0));
                    specStrength = mix(specStrength, 0.18, wFoot);
                }

                // 9. GLOSSY 3D EYES WITH DYNAMIC EYE-PINNING & BLINKING / DROWSY EYELIDS!
                if (wEye > 0.02) {
                    vec3 eyeCenter = (vLocalPos.x > 0.0)
                        ? vec3(0.0725, 0.3870, 0.3895)
                        : vec3(-0.1801, 0.3858, 0.3143);
                    vec3 relE = vLocalPos - eyeCenter;
                    float eyeR = length(relE) / 0.044;

                    // Eyelid sweeps smoothly downward from top of eye as uEyeClose goes 0 -> 1
                    float lidLine = mix(0.046, -0.048, uEyeClose);
                    float eyelidMask = smoothstep(lidLine - 0.008, lidLine + 0.008, relE.y) * smoothstep(0.02, 0.12, uEyeClose);
                    float lidCrease = smoothstep(0.009, 0.0, abs(relE.y - lidLine)) * smoothstep(0.05, 0.25, uEyeClose);

                    vec3 eyeCol;
                    if (uEyeType == 2) {
                        // RUBY_RED (Albino / Lutino)
                        float pupilR = 0.52 - uEyePin * 0.20;
                        vec3 ruby = mix(vec3(0.76, 0.14, 0.19), vec3(0.36, 0.03, 0.06), clamp(eyeR, 0.0, 1.0));
                        eyeCol = mix(ruby, vec3(0.16, 0.01, 0.03), smoothstep(pupilR + 0.10, pupilR - 0.08, eyeR));
                    } else if (uEyeType == 1) {
                        // BABY_BLACK (glossy black doe eye)
                        eyeCol = vec3(0.04, 0.045, 0.06);
                    } else {
                        // NATURAL_IRIS (adult ivory iris ring + dynamic excited eye-pinning!)
                        float pupilR = 0.58 - uEyePin * 0.25;
                        float irisRing = smoothstep(0.95, 0.72, eyeR);
                        float pupil = smoothstep(pupilR + 0.09, pupilR - 0.07, eyeR);
                        eyeCol = mix(vec3(0.09, 0.10, 0.12), vec3(0.88, 0.90, 0.85), irisRing * (0.45 + 0.55 * uEyePin));
                        eyeCol = mix(eyeCol, vec3(0.025, 0.03, 0.04), pupil);
                    }

                    // Crisp wet cornea window catchlight
                    float catchlight = smoothstep(0.28, 0.06, length(relE.yz - vec2(0.012, 0.014)) / 0.044);
                    eyeCol += vec3(0.95, 0.98, 1.0) * catchlight * 0.65;

                    // Blend feathered eyelid over eye when blinking / sleeping
                    vec3 lidColor = uHeadColor * 0.84 * (1.0 - lidCrease * 0.45);
                    vec3 finalEye = mix(eyeCol, lidColor, eyelidMask);

                    float eBlend = clamp(wEye * 1.15, 0.0, 1.0);
                    albedo = mix(albedo, finalEye, eBlend);
                    float openEye = eBlend * (1.0 - eyelidMask);
                    specStrength = mix(specStrength, 0.95, openEye);
                    specPower = mix(specPower, 110.0, openEye);
                }

                // --- BALANCED STUDIO 3-POINT LIGHTING (avoids double-darkening pre-shaded photo texture!) ---
                vec3 keyDir = normalize(vec3(-0.55, 0.72, 0.68));
                vec3 fillDir = normalize(vec3(0.65, 0.22, 0.42));

                float wrap = 0.52;
                float keyDiff = clamp((dot(N, keyDir) + wrap) / (1.0 + wrap), 0.0, 1.0);
                float fillDiff = clamp(dot(N, fillDir), 0.0, 1.0) * 0.22;

                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.46, 0.45, 0.46), vec3(0.58, 0.61, 0.65), hemi);

                vec3 H = normalize(keyDir + V);
                float spec = pow(max(dot(N, H), 0.0), specPower) * specStrength;

                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
                vec3 rimCol = mix(vec3(1.0, 0.98, 0.92), vec3(0.55, 0.68, 0.95), uNightMix);

                vec3 keyCol = mix(vec3(1.02, 1.00, 0.96), vec3(0.58, 0.68, 0.90), uNightMix);
                vec3 lit = albedo * (ambient + keyDiff * keyCol * 0.58 + fillDiff * vec3(0.84, 0.90, 1.0));
                lit += vec3(1.0, 0.99, 0.96) * spec;
                lit += rimCol * fresnel * 0.24 * (0.45 + 0.55 * keyDiff);

                // Soft moonlit twilight tint at night
                lit = mix(lit, lit * vec3(0.72, 0.80, 0.96), uNightMix * 0.45);
                lit = clamp(lit, 0.0, 1.0);

                // Premultiplied alpha = 1.0 for crisp transparent overlays & Compose views
                gl_FragColor = vec4(lit, 1.0);
            }
        """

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

                float barbNoise = vnoise(vec2(vUv.x * 75.0, vUv.y * 22.0));
                float microBarb = sin(vUv.x * 240.0 + barbNoise * 3.0) * 0.5 + 0.5;

                if (uPartType == 0) {
                    float bellyMask = smoothstep(0.58, 0.28, vUv.y + (barbNoise - 0.5) * 0.07);
                    float backBias = smoothstep(0.15, -0.35, vLocalPos.z);
                    float lowerFactor = bellyMask * (1.0 - backBias * 0.65);
                    albedo = mix(uPrimaryColor, uSecondaryColor, lowerFactor);
                    float neckBlend = smoothstep(0.78, 0.96, vUv.y + (barbNoise - 0.5) * 0.05);
                    albedo = mix(albedo, uAccentColor, neckBlend);
                    vec2 fGrid = vec2(vUv.x * 16.0, vUv.y * 14.0);
                    fGrid.x += mod(floor(fGrid.y), 2.0) * 0.5;
                    vec2 fCell = fract(fGrid) - vec2(0.5, 0.45);
                    float fDist = length(fCell * vec2(1.0, 1.15));
                    float fEdge = smoothstep(0.52, 0.36, fDist);
                    featherBump = (fEdge - 0.5) * 0.22 + (microBarb - 0.5) * 0.10;
                    ao *= 0.88 + 0.12 * fEdge;
                    albedo *= 0.94 + 0.09 * barbNoise;
                    ao *= 0.82 + 0.18 * smoothstep(0.86, 0.68, vUv.y);
                } else if (uPartType == 1) {
                    vec3 lp = normalize(vLocalPos);
                    albedo = uPrimaryColor * (0.95 + 0.08 * barbNoise);
                    if (uWingPattern != 5) {
                        float barCoord = lp.y * 15.5 + lp.z * 9.5;
                        float wave = sin(barCoord * 3.14159 + sin(lp.x * 10.0) * 0.45);
                        float stripe = smoothstep(0.28, 0.72, wave);
                        float crownStart = (uWingPattern == 1) ? -0.05 : 0.34;
                        float backMask = smoothstep(crownStart, crownStart - 0.36, lp.z - lp.y * 0.32);
                        float aboveThroat = smoothstep(-0.55, -0.15, lp.y);
                        float stripeStrength = (uWingPattern == 1 || uWingPattern == 2) ? 0.52 : 0.88;
                        albedo = mix(albedo, uMarkingColor, stripe * backMask * aboveThroat * stripeStrength);
                        featherBump += stripe * backMask * 0.12;
                    }
                    vec2 cheekPos = vec2(abs(lp.x) - 0.62, lp.y + 0.34);
                    float cheekD = length(vec2(cheekPos.x * 1.4, cheekPos.y * 2.1));
                    float cheekMask = smoothstep(0.38, 0.18, cheekD) * smoothstep(0.12, 0.48, lp.z);
                    albedo = mix(albedo, uSecondaryColor, cheekMask * 0.92);
                    specStrength += cheekMask * 0.22;
                    if (uThroatSpots > 0 && uWingPattern != 5) {
                        float spotR = (uThroatSpots == 1) ? 0.055 : 0.082;
                        float s1 = smoothstep(spotR, spotR * 0.45, length(vec2(abs(lp.x) - 0.20, lp.y + 0.62)));
                        float s2 = smoothstep(spotR, spotR * 0.45, length(vec2(abs(lp.x) - 0.46, lp.y + 0.56)));
                        float spotMask = max(s1, s2) * smoothstep(0.35, 0.68, lp.z);
                        albedo = mix(albedo, uMarkingColor, spotMask * 0.94);
                    }
                    featherBump += (microBarb - 0.5) * 0.12;
                } else if (uPartType == 2) {
                    vec2 wg = vec2(vUv.x * 9.0, vUv.y * 8.0);
                    wg.x += mod(floor(wg.y), 2.0) * 0.5;
                    vec2 wc = fract(wg) - vec2(0.5, 0.42);
                    float scallop = length(vec2(wc.x * 1.05, wc.y * 1.25));
                    vec3 wingBase = (uWingPattern == 1) ? mix(uPrimaryColor, uSecondaryColor, 0.45) : uPrimaryColor;
                    float isPiedClear = (uWingPattern == 6 && hash21(floor(wg)) < 0.35) ? 1.0 : 0.0;
                    if (uWingPattern == 5 || isPiedClear > 0.5) {
                        albedo = wingBase * (0.94 + 0.08 * smoothstep(0.55, 0.2, scallop));
                    } else if (uWingPattern == 2) {
                        float ring = smoothstep(0.30, 0.39, scallop) * smoothstep(0.52, 0.44, scallop);
                        albedo = mix(wingBase * 1.05, uMarkingColor, ring * 0.92);
                    } else {
                        float centerR = (uWingPattern == 1) ? 0.30 : 0.38;
                        float darkCore = smoothstep(centerR + 0.08, centerR - 0.04, scallop);
                        albedo = mix(wingBase * 1.06, uMarkingColor, darkCore * 0.94);
                    }
                    float tileEdge = smoothstep(0.54, 0.36, scallop);
                    ao *= 0.80 + 0.20 * tileEdge;
                    featherBump = (tileEdge - 0.5) * 0.34 + (microBarb - 0.5) * 0.14;
                    specStrength = 0.20;
                    specPower = 32.0;
                } else if (uPartType == 3) {
                    albedo = mix(uPrimaryColor, uSecondaryColor, vUv.y);
                    float shaft = smoothstep(0.08, 0.0, abs(vUv.x - 0.5));
                    albedo = mix(albedo, vec3(0.95, 0.97, 1.0), shaft * 0.22);
                    featherBump = (microBarb - 0.5) * 0.16 + shaft * 0.25;
                    specStrength = 0.24;
                    specPower = 36.0;
                } else if (uPartType == 4) {
                    albedo = mix(uPrimaryColor, uSecondaryColor, smoothstep(0.25, 0.95, vUv.y));
                    specStrength = 0.55;
                    specPower = 64.0;
                    ao *= 0.84 + 0.16 * smoothstep(0.0, 0.22, vUv.y);
                } else if (uPartType == 5) {
                    vec3 lp = normalize(vLocalPos);
                    albedo = mix(uPrimaryColor, uSecondaryColor, smoothstep(0.3, -0.6, lp.y));
                    float nostrilDist = length(vec2(abs(lp.x) - 0.50, lp.y - 0.22) * vec2(1.4, 1.8));
                    float nostril = smoothstep(0.28, 0.14, nostrilDist) * smoothstep(0.15, 0.55, lp.z);
                    albedo = mix(albedo, vec3(0.07, 0.07, 0.10), nostril);
                    specStrength = 0.42 * (1.0 - nostril);
                    specPower = 48.0;
                } else if (uPartType == 6) {
                    vec3 lp = normalize(vLocalPos);
                    float frontR = length(lp.xy);
                    float facingFront = smoothstep(0.0, 0.25, lp.z);
                    if (uEyeType == 2) {
                        float pupilR = 0.44 - uEyePin * 0.18;
                        vec3 rubyIris = mix(vec3(0.82, 0.16, 0.22), vec3(0.45, 0.04, 0.08), frontR);
                        albedo = mix(rubyIris, vec3(0.18, 0.01, 0.03), smoothstep(pupilR + 0.05, pupilR - 0.03, frontR));
                    } else if (uEyeType == 1) {
                        albedo = vec3(0.04, 0.05, 0.07);
                    } else {
                        float pupilR = 0.50 - uEyePin * 0.22;
                        float irisRing = smoothstep(0.84, 0.72, frontR);
                        float pupilMask = smoothstep(pupilR + 0.05, pupilR - 0.03, frontR);
                        vec3 irisCol = vec3(0.92, 0.94, 0.89) * (0.90 + 0.12 * sin(atan(lp.y, lp.x) * 24.0));
                        albedo = mix(vec3(0.10, 0.12, 0.14), irisCol, irisRing * facingFront);
                        albedo = mix(albedo, vec3(0.02, 0.025, 0.035), pupilMask * facingFront);
                    }
                    specStrength = 1.15;
                    specPower = 128.0;
                } else if (uPartType == 7) {
                    float grain = vnoise(vec2(vUv.y * 32.0, vUv.x * 10.0));
                    float ridge = vnoise(vec2(vUv.y * 64.0, vUv.x * 22.0));
                    albedo = mix(uSecondaryColor, uPrimaryColor, grain * 0.75 + ridge * 0.25);
                    featherBump = (ridge - 0.5) * 0.35;
                    specStrength = 0.08;
                    specPower = 16.0;
                } else if (uPartType == 8) {
                    float scaleRing = sin(vUv.y * 36.0) * 0.5 + 0.5;
                    albedo = mix(uSecondaryColor, uPrimaryColor, 0.45 + 0.55 * scaleRing);
                    featherBump = (scaleRing - 0.5) * 0.18;
                    specStrength = 0.18;
                } else if (uPartType == 11) {
                    float ripple = sin(length(vLocalPos.xz) * 48.0 - uTime * 8.0) * 0.5 + 0.5;
                    albedo = mix(uSecondaryColor, uPrimaryColor, 0.55 + 0.45 * ripple);
                    specStrength = 0.95;
                    specPower = 96.0;
                } else {
                    albedo = mix(uSecondaryColor, uPrimaryColor, 0.55 + 0.45 * clamp(N.y * 0.5 + 0.5, 0.0, 1.0));
                    specStrength = (uPartType == 10) ? 0.55 : 0.16;
                    specPower = (uPartType == 10) ? 64.0 : 24.0;
                }

                vec3 perturbedN = normalize(N + vec3(featherBump * 0.35, featherBump * 0.28, featherBump * 0.20));
                vec3 keyDir = normalize(vec3(-0.55, 0.74, 0.68));
                vec3 fillDir = normalize(vec3(0.65, 0.20, 0.40));
                float wrap = (uPartType == 6 || uPartType == 4 || uPartType == 10) ? 0.08 : 0.38;
                float keyDiff = clamp((dot(perturbedN, keyDir) + wrap) / (1.0 + wrap), 0.0, 1.0);
                float fillDiff = clamp(dot(perturbedN, fillDir), 0.0, 1.0) * 0.26;
                float hemi = perturbedN.y * 0.5 + 0.5;
                vec3 skyAmb = mix(vec3(0.24, 0.22, 0.20), vec3(0.36, 0.42, 0.48), hemi);
                vec3 H = normalize(keyDir + V);
                float spec = pow(max(dot(perturbedN, H), 0.0), specPower) * specStrength;
                float fresnel = pow(1.0 - max(dot(perturbedN, V), 0.0), 3.0);
                vec3 rimCol = mix(vec3(1.0, 0.98, 0.90), vec3(0.55, 0.68, 0.95), uNightMix);
                float rimStrength = (uPartType == 7) ? 0.14 : 0.34;
                vec3 keyColor = mix(vec3(1.04, 1.00, 0.93), vec3(0.55, 0.65, 0.88), uNightMix);
                vec3 color = albedo * (skyAmb + keyDiff * keyColor * 0.88 + fillDiff * vec3(0.76, 0.86, 1.0)) * ao;
                color += vec3(1.0, 0.99, 0.95) * spec;
                color += rimCol * fresnel * rimStrength * (0.45 + 0.55 * keyDiff);
                color = mix(color, color * vec3(0.70, 0.78, 0.96), uNightMix * 0.48);
                color = color / (color + vec3(0.18)) * 1.12;
                color = clamp(color, 0.0, 1.0);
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
                    float moonD = length((vUv - vec2(0.78, 0.84)) * vec2(1.0, 1.8));
                    col += vec3(0.75, 0.85, 1.0) * smoothstep(0.28, 0.0, moonD) * 0.22;
                } else {
                    float sunD = length((vUv - vec2(0.22, 0.82)) * vec2(1.0, 1.6));
                    col += vec3(1.0, 0.97, 0.84) * smoothstep(0.55, 0.0, sunD) * 0.20;
                }
                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
