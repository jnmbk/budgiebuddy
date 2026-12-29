package com.muhabbetkusum.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.muhabbetkusum.app.MainActivity
import com.muhabbetkusum.app.R
import com.muhabbetkusum.app.audio.BudgieSoundEngine
import com.muhabbetkusum.app.audio.BudgieSoundType
import com.muhabbetkusum.app.data.BudgieRepository
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.model.BudgiePose
import com.muhabbetkusum.app.render3d.BudgieGLOffscreenRenderer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Interactive 3D Home Screen Widget displaying the real-time 3D OpenGL ES budgerigar
 * (plus optional 2nd companion friend), supporting transparent background option,
 * 6-frame tap animation bursts, and strict Android Media volume audio.
 */
class BudgieAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgetsToIdle(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in setOf(ACTION_CHIRP, ACTION_PET, ACTION_FEED, ACTION_WATER)) return

        val appCtx = context.applicationContext
        val pendingResult = goAsync()

        Thread {
            try {
                val repo = BudgieRepository.getInstance(appCtx)
                val care = repo.refreshVitals()
                val isNight = BudgieSleepAndCareLogic.isNightSleepNow(care)

                val (behavior, sound, statusLabel) = when (action) {
                    ACTION_CHIRP -> {
                        if (isNight) {
                            Triple(BudgieBehavior.NIGHT_SLEEP, BudgieSoundType.SLEEPY_MURMUR, "Uykulu...")
                        } else {
                            if (BudgieSleepAndCareLogic.isDayNapActive(care)) repo.wakeFromNap()
                            Triple(BudgieBehavior.HEAD_BOB, BudgieSoundType.CHIRP_CONTACT, "Cik cik!")
                        }
                    }
                    ACTION_PET -> {
                        repo.petBird()
                        if (isNight) {
                            Triple(BudgieBehavior.NIGHT_SLEEP, BudgieSoundType.BEAK_GRIND, "Huzurlu")
                        } else {
                            Triple(BudgieBehavior.PETTING_BLISS, BudgieSoundType.PET_PURR, "Sevindi")
                        }
                    }
                    ACTION_FEED -> {
                        repo.feedBird()
                        Triple(BudgieBehavior.EAT_SEEDS, BudgieSoundType.SEED_EAT, "Yem yiyor")
                    }
                    ACTION_WATER -> {
                        repo.waterBird()
                        Triple(BudgieBehavior.DRINK_WATER, BudgieSoundType.WATER_DRINK, "Su içiyor")
                    }
                    else -> return@Thread
                }

                BudgieSoundEngine.playOneShotOnMediaStream(
                    context = appCtx,
                    type = sound,
                    soundEnabled = care.soundEnabled,
                    isNightQuiet = isNight && care.nightQuietMode
                )

                val mgr = AppWidgetManager.getInstance(appCtx)
                val ids = mgr.getAppWidgetIds(ComponentName(appCtx, BudgieAppWidgetProvider::class.java))
                if (ids.isEmpty()) return@Thread

                val updatedCare = repo.careState.value
                val frames = buildInteractionFrames(behavior, isNight, updatedCare.companionEnabled)

                for ((primaryPose, compPose) in frames) {
                    renderAndPushWidgets(appCtx, mgr, ids, updatedCare, statusLabel, primaryPose, compPose)
                    Thread.sleep(270L)
                }

                updateWidgetsToIdle(appCtx, mgr, ids)
            } catch (_: Throwable) {
                // Keep widget resilient
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    private fun buildInteractionFrames(
        behavior: BudgieBehavior,
        isNight: Boolean,
        companionEnabled: Boolean
    ): List<Pair<BudgiePose, BudgiePose?>> {
        val isTurnCare = companionEnabled && (behavior == BudgieBehavior.EAT_SEEDS || behavior == BudgieBehavior.DRINK_WATER)
        return (0..5).map { idx ->
            val p = idx / 5f
            val t = idx * 0.32f
            fun makePose(b: BudgieBehavior, stepIdx: Int): BudgiePose = when (b) {
                BudgieBehavior.HEAD_BOB -> BudgiePose(
                    behavior = BudgieBehavior.HEAD_BOB,
                    timeSec = t,
                    headOffsetY = sin(stepIdx * 2.1f) * 10f,
                    headTiltDeg = sin(stepIdx * 1.8f) * 11f,
                    beakOpen = if (stepIdx % 2 == 0) 0.52f else 0.14f,
                    eyePinAmount = if (stepIdx % 2 == 0) 0.9f else 0.45f,
                    tailWagDeg = sin(stepIdx * 2.0f) * 8f
                )
                BudgieBehavior.PETTING_BLISS -> BudgiePose(
                    behavior = BudgieBehavior.PETTING_BLISS,
                    timeSec = t,
                    fluffAmount = 0.55f + 0.15f * sin(p * PI.toFloat()),
                    cheekFluff = 0.92f,
                    drowsiness = 0.96f,
                    headTiltDeg = -9f + sin(stepIdx * 1.5f) * 4f,
                    headOffsetY = 5f,
                    pettingIntensity = 1f
                )
                BudgieBehavior.EAT_SEEDS -> BudgiePose(
                    behavior = BudgieBehavior.EAT_SEEDS,
                    timeSec = t,
                    eatProgress = 1f,
                    beakOpen = if (stepIdx % 2 == 0) 0.35f else 0.08f,
                    headOffsetX = -9f,
                    headOffsetY = 10f + abs(sin(stepIdx * 2.2f)) * 8f
                )
                BudgieBehavior.DRINK_WATER -> {
                    val swallowing = (stepIdx % 3) == 2
                    BudgiePose(
                        behavior = BudgieBehavior.DRINK_WATER,
                        timeSec = if (swallowing) 0.65f else 0.22f,
                        drinkProgress = 1f,
                        headTiltDeg = if (swallowing) 20f else -4f,
                        headOffsetY = if (swallowing) -6f else 14f,
                        headOffsetX = if (swallowing) 0f else -9f,
                        beakOpen = 0.22f
                    )
                }
                else -> BudgiePose(
                    behavior = BudgieBehavior.NIGHT_SLEEP,
                    timeSec = t,
                    fluffAmount = 0.9f,
                    oneFootTuck = 1f,
                    drowsiness = 1f,
                    sleepTuckAmount = if (stepIdx in 1..3) 0.45f else 1f,
                    isNightAmbiance = isNight
                )
            }

            if (isTurnCare) {
                if (idx < 3) {
                    // Bird 1 eats/drinks first while Bird 2 watches curiously!
                    makePose(behavior, idx) to BudgiePose(
                        behavior = BudgieBehavior.CURIOUS_TILT,
                        timeSec = t,
                        headTiltDeg = 12f
                    )
                } else {
                    // Bird 2 takes its turn eating/drinking right after Bird 1!
                    BudgiePose(
                        behavior = BudgieBehavior.IDLE,
                        timeSec = t,
                        headTiltDeg = -8f
                    ) to makePose(behavior, idx - 3)
                }
            } else {
                val primary = makePose(behavior, idx)
                val comp = if (companionEnabled) primary.copy(headTiltDeg = -primary.headTiltDeg * 0.6f) else null
                primary to comp
            }
        }
    }

    companion object {
        const val ACTION_CHIRP = "com.muhabbetkusum.app.WIDGET_CHIRP"
        const val ACTION_FEED = "com.muhabbetkusum.app.WIDGET_FEED"
        const val ACTION_WATER = "com.muhabbetkusum.app.WIDGET_WATER"
        const val ACTION_PET = "com.muhabbetkusum.app.WIDGET_PET"

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, BudgieAppWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateWidgetsToIdle(context, mgr, ids)
            }
        }

        private fun updateWidgetsToIdle(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val repo = BudgieRepository.getInstance(context)
            val care = repo.refreshVitals()
            val isNight = BudgieSleepAndCareLogic.isNightSleepNow(care)
            val isNap = BudgieSleepAndCareLogic.isDayNapActive(care)

            val (statusText, pose) = when {
                isNight -> "Uyuyor" to BudgiePose(
                    behavior = BudgieBehavior.NIGHT_SLEEP,
                    fluffAmount = 0.92f,
                    oneFootTuck = 1f,
                    drowsiness = 1f,
                    sleepTuckAmount = 1f,
                    isNightAmbiance = true
                )
                isNap -> "Şekerleme" to BudgiePose(
                    behavior = BudgieBehavior.DAY_NAP,
                    fluffAmount = 0.78f,
                    oneFootTuck = 1f,
                    drowsiness = 1f
                )
                care.isHungry -> "Acıktı" to BudgiePose(
                    behavior = BudgieBehavior.CURIOUS_TILT,
                    headTiltDeg = 14f,
                    showHungryHint = true
                )
                care.isThirsty -> "Susadı" to BudgiePose(
                    behavior = BudgieBehavior.CURIOUS_TILT,
                    headTiltDeg = -14f,
                    showThirstyHint = true
                )
                else -> "Neşeli" to BudgiePose(
                    behavior = BudgieBehavior.IDLE,
                    headTiltDeg = 6f
                )
            }

            renderAndPushWidgets(context, appWidgetManager, appWidgetIds, care, statusText, pose, null)
        }

        private fun renderAndPushWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            care: BudgieCareState,
            statusText: String,
            pose: BudgiePose,
            companionPoseOverride: BudgiePose?
        ) {
            val repo = BudgieRepository.getInstance(context)
            val appearance = repo.appearance.value
            val compApp = if (care.companionEnabled) repo.companionAppearance.value else null
            val compPose = if (compApp != null) {
                companionPoseOverride ?: pose.copy(headTiltDeg = -pose.headTiltDeg * 0.6f)
            } else null

            val birdBitmap = BudgieGLOffscreenRenderer.renderSnapshotBitmap(
                context = context,
                width = 420,
                height = 460,
                appearance = appearance,
                pose = pose,
                companionAppearance = compApp,
                companionPose = compPose,
                drawPerch = true,
                drawProps = true
            )

            val openAppPi = PendingIntent.getActivity(
                context, 3000,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            fun actionPi(action: String, reqCode: Int): PendingIntent {
                val i = Intent(context, BudgieAppWidgetProvider::class.java).apply {
                    this.action = action
                }
                return PendingIntent.getBroadcast(
                    context, reqCode, i,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            val chirpPi = actionPi(ACTION_CHIRP, 3001)
            val petPi = actionPi(ACTION_PET, 3002)
            val feedPi = actionPi(ACTION_FEED, 3003)
            val waterPi = actionPi(ACTION_WATER, 3004)

            val bgRes = if (care.widgetTransparentBg) android.R.color.transparent else R.drawable.widget_bg

            for (id in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_budgie).apply {
                    setInt(R.id.widget_root, "setBackgroundResource", bgRes)
                    setTextViewText(R.id.widget_name, care.displayNames())
                    setTextViewText(R.id.widget_status, statusText)
                    setImageViewBitmap(R.id.widget_bird_image, birdBitmap)
                    setOnClickPendingIntent(R.id.widget_name, openAppPi)
                    setOnClickPendingIntent(R.id.widget_status, openAppPi)
                    setOnClickPendingIntent(R.id.widget_bird_image, chirpPi)
                    setOnClickPendingIntent(R.id.widget_btn_chirp, chirpPi)
                    setOnClickPendingIntent(R.id.widget_btn_pet, petPi)
                    setOnClickPendingIntent(R.id.widget_btn_feed, feedPi)
                    setOnClickPendingIntent(R.id.widget_btn_water, waterPi)
                }
                appWidgetManager.updateAppWidget(id, views)
            }
        }
    }
}
