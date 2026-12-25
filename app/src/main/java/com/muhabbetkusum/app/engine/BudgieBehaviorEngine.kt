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
 * - Natural circadian night sleep (head tucked into back/wing feathers)
 * - Occasional spontaneous daytime naps
 * - All 15 researched behaviors (head bobbing + eye pinning, wing/leg stretch, fluff shudder + tail wag,
 *   preening, one-foot contentment, morning wing flaps, yawning, beak grinding, petting bliss, seed eating, water drinking)
 */
class BudgieBehaviorEngine(
    private val onSoundRequest: (BudgieSoundType) -> Unit = {}
) {
    private val rng = Random.Default

    var currentBehavior: BudgieBehavior = BudgieBehavior.IDLE
        private set

    private var totalTimeSec = 0f
    private var behaviorElapsedSec = 0f
    private var behaviorDurationSec = 4.5f

    // Natural randomized eye blinking
    private var blinkTimerSec = 2.4f
    private var blinkProgress = -1f

    // Continuous smooth petting state
    private var pettingHeat = 0f
    private var lastPetSoundSec = -10f

    // Smoothly interpolated visual parameters
    private var smoothFluff = 0f
    private var smoothCheekFluff = 0f
    private var smoothOneFoot = 0f
    private var smoothSleepTuck = 0f
    private var smoothDrowsy = 0f
    private var smoothPreen = 0f
    private var smoothEat = 0f
    private var smoothDrink = 0f

    // Idle curious look target
    private var curiousTiltTarget = 16f

    // Force-override sleep preview mode (for testing night sleep in app if desired)
    var forceNightPreview: Boolean = false

    fun triggerBehavior(behavior: BudgieBehavior, playSound: Boolean = true) {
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
            BudgieBehavior.YAWNING -> 1.7f
            BudgieBehavior.BEAK_GRINDING -> 2.6f
            BudgieBehavior.EAT_SEEDS -> 3.6f
            BudgieBehavior.DRINK_WATER -> 3.4f
            BudgieBehavior.DAY_NAP -> 12f
            BudgieBehavior.NIGHT_SLEEP -> 30f
        }
        if (behavior == BudgieBehavior.CURIOUS_TILT) {
            curiousTiltTarget = (if (rng.nextBoolean()) 1f else -1f) * (15f + rng.nextFloat() * 9f)
        }
        if (playSound) {
            when (behavior) {
                BudgieBehavior.HEAD_BOB -> {
                    onSoundRequest(if (rng.nextFloat() < 0.42f) BudgieSoundType.WARBLE_HAPPY else BudgieSoundType.CHIRP_CONTACT)
                }
                BudgieBehavior.WING_FLAP -> onSoundRequest(BudgieSoundType.WING_FLAP)
                BudgieBehavior.BEAK_GRINDING -> onSoundRequest(BudgieSoundType.BEAK_GRIND)
                BudgieBehavior.YAWNING -> onSoundRequest(BudgieSoundType.YAWN_SQUEAK)
                BudgieBehavior.EAT_SEEDS -> onSoundRequest(BudgieSoundType.SEED_EAT)
                BudgieBehavior.DRINK_WATER -> onSoundRequest(BudgieSoundType.WATER_DRINK)
                BudgieBehavior.PETTING_BLISS -> onSoundRequest(BudgieSoundType.PET_PURR)
                else -> Unit
            }
        }
    }

    /**
     * Handles a tap on the bird.
     */
    fun onTap(careState: BudgieCareState, nowMs: Long = System.currentTimeMillis()): Boolean {
        val isNight = forceNightPreview || BudgieSleepAndCareLogic.isNightSleepNow(careState, nowMs)
        if (isNight) {
            // Soft sleepy murmur without rudely waking the bird during night sleep
            onSoundRequest(BudgieSoundType.SLEEPY_MURMUR)
            smoothSleepTuck = 0.52f // brief sleepy peek before tucking back in!
            return false
        }
        if (currentBehavior == BudgieBehavior.DAY_NAP) {
            // Gently wake from daytime nap with a cute yawn or stretch!
            triggerBehavior(if (rng.nextBoolean()) BudgieBehavior.WING_STRETCH else BudgieBehavior.YAWNING, playSound = true)
            return true
        }
        // Enthusiastic budgie response: head-bob + chirp/warble or playful wing flap
        val roll = rng.nextFloat()
        when {
            roll < 0.65f -> triggerBehavior(BudgieBehavior.HEAD_BOB, playSound = true)
            roll < 0.85f -> {
                triggerBehavior(BudgieBehavior.CURIOUS_TILT, playSound = false)
                onSoundRequest(BudgieSoundType.CHIRP_CONTACT)
            }
            else -> {
                triggerBehavior(BudgieBehavior.FLUFF_SHUDDER, playSound = false)
                onSoundRequest(BudgieSoundType.CHIRP_CONTACT)
            }
        }
        return true
    }

    /**
     * Handles continuous finger stroking/petting across the bird.
     */
    fun onPetStroke(careState: BudgieCareState, nowMs: Long = System.currentTimeMillis()) {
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
            currentBehavior != BudgieBehavior.DRINK_WATER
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

    /**
     * Advances animation clock by [dtSec] and returns the next 60 FPS [BudgiePose].
     */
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

        val isNight = forceNightPreview || BudgieSleepAndCareLogic.isNightSleepNow(careState, nowMs)
        val isDayNap = BudgieSleepAndCareLogic.isDayNapActive(careState, nowMs)

        // Enforce circadian night sleep & active daytime nap
        if (isNight) {
            if (currentBehavior != BudgieBehavior.NIGHT_SLEEP &&
                currentBehavior != BudgieBehavior.EAT_SEEDS &&
                currentBehavior != BudgieBehavior.DRINK_WATER
            ) {
                currentBehavior = BudgieBehavior.NIGHT_SLEEP
                behaviorElapsedSec = 0f
                behaviorDurationSec = 60f
            }
        } else if (isDayNap) {
            if (currentBehavior != BudgieBehavior.DAY_NAP &&
                currentBehavior != BudgieBehavior.BEAK_GRINDING &&
                currentBehavior != BudgieBehavior.EAT_SEEDS &&
                currentBehavior != BudgieBehavior.DRINK_WATER
            ) {
                currentBehavior = BudgieBehavior.DAY_NAP
                behaviorElapsedSec = 0f
                behaviorDurationSec = 20f
            }
        } else if (currentBehavior == BudgieBehavior.NIGHT_SLEEP || currentBehavior == BudgieBehavior.DAY_NAP) {
            // Morning wake-up stretch!
            triggerBehavior(BudgieBehavior.WING_STRETCH, playSound = false)
            onSoundRequest(BudgieSoundType.CHIRP_CONTACT)
        }

        // Autonomous state transitions when current behavior completes
        if (behaviorElapsedSec >= behaviorDurationSec &&
            currentBehavior != BudgieBehavior.NIGHT_SLEEP &&
            currentBehavior != BudgieBehavior.DAY_NAP
        ) {
            if (currentBehavior == BudgieBehavior.PREENING) {
                // Real budgies almost always finish preening with a fluff-shudder & tail wag!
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

        // Natural randomized blinking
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

        // Compute target continuous pose variables
        var targetFluff = 0f
        var targetCheekFluff = pettingHeat
        var targetOneFoot = 0f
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

        when (currentBehavior) {
            BudgieBehavior.IDLE -> {
                // Subtle curious alert glance
                headTilt = sin(totalTimeSec * 0.85f) * 3.5f
            }
            BudgieBehavior.CURIOUS_TILT -> {
                val ease = sin(p * PI.toFloat())
                headTilt = curiousTiltTarget * ease
                headOffX = -4f * ease
                eyePin = 0.25f * ease
            }
            BudgieBehavior.HEAD_BOB -> {
                // Authentic rapid rhythmic budgerigar vertical head-bobbing + eye pinning!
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
                // Smooth rise, luxurious hold, smooth tuck!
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
                    p < 0.30f -> {
                        // Puff into a cute round feather ball
                        targetFluff = (p / 0.30f)
                    }
                    p < 0.68f -> {
                        // Brisk whole-body feather shake!
                        targetFluff = 1.0f
                        shudderX = sin(behaviorElapsedSec * 58f)
                        wingFlap = 0.14f * abs(sin(behaviorElapsedSec * 42f))
                    }
                    else -> {
                        // Snappy happy tail wag finish!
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
            BudgieBehavior.YAWNING -> {
                val env = sin(p * PI.toFloat())
                beakOpen = env * 0.96f
                headTilt = 9f * env
                headOffY = -5f * env
                targetDrowsy = 0.45f * env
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
                    // Dipping beak into water
                    val d = sin((cycle / 0.52f) * PI.toFloat())
                    headOffY = 16f * d * targetDrink
                    headOffX = -10f * d * targetDrink
                    beakOpen = 0.22f * d
                } else {
                    // Tilting head upward to swallow!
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

        // Smooth interpolation for silky 60 FPS transitions
        val lerp = (dt * 6.5f).coerceAtMost(1f)
        smoothFluff += (targetFluff - smoothFluff) * lerp
        smoothCheekFluff += (targetCheekFluff - smoothCheekFluff) * lerp
        smoothOneFoot += (targetOneFoot - smoothOneFoot) * (dt * 4.5f).coerceAtMost(1f)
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
            preenProgress = smoothPreen,
            eatProgress = smoothEat,
            drinkProgress = smoothDrink,
            sleepTuckAmount = smoothSleepTuck,
            pettingIntensity = pettingHeat,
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
            roll < 0.20f -> triggerBehavior(BudgieBehavior.CURIOUS_TILT, playSound = false)
            roll < 0.34f -> triggerBehavior(BudgieBehavior.PREENING, playSound = false)
            roll < 0.48f -> triggerBehavior(BudgieBehavior.ONE_FOOT_REST, playSound = false)
            roll < 0.60f -> triggerBehavior(BudgieBehavior.WING_STRETCH, playSound = false)
            roll < 0.72f -> triggerBehavior(BudgieBehavior.FLUFF_SHUDDER, playSound = false)
            roll < 0.80f -> triggerBehavior(BudgieBehavior.BEAK_GRINDING, playSound = true)
            roll < 0.87f -> triggerBehavior(BudgieBehavior.YAWNING, playSound = false)
            roll < 0.94f -> triggerBehavior(BudgieBehavior.HEAD_BOB, playSound = true)
            roll < 0.97f -> triggerBehavior(BudgieBehavior.WING_FLAP, playSound = true)
            else -> {
                if (careState.daytimeNapsEnabled && careState.energy < 0.80f) {
                    onRequestSpontaneousNap?.invoke()
                    triggerBehavior(BudgieBehavior.DAY_NAP, playSound = false)
                } else {
                    triggerBehavior(BudgieBehavior.CURIOUS_TILT, playSound = false)
                }
            }
        }
    }
}
