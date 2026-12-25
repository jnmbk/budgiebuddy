package com.muhabbetkusum.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.muhabbetkusum.app.MainActivity
import com.muhabbetkusum.app.R
import com.muhabbetkusum.app.audio.BudgieSoundEngine
import com.muhabbetkusum.app.data.BudgieRepository
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.model.BudgiePose
import com.muhabbetkusum.app.render.RealisticBudgieRenderer
import com.muhabbetkusum.app.widget.BudgieAppWidgetProvider
import kotlin.math.hypot

/**
 * Floating Home Screen Budgerigar Overlay Service.
 *
 * Interactions directly on the phone's home screen:
 * - Single tap: Chirp & head-bob (or wake gently from nap)
 * - Finger stroke/rub: Pet the bird (cheek fluff, blissful closed eyes, soft purr)
 * - Long-press & drag: Move the bird anywhere on the screen
 * - Double tap: Show/hide compact quick-care bar (Yem, Su, Şekerleme, Tip, Gizle)
 */
class BudgieOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var repo: BudgieRepository
    private lateinit var soundEngine: BudgieSoundEngine
    private val renderer = RealisticBudgieRenderer()
    private lateinit var behaviorEngine: BudgieBehaviorEngine

    private var rootContainer: LinearLayout? = null
    private var quickBar: LinearLayout? = null
    private var birdView: FloatingBudgieView? = null
    private var overlayWindowParams: WindowManager.LayoutParams? = null

    private val handler = Handler(Looper.getMainLooper())
    private var lastFrameMs = SystemClock.uptimeMillis()
    private var lastScaleApplied = -1f
    private var running = false

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            val nowUptime = SystemClock.uptimeMillis()
            val dt = ((nowUptime - lastFrameMs) / 1000f).coerceIn(0.01f, 0.08f)
            lastFrameMs = nowUptime

            val care = repo.careState.value
            if (care.overlaySizeScale != lastScaleApplied) {
                applyOverlaySize(care.overlaySizeScale)
                lastScaleApplied = care.overlaySizeScale
            }

            val pose = behaviorEngine.step(
                dtSec = dt,
                careState = care,
                onRequestSpontaneousNap = { repo.startDayNap(15) }
            )
            birdView?.updatePose(pose)

            // Adaptive refresh rate: smooth 45fps awake, battery-saving 12fps when deeply sleeping
            val delayMs = if (pose.sleepTuckAmount > 0.85f || pose.drowsiness > 0.9f) 80L else 22L
            handler.postDelayed(this, delayMs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        repo = BudgieRepository.getInstance(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        soundEngine = BudgieSoundEngine(this)
        behaviorEngine = BudgieBehaviorEngine { soundType ->
            val care = repo.careState.value
            val isNight = BudgieSleepAndCareLogic.isNightSleepNow(care)
            soundEngine.play(
                type = soundType,
                volume = care.soundVolume,
                isNightQuiet = isNight && care.nightQuietMode
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundNotification()
        if (rootContainer == null) {
            attachOverlayWindow()
        }
        repo.setOverlayActive(true)
        if (!running) {
            running = true
            lastFrameMs = SystemClock.uptimeMillis()
            handler.post(frameRunnable)
        }
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Ana Ekran Muhabbet Kuşu",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Yüzen muhabbet kuşunun ana ekranda canlı çalışmasını sağlar."
            }
            nm.createNotificationChannel(ch)
        }

        val openPi = PendingIntent.getActivity(
            this, 2001,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this, 2002,
            Intent(this, BudgieOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val birdName = repo.careState.value.name
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$birdName ana ekranınızda")
            .setContentText("Dokunun, okşayın veya çift dokunarak yem/su verin")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openPi)
            .addAction(0, "Gizle", stopPi)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun attachOverlayWindow() {
        val care = repo.careState.value
        val density = resources.displayMetrics.density
        val baseSizePx = (176 * density * care.overlaySizeScale).toInt()
        lastScaleApplied = care.overlaySizeScale

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val menuBar = buildQuickCareBar(density).apply {
            visibility = View.GONE
        }
        quickBar = menuBar

        val view = FloatingBudgieView(this)
        birdView = view

        container.addView(menuBar)
        container.addView(view, LinearLayout.LayoutParams(baseSizePx, (baseSizePx * 1.08f).toInt()))
        rootContainer = container

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = care.overlayX
            y = care.overlayY
        }
        overlayWindowParams = params
        windowManager.addView(container, params)
    }

    private fun applyOverlaySize(scale: Float) {
        val view = birdView ?: return
        val container = rootContainer ?: return
        val params = overlayWindowParams ?: return
        val density = resources.displayMetrics.density
        val px = (176 * density * scale).toInt()
        view.layoutParams = LinearLayout.LayoutParams(px, (px * 1.08f).toInt())
        runCatching { windowManager.updateViewLayout(container, params) }
    }

    private fun buildQuickCareBar(density: Float): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            val padH = (6 * density).toInt()
            val padV = (4 * density).toInt()
            setPadding(padH, padV, padH, padV)
            background = GradientDrawable().apply {
                setColor(0xEEFFFFFF.toInt())
                cornerRadius = 18 * density
                setStroke((1 * density).toInt(), 0x332E5A3C)
            }
            elevation = 6 * density
        }

        fun addChip(label: String, onClick: () -> Unit) {
            val tv = TextView(this).apply {
                text = label
                textSize = 11f
                setTextColor(0xFF1F3828.toInt())
                val pH = (8 * density).toInt()
                val pV = (4 * density).toInt()
                setPadding(pH, pV, pH, pV)
                setOnClickListener {
                    onClick()
                    quickBar?.visibility = View.GONE
                }
            }
            bar.addView(tv)
        }

        addChip("Yem") {
            repo.feedBird()
            behaviorEngine.triggerBehavior(BudgieBehavior.EAT_SEEDS, playSound = true)
            BudgieAppWidgetProvider.updateAllWidgets(this)
        }
        addChip("Su") {
            repo.waterBird()
            behaviorEngine.triggerBehavior(BudgieBehavior.DRINK_WATER, playSound = true)
            BudgieAppWidgetProvider.updateAllWidgets(this)
        }
        addChip("Uyut") {
            repo.startDayNap(15)
            behaviorEngine.triggerBehavior(BudgieBehavior.BEAK_GRINDING, playSound = true)
            BudgieAppWidgetProvider.updateAllWidgets(this)
        }
        addChip("Tip") {
            val i = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_TAB, 1)
            }
            startActivity(i)
        }
        addChip("X") {
            stopSelf()
        }
        return bar
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        rootContainer?.let { runCatching { windowManager.removeView(it) } }
        rootContainer = null
        birdView = null
        quickBar = null
        repo.setOverlayActive(false)
        soundEngine.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Custom transparent Canvas View supporting tap, double-tap, finger stroking (petting),
     * and long-press dragging directly on the Android home screen.
     */
    private inner class FloatingBudgieView(context: Context) : View(context) {
        private var currentPose: BudgiePose = BudgiePose()
        private val drawBounds = RectF()
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

        private var downRawX = 0f
        private var downRawY = 0f
        private var startParamX = 0
        private var startParamY = 0
        private var lastTouchX = 0f
        private var lastTouchY = 0f
        private var strokeDistance = 0f
        private var isDragging = false
        private var isPetting = false
        private var lastTapMs = 0L

        private val longPressRunnable = Runnable {
            if (!isPetting) {
                isDragging = true
                performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            }
        }

        fun updatePose(pose: BudgiePose) {
            currentPose = pose
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            drawBounds.set(0f, 0f, width.toFloat(), height.toFloat())
            renderer.draw(
                canvas = canvas,
                bounds = drawBounds,
                appearance = repo.appearance.value,
                pose = currentPose,
                drawPerch = true,
                drawProps = true
            )
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val params = overlayWindowParams ?: return false
            val container = rootContainer ?: return false

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastTouchX = event.x
                    lastTouchY = event.y
                    startParamX = params.x
                    startParamY = params.y
                    strokeDistance = 0f
                    isDragging = false
                    isPetting = false
                    handler.postDelayed(longPressRunnable, 340L)
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    val totalDx = event.rawX - downRawX
                    val totalDy = event.rawY - downRawY
                    if (isDragging) {
                        params.x = startParamX + totalDx.toInt()
                        params.y = startParamY + totalDy.toInt()
                        runCatching { windowManager.updateViewLayout(container, params) }
                        return true
                    }

                    val stepDist = hypot(event.x - lastTouchX, event.y - lastTouchY)
                    lastTouchX = event.x
                    lastTouchY = event.y
                    strokeDistance += stepDist

                    if (strokeDistance > touchSlop * 1.4f) {
                        handler.removeCallbacks(longPressRunnable)
                        isPetting = true
                        behaviorEngine.onPetStroke(repo.careState.value)
                    }
                    return true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    if (isDragging) {
                        repo.saveOverlayPosition(params.x, params.y)
                    } else if (isPetting) {
                        repo.petBird()
                        BudgieAppWidgetProvider.updateAllWidgets(context)
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        val now = SystemClock.uptimeMillis()
                        val care = repo.careState.value
                        // Check if user tapped the hungry/thirsty bubble in top-left quadrant
                        val tappedNeedBubble = (care.isHungry || care.isThirsty) &&
                            event.x < width * 0.42f && event.y < height * 0.38f

                        if (tappedNeedBubble) {
                            if (care.isHungry) {
                                repo.feedBird()
                                behaviorEngine.triggerBehavior(BudgieBehavior.EAT_SEEDS, playSound = true)
                            } else {
                                repo.waterBird()
                                behaviorEngine.triggerBehavior(BudgieBehavior.DRINK_WATER, playSound = true)
                            }
                            BudgieAppWidgetProvider.updateAllWidgets(context)
                        } else if (now - lastTapMs < 320L) {
                            // Double tap toggles compact quick-care bar
                            quickBar?.let { bar ->
                                bar.visibility = if (bar.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                            }
                            lastTapMs = 0L
                        } else {
                            lastTapMs = now
                            val woke = behaviorEngine.onTap(care)
                            if (woke && BudgieSleepAndCareLogic.isDayNapActive(care)) {
                                repo.wakeFromNap()
                            }
                        }
                    }
                    isDragging = false
                    isPetting = false
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    companion object {
        private const val CHANNEL_ID = "budgie_overlay_service"
        private const val NOTIF_ID = 4400
        const val ACTION_STOP = "com.muhabbetkusum.app.STOP_OVERLAY"

        fun start(context: Context) {
            val intent = Intent(context, BudgieOverlayService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BudgieOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
