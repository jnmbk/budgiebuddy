package com.muhabbetkusum.app.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import com.muhabbetkusum.app.audio.BudgieSoundEngine
import com.muhabbetkusum.app.data.BudgieRepository
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.render.RealisticBudgieRenderer
import java.util.Calendar
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Interactive Android Live Wallpaper featuring the realistic budgerigar perched on a natural branch
 * with real-time time-of-day atmospheric sky lighting (dawn, day, sunset, starry night).
 * Responds directly to taps and finger strokes right on the phone's home screen!
 */
class BudgieWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = BudgieWallpaperEngine()

    private inner class BudgieWallpaperEngine : Engine() {

        private val repo = BudgieRepository.getInstance(applicationContext)
        private val soundEngine = BudgieSoundEngine(applicationContext)
        private val renderer = RealisticBudgieRenderer()
        private val behaviorEngine = BudgieBehaviorEngine { soundType ->
            val care = repo.careState.value
            val isNight = BudgieSleepAndCareLogic.isNightSleepNow(care)
            soundEngine.play(
                type = soundType,
                volume = care.soundVolume,
                isNightQuiet = isNight && care.nightQuietMode
            )
        }

        private val handler = Handler(Looper.getMainLooper())
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val birdBounds = RectF()
        private var visible = false
        private var lastFrameMs = SystemClock.uptimeMillis()

        private var touchDownX = 0f
        private var touchDownY = 0f
        private var lastX = 0f
        private var lastY = 0f
        private var movedDist = 0f

        private val drawRunnable = object : Runnable {
            override fun run() {
                if (!visible) return
                drawFrame()
                val care = repo.careState.value
                val delayMs = if (BudgieSleepAndCareLogic.isNightSleepNow(care)) 65L else 24L
                handler.postDelayed(this, delayMs)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                repo.refreshVitals()
                lastFrameMs = SystemClock.uptimeMillis()
                handler.post(drawRunnable)
            } else {
                handler.removeCallbacks(drawRunnable)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
            visible = false
            handler.removeCallbacks(drawRunnable)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawRunnable)
            soundEngine.release()
            super.onDestroy()
        }

        override fun onTouchEvent(event: MotionEvent) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touchDownX = event.x
                    touchDownY = event.y
                    lastX = event.x
                    lastY = event.y
                    movedDist = 0f
                }
                MotionEvent.ACTION_MOVE -> {
                    if (birdBounds.contains(event.x, event.y)) {
                        movedDist += hypot(event.x - lastX, event.y - lastY)
                        lastX = event.x
                        lastY = event.y
                        if (movedDist > 26f) {
                            behaviorEngine.onPetStroke(repo.careState.value)
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (birdBounds.contains(touchDownX, touchDownY)) {
                        if (movedDist > 26f) {
                            repo.petBird()
                        } else {
                            val care = repo.careState.value
                            val tappedNeed = (care.isHungry || care.isThirsty) &&
                                event.x < birdBounds.left + birdBounds.width() * 0.42f &&
                                event.y < birdBounds.top + birdBounds.height() * 0.38f
                            if (tappedNeed) {
                                if (care.isHungry) {
                                    repo.feedBird()
                                    behaviorEngine.triggerBehavior(BudgieBehavior.EAT_SEEDS, playSound = true)
                                } else {
                                    repo.waterBird()
                                    behaviorEngine.triggerBehavior(BudgieBehavior.DRINK_WATER, playSound = true)
                                }
                            } else {
                                val woke = behaviorEngine.onTap(care)
                                if (woke && BudgieSleepAndCareLogic.isDayNapActive(care)) {
                                    repo.wakeFromNap()
                                }
                            }
                        }
                    }
                }
            }
            super.onTouchEvent(event)
        }

        private fun drawFrame() {
            val holder = surfaceHolder ?: return
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    val now = SystemClock.uptimeMillis()
                    val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.01f, 0.08f)
                    lastFrameMs = now

                    val w = canvas.width.toFloat()
                    val h = canvas.height.toFloat()
                    val care = repo.careState.value
                    val pose = behaviorEngine.step(
                        dtSec = dt,
                        careState = care,
                        onRequestSpontaneousNap = { repo.startDayNap(15) }
                    )

                    drawTimeOfDayBackdrop(canvas, w, h, pose.timeSec, pose.isNightAmbiance)

                    // Position bird comfortably in lower-middle home screen area above dock
                    val birdW = minOf(w * 0.78f, h * 0.46f)
                    val birdH = birdW * 1.10f
                    val left = (w - birdW) * 0.5f
                    val top = h * 0.34f
                    birdBounds.set(left, top, left + birdW, top + birdH)

                    renderer.draw(
                        canvas = canvas,
                        bounds = birdBounds,
                        appearance = repo.appearance.value,
                        pose = pose,
                        drawPerch = true,
                        drawProps = true
                    )
                }
            } finally {
                if (canvas != null) {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }

        private fun drawTimeOfDayBackdrop(
            canvas: Canvas,
            w: Float,
            h: Float,
            timeSec: Float,
            isNight: Boolean
        ) {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val (topCol, midCol, botCol) = when {
                isNight || hour >= 21 || hour < 6 -> Triple(
                    0xFF0E1B33.toInt(),
                    0xFF1A2F52.toInt(),
                    0xFF263E57.toInt()
                )
                hour in 6..9 -> Triple(
                    0xFFCDE7F5.toInt(),
                    0xFFF8E8CE.toInt(),
                    0xFFDAEBD3.toInt()
                )
                hour in 17..20 -> Triple(
                    0xFF6B85B3.toInt(),
                    0xFFE5AE89.toInt(),
                    0xFFC2CEAD.toInt()
                )
                else -> Triple(
                    0xFFD7EFFB.toInt(),
                    0xFFECF7EC.toInt(),
                    0xFFD4E8D0.toInt()
                )
            }

            bgPaint.reset()
            bgPaint.isAntiAlias = true
            bgPaint.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(topCol, midCol, botCol),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, bgPaint)

            if (isNight || hour >= 21 || hour < 6) {
                // Soft twinkling stars & warm moon glow
                bgPaint.shader = null
                for (i in 0..24) {
                    val sx = ((i * 197 + 43) % 100) / 100f * w
                    val sy = ((i * 131 + 19) % 45) / 100f * h
                    val twinkle = 0.45f + 0.55f * sin(timeSec * 1.4f + i * 1.7f)
                    bgPaint.color = Color.argb((twinkle * 180).toInt().coerceIn(30, 210), 235, 242, 255)
                    canvas.drawCircle(sx, sy, 1.8f + (i % 3), bgPaint)
                }
                bgPaint.shader = RadialGradient(
                    w * 0.80f, h * 0.16f, w * 0.24f,
                    Color.argb(60, 232, 242, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(w * 0.80f, h * 0.16f, w * 0.24f, bgPaint)
            } else {
                // Soft natural sunlit foliage bokeh circles
                for (i in 0..7) {
                    val bx = ((i * 223 + 30) % 100) / 100f * w
                    val by = ((i * 149 + 20) % 75) / 100f * h
                    val br = w * (0.12f + (i % 3) * 0.06f)
                    bgPaint.shader = RadialGradient(
                        bx, by, br,
                        Color.argb(34, 255, 252, 230),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(bx, by, br, bgPaint)
                }
            }
        }
    }
}
