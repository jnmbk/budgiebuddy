package com.muhabbetkusum.app.render3d

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Loads the pre-optimized, stub-removed, anatomically rigged 3D budgerigar model
 * (`assets/budgie_model.bm3d`) and its 1024x1024 photorealistic feather texture
 * (`assets/budgie_color.jpg`) into OpenGL ES 2.0 GPU buffers (VBO + IBO + Mipmapped Texture).
 *
 * Raw parsed geometry is cached in-process so multiple EGL surfaces (Main App, Floating Overlay,
 * Live Wallpaper, Home Screen Widget) initialize instantaneously without re-reading disk assets.
 */
class BudgieAssetModel {

    var vertexVbo: Int = 0
        private set
    var indexVbo: Int = 0
        private set
    var textureId: Int = 0
        private set
    var indexCount: Int = 0
        private set
    var isLoaded: Boolean = false
        private set

    fun loadGL(context: Context): Boolean {
        val raw = getOrLoadRawMesh(context) ?: return false

        val vbos = IntArray(2)
        GLES20.glGenBuffers(2, vbos, 0)
        vertexVbo = vbos[0]
        indexVbo = vbos[1]

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vertexVbo)
        raw.vertexBytes.position(0)
        GLES20.glBufferData(
            GLES20.GL_ARRAY_BUFFER,
            raw.vertexBytes.capacity(),
            raw.vertexBytes,
            GLES20.GL_STATIC_DRAW
        )

        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, indexVbo)
        raw.indexBytes.position(0)
        GLES20.glBufferData(
            GLES20.GL_ELEMENT_ARRAY_BUFFER,
            raw.indexBytes.capacity(),
            raw.indexBytes,
            GLES20.GL_STATIC_DRAW
        )

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)

        indexCount = raw.indexCount
        textureId = uploadColorTexture(context)
        isLoaded = vertexVbo != 0 && indexVbo != 0 && textureId != 0 && indexCount > 0
        return isLoaded
    }

    private fun uploadColorTexture(context: Context): Int {
        val bmp = try {
            context.assets.open(TEXTURE_ASSET).use { stream ->
                val opts = BitmapFactory.Options().apply {
                    inScaled = false
                }
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Throwable) {
            null
        } ?: return 0

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        bmp.recycle()
        return texId
    }

    fun release() {
        val vbos = intArrayOf(vertexVbo, indexVbo).filter { it != 0 }.toIntArray()
        if (vbos.isNotEmpty()) {
            GLES20.glDeleteBuffers(vbos.size, vbos, 0)
        }
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
        }
        vertexVbo = 0
        indexVbo = 0
        textureId = 0
        indexCount = 0
        isLoaded = false
    }

    private data class RawMesh(
        val vertexBytes: ByteBuffer,
        val indexBytes: ByteBuffer,
        val vertexCount: Int,
        val indexCount: Int
    )

    companion object {
        const val MODEL_ASSET = "budgie_model.bm3d"
        const val TEXTURE_ASSET = "budgie_color.jpg"
        const val FLOATS_PER_VERTEX = 20
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

        @Volatile
        private var cachedRawMesh: RawMesh? = null

        private fun getOrLoadRawMesh(context: Context): RawMesh? {
            cachedRawMesh?.let { return it }
            synchronized(this) {
                cachedRawMesh?.let { return it }
                val bytes = try {
                    context.assets.open(MODEL_ASSET).use { it.readBytes() }
                } catch (_: Throwable) {
                    return null
                }
                if (bytes.size < 16) return null
                // Validate "BM3D" magic header
                if (bytes[0] != 'B'.code.toByte() ||
                    bytes[1] != 'M'.code.toByte() ||
                    bytes[2] != '3'.code.toByte() ||
                    bytes[3] != 'D'.code.toByte()
                ) {
                    return null
                }
                val header = ByteBuffer.wrap(bytes, 4, 12).order(ByteOrder.LITTLE_ENDIAN)
                val version = header.int
                val vCount = header.int
                val iCount = header.int
                if (version != 1 || vCount <= 0 || iCount <= 0) return null

                val vertByteLen = vCount * STRIDE_BYTES
                val idxByteLen = iCount * 2
                if (16 + vertByteLen + idxByteLen > bytes.size) return null

                val vBuf = ByteBuffer.allocateDirect(vertByteLen).order(ByteOrder.nativeOrder())
                vBuf.put(bytes, 16, vertByteLen)
                vBuf.position(0)

                val iBuf = ByteBuffer.allocateDirect(idxByteLen).order(ByteOrder.nativeOrder())
                iBuf.put(bytes, 16 + vertByteLen, idxByteLen)
                iBuf.position(0)

                val loaded = RawMesh(vBuf, iBuf, vCount, iCount)
                cachedRawMesh = loaded
                return loaded
            }
        }
    }
}
