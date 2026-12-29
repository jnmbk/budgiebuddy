package com.muhabbetkusum.app.engine

import com.muhabbetkusum.app.audio.BudgieSoundType
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.model.BudgiePose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Autonomous 60 FPS behavioral animation engine modeling authentic Melopsittacus undulatus movements:
 * - Natural circadian night sleep (head tucked smoothly behind shoulder feathers)
 * - Occasional spontaneous daytime naps
 * - Spontaneous flight arcs between main wooden branch and upper side branch (FLY_TO_BRANCH)
 * - 5 rapid consecutive taps trigger FLY_AWAY (bird flies offscreen & stays hidden for 5 minutes!)
 */
class BudgieBehaviorEngine(
    private val enableFiveTapFlyAway: Boolean = false,
    private val onSoundRequest: (BudgieSoundType) -> Unit = {},
    private val onFlyAwayTriggered: () -> Unit = {}
) {
    private val rng = Random.Default

    var currentBehavior: BudgieBehavior = BudgieBehavior.IDLE
        private set

    private var totalTimeSec = 0f
    private var behaviorElapsedSec = 0f
    private var behaviorDurationSec = 4.5f

    private var blinkTimerSec = 2.4f
    private var blinkProgress = -1f

    private var pettingHeat = 0f
    private var lastPetSoundSec = -10f

    // Smoothly interpolated visual parameters
    private var smoothFluff = 0f
    private var smoothCheekFluff = 0f
    private var smoothOneFoot = 0f
    private var smoothScratchNeck = 0f
    private var smoothSleepTuck = 0f
    private var smoothDrowsy = 0f
    private var smoothPreen = 0f
    private var smoothEat = 0f
    private var smoothDrink = 0f

    // Scheduled delayed behavior (used so 2nd companion bird eats/drinks politely in turn!)
    private var pendingBehavior: BudgieBehavior? = null
    private var pendingDelaySec = 0f
    private var pendingPlaySound = true

    // Branch hopping state: 0 = main lower perch, 1 = upper/back perch
    private var currentBranch = 0
    private var targetBranch = 0
    private var currentPerchX = 0f
    private var currentPerchY = 0f
    private var currentPerchZ = 0f
    private var flightStartX = 0f
    private var flightStartY = 0f
    private var flightStartZ = 0f
    private var afterFlightBehavior: BudgieBehavior? = null
    private var afterFlightPlaySound: Boolean = true

    // 5-rapid-tap fly-away detector (5 taps within 2.5 seconds -> bird flies away for 5 min!)
    private val recentTapTimestamps = ArrayDeque<Long>(8)
    private var flyAwayElapsedSec = -1f

    private var curiousTiltTarget = 16f
    var forceNightPreview: Boolean = false

    /** Returns true when the bird is currently perched on or flying toward the upper/back branch. */
    fun isOnUpperBranch(): Boolean =
        currentBranch != 0 || (currentBehavior == BudgieBehavior.FLY_TO_BRANCH && targetBranch != 0)

    fun scheduleBehavior(behavior: BudgieBehavior, delaySec: Float, playSound: Boolean = true) {
        pendingBehavior = behavior
        pendingDelaySec = delaySec.coerceAtLeast(0f)
        pendingPlaySound = playSound
    }

    fun triggerBehavior(behavior: BudgieBehavior, playSound: Boolean = true) {
        // When feeding or watering while perched on (or flying to) the back branch, fly forward first!
        if ((behavior == BudgieBehavior.EAT_SEEDS || behavior == BudgieBehavior.DRINK_WATER) && isOnUpperBranch()) {
            afterFlightBehavior = behavior
            afterFlightPlaySound = playSound
            currentBehavior = BudgieBehavior.FLY_TO_BRANCH
            behaviorElapsedSec = 0f
            behaviorDurationSec = 1.15f
            targetBranch = 0
            flightStartX = currentPerchX
            flightStartY = currentPerchY
            flightStartZ = currentPerchZ
            if (playSound) {
                onSoundRequest(BudgieSoundType.WING_FLAP)
            }
            return
        }

        if (behavior != BudgieBehavior.FLY_TO_BRANCH) {
            afterFlightBehavior = null
        }

        currentBehavior = behavior
        behaviorElapsedSec = 0f
        behaviorDurationSec = when (behavior) {
            BudgieBehavior.IDLE -> 3.5f + rng.nextFloat() * 3.5f
            BudgieBehavior.CURIOUS_TILT -> 2.8f + rng.nextFloat() * 1.4f
            BudgieBehavior.HEAD_BOB -> 2.4f
            BudgieBehavior.PETTING_BLISS -> 2.2f
            BudgieBehavior.WING_STRETCH -> 2.7f
            BudgieBehavior.FLUFF_SHUDDER -> 2.4f
            BudgieBehavior.PREENING -> 3.4f
            BudgieBehavior.ONE_FOOT_REST -> 6.0f + rng.nextFloat() * 4.0f
            BudgieBehavior.WING_FLAP -> 1.5f
            BudgieBehavior.FLY_TO_BRANCH -> 1.35f
            BudgieBehavior.FLY_AWAY -> 1.25f
            BudgieBehavior.YAWNING -> 2.35f
            BudgieBehavior.SCRATCH_NECK -> 3.40f
            BudgieBehavior.BEAK_GRINDING -> 2.6f
            BudgieBehavior.EAT_SEEDS -> 3.4f
            BudgieBehavior.DRINK_WATER -> 3.2f
            BudgieBehavior.DAY_NAP -> 12f
            BudgieBehavior.NIGHT_SLEEP -> 30f
        }
        if (behavior == BudgieBehavior.CURIOUS_TILT) {
            curiousTiltTarget = (if (rng.nextBoolean()) 1f else -1f) * (15f + rng.nextFloat() * 9f)
        }
        if (behavior == BudgieBehavior.FLY_TO_BRANCH) {
            targetBranch = if (currentBranch == 0) 1 else 0
            flightStartX = currentPerchX
            flightStartY = currentPerchY
            flightStartZ = currentPerchZ
        }
        if (behavior == BudgieBehavior.FLY_AWAY) {
            flyAwayElapsedSec = 0f
        }
        if (playSound) {
            when (behavior) {
                BudgieBehavior.HEAD_BOB -> {
                    onSoundRequest(if (rng.nextFloat() < 0.42f) BudgieSoundType.WARBLE_HAPPY else BudgieSoundType.CHIRP_CONTACT)
                }
                BudgieBehavior.WING_FLAP, BudgieBehavior.FLY_TO_BRANCH -> onSoundRequest(BudgieSoundType.WING_FLAP)
                BudgieBehavior.FLY_AWAY -> onSoundRequest(BudgieSoundType.WING_FLAP)
                BudgieBehavior.BEAK_GRINDING -> onSoundRequest(BudgieSoundType.BEAK_GRIND)
                BudgieBehavior.YAWNING -> onSoundRequest(BudgieSoundType.YAWN_SQUEAK)
                BudgieBehavior.SCRATCH_NECK -> onSoundRequest(BudgieSoundType.PET_PURR)
                BudgieBehavior.EAT_SEEDS -> onSoundRequest(BudgieSoundType.SEED_EAT)
                BudgieBehavior.DRINK_WATER -> onSoundRequest(BudgieSoundType.WATER_DRINK)
                BudgieBehavior.PETTING_BLISS -> onSoundRequest(BudgieSoundType.PET_PURR)
                else -> Unit
            }
        }
    }

    /**
     * Handles a tap on the bird. 5 rapid taps within 2.5 seconds scares the bird so it flies away for 5 minutes!
     */
    fun onTap(careState: BudgieCareState, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (enableFiveTapFlyAway && careState.isHiddenNow(nowMs)) return false

        // Track 5 rapid consecutive taps within 2.5 seconds (Floating Overlay bird only!)
        if (enableFiveTapFlyAway) {
            recentTapTimestamps.addLast(nowMs)
            while (recentTapTimestamps.isNotEmpty() && nowMs - recentTapTimestamps.first() > 2500L) {
                recentTapTimestamps.removeFirst()
            }
            if (recentTapTimestamps.size >= 5) {
                recentTapTimestamps.clear()
                triggerBehavior(BudgieBehavior.FLY_AWAY, playSound = true)
                onFlyAwayTriggered()
                return true
            }
        }

        val isNight = forceNightPreview || BudgieSleepAndCareLogic.isNightSleepNow(careState, nowMs)
        if (isNight) {
            onSoundRequest(BudgieSoundType.SLEEPY_MURMUR)
            smoothSleepTuck = 0.50f
            return false
        }
        if (currentBehavior == BudgieBehavior.DAY_NAP) {
            triggerBehavior(if (rng.nextBoolean()) BudgieBehavior.WING_STRETCH else BudgieBehavior.YAWNING, playSound = true)
            return true
        }

        val roll = rng.nextFloat()
        when {
            roll < 0.58f -> triggerBehavior(BudgieBehavior.HEAD_BOB, playSound = true)
            roll < 0.78f -> {
                triggerBehavior(BudgieBehavior.CURIOUS_TILT, playSound = false)
                onSoundRequest(BudgieSoundType.CHIRP_CONTACT)
            }
            roll < 0.90f -> {
                triggerBehavior(BudgieBehavior.FLUFF_SHUDDER, playSound = false)
                onSoundRequest(BudgieSoundType.CHIRP_CONTACT)
            }
            else -> triggerBehavior(BudgieBehavior.FLY_TO_BRANCH, playSound = true)
        }
        return true
    }

    fun onPetStroke(careState: BudgieCareState, nowMs: Long = System.currentTimeMillis()) {
        if (careState.isHiddenNow(nowMs)) return
        val isNight = forceNightPreview || BudgieSleepAndCareLogic.isNightSleepNow(careState, nowMs)
        if (isNight) {
            if (totalTimeSec - lastPetSoundSec > 2.2f) {
                onSoundRequest(BudgieSoundType.BEAK_GRIND)
                lastPetSoundSec = totalTimeSec
            }
            pettingHeat = (pettingHeat + 0.14f).coerceAtMost(0.55f)
            return
        }
        pettingHeat = (pettingHeat + 0.22f).coerceAtMost(1.0f)
        if (currentBehavior != BudgieBehavior.PETTING_BLISS &&
            currentBehavior != BudgieBehavior.EAT_SEEDS &&
            currentBehavior != BudgieBehavior.DRINK_WATER &&
            currentBehavior != BudgieBehavior.FLY_TO_BRANCH
        ) {
            triggerBehavior(BudgieBehavior.PETTING_BLISS, playSound = false)
        } else {
            behaviorElapsedSec = minOf(behaviorElapsedSec, 0.5f)
        }

        if (totalTimeSec - lastPetSoundSec > 1.35f) {
            onSoundRequest(BudgieSoundType.PET_PURR)
            lastPetSoundSec = totalTimeSec
        }
    }

    fun step(
        dtSec: Float,
        careState: BudgieCareState,
        nowMs: Long = System.currentTimeMillis(),
        onRequestSpontaneousNap: (() -> Unit)? = null
    ): BudgiePose {
        val dt = dtSec.coerceIn(0.001f, 0.08f)
        totalTimeSec += dt
        behaviorElapsedSec += dt
        pettingHeat = (pettingHeat - dt * 0.55f).coerceAtLeast(0f)

        // Fire scheduled delayed behavior (e.g., companion bird eating/drinking in turn!)
        val nextScheduled = pendingBehavior
        if (nextScheduled != null) {
            pendingDelaySec -= dt
            if (pendingDelaySec <= 0f) {
                pendingBehavior = null
                triggerBehavior(nextScheduled, playSound = pendingPlaySound)
            }
        }

        val isNight = forceNightPreview || BudgieSleepAndCareLogic.isNightSleepNow(careState, nowMs)

        // Handle 5-minute fly-away hide state (Floating Overlay bird only)
        if (enableFiveTapFlyAway && careState.isHiddenNow(nowMs)) {
            if (flyAwayElapsedSec < 0f) {
                // Already hidden from an earlier session/view
                return BudgiePose(
                    behavior = BudgieBehavior.FLY_AWAY,
                    timeSec = totalTimeSec,
                    isHidden = true,
                    isNightAmbiance = isNight
                )
            }
            flyAwayElapsedSec += dt
            val fp = (flyAwayElapsedSec / 1.15f).coerceIn(0f, 1f)
            if (fp >= 1f) {
                return BudgiePose(
                    behavior = BudgieBehavior.FLY_AWAY,
                    timeSec = totalTimeSec,
                    isHidden = true,
                    isNightAmbiance = isNight
                )
            }
            return BudgiePose(
                behavior = BudgieBehavior.FLY_AWAY,
                timeSec = totalTimeSec,
                wingFlapAngle = abs(sin(flyAwayElapsedSec * 34f)),
                tailFan = 0.7f,
                perchPosX = currentPerchX + fp * 1.45f,
                perchPosY = currentPerchY + fp * fp * 1.95f,
                perchPosZ = currentPerchZ - fp * 0.65f,
                isHidden = false,
                isNightAmbiance = isNight
            )
        } else if (flyAwayElapsedSec >= 0f || currentBehavior == BudgieBehavior.FLY_AWAY) {
            // 5 minutes elapsed (or user clicked Recall): fly gracefully back onto main branch!
            flyAwayElapsedSec = -1f
            currentBranch = 0
            targetBranch = 0
            triggerBehavior(BudgieBehavior.WING_FLAP, playSound = true)
        }

        val isDayNap = BudgieSleepAndCareLogic.isDayNapActive(careState, nowMs)
        val isCareFlight = currentBehavior == BudgieBehavior.FLY_TO_BRANCH &&
            (afterFlightBehavior == BudgieBehavior.EAT_SEEDS || afterFlightBehavior == BudgieBehavior.DRINK_WATER)

        if (isNight) {
            if (currentBehavior != BudgieBehavior.NIGHT_SLEEP &&
                currentBehavior != BudgieBehavior.EAT_SEEDS &&
                currentBehavior != BudgieBehavior.DRINK_WATER &&
                !isCareFlight
            ) {
                currentBehavior = BudgieBehavior.NIGHT_SLEEP
                behaviorElapsedSec = 0f
                behaviorDurationSec = 60f
            }
        } else if (isDayNap) {
            if (currentBehavior != BudgieBehavior.DAY_NAP &&
                currentBehavior != BudgieBehavior.BEAK_GRINDING &&
                currentBehavior != BudgieBehavior.EAT_SEEDS &&
                currentBehavior != BudgieBehavior.DRINK_WATER &&
                !isCareFlight
            ) {
                currentBehavior = BudgieBehavior.DAY_NAP
                behaviorElapsedSec = 0f
                behaviorDurationSec = 20f
            }
        } else if (currentBehavior == BudgieBehavior.NIGHT_SLEEP || currentBehavior == BudgieBehavior.DAY_NAP) {
            triggerBehavior(BudgieBehavior.WING_STRETCH, playSound = false)
            onSoundRequest(BudgieSoundType.CHIRP_CONTACT)
        }

        if (behaviorElapsedSec >= behaviorDurationSec &&
            currentBehavior != BudgieBehavior.NIGHT_SLEEP &&
            currentBehavior != BudgieBehavior.DAY_NAP
        ) {
            if (currentBehavior == BudgieBehavior.FLY_TO_BRANCH) {
                currentBranch = targetBranch
                val queued = afterFlightBehavior
                val queuedSound = afterFlightPlaySound
                afterFlightBehavior = null
                if (queued != null) {
                    triggerBehavior(queued, playSound = queuedSound)
                } else {
                    triggerBehavior(BudgieBehavior.CURIOUS_TILT, playSound = false)
                }
            } else if (currentBehavior == BudgieBehavior.PREENING || currentBehavior == BudgieBehavior.SCRATCH_NECK) {
                triggerBehavior(BudgieBehavior.FLUFF_SHUDDER, playSound = false)
            } else if (currentBehavior == BudgieBehavior.YAWNING && careState.daytimeNapsEnabled && rng.nextFloat() < 0.35f) {
                onRequestSpontaneousNap?.invoke()
                triggerBehavior(BudgieBehavior.BEAK_GRINDING, playSound = true)
            } else if (currentBehavior != BudgieBehavior.IDLE) {
                triggerBehavior(BudgieBehavior.IDLE, playSound = false)
            } else {
                pickNextSpontaneousBehavior(careState, onRequestSpontaneousNap)
            }
        }

        blinkTimerSec -= dt
        if (blinkTimerSec <= 0f) {
            blinkProgress = 0f
            blinkTimerSec = 2.0f + rng.nextFloat() * 3.8f
        }
        val blinkAmt = if (blinkProgress >= 0f) {
            blinkProgress += dt * 7.8f
            if (blinkProgress >= 1f) {
                blinkProgress = -1f
                0f
            } else {
                sin(blinkProgress * PI.toFloat())
            }
        } else 0f

        val p = (behaviorElapsedSec / behaviorDurationSec).coerceIn(0f, 1f)

        // Branch 3D coordinates (Main lower branch = (0,0,0), Upper/back branch = (0.34, 0.25, -0.86))
        val b0x = 0f; val b0y = 0f; val b0z = 0f
        val b1x = 0.34f; val b1y = 0.25f; val b1z = -0.86f

        var targetFluff = 0f
        var targetCheekFluff = pettingHeat
        var targetOneFoot = 0f
        var targetScratchNeck = 0f
        var targetSleepTuck = 0f
        var targetDrowsy = 0f
        var targetPreen = 0f
        var targetEat = 0f
        var targetDrink = 0f

        var headTilt = sin(totalTimeSec * 0.7f) * 2.2f
        var headOffX = 0f
        var headOffY = sin(totalTimeSec * 1.9f) * 1.1f
        var beakOpen = 0f
        var beakGrind = 0f
        var eyePin = 0f
        var shudderX = 0f
        var wingStretch = 0f
        var wingFlap = 0f
        var tailWag = 0f
        var tailFan = 0f

        // Compute perch position (resting on currentBranch OR parabolic 3D flight arc!)
        if (currentBehavior == BudgieBehavior.FLY_TO_BRANCH) {
            val sx = flightStartX
            val sy = flightStartY
            val sz = flightStartZ
            val ex = if (targetBranch == 0) b0x else b1x
            val ey = if (targetBranch == 0) b0y else b1y
            val ez = if (targetBranch == 0) b0z else b1z

            val smoothP = p * p * (3f - 2f * p)
            val arcLift = sin(p * PI.toFloat()) * 0.22f
            currentPerchX = sx + (ex - sx) * smoothP
            currentPerchY = sy + (ey - sy) * smoothP + arcLift
            currentPerchZ = sz + (ez - sz) * smoothP + sin(p * PI.toFloat()) * 0.14f
            wingFlap = abs(sin(behaviorElapsedSec * 32f)) * sin(p * PI.toFloat())
            tailFan = 0.75f * sin(p * PI.toFloat())
            headOffY = -6f * sin(p * PI.toFloat())
        } else {
            val tx = if (currentBranch == 0) b0x else b1x
            val ty = if (currentBranch == 0) b0y else b1y
            val tz = if (currentBranch == 0) b0z else b1z
            val pLerp = (dt * 8f).coerceAtMost(1f)
            currentPerchX += (tx - currentPerchX) * pLerp
            currentPerchY += (ty - currentPerchY) * pLerp
            currentPerchZ += (tz - currentPerchZ) * pLerp
        }

        when (currentBehavior) {
            BudgieBehavior.IDLE -> {
                headTilt = sin(totalTimeSec * 0.85f) * 3.5f
            }
            BudgieBehavior.CURIOUS_TILT -> {
                val ease = sin(p * PI.toFloat())
                headTilt = curiousTiltTarget * ease
                headOffX = -4f * ease
                eyePin = 0.25f * ease
            }
            BudgieBehavior.HEAD_BOB -> {
                val env = sin(p * PI.toFloat())
                val bobWave = sin(behaviorElapsedSec * 19.5f)
                headOffY = bobWave * 11.5f * env
                headOffX = -5f * abs(bobWave) * env
                headTilt = bobWave * 7f * env
                eyePin = (0.55f + 0.45f * abs(sin(behaviorElapsedSec * 11f))) * env
                beakOpen = maxOf(0f, sin(behaviorElapsedSec * 14f)) * 0.55f * env
                tailWag = sin(behaviorElapsedSec * 12f) * 4f * env
            }
            BudgieBehavior.PETTING_BLISS -> {
                targetFluff = 0.55f
                targetCheekFluff = maxOf(0.85f, pettingHeat)
                targetDrowsy = 0.96f
                headTilt = -10f + sin(totalTimeSec * 2.6f) * 3.5f
                headOffY = 7f + sin(totalTimeSec * 3.2f) * 2.5f
                beakOpen = maxOf(0f, sin(totalTimeSec * 5f)) * 0.14f
            }
            BudgieBehavior.WING_STRETCH -> {
                val env = when {
                    p < 0.25f -> p / 0.25f
                    p < 0.72f -> 1f
                    else -> (1f - p) / 0.28f
                }
                wingStretch = env
                tailFan = env
                headOffX = -6f * env
                headOffY = 4f * env
                headTilt = -7f * env
            }
            BudgieBehavior.FLUFF_SHUDDER -> {
                when {
                    p < 0.30f -> targetFluff = (p / 0.30f)
                    p < 0.68f -> {
                        targetFluff = 1.0f
                        shudderX = sin(behaviorElapsedSec * 58f)
                        wingFlap = 0.16f * abs(sin(behaviorElapsedSec * 42f))
                    }
                    else -> {
                        val tp = (p - 0.68f) / 0.32f
                        targetFluff = (1f - tp) * 0.5f
                        tailWag = sin(tp * PI.toFloat() * 6f) * 16f * (1f - tp * 0.35f)
                    }
                }
            }
            BudgieBehavior.PREENING -> {
                val env = sin(p * PI.toFloat())
                targetPreen = env
                targetFluff = 0.28f * env
                beakOpen = abs(sin(behaviorElapsedSec * 16f)) * 0.26f * env
            }
            BudgieBehavior.ONE_FOOT_REST -> {
                targetOneFoot = 1f
                targetFluff = 0.42f
                targetDrowsy = 0.35f
                headTilt = sin(totalTimeSec * 0.5f) * 4f
            }
            BudgieBehavior.WING_FLAP -> {
                val env = sin(p * PI.toFloat())
                wingFlap = abs(sin(behaviorElapsedSec * 28f)) * env
                headOffY = -6f * env
                tailFan = 0.6f * env
                beakOpen = 0.25f * env
            }
            BudgieBehavior.FLY_TO_BRANCH, BudgieBehavior.FLY_AWAY -> Unit
            BudgieBehavior.YAWNING -> {
                // Authentic budgerigar yawn: smooth open -> wide hold showing pink tongue -> cozy close!
                val env = when {
                    p < 0.22f -> sin((p / 0.22f) * PI.toFloat() * 0.5f)
                    p < 0.72f -> 0.94f + 0.06f * sin((p - 0.22f) / 0.50f * PI.toFloat())
                    else -> sin(((1f - p) / 0.28f) * PI.toFloat() * 0.5f)
                }
                beakOpen = env
                headTilt = 7f * env
                headOffY = -7f * env
                targetDrowsy = 0.72f * env
                targetFluff = 0.28f * env
            }
            BudgieBehavior.SCRATCH_NECK -> {
                // Phase 1 (0..36%): slow gentle foot approach toward lowered tilted neck
                // Phase 2 (36..80%): foot stays on neck and wiggles rapidly (~6 Hz)
                // Phase 3 (80..100%): smooth gentle lowering back to the perch
                val approach = when {
                    p < 0.36f -> {
                        val t = p / 0.36f
                        t * t * (3f - 2f * t)
                    }
                    p < 0.80f -> 1f
                    else -> {
                        val t = (1f - p) / 0.20f
                        t * t * (3f - 2f * t)
                    }
                }
                val wiggle = if (p in 0.34f..0.80f) {
                    sin(((p - 0.34f) / 0.46f).coerceIn(0f, 1f) * PI.toFloat()).coerceAtLeast(0f).let { minOf(1f, it * 3.5f) }
                } else 0f
                targetScratchNeck = approach
                targetFluff = 0.34f * approach
                targetCheekFluff = 0.78f * approach
                targetDrowsy = 0.84f * approach
                headTilt = -18f * approach + sin(behaviorElapsedSec * 36f) * 2.2f * wiggle
            }
            BudgieBehavior.BEAK_GRINDING -> {
                targetFluff = 0.62f
                targetOneFoot = 0.85f
                targetDrowsy = 0.72f
                beakGrind = sin(behaviorElapsedSec * 24f)
                beakOpen = 0.08f * abs(sin(behaviorElapsedSec * 12f))
            }
            BudgieBehavior.EAT_SEEDS -> {
                targetEat = sin(minOf(1f, p * 4f) * PI.toFloat() * 0.5f) * (if (p > 0.85f) (1f - p) / 0.15f else 1f)
                beakOpen = abs(sin(behaviorElapsedSec * 18f)) * 0.32f
                headOffY = 12f * targetEat + abs(sin(behaviorElapsedSec * 16f)) * 9f
                headOffX = -10f * targetEat
            }
            BudgieBehavior.DRINK_WATER -> {
                targetDrink = sin(minOf(1f, p * 4f) * PI.toFloat() * 0.5f) * (if (p > 0.85f) (1f - p) / 0.15f else 1f)
                val cycle = (totalTimeSec * 1.15f) % 1f
                if (cycle < 0.52f) {
                    val d = sin((cycle / 0.52f) * PI.toFloat())
                    headOffY = 16f * d * targetDrink
                    headOffX = -10f * d * targetDrink
                    beakOpen = 0.22f * d
                } else {
                    val s = sin(((cycle - 0.52f) / 0.48f) * PI.toFloat())
                    headTilt = 22f * s * targetDrink
                    headOffY = -8f * s * targetDrink
                    beakOpen = 0.16f * abs(sin(behaviorElapsedSec * 14f))
                }
            }
            BudgieBehavior.DAY_NAP -> {
                targetFluff = 0.78f
                targetOneFoot = 1f
                targetDrowsy = 1f
                headOffY = 5f
                headTilt = -4f
                if (sin(totalTimeSec * 0.45f) > 0.92f) {
                    beakGrind = sin(totalTimeSec * 22f)
                }
            }
            BudgieBehavior.NIGHT_SLEEP -> {
                targetFluff = 0.92f
                targetOneFoot = 1f
                targetDrowsy = 1f
                targetSleepTuck = 1f
            }
        }

        val lerp = (dt * 6.5f).coerceAtMost(1f)
        smoothFluff += (targetFluff - smoothFluff) * lerp
        smoothCheekFluff += (targetCheekFluff - smoothCheekFluff) * lerp
        smoothOneFoot += (targetOneFoot - smoothOneFoot) * (dt * 4.5f).coerceAtMost(1f)
        smoothScratchNeck += (targetScratchNeck - smoothScratchNeck) * (dt * 10.0f).coerceAtMost(1f)
        smoothSleepTuck += (targetSleepTuck - smoothSleepTuck) * (dt * 2.8f).coerceAtMost(1f)
        smoothDrowsy += (targetDrowsy - smoothDrowsy) * lerp
        smoothPreen += (targetPreen - smoothPreen) * lerp
        smoothEat += (targetEat - smoothEat) * lerp
        smoothDrink += (targetDrink - smoothDrink) * lerp

        val breathSpeed = if (isNight || currentBehavior == BudgieBehavior.DAY_NAP) 1.35f else 2.6f

        return BudgiePose(
            behavior = currentBehavior,
            timeSec = totalTimeSec,
            breathPhase = totalTimeSec * breathSpeed,
            blinkAmount = blinkAmt,
            drowsiness = smoothDrowsy,
            eyePinAmount = eyePin,
            headTiltDeg = headTilt,
            headOffsetX = headOffX,
            headOffsetY = headOffY,
            beakOpen = beakOpen,
            beakGrindOffset = beakGrind,
            fluffAmount = smoothFluff,
            cheekFluff = smoothCheekFluff,
            shudderOffsetX = shudderX,
            wingStretch = wingStretch,
            wingFlapAngle = wingFlap,
            tailWagDeg = tailWag,
            tailFan = tailFan,
            oneFootTuck = smoothOneFoot,
            scratchNeckProgress = smoothScratchNeck,
            preenProgress = smoothPreen,
            eatProgress = smoothEat,
            drinkProgress = smoothDrink,
            sleepTuckAmount = smoothSleepTuck,
            pettingIntensity = pettingHeat,
            perchPosX = currentPerchX,
            perchPosY = currentPerchY,
            perchPosZ = currentPerchZ,
            isHidden = false,
            showHungryHint = careState.isHungry,
            showThirstyHint = careState.isThirsty && !careState.isHungry,
            isNightAmbiance = isNight
        )
    }

    private fun pickNextSpontaneousBehavior(
        careState: BudgieCareState,
        onRequestSpontaneousNap: (() -> Unit)?
    ) {
        val roll = rng.nextFloat()
        when {
            roll < 0.14f -> triggerBehavior(BudgieBehavior.CURIOUS_TILT, playSound = false)
            roll < 0.24f -> triggerBehavior(BudgieBehavior.PREENING, playSound = false)
            roll < 0.34f -> triggerBehavior(BudgieBehavior.SCRATCH_NECK, playSound = false)
            roll < 0.44f -> triggerBehavior(BudgieBehavior.ONE_FOOT_REST, playSound = false)
            roll < 0.54f -> triggerBehavior(BudgieBehavior.WING_STRETCH, playSound = false)
            roll < 0.64f -> triggerBehavior(BudgieBehavior.FLUFF_SHUDDER, playSound = false)
            roll < 0.74f -> triggerBehavior(BudgieBehavior.FLY_TO_BRANCH, playSound = true)
            roll < 0.82f -> triggerBehavior(BudgieBehavior.BEAK_GRINDING, playSound = true)
            roll < 0.90f -> triggerBehavior(BudgieBehavior.YAWNING, playSound = true)
            roll < 0.96f -> triggerBehavior(BudgieBehavior.HEAD_BOB, playSound = true)
            roll < 0.98f -> triggerBehavior(BudgieBehavior.WING_FLAP, playSound = true)
            else -> {
                if (careState.daytimeNapsEnabled && careState.energy < 0.80f) {
                    onRequestSpontaneousNap?.invoke()
                    triggerBehavior(BudgieBehavior.DAY_NAP, playSound = false)
                } else {
                    triggerBehavior(BudgieBehavior.FLY_TO_BRANCH, playSound = true)
                }
            }
        }
    }
}
