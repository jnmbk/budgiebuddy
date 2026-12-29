package com.muhabbetkusum.app

import com.muhabbetkusum.app.audio.BudgieSoundType
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.model.BodyBuild
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.model.BudgieCatalog
import com.muhabbetkusum.app.model.MutationCategory
import com.muhabbetkusum.app.model.ScreenOffNotificationMode
import com.muhabbetkusum.app.render3d.BudgieGL3DRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BudgieLogicTest {

    @Test
    fun nightSleepWindow_crossingMidnight_worksAccurately() {
        assertFalse(BudgieSleepAndCareLogic.isNightSleepHour(21, 22, 7))
        assertTrue(BudgieSleepAndCareLogic.isNightSleepHour(22, 22, 7))
        assertTrue(BudgieSleepAndCareLogic.isNightSleepHour(0, 22, 7))
        assertTrue(BudgieSleepAndCareLogic.isNightSleepHour(6, 22, 7))
        assertFalse(BudgieSleepAndCareLogic.isNightSleepHour(7, 22, 7))
        assertFalse(BudgieSleepAndCareLogic.isNightSleepHour(14, 22, 7))
    }

    @Test
    fun careVitals_decayGentlyAndRecoverOnFeedWaterPet() {
        val t0 = 1_700_000_000_000L
        val initial = BudgieCareState(
            hunger = 0.8f,
            thirst = 0.8f,
            happiness = 0.8f,
            energy = 0.8f,
            lastUpdatedMs = t0,
            sleepStartHour = 23,
            sleepEndHour = 23
        )
        val after4Hours = BudgieSleepAndCareLogic.advanceVitals(initial, t0 + 4 * 3_600_000L)
        assertTrue(after4Hours.hunger < initial.hunger)
        assertTrue(after4Hours.thirst < initial.thirst)
        assertTrue(after4Hours.hunger >= 0.10f)
        assertTrue(after4Hours.thirst >= 0.10f)

        val fed = BudgieSleepAndCareLogic.applyFeed(after4Hours, t0 + 4 * 3_600_000L)
        assertTrue(fed.hunger > after4Hours.hunger)

        val watered = BudgieSleepAndCareLogic.applyWater(fed, t0 + 4 * 3_600_000L)
        assertTrue(watered.thirst > fed.thirst)

        val petted = BudgieSleepAndCareLogic.applyPet(watered, t0 + 4 * 3_600_000L)
        assertTrue(petted.happiness >= watered.happiness)
    }

    @Test
    fun screenOffNotificationPolicy_respectsHungryOnlyAndNeverModes() {
        val awakeCareBase = BudgieCareState(
            hunger = 0.8f,
            thirst = 0.2f, // thirsty only
            sleepStartHour = 23,
            sleepEndHour = 23,
            careNotificationsEnabled = true,
            screenOffNotificationMode = ScreenOffNotificationMode.ONLY_WHEN_HUNGRY
        )
        // Screen ON: thirsty reminder allowed
        assertTrue(BudgieSleepAndCareLogic.shouldSendCareNotification(awakeCareBase, isScreenOn = true))
        // Screen OFF + ONLY_WHEN_HUNGRY: thirsty-only is suppressed
        assertFalse(BudgieSleepAndCareLogic.shouldSendCareNotification(awakeCareBase, isScreenOn = false))
        // Screen OFF + ONLY_WHEN_HUNGRY + hungry: allowed!
        assertTrue(BudgieSleepAndCareLogic.shouldSendCareNotification(awakeCareBase.copy(hunger = 0.2f), isScreenOn = false))
        // Screen OFF + NEVER: even hungry is suppressed
        assertFalse(
            BudgieSleepAndCareLogic.shouldSendCareNotification(
                awakeCareBase.copy(hunger = 0.2f, screenOffNotificationMode = ScreenOffNotificationMode.NEVER),
                isScreenOn = false
            )
        )
    }

    @Test
    fun mutationCatalog_hasCompleteUniquePresetsAndBodyBuilds() {
        val presets = BudgieCatalog.presets
        assertTrue("Expected at least 20 authentic mutations", presets.size >= 20)
        assertEquals(presets.size, presets.map { it.id }.toSet().size)

        assertTrue(BodyBuild.SLIM.bodyWidthScale < BodyBuild.CLASSIC.bodyWidthScale)
        assertTrue(BodyBuild.CLASSIC.bodyWidthScale < BodyBuild.JUMBO.bodyWidthScale)

        MutationCategory.entries
            .filter { it != MutationCategory.ALL }
            .forEach { cat ->
                assertTrue(presets.count { it.category == cat } >= 2)
            }

        val rng = Random(42)
        repeat(20) {
            val randomBird = BudgieCatalog.randomRealistic(rng)
            assertEquals("custom", randomBird.presetId)
            assertTrue((randomBird.headColor ushr 24) == 0xFF)
        }
    }

    @Test
    fun behaviorEngine_nightSleepTucksHeadAndTapMurmursSoftly() {
        val played = mutableListOf<BudgieSoundType>()
        val engine = BudgieBehaviorEngine(onSoundRequest = { played += it })
        engine.forceNightPreview = true

        val care = BudgieCareState()
        var pose = engine.step(0.05f, care)
        repeat(60) { pose = engine.step(0.05f, care) }

        assertEquals(BudgieBehavior.NIGHT_SLEEP, pose.behavior)
        assertTrue(pose.sleepTuckAmount > 0.75f)
        assertTrue(pose.fluffAmount > 0.7f)

        val woke = engine.onTap(care)
        assertFalse(woke)
        assertTrue(played.contains(BudgieSoundType.SLEEPY_MURMUR))
    }

    @Test
    fun behaviorEngine_fiveRapidTapsTriggersFlyAwayOnlyForOverlay() {
        val care = BudgieCareState(sleepStartHour = 23, sleepEndHour = 23)
        var overlayFlew = false
        var appFlew = false

        val overlayEngine = BudgieBehaviorEngine(
            enableFiveTapFlyAway = true,
            onFlyAwayTriggered = { overlayFlew = true }
        )
        val appEngine = BudgieBehaviorEngine(
            enableFiveTapFlyAway = false,
            onFlyAwayTriggered = { appFlew = true }
        )

        val baseTime = 1_700_000_000_000L
        repeat(5) { idx ->
            overlayEngine.onTap(care, nowMs = baseTime + idx * 250L)
            appEngine.onTap(care, nowMs = baseTime + idx * 250L)
        }

        assertTrue("Floating overlay bird should fly away on 5 rapid taps", overlayFlew)
        assertEquals(BudgieBehavior.FLY_AWAY, overlayEngine.currentBehavior)
        assertFalse("Main app bird must not fly away on 5 rapid taps", appFlew)
    }

    @Test
    fun behaviorEngine_branchFlightMovesAcross3DArc() {
        val care = BudgieCareState(sleepStartHour = 23, sleepEndHour = 23)
        val engine = BudgieBehaviorEngine()
        engine.triggerBehavior(BudgieBehavior.FLY_TO_BRANCH, playSound = false)

        var maxArcY = 0f
        var finalPose = engine.step(0.05f, care)
        repeat(28) {
            finalPose = engine.step(0.05f, care)
            if (finalPose.perchPosY > maxArcY) maxArcY = finalPose.perchPosY
        }
        assertTrue("Bird should arc upward while flying to upper branch", maxArcY in 0.28f..0.44f)
        assertTrue("Bird should settle onto upper branch X offset", finalPose.perchPosX > 0.25f)
        assertTrue("Upper branch Y stays cleanly inside camera viewport", finalPose.perchPosY in 0.18f..0.28f)
    }

    @Test
    fun careState_displayNamesIncludesCompanionNameWhenEnabled() {
        val single = BudgieCareState(name = "Maviş", companionName = "Boncuk", companionEnabled = false)
        assertEquals("Maviş", single.displayNames())

        val pair = single.copy(companionEnabled = true)
        assertEquals("Maviş & Boncuk", pair.displayNames())
    }

    @Test
    fun behaviorEngine_pettingTriggersBlissAndCheekFluff() {
        val played = mutableListOf<BudgieSoundType>()
        val engine = BudgieBehaviorEngine(onSoundRequest = { played += it })
        val care = BudgieCareState(sleepStartHour = 23, sleepEndHour = 23)

        engine.onPetStroke(care)
        var pose = engine.step(0.05f, care)
        repeat(15) {
            engine.onPetStroke(care)
            pose = engine.step(0.05f, care)
        }
        assertEquals(BudgieBehavior.PETTING_BLISS, pose.behavior)
        assertTrue(pose.cheekFluff > 0.6f)
        assertTrue(pose.drowsiness > 0.6f)
        assertTrue(played.contains(BudgieSoundType.PET_PURR))
    }

    @Test
    fun glbAssetModel_hasValidBinaryHeaderBoundsAndTexture() {
        val modelFile = java.io.File("src/main/assets/budgie_model.bm3d")
        val texFile = java.io.File("src/main/assets/budgie_color.jpg")
        assertTrue("Expected budgie_model.bm3d asset", modelFile.exists() && modelFile.length() > 100_000)
        assertTrue("Expected budgie_color.jpg asset", texFile.exists() && texFile.length() > 50_000)

        val bytes = modelFile.readBytes()
        assertEquals("BM3D", String(bytes, 0, 4))
        val hdr = java.nio.ByteBuffer.wrap(bytes, 4, 12).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val version = hdr.int
        val vCount = hdr.int
        val iCount = hdr.int
        assertEquals(1, version)
        assertTrue("Vertex count must fit GL_UNSIGNED_SHORT", vCount in 5_000..65_534)
        assertTrue("Index count must be positive multiple of 3", iCount > 15_000 && iCount % 3 == 0)
        assertEquals(16 + vCount * 80 + iCount * 2, bytes.size)

        // Verify sample vertices have finite coordinates and zero unmarked foot/claw tips below y = -0.435
        val vBuf = java.nio.ByteBuffer.wrap(bytes, 16, vCount * 80).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        for (i in 0 until vCount) {
            val base = i * 20
            val x = vBuf.get(base)
            val y = vBuf.get(base + 1)
            val z = vBuf.get(base + 2)
            val wCereOrNegFoot = vBuf.get(base + 12)
            assertTrue("Vertex position must be finite", x.isFinite() && y.isFinite() && z.isFinite())
            assertTrue("Stub X should be removed (|x| <= 0.40)", kotlin.math.abs(x) <= 0.40f)
            if (y < -0.435f && z > -0.165f && kotlin.math.abs(x) > 0.06f) {
                assertTrue("All foot/claw vertices below y=-0.435 must be marked wFoot=1", wCereOrNegFoot < -0.5f)
            }
        }
    }

    @Test
    fun behaviorEngine_yawningOpensBeakWideAndScratchNeckRaisesFoot() {
        val care = BudgieCareState(sleepStartHour = 23, sleepEndHour = 23)
        val engine = BudgieBehaviorEngine()

        // Yawning opens beak wide enough (> 0.85) to reveal the pink tongue
        engine.triggerBehavior(BudgieBehavior.YAWNING, playSound = false)
        var maxBeakOpen = 0f
        repeat(40) {
            val pose = engine.step(0.05f, care)
            if (pose.beakOpen > maxBeakOpen) maxBeakOpen = pose.beakOpen
        }
        assertTrue("Yawning should open beak wide to reveal tongue", maxBeakOpen > 0.90f)

        // Neck scratching approaches slowly first, then holds at peak for rapid wiggling
        engine.triggerBehavior(BudgieBehavior.SCRATCH_NECK, playSound = false)
        var earlyScratch = 0f
        var maxScratch = 0f
        var maxCheek = 0f
        repeat(45) { idx ->
            val pose = engine.step(0.05f, care)
            if (idx == 6) earlyScratch = pose.scratchNeckProgress
            if (pose.scratchNeckProgress > maxScratch) maxScratch = pose.scratchNeckProgress
            if (pose.cheekFluff > maxCheek) maxCheek = pose.cheekFluff
        }
        assertTrue("Foot should lift slowly at start (early=$earlyScratch)", earlyScratch in 0.02f..0.40f)
        assertTrue("SCRATCH_NECK should reach full neck contact", maxScratch > 0.90f)
        assertTrue("SCRATCH_NECK should fluff cheek feathers", maxCheek > 0.60f)
    }

    @Test
    fun behaviorEngine_scheduledCompanionTurnTriggersAfterPrimaryFinishes() {
        val care = BudgieCareState(sleepStartHour = 23, sleepEndHour = 23, companionEnabled = true)
        val companion = BudgieBehaviorEngine()
        companion.triggerBehavior(BudgieBehavior.CURIOUS_TILT, playSound = false)
        companion.scheduleBehavior(BudgieBehavior.EAT_SEEDS, delaySec = 3.0f, playSound = false)

        // At 1.5s companion is still waiting politely
        repeat(30) { companion.step(0.05f, care) }
        assertTrue("Companion should wait before its turn", companion.currentBehavior != BudgieBehavior.EAT_SEEDS)

        // After 3.2s companion starts eating its turn!
        repeat(35) { companion.step(0.05f, care) }
        assertEquals(BudgieBehavior.EAT_SEEDS, companion.currentBehavior)
    }

    @Test
    fun behaviorEngine_feedOrWaterFromUpperBranchFliesToFrontFirst() {
        val care = BudgieCareState(sleepStartHour = 23, sleepEndHour = 23)
        val engine = BudgieBehaviorEngine()

        // First fly up to the back/upper branch and settle there
        engine.triggerBehavior(BudgieBehavior.FLY_TO_BRANCH, playSound = false)
        repeat(30) { engine.step(0.05f, care) }
        assertTrue("Bird should be perched on upper/back branch", engine.isOnUpperBranch())

        // Trigger EAT_SEEDS -> bird must fly to front branch first before eating
        engine.triggerBehavior(BudgieBehavior.EAT_SEEDS, playSound = false)
        assertEquals(BudgieBehavior.FLY_TO_BRANCH, engine.currentBehavior)

        // Mid-flight: still flying forward
        repeat(10) { engine.step(0.05f, care) }
        assertEquals(BudgieBehavior.FLY_TO_BRANCH, engine.currentBehavior)

        // After flight completes (~1.15s), bird lands on front branch and begins EAT_SEEDS
        var pose = engine.step(0.05f, care)
        repeat(20) { pose = engine.step(0.05f, care) }
        assertFalse("Bird should now be back on front branch", engine.isOnUpperBranch())
        assertEquals(BudgieBehavior.EAT_SEEDS, pose.behavior)
        assertTrue("Bird Z should be back near front branch (0)", kotlin.math.abs(pose.perchPosZ) < 0.1f)
    }

    @Test
    fun glbAssetModel_hasNoUvSeamRigWeightMismatches() {
        val modelFile = java.io.File("src/main/assets/budgie_model.bm3d")
        val bytes = modelFile.readBytes()
        val hdr = java.nio.ByteBuffer.wrap(bytes, 4, 12).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        hdr.int // version
        val vCount = hdr.int
        val vBuf = java.nio.ByteBuffer.wrap(bytes, 16, vCount * 80).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer()

        val seamMap = HashMap<Triple<Int, Int, Int>, FloatArray>(vCount)
        for (i in 0 until vCount) {
            val base = i * 20
            val key = Triple(
                kotlin.math.round(vBuf.get(base) * 10_000f).toInt(),
                kotlin.math.round(vBuf.get(base + 1) * 10_000f).toInt(),
                kotlin.math.round(vBuf.get(base + 2) * 10_000f).toInt()
            )
            val rig = floatArrayOf(
                vBuf.get(base + 16),
                vBuf.get(base + 17),
                vBuf.get(base + 18),
                vBuf.get(base + 19)
            )
            val prev = seamMap.putIfAbsent(key, rig)
            if (prev != null) {
                for (c in 0..3) {
                    assertTrue(
                        "UV seam vertices must share identical rig weights to prevent tearing",
                        kotlin.math.abs(prev[c] - rig[c]) < 1e-4f
                    )
                }
            }
        }
    }

    @Test
    fun oneFootSleepAndRest_centersStandingFootWithoutAffectingNeckScratch() {
        // Pure weight mapping: full centering reached by 0.85 (BEAK_GRINDING..NIGHT_SLEEP), zero when idle/scratching
        assertEquals(0f, BudgieGL3DRenderer.computeStandingFootCenter(0f), 1e-4f)
        assertEquals(0.5f, BudgieGL3DRenderer.computeStandingFootCenter(0.425f), 1e-3f)
        assertEquals(1f, BudgieGL3DRenderer.computeStandingFootCenter(0.85f), 1e-4f)
        assertEquals(1f, BudgieGL3DRenderer.computeStandingFootCenter(1f), 1e-4f)

        // Neck scratch hides the welded -X foot without shifting the standing +X foot to sleep-center
        assertEquals(1f, BudgieGL3DRenderer.computeRightFootTuck(oneFootTuck = 0f, scratchNeckProgress = 0.25f), 1e-4f)
        assertEquals(0f, BudgieGL3DRenderer.computeStandingFootCenter(oneFootTuck = 0f), 1e-4f)

        val care = BudgieCareState(sleepStartHour = 23, sleepEndHour = 23)
        for (behavior in listOf(
            BudgieBehavior.NIGHT_SLEEP,
            BudgieBehavior.DAY_NAP,
            BudgieBehavior.ONE_FOOT_REST,
            BudgieBehavior.BEAK_GRINDING
        )) {
            val engine = BudgieBehaviorEngine()
            if (behavior == BudgieBehavior.NIGHT_SLEEP) {
                engine.forceNightPreview = true
            } else {
                engine.triggerBehavior(behavior, playSound = false)
            }
            val activeCare = if (behavior == BudgieBehavior.DAY_NAP) {
                care.copy(napUntilMs = System.currentTimeMillis() + 60_000L)
            } else {
                care
            }
            var pose = engine.step(0.05f, activeCare)
            repeat(35) { pose = engine.step(0.05f, activeCare) }
            assertEquals(
                "$behavior should fully center standing foot under body",
                1f,
                BudgieGL3DRenderer.computeStandingFootCenter(pose.oneFootTuck),
                0.02f
            )
            assertEquals(
                "$behavior should fully tuck right foot into belly",
                1f,
                BudgieGL3DRenderer.computeRightFootTuck(pose.oneFootTuck, pose.scratchNeckProgress),
                0.02f
            )
        }

        // Verify SCRATCH_NECK keeps standing foot uncentered while hiding right foot
        val scratchEngine = BudgieBehaviorEngine()
        scratchEngine.triggerBehavior(BudgieBehavior.SCRATCH_NECK, playSound = false)
        var scratchPose = scratchEngine.step(0.05f, care)
        repeat(25) { scratchPose = scratchEngine.step(0.05f, care) }
        assertEquals(0f, BudgieGL3DRenderer.computeStandingFootCenter(scratchPose.oneFootTuck), 1e-4f)
        assertEquals(1f, BudgieGL3DRenderer.computeRightFootTuck(scratchPose.oneFootTuck, scratchPose.scratchNeckProgress), 1e-4f)
    }

    @Test
    fun glbAssetModel_standingFootCenteringMatchesMeshSymmetry() {
        val modelFile = java.io.File("src/main/assets/budgie_model.bm3d")
        val bytes = modelFile.readBytes()
        val hdr = java.nio.ByteBuffer.wrap(bytes, 4, 12).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        hdr.int // version
        val vCount = hdr.int
        val vBuf = java.nio.ByteBuffer.wrap(bytes, 16, vCount * 80).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer()

        var leftSumX = 0.0
        var leftCount = 0
        var rightSumX = 0.0
        var rightCount = 0
        for (i in 0 until vCount) {
            val base = i * 20
            val x = vBuf.get(base)
            val wFoot = -vBuf.get(base + 12)
            if (wFoot > 0.5f) {
                if (x > 0f) {
                    leftSumX += x
                    leftCount++
                } else {
                    rightSumX += x
                    rightCount++
                }
            }
        }
        assertTrue("Expected standing (+X) foot vertices", leftCount > 500)
        assertTrue("Expected tucked (-X) foot vertices", rightCount > 500)
        val leftMeanX = (leftSumX / leftCount).toFloat()
        val rightMeanX = (rightSumX / rightCount).toFloat()
        assertEquals("Left standing foot should center around +0.174 to match shader centering shift", 0.174f, leftMeanX, 0.010f)
        assertEquals("Left and right feet should be symmetric around body midline X=0", 0f, (leftMeanX + rightMeanX) * 0.5f, 0.010f)
    }
}
