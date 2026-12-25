package com.muhabbetkusum.app.wallpaper

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import com.muhabbetkusum.app.audio.BudgieSoundEngine
import com.muhabbetkusum.app.data.BudgieRepository
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.render3d.BudgieGL3DRenderer
import java.util.Calendar
import kotlin.math.hypot

/**
 * Real-time 3D OpenGL ES Live Wallpaper featuring the sculpted 3D budgerigar (and optional 2nd friend),
 * two 3D wooden branches for branch-to-branch hopping, dynamic time-of-day sky shader,
 * and direct touch-to-chirp / stroke-to-pet interaction on the Android home screen.
 */
class BudgieWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = BudgieGLWallpaperEngine()

    private inner class BudgieGLWallpaperEngine : Engine() {

        private val repo = BudgieRepository.getInstance(applicationContext)
        private val soundEngine = BudgieSoundEngine(applicationContext)
        private val behaviorEngine = BudgieBehaviorEngine(
            enableFiveTapFlyAway = false,
            onSoundRequest = { soundType ->
                val care = repo.careState.value
                val isNight = BudgieSleepAndCareLogic.isNightSleepNow(care)
                soundEngine.play(
                    type = soundType,
                    soundEnabled = care.soundEnabled,
                    isNightQuiet = isNight && care.nightQuietMode
                )
            }
        )
        private val companionEngine = BudgieBehaviorEngine(enableFiveTapFlyAway = false)

        private var renderThread: WallpaperGLThread? = null
        @Volatile private var visible = false
        private var surfaceW = 1080
        private var surfaceH = 2200

        private var lastX = 0f
        private var lastY = 0f
        private var movedDist = 0f

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            startThread(holder)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceW = width
            surfaceH = height
            renderThread?.requestResize(width, height)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                repo.refreshVitals()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            stopThread()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            stopThread()
            soundEngine.release()
            super.onDestroy()
        }

        override fun onTouchEvent(event: MotionEvent) {
            val inBirdZone = event.y in (surfaceH * 0.20f)..(surfaceH * 0.80f)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.x
                    lastY = event.y
                    movedDist = 0f
                }
                MotionEvent.ACTION_MOVE -> {
                    if (inBirdZone) {
                        movedDist += hypot(event.x - lastX, event.y - lastY)
                        lastX = event.x
                        lastY = event.y
                        if (movedDist > 26f) {
                            behaviorEngine.onPetStroke(repo.careState.value)
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (inBirdZone) {
                        if (movedDist > 26f) {
                            repo.petBird()
                        } else {
                            val care = repo.careState.value
                            val woke = behaviorEngine.onTap(care)
                            if (woke && BudgieSleepAndCareLogic.isDayNapActive(care)) {
                                repo.wakeFromNap()
                            }
                        }
                    }
                }
            }
            super.onTouchEvent(event)
        }

        private fun startThread(holder: SurfaceHolder) {
            stopThread()
            val t = WallpaperGLThread(holder)
            renderThread = t
            t.start()
        }

        private fun stopThread() {
            renderThread?.stopLoop()
            runCatching { renderThread?.join(500L) }
            renderThread = null
        }

        private inner class WallpaperGLThread(
            private val holder: SurfaceHolder
        ) : Thread("BudgieWallpaperGL") {

            @Volatile private var running = true
            @Volatile private var reqW = surfaceW
            @Volatile private var reqH = surfaceH
            @Volatile private var sizeDirty = true

            fun requestResize(w: Int, h: Int) {
                reqW = w
                reqH = h
                sizeDirty = true
            }

            fun stopLoop() {
                running = false
                interrupt()
            }

            override fun run() {
                var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
                var context: EGLContext = EGL14.EGL_NO_CONTEXT
                var surface: EGLSurface = EGL14.EGL_NO_SURFACE
                val renderer = BudgieGL3DRenderer()

                try {
                    display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                    val ver = IntArray(2)
                    if (!EGL14.eglInitialize(display, ver, 0, ver, 1)) return

                    val config = chooseConfig(display) ?: return
                    val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
                    context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
                    if (context == EGL14.EGL_NO_CONTEXT) return

                    surface = EGL14.eglCreateWindowSurface(display, config, holder.surface, intArrayOf(EGL14.EGL_NONE), 0)
                    if (surface == EGL14.EGL_NO_SURFACE) return

                    if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return

                    renderer.initGL(applicationContext)
                    var lastMs = SystemClock.uptimeMillis()

                    while (running) {
                        if (!visible) {
                            try {
                                sleep(120L)
                            } catch (_: InterruptedException) {
                                break
                            }
                            lastMs = SystemClock.uptimeMillis()
                            continue
                        }

                        val nowMs = SystemClock.uptimeMillis()
                        val dt = ((nowMs - lastMs) / 1000f).coerceIn(0.01f, 0.08f)
                        lastMs = nowMs

                        if (sizeDirty) {
                            sizeDirty = false
                            renderer.resize(reqW, reqH)
                        }

                        val care = repo.careState.value
                        val pose = behaviorEngine.step(
                            dtSec = dt,
                            careState = care,
                            onRequestSpontaneousNap = { repo.startDayNap(15) }
                        )
                        val compApp = if (care.companionEnabled) repo.companionAppearance.value else null
                        val compPose = if (compApp != null) companionEngine.step(dtSec = dt, careState = care) else null

                        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                        renderer.renderFrame(
                            appearance = repo.appearance.value,
                            pose = pose,
                            companionAppearance = compApp,
                            companionPose = compPose,
                            drawPerch = true,
                            drawProps = true,
                            drawSkyBackdrop = true,
                            skyHour = hour,
                            verticalOffset = -0.10f
                        )
                        EGL14.eglSwapBuffers(display, surface)

                        val targetMs = if (pose.sleepTuckAmount > 0.85f) 70L else 22L
                        val spent = SystemClock.uptimeMillis() - nowMs
                        try {
                            sleep((targetMs - spent).coerceAtLeast(4L))
                        } catch (_: InterruptedException) {
                            break
                        }
                    }
                } catch (_: Throwable) {
                    // Clean shutdown on surface teardown
                } finally {
                    runCatching { renderer.release() }
                    if (display != EGL14.EGL_NO_DISPLAY) {
                        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                        if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                        EGL14.eglTerminate(display)
                    }
                }
            }

            private fun chooseConfig(display: EGLDisplay): EGLConfig? {
                val msaa = intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 16,
                    EGL14.EGL_SAMPLE_BUFFERS, 1,
                    EGL14.EGL_SAMPLES, 4,
                    EGL14.EGL_NONE
                )
                val plain = intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 16,
                    EGL14.EGL_NONE
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val n = IntArray(1)
                if (EGL14.eglChooseConfig(display, msaa, 0, configs, 0, 1, n, 0) && n[0] > 0) return configs[0]
                if (EGL14.eglChooseConfig(display, plain, 0, configs, 0, 1, n, 0) && n[0] > 0) return configs[0]
                return null
            }
        }
    }
}
