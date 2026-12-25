package com.muhabbetkusum.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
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
 * Audio engine routed strictly to Android's MEDIA volume stream (USAGE_MEDIA / STREAM_MUSIC)
 * so hardware volume buttons and phone media settings control the bird's loudness naturally.
 * Applies gentle gain headroom so chirps sound warm, realistic, and never harsh or overly loud.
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
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
        volume: Float = 0.55f,
        isNightQuiet: Boolean = false,
        minIntervalMs: Long = 240L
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

        // Gentle master headroom (0.42f) + perceptual curve so sounds follow phone Media volume softly
        val typeScale = when (type) {
            BudgieSoundType.CHIRP_CONTACT -> 0.36f
            BudgieSoundType.WARBLE_HAPPY -> 0.34f
            BudgieSoundType.PET_PURR -> 0.32f
            BudgieSoundType.BEAK_GRIND -> 0.30f
            BudgieSoundType.SLEEPY_MURMUR -> 0.22f
            BudgieSoundType.YAWN_SQUEAK -> 0.26f
            else -> 0.36f
        }
        val curvedVol = volume.coerceIn(0f, 1f).let { it * it * 0.4f + it * 0.6f }
        val effectiveVol = (curvedVol * typeScale * (if (isNightQuiet) 0.28f else 1f)).coerceIn(0f, 0.55f)

        val pitchRate = when (type) {
            BudgieSoundType.BEAK_GRIND, BudgieSoundType.SEED_EAT, BudgieSoundType.WATER_DRINK ->
                0.96f + rng.nextFloat() * 0.08f
            else ->
                0.95f + rng.nextFloat() * 0.10f
        }
        soundPool.play(soundId, effectiveVol, effectiveVol, 1, 0, pitchRate)
        lastPlayMs = now
    }

    fun release() {
        soundPool.release()
    }

    companion object {
        /**
         * Reliable one-shot media-stream playback for short-lived contexts like AppWidget BroadcastReceivers
         * where SoundPool async preloading may not finish in time.
         */
        fun playOneShotOnMediaStream(
            context: Context,
            type: BudgieSoundType,
            volume: Float,
            isNightQuiet: Boolean
        ) {
            if (volume <= 0.01f) return
            if (isNightQuiet && type != BudgieSoundType.SLEEPY_MURMUR && type != BudgieSoundType.BEAK_GRIND) {
                return
            }

            val resId = when (type) {
                BudgieSoundType.CHIRP_CONTACT -> listOf(
                    R.raw.chirp_contact_1,
                    R.raw.chirp_contact_2,
                    R.raw.chirp_contact_3,
                    R.raw.chirp_contact_4
                ).random()
                BudgieSoundType.WARBLE_HAPPY -> listOf(R.raw.warble_happy_1, R.raw.warble_happy_2).random()
                BudgieSoundType.PET_PURR -> listOf(R.raw.pet_purr_1, R.raw.pet_purr_2).random()
                BudgieSoundType.BEAK_GRIND -> R.raw.beak_grind
                BudgieSoundType.SEED_EAT -> R.raw.seed_eat
                BudgieSoundType.WATER_DRINK -> R.raw.water_drink
                BudgieSoundType.WING_FLAP -> R.raw.wing_flap
                BudgieSoundType.SLEEPY_MURMUR -> R.raw.sleepy_murmur
                BudgieSoundType.YAWN_SQUEAK -> R.raw.yawn_squeak
            }

            val curvedVol = volume.coerceIn(0f, 1f).let { it * it * 0.4f + it * 0.6f }
            val effectiveVol = (curvedVol * 0.36f * (if (isNightQuiet) 0.28f else 1f)).coerceIn(0f, 0.50f)

            runCatching {
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val afd = context.resources.openRawResourceFd(resId)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                mp.setVolume(effectiveVol, effectiveVol)
                mp.setOnCompletionListener { player ->
                    runCatching { player.release() }
                }
                mp.setOnErrorListener { player, _, _ ->
                    runCatching { player.release() }
                    true
                }
                mp.prepare()
                mp.start()
            }
        }
    }
}
