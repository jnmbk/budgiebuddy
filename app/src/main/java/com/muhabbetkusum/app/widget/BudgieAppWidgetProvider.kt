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
import com.muhabbetkusum.app.model.BudgiePose
import com.muhabbetkusum.app.render.RealisticBudgieRenderer

/**
 * Android Home Screen Widget displaying the user's customized realistic budgerigar
 * with live sleep/nap/hunger/thirst visual state and 1-tap Öt, Sev, Yem, Su actions.
 */
class BudgieAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgetsInternal(context, appWidgetManager, appWidgetIds, highlightBehavior = null)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val repo = BudgieRepository.getInstance(context)
        val care = repo.refreshVitals()
        val isNight = BudgieSleepAndCareLogic.isNightSleepNow(care)

        val (behavior, sound) = when (action) {
            ACTION_CHIRP -> {
                if (isNight) BudgieBehavior.NIGHT_SLEEP to BudgieSoundType.SLEEPY_MURMUR
                else {
                    if (BudgieSleepAndCareLogic.isDayNapActive(care)) repo.wakeFromNap()
                    BudgieBehavior.HEAD_BOB to BudgieSoundType.CHIRP_CONTACT
                }
            }
            ACTION_PET -> {
                repo.petBird()
                if (isNight) BudgieBehavior.NIGHT_SLEEP to BudgieSoundType.BEAK_GRIND
                else BudgieBehavior.PETTING_BLISS to BudgieSoundType.PET_PURR
            }
            ACTION_FEED -> {
                repo.feedBird()
                BudgieBehavior.EAT_SEEDS to BudgieSoundType.SEED_EAT
            }
            ACTION_WATER -> {
                repo.waterBird()
                BudgieBehavior.DRINK_WATER to BudgieSoundType.WATER_DRINK
            }
            else -> return
        }

        // Play quick audio response asynchronously
        val engine = BudgieSoundEngine(context.applicationContext)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            engine.play(
                type = sound,
                volume = care.soundVolume,
                isNightQuiet = isNight && care.nightQuietMode,
                minIntervalMs = 0L
            )
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                engine.release()
            }, 2600L)
        }, 120L)

        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, BudgieAppWidgetProvider::class.java))
        updateWidgetsInternal(context, mgr, ids, highlightBehavior = behavior)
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
                updateWidgetsInternal(context, mgr, ids, highlightBehavior = null)
            }
        }

        private fun updateWidgetsInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            highlightBehavior: BudgieBehavior?
        ) {
            val repo = BudgieRepository.getInstance(context)
            val appearance = repo.appearance.value
            val care = repo.refreshVitals()
            val isNight = BudgieSleepAndCareLogic.isNightSleepNow(care)
            val isNap = BudgieSleepAndCareLogic.isDayNapActive(care)

            val (statusText, pose) = when {
                highlightBehavior == BudgieBehavior.EAT_SEEDS -> "Yem yiyor" to BudgiePose(
                    behavior = BudgieBehavior.EAT_SEEDS,
                    eatProgress = 1f,
                    beakOpen = 0.25f
                )
                highlightBehavior == BudgieBehavior.DRINK_WATER -> "Su içiyor" to BudgiePose(
                    behavior = BudgieBehavior.DRINK_WATER,
                    drinkProgress = 1f,
                    headTiltDeg = 14f
                )
                highlightBehavior == BudgieBehavior.PETTING_BLISS -> "Sevindi" to BudgiePose(
                    behavior = BudgieBehavior.PETTING_BLISS,
                    fluffAmount = 0.55f,
                    cheekFluff = 0.9f,
                    drowsiness = 0.96f,
                    pettingIntensity = 1f
                )
                highlightBehavior == BudgieBehavior.HEAD_BOB -> "Cik cik!" to BudgiePose(
                    behavior = BudgieBehavior.HEAD_BOB,
                    eyePinAmount = 0.85f,
                    beakOpen = 0.45f,
                    headTiltDeg = -8f
                )
                isNight -> "Uyuyor" to BudgiePose(
                    behavior = BudgieBehavior.NIGHT_SLEEP,
                    fluffAmount = 0.9f,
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

            val renderer = RealisticBudgieRenderer()
            val birdBitmap = renderer.renderSnapshotBitmap(
                width = 420,
                height = 460,
                appearance = appearance,
                pose = pose,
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

            for (id in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_budgie).apply {
                    setTextViewText(R.id.widget_name, care.name)
                    setTextViewText(R.id.widget_status, statusText)
                    setImageViewBitmap(R.id.widget_bird_image, birdBitmap)
                    setOnClickPendingIntent(R.id.widget_bird_image, openAppPi)
                    setOnClickPendingIntent(R.id.widget_btn_chirp, actionPi(ACTION_CHIRP, 3001))
                    setOnClickPendingIntent(R.id.widget_btn_pet, actionPi(ACTION_PET, 3002))
                    setOnClickPendingIntent(R.id.widget_btn_feed, actionPi(ACTION_FEED, 3003))
                    setOnClickPendingIntent(R.id.widget_btn_water, actionPi(ACTION_WATER, 3004))
                }
                appWidgetManager.updateAppWidget(id, views)
            }
        }
    }
}
