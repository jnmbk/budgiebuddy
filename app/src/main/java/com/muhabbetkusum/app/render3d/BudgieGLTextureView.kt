package com.muhabbetkusum.app.render3d

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.SystemClock
import android.view.TextureView
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgiePose

/**
 * Transparent OpenGL ES 2.0 TextureView with a dedicated EGL 1.4 background render thread.
 *
 * Unlike GLSurfaceView (which punches an opaque black hole in WindowManager overlays and Compose),
 * TextureView with isOpaque = false composites true 3D OpenGL ES geometry with crystal-clear
 * transparency over Compose cards AND over Android's Home Screen WindowManager overlay!
 */
class BudgieGLTextureView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {

    @Volatile
    var stateProvider: (() -> RenderSnapshot)? = null

    data class RenderSnapshot(
        val appearance: BudgieAppearance,
        val pose: BudgiePose,
        val companionAppearance: BudgieAppearance? = null,
        val companionPose: BudgiePose? = null,
        val drawPerch: Boolean = true,
        val drawProps: Boolean = true,
        val lowPowerFps: Boolean = false
    )

    private var renderThread: GLRenderThread? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        stopRenderThread()
        val thread = GLRenderThread(surface, width, height)
        renderThread = thread
        thread.start()
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.requestResize(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        stopRenderThread()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    fun stopRenderThread() {
        renderThread?.stopRendering()
        runCatching { renderThread?.join(500L) }
        renderThread = null
    }

    private inner class GLRenderThread(
        private val surfaceTexture: SurfaceTexture,
        initialW: Int,
        initialH: Int
    ) : Thread("BudgieGL3DThread") {

        @Volatile
        private var running = true

        @Volatile
        private var pendingWidth = initialW

        @Volatile
        private var pendingHeight = initialH

        @Volatile
        private var sizeDirty = true

        fun requestResize(w: Int, h: Int) {
            pendingWidth = w
            pendingHeight = h
            sizeDirty = true
        }

        fun stopRendering() {
            running = false
            interrupt()
        }

        override fun run() {
            var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
            var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
            var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
            val renderer = BudgieGL3DRenderer()

            try {
                eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                val version = IntArray(2)
                if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return

                val config = chooseEglConfig(eglDisplay) ?: return
                val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
                eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
                if (eglContext == EGL14.EGL_NO_CONTEXT) return

                val surfAttribs = intArrayOf(EGL14.EGL_NONE)
                eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surfaceTexture, surfAttribs, 0)
                if (eglSurface == EGL14.EGL_NO_SURFACE) return

                if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return

                renderer.initGL(context.applicationContext)

                while (running) {
                    val frameStart = SystemClock.uptimeMillis()
                    if (sizeDirty) {
                        sizeDirty = false
                        renderer.resize(pendingWidth, pendingHeight)
                    }

                    val snap = stateProvider?.invoke()
                    if (snap != null) {
                        renderer.renderFrame(
                            appearance = snap.appearance,
                            pose = snap.pose,
                            companionAppearance = snap.companionAppearance,
                            companionPose = snap.companionPose,
                            drawPerch = snap.drawPerch,
                            drawProps = snap.drawProps
                        )
                        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                    }

                    val targetMs = if (snap?.lowPowerFps == true) 75L else 20L
                    val spent = SystemClock.uptimeMillis() - frameStart
                    val sleepMs = (targetMs - spent).coerceAtLeast(4L)
                    try {
                        sleep(sleepMs)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            } catch (_: Throwable) {
                // Gracefully exit render loop if surface is torn down
            } finally {
                runCatching { renderer.release() }
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                    EGL14.eglTerminate(eglDisplay)
                }
            }
        }

        private fun chooseEglConfig(display: EGLDisplay): EGLConfig? {
            // Try 4x MSAA transparent RGBA8888 + Depth16 first, fallback to non-MSAA
            val msaaAttribs = intArrayOf(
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
            val fallbackAttribs = intArrayOf(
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
            val num = IntArray(1)
            if (EGL14.eglChooseConfig(display, msaaAttribs, 0, configs, 0, 1, num, 0) && num[0] > 0) {
                return configs[0]
            }
            if (EGL14.eglChooseConfig(display, fallbackAttribs, 0, configs, 0, 1, num, 0) && num[0] > 0) {
                return configs[0]
            }
            return null
        }
    }
}
