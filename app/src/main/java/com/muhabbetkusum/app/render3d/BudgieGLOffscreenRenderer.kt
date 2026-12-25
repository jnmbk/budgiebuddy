package com.muhabbetkusum.app.render3d

import android.content.Context
import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgiePose
import com.muhabbetkusum.app.render.RealisticBudgieRenderer
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Offscreen EGL 1.4 Pbuffer renderer that captures our exact real-time 3D OpenGL ES budgerigar
 * into a crisp transparent Bitmap for the Android Home Screen Widget.
 * Automatically falls back to RealisticBudgieRenderer only if a device lacks headless EGL Pbuffer.
 */
object BudgieGLOffscreenRenderer {

    fun renderSnapshotBitmap(
        context: Context,
        width: Int,
        height: Int,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        companionAppearance: BudgieAppearance? = null,
        companionPose: BudgiePose? = null,
        drawPerch: Boolean = true,
        drawProps: Boolean = true
    ): Bitmap {
        val glResult = runCatching {
            renderWithEglPbuffer(
                context.applicationContext, width, height, appearance, pose, companionAppearance, companionPose, drawPerch, drawProps
            )
        }.getOrNull()

        if (glResult != null) return glResult

        // Safe fallback if device rejects Pbuffer EGL surface
        return RealisticBudgieRenderer().renderSnapshotBitmap(
            width = width,
            height = height,
            appearance = appearance,
            pose = pose,
            drawPerch = drawPerch,
            drawProps = drawProps
        )
    }

    private fun renderWithEglPbuffer(
        appContext: Context,
        width: Int,
        height: Int,
        appearance: BudgieAppearance,
        pose: BudgiePose,
        companionAppearance: BudgieAppearance?,
        companionPose: BudgiePose?,
        drawPerch: Boolean,
        drawProps: Boolean
    ): Bitmap? {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        val renderer = BudgieGL3DRenderer()

        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(display, ver, 0, ver, 1)) return null

            val attribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            if (!EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, num, 0) || num[0] <= 0) {
                return null
            }

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (context == EGL14.EGL_NO_CONTEXT) return null

            val pbufAttribs = intArrayOf(
                EGL14.EGL_WIDTH, width,
                EGL14.EGL_HEIGHT, height,
                EGL14.EGL_NONE
            )
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], pbufAttribs, 0)
            if (surface == EGL14.EGL_NO_SURFACE) return null

            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return null

            renderer.initGL(appContext)
            renderer.resize(width, height)
            renderer.renderFrame(
                appearance = appearance,
                pose = pose,
                companionAppearance = companionAppearance,
                companionPose = companionPose,
                drawPerch = drawPerch,
                drawProps = drawProps
            )
            GLES20.glFinish()

            val pixelBuf = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuf)

            // Flip Y-axis from OpenGL bottom-left origin to Android top-left Bitmap origin
            val raw = ByteArray(width * height * 4)
            pixelBuf.rewind()
            pixelBuf.get(raw)
            val flipped = ByteArray(raw.size)
            val rowBytes = width * 4
            for (y in 0 until height) {
                System.arraycopy(raw, (height - 1 - y) * rowBytes, flipped, y * rowBytes, rowBytes)
            }

            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(ByteBuffer.wrap(flipped))
            return bmp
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
}
