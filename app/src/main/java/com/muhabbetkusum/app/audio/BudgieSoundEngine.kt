package com.muhabbetkusum.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import com.muhabbetkusum.app.R
import java.util.concurrent.CopyOnWriteArrayList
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
 * Audio engine powered directly by MediaPlayer on Android's MEDIA stream (USAGE_MEDIA / STREAM_MUSIC).
 *
 * Avoids Android's SoundPool stream-volume desync bug:
 * - Strictly checks AudioManager.STREAM_MUSIC (if phone Media volume is 0 or muted, stays 100% silent).
 * - Scales naturally with the phone's hardware Media volume keys and settings — no separate volume bar.
 */
class BudgieSoundEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val activePlayers = CopyOnWriteArrayList<MediaPlayer>()
    private var lastPlayMs = 0L
    private val rng = Random.Default

    fun play(
        type: BudgieSoundType,
        soundEnabled: Boolean = true,
        isNightQuiet: Boolean = false,
        minIntervalMs: Long = 260L
    ) {
        if (!soundEnabled) return
        val now = System.currentTimeMillis()
        if (now - lastPlayMs < minIntervalMs) return
        if (isNightQuiet && type != BudgieSoundType.SLEEPY_MURMUR && type != BudgieSoundType.BEAK_GRIND) {
            return
        }

        // Respect phone Media volume strictly: if Media is muted or 0, stay completely silent
        val mediaVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (mediaVol <= 0 || audioManager.isStreamMute(AudioManager.STREAM_MUSIC)) {
            return
        }

        val resId = pickRawResId(type, rng)
        val gain = typeBaseGain(type) * (if (isNightQuiet) 0.30f else 1.0f)
        val pitchRate = when (type) {
            BudgieSoundType.BEAK_GRIND, BudgieSoundType.SEED_EAT, BudgieSoundType.WATER_DRINK ->
                0.96f + rng.nextFloat() * 0.08f
            else ->
                0.96f + rng.nextFloat() * 0.09f
        }

        // Keep at most 2 concurrent chirps so rapid taps stay clean
        while (activePlayers.size >= 2) {
            val oldest = activePlayers.removeAt(0)
            runCatching {
                if (oldest.isPlaying) oldest.stop()
                oldest.release()
            }
        }

        playInternal(appContext, resId, gain, pitchRate, activePlayers)
        lastPlayMs = now
    }

    fun release() {
        for (mp in activePlayers) {
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        activePlayers.clear()
    }

    companion object {
        private val mediaAttributes: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        private fun pickRawResId(type: BudgieSoundType, rng: Random = Random.Default): Int {
            return when (type) {
                BudgieSoundType.CHIRP_CONTACT -> listOf(
                    R.raw.chirp_contact_1,
                    R.raw.chirp_contact_2,
                    R.raw.chirp_contact_3,
                    R.raw.chirp_contact_4
                ).random(rng)
                BudgieSoundType.WARBLE_HAPPY -> listOf(R.raw.warble_happy_1, R.raw.warble_happy_2).random(rng)
                BudgieSoundType.PET_PURR -> listOf(R.raw.pet_purr_1, R.raw.pet_purr_2).random(rng)
                BudgieSoundType.BEAK_GRIND -> R.raw.beak_grind
                BudgieSoundType.SEED_EAT -> R.raw.seed_eat
                BudgieSoundType.WATER_DRINK -> R.raw.water_drink
                BudgieSoundType.WING_FLAP -> R.raw.wing_flap
                BudgieSoundType.SLEEPY_MURMUR -> R.raw.sleepy_murmur
                BudgieSoundType.YAWN_SQUEAK -> R.raw.yawn_squeak
            }
        }

        private fun typeBaseGain(type: BudgieSoundType): Float {
            // Balanced natural gain; phone's STREAM_MUSIC volume controls overall loudness directly
            return when (type) {
                BudgieSoundType.CHIRP_CONTACT -> 0.55f
                BudgieSoundType.WARBLE_HAPPY -> 0.50f
                BudgieSoundType.PET_PURR -> 0.48f
                BudgieSoundType.BEAK_GRIND -> 0.45f
                BudgieSoundType.SLEEPY_MURMUR -> 0.34f
                BudgieSoundType.YAWN_SQUEAK -> 0.40f
                else -> 0.52f
            }
        }

        private fun playInternal(
            context: Context,
            resId: Int,
            gain: Float,
            pitchRate: Float,
            tracker: MutableList<MediaPlayer>?
        ) {
            runCatching {
                val mp = MediaPlayer()
                mp.setAudioAttributes(mediaAttributes)
                val afd = context.resources.openRawResourceFd(resId)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                val clampedGain = gain.coerceIn(0f, 0.85f)
                mp.setVolume(clampedGain, clampedGain)
                mp.setOnCompletionListener { player ->
                    tracker?.remove(player)
                    runCatching { player.release() }
                }
                mp.setOnErrorListener { player, _, _ ->
                    tracker?.remove(player)
                    runCatching { player.release() }
                    true
                }
                mp.prepare()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    runCatching {
                        mp.playbackParams = mp.playbackParams.setPitch(pitchRate)
                    }
                }
                tracker?.add(mp)
                mp.start()
            }
        }

        fun playOneShotOnMediaStream(
            context: Context,
            type: BudgieSoundType,
            soundEnabled: Boolean,
            isNightQuiet: Boolean
        ) {
            if (!soundEnabled) return
            if (isNightQuiet && type != BudgieSoundType.SLEEPY_MURMUR && type != BudgieSoundType.BEAK_GRIND) {
                return
            }
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val mediaVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (mediaVol <= 0 || am.isStreamMute(AudioManager.STREAM_MUSIC)) {
                return
            }
            val resId = pickRawResId(type)
            val gain = typeBaseGain(type) * (if (isNightQuiet) 0.30f else 1.0f)
            playInternal(context.applicationContext, resId, gain, 1.0f, null)
        }
    }
}
