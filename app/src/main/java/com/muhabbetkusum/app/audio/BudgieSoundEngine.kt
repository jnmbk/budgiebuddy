package com.muhabbetkusum.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.muhabbetkusum.app.R
import kotlin.random.Random

enum class BudgieSoundType {
    CHIRP_CONTACT,
    WARBLE_HAPPY,
    PET_PURR,
    BEAK_GRIND,
    SEED_EAT,
    WATER_DRINK,
    WING_FLAP,
    SLEEPY_MURMUR,
    YAWN_SQUEAK
}

/**
 * Low-latency SoundPool engine playing our bioacoustic budgerigar sound bank
 * with subtle natural pitch variation so vocalizations never feel repetitive.
 */
class BudgieSoundEngine(context: Context) {

    private val soundPool: SoundPool
    private val contactIds = mutableListOf<Int>()
    private val warbleIds = mutableListOf<Int>()
    private val purrIds = mutableListOf<Int>()
    private var beakGrindId = 0
    private var seedEatId = 0
    private var waterDrinkId = 0
    private var wingFlapId = 0
    private var sleepyMurmurId = 0
    private var yawnSqueakId = 0

    private var lastPlayMs = 0L
    private val rng = Random.Default

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()

        contactIds += soundPool.load(context, R.raw.chirp_contact_1, 1)
        contactIds += soundPool.load(context, R.raw.chirp_contact_2, 1)
        contactIds += soundPool.load(context, R.raw.chirp_contact_3, 1)
        contactIds += soundPool.load(context, R.raw.chirp_contact_4, 1)

        warbleIds += soundPool.load(context, R.raw.warble_happy_1, 1)
        warbleIds += soundPool.load(context, R.raw.warble_happy_2, 1)

        purrIds += soundPool.load(context, R.raw.pet_purr_1, 1)
        purrIds += soundPool.load(context, R.raw.pet_purr_2, 1)

        beakGrindId = soundPool.load(context, R.raw.beak_grind, 1)
        seedEatId = soundPool.load(context, R.raw.seed_eat, 1)
        waterDrinkId = soundPool.load(context, R.raw.water_drink, 1)
        wingFlapId = soundPool.load(context, R.raw.wing_flap, 1)
        sleepyMurmurId = soundPool.load(context, R.raw.sleepy_murmur, 1)
        yawnSqueakId = soundPool.load(context, R.raw.yawn_squeak, 1)
    }

    fun play(
        type: BudgieSoundType,
        volume: Float = 0.85f,
        isNightQuiet: Boolean = false,
        minIntervalMs: Long = 220L
    ) {
        val now = System.currentTimeMillis()
        if (now - lastPlayMs < minIntervalMs) return
        if (volume <= 0.01f) return
        if (isNightQuiet && type != BudgieSoundType.SLEEPY_MURMUR && type != BudgieSoundType.BEAK_GRIND) {
            return
        }

        val soundId = when (type) {
            BudgieSoundType.CHIRP_CONTACT -> contactIds.randomOrNull(rng) ?: 0
            BudgieSoundType.WARBLE_HAPPY -> warbleIds.randomOrNull(rng) ?: 0
            BudgieSoundType.PET_PURR -> purrIds.randomOrNull(rng) ?: 0
            BudgieSoundType.BEAK_GRIND -> beakGrindId
            BudgieSoundType.SEED_EAT -> seedEatId
            BudgieSoundType.WATER_DRINK -> waterDrinkId
            BudgieSoundType.WING_FLAP -> wingFlapId
            BudgieSoundType.SLEEPY_MURMUR -> sleepyMurmurId
            BudgieSoundType.YAWN_SQUEAK -> yawnSqueakId
        }
        if (soundId == 0) return

        val effectiveVol = (if (isNightQuiet) volume * 0.25f else volume).coerceIn(0f, 1f)
        val pitchRate = when (type) {
            BudgieSoundType.BEAK_GRIND, BudgieSoundType.SEED_EAT, BudgieSoundType.WATER_DRINK ->
                0.96f + rng.nextFloat() * 0.08f
            else ->
                0.95f + rng.nextFloat() * 0.11f
        }
        soundPool.play(soundId, effectiveVol, effectiveVol, 1, 0, pitchRate)
        lastPlayMs = now
    }

    fun release() {
        soundPool.release()
    }
}
