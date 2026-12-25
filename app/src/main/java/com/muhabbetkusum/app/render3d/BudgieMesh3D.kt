package com.muhabbetkusum.app.render3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved 3D mesh buffer: [x, y, z, nx, ny, nz, u, v] (8 floats per vertex).
 */
class MeshData(
    val vertexBuffer: FloatBuffer,
    val indexBuffer: ShortBuffer,
    val indexCount: Int
)

/**
 * High-poly procedural 3D anatomical budgerigar (Melopsittacus undulatus) geometry builder.
 *
 * Coordinate convention (right-handed 3D space):
 *   +X = bird's left (viewer's right when looking head-on)
 *   +Y = up
 *   +Z = forward (beak direction)
 *   Perch sits at Y = -0.58; bird torso rises gracefully from Y = -0.56 to Y = +0.46.
 */
object BudgieMesh3D {

    /**
     * Sleek, athletic lofted 3D torso + continuous avian neck spine.
     * The slim base proportions match a real wild Australian budgerigar;
     * BodyBuild scales X/Z smoothly for SLIM, CLASSIC, or JUMBO builds.
     */
    fun createTorsoAndNeckMesh(): MeshData {
        val rings = 34
        val sectors = 32

        fun spineCenterY(t: Float): Float = -0.56f + t * 1.12f // -0.56 (vent/rump) -> +0.56 (upper neck inside skull)
        fun spineCenterZ(t: Float): Float {
            // Natural parakeet S-curve: rump slopes back (-Z), chest swells gently (+Z), neck curves gracefully
            return -0.26f * (1f - t).pow(1.6f) + 0.14f * sin(t * PI.toFloat()) + 0.04f * t
        }
        fun radiusX(t: Float): Float {
            // Slender tapered rump -> streamlined elliptical chest -> narrow elegant neck
            return when {
                t < 0.15f -> {
                    val u = t / 0.15f
                    0.055f + 0.175f * sin(u * PI.toFloat() * 0.5f)
                }
                t < 0.72f -> {
                    val u = (t - 0.15f) / 0.57f
                    0.23f + 0.055f * sin(u * PI.toFloat()) - 0.04f * u
                }
                else -> {
                    val u = (t - 0.72f) / 0.28f
                    // Smooth taper into neck that fits snugly inside head base
                    0.205f - 0.045f * sin(u * PI.toFloat() * 0.85f)
                }
            }
        }
        fun radiusZ(t: Float): Float {
            return radiusX(t) * (1.14f + 0.08f * sin(t * PI.toFloat()))
        }

        val verts = FloatArray((rings + 1) * (sectors + 1) * 8)
        var vi = 0
        for (r in 0..rings) {
            val t = r.toFloat() / rings
            val cy = spineCenterY(t)
            val cz = spineCenterZ(t)
            val rx = radiusX(t)
            val rz = radiusZ(t)

            // Finite-difference tangent for smooth analytical surface normals
            val dt = 0.005f
            val t0 = (t - dt).coerceAtLeast(0f)
            val t1 = (t + dt).coerceAtMost(1f)
            val dy = spineCenterY(t1) - spineCenterY(t0)
            val dz = spineCenterZ(t1) - spineCenterZ(t0)
            val drx = radiusX(t1) - radiusX(t0)
            val drz = radiusZ(t1) - radiusZ(t0)

            for (s in 0..sectors) {
                val u = s.toFloat() / sectors
                val theta = u * 2.0 * PI
                val cosT = cos(theta).toFloat()
                val sinT = sin(theta).toFloat()

                // Slight anatomical keel-breast contour (+Z fuller, -Z smoother back)
                val frontBoost = if (cosT > 0f) 1f + 0.06f * cosT * sin(t * PI.toFloat()) else 1f
                val px = sinT * rx
                val py = cy
                val pz = cz + cosT * rz * frontBoost

                // Tangent along sector (dP/dTheta) and along spine (dP/dt)
                val tx = cosT * rx
                val ty = 0f
                val tz = -sinT * rz * frontBoost

                val bx = sinT * drx
                val by = dy
                val bz = dz + cosT * drz * frontBoost

                // Cross(tangent_theta, tangent_spine) pointing outward
                var nx = ty * bz - tz * by
                var ny = tz * bx - tx * bz
                var nz = tx * by - ty * bx
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                nx /= len; ny /= len; nz /= len

                verts[vi++] = px
                verts[vi++] = py
                verts[vi++] = pz
                verts[vi++] = nx
                verts[vi++] = ny
                verts[vi++] = nz
                verts[vi++] = u
                verts[vi++] = t
            }
        }

        return buildGridMesh(verts, rings, sectors)
    }

    /**
     * Sculpted 3D parrot cranium with rounded forehead dome, gently flattened eye planes,
     * plush cheek contours, and smooth lower neck collar.
     */
    fun createHeadMesh(): MeshData {
        val rings = 26
        val sectors = 32
        val verts = FloatArray((rings + 1) * (sectors + 1) * 8)

        fun evalHead(phi: Float, theta: Float): FloatArray {
            val sinP = sin(phi)
            val cosP = cos(phi)
            val sinT = sin(theta)
            val cosT = cos(theta) // +1 = front (face/forehead), -1 = back (occiput/nape)

            var rx = 0.215f
            var ry = 0.235f
            var rz = 0.245f

            // Subtle smooth parakeet forehead dome & sleeker back crown
            if (cosT > 0f && cosP > 0f) {
                rz += 0.025f * cosT * sinP
                ry += 0.015f * cosP * cosT
            }
            // Gently flatten lateral eye area so glossy 3D eyeballs seat naturally
            val eyeSide = absFloat(sinT) * sinP
            rx -= 0.016f * eyeSide * eyeSide * (if (cosP > -0.2f && cosP < 0.5f) 1f else 0f)
            // Softly widen lower cheek/mask feathers
            if (cosP < 0.1f && cosP > -0.7f) {
                val cheekW = sin(((cosP + 0.7f) / 0.8f).coerceIn(0f, 1f) * PI.toFloat())
                rx += 0.018f * cheekW
            }
            // Gentle downward extension into upper neck collar for seamless overlap
            val py = cosP * ry - (if (cosP < -0.5f) (-cosP - 0.5f) * 0.09f else 0f)
            val px = sinP * sinT * rx
            val pz = sinP * cosT * rz
            return floatArrayOf(px, py, pz)
        }

        var vi = 0
        for (r in 0..rings) {
            val v = r.toFloat() / rings
            val phi = (0.01f + v * 0.98f) * PI.toFloat()
            for (s in 0..sectors) {
                val u = s.toFloat() / sectors
                val theta = u * 2f * PI.toFloat()

                val p = evalHead(phi, theta)
                val eps = 0.01f
                val pPhi = evalHead((phi + eps).coerceAtMost(PI.toFloat() - 0.002f), theta)
                val pThe = evalHead(phi, theta + eps)

                val dPhiX = pPhi[0] - p[0]; val dPhiY = pPhi[1] - p[1]; val dPhiZ = pPhi[2] - p[2]
                val dTheX = pThe[0] - p[0]; val dTheY = pThe[1] - p[1]; val dTheZ = pThe[2] - p[2]

                var nx = dPhiY * dTheZ - dPhiZ * dTheY
                var ny = dPhiZ * dTheX - dPhiX * dTheZ
                var nz = dPhiX * dTheY - dPhiY * dTheX
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                // Ensure normal points outward
                if (nx * p[0] + ny * p[1] + nz * p[2] < 0f) {
                    nx = -nx; ny = -ny; nz = -nz
                }
                nx /= len; ny /= len; nz /= len

                verts[vi++] = p[0]
                verts[vi++] = p[1]
                verts[vi++] = p[2]
                verts[vi++] = nx
                verts[vi++] = ny
                verts[vi++] = nz
                verts[vi++] = u
                verts[vi++] = v
            }
        }
        return buildGridMesh(verts, rings, sectors)
    }

    /**
     * Sculpted 3D hooked upper parrot mandible curving forward and sharply downward to a fine tip.
     */
    fun createUpperBeakMesh(): MeshData {
        val rings = 16
        val sectors = 18
        val verts = FloatArray((rings + 1) * (sectors + 1) * 8)

        fun evalBeak(t: Float, theta: Float): FloatArray {
            // t = 0 at cere base -> t = 1 at curved downward sharp tip
            val cz = t * 0.135f * (1f - 0.22f * t * t)
            val cy = -0.015f - t * t * 0.145f
            val rx = (1f - t).pow(0.75f) * 0.056f
            val ry = (1f - t).pow(0.85f) * 0.050f
            val cosT = cos(theta)
            val sinT = sin(theta)
            // Slightly arched culmen ridge on top, flatter concave cutting surface underneath
            val ridge = if (cosT > 0f) 1.15f else 0.55f
            val px = sinT * rx
            val py = cy + cosT * ry * ridge
            val pz = cz + cosT * 0.012f * (1f - t)
            return floatArrayOf(px, py, pz)
        }

        return buildParametricSurface(rings, sectors, ::evalBeak)
    }

    /**
     * Articulated 3D lower mandible tucked neatly underneath upper beak; opens smoothly when chirping/yawning.
     */
    fun createLowerBeakMesh(): MeshData {
        val rings = 10
        val sectors = 14
        return buildParametricSurface(rings, sectors) { t, theta ->
            val cz = t * 0.078f
            val cy = -0.058f - t * 0.032f
            val rx = (1f - t * 0.85f) * 0.044f
            val ry = (1f - t * 0.85f) * 0.028f
            floatArrayOf(sin(theta) * rx, cy + cos(theta) * ry, cz)
        }
    }

    /**
     * Plump 3D bi-lobed waxy cere cushion above upper beak with sculpted left/right nostril dimples.
     */
    fun createCereMesh(): MeshData {
        val rings = 14
        val sectors = 20
        return buildParametricSurface(rings, sectors) { v, theta ->
            val phi = (0.04f + v * 0.92f) * PI.toFloat()
            val sinP = sin(phi)
            val cosP = cos(phi)
            val sinT = sin(theta)
            val cosT = cos(theta)
            // Bi-lobed peanut-like cere pillow
            val lobe = 1f + 0.16f * sinT * sinT
            val px = sinP * sinT * 0.064f * lobe
            val py = cosP * 0.034f * lobe
            val pz = sinP * cosT * 0.042f
            floatArrayOf(px, py, pz)
        }
    }

    /**
     * High-detail smooth 3D sphere for eyeballs, eyelids, seeds, and water droplets.
     */
    fun createSphereMesh(rings: Int = 18, sectors: Int = 22, radius: Float = 1f): MeshData {
        val verts = FloatArray((rings + 1) * (sectors + 1) * 8)
        var vi = 0
        for (r in 0..rings) {
            val v = r.toFloat() / rings
            val phi = v * PI.toFloat()
            val sinP = sin(phi)
            val cosP = cos(phi)
            for (s in 0..sectors) {
                val u = s.toFloat() / sectors
                val theta = u * 2f * PI.toFloat()
                val nx = sinP * sin(theta)
                val ny = cosP
                val nz = sinP * cos(theta)
                verts[vi++] = nx * radius
                verts[vi++] = ny * radius
                verts[vi++] = nz * radius
                verts[vi++] = nx
                verts[vi++] = ny
                verts[vi++] = nz
                verts[vi++] = u
                verts[vi++] = v
            }
        }
        return buildGridMesh(verts, rings, sectors)
    }

    /**
     * Curved aerodynamic 3D sculpted wing shell (side = +1f for left wing, -1f for right wing).
     * Pivot at (0, 0, 0) corresponds directly to the anatomical shoulder joint so 3D wing flapping
     * and wing stretching articulate cleanly!
     */
    fun createWingMesh(side: Float): MeshData {
        val rings = 22
        val sectors = 20
        return buildParametricSurface(rings, sectors) { t, theta ->
            // t = 0 at shoulder joint -> t = 1 at slender pointed primary wing tips near rump
            val y = -t * 0.68f
            val zCenter = -t * 0.34f - sin(t * PI.toFloat()) * 0.05f
            // Smooth airfoil thickness & chord width tapering cleanly to primary tip
            val chordZ = (0.19f * sin(t.pow(0.68f) * PI.toFloat())).coerceAtLeast(0.015f)
            val thickX = (0.068f * sin(t.pow(0.62f) * PI.toFloat())).coerceAtLeast(0.008f)

            val cosT = cos(theta)
            val sinT = sin(theta)

            // Outer surface bows convexly outward to hug the 3D ribcage cleanly
            val xHull = side * (0.015f + (if (sinT * side > 0f) 1.25f else 0.55f) * sinT * side * thickX)
            val xCurve = side * (0.045f * sin(t * PI.toFloat()) - 0.06f * t * t)
            val px = xHull + xCurve
            val py = y + 0.04f * (1f - t) * cosT
            val pz = zCenter + cosT * chordZ
            floatArrayOf(px, py, pz)
        }
    }

    /**
     * Long slender 3D parakeet tail assembly (central tapered rectrix + stepped lateral tail feathers).
     * Pivot at (0, 0, 0) at rump base.
     */
    fun createTailMesh(): MeshData {
        val rings = 18
        val sectors = 16
        return buildParametricSurface(rings, sectors) { t, theta ->
            // Long sleek diagonal parakeet tail extending downward & slightly backward
            val py = -t * 0.92f
            val pz = -t * 0.34f - t * t * 0.06f
            // Width narrows gracefully to an elegant rounded parakeet tail tip
            val rx = (0.072f * (1f - 0.62f * t) * sin((0.12f + t * 0.86f) * PI.toFloat()).pow(0.35f)).coerceAtLeast(0.012f)
            val rz = 0.022f * (1f - 0.55f * t)
            val px = sin(theta) * rx
            val pzOff = cos(theta) * rz
            floatArrayOf(px, py, pz + pzOff)
        }
    }

    /**
     * 3D curved natural wooden perch cylinder with subtle organic bend & taper.
     */
    fun createPerchMesh(): MeshData {
        val rings = 28
        val sectors = 20
        return buildParametricSurface(rings, sectors) { t, theta ->
            val x = -1.25f + t * 2.50f
            val yBend = 0.045f * sin(t * PI.toFloat()) - 0.02f * cos(t * 2.3f * PI.toFloat())
            val zBend = 0.03f * sin(t * 1.6f * PI.toFloat())
            val r = 0.068f + 0.012f * sin(t * 5.0f) - 0.010f * t
            floatArrayOf(x, yBend + cos(theta) * r, zBend + sin(theta) * r)
        }
    }

    /**
     * 3D curved toe cylinder (used for zygodactyl feet gripping around the wooden branch).
     */
    fun createCurvedToeMesh(): MeshData {
        val rings = 10
        val sectors = 12
        return buildParametricSurface(rings, sectors) { t, theta ->
            val angle = t * 1.45f // wraps smoothly around cylindrical perch!
            val arcR = 0.082f
            val py = cos(angle) * arcR - arcR
            val pz = sin(angle) * arcR
            val r = 0.017f * (1f - 0.35f * t)
            floatArrayOf(sin(theta) * r, py + cos(theta) * r, pz + cos(theta) * r * 0.4f)
        }
    }

    /**
     * 3D glazed ceramic bowl for millet seeds or fresh water.
     */
    fun createBowlMesh(): MeshData {
        val rings = 14
        val sectors = 24
        return buildParametricSurface(rings, sectors) { t, theta ->
            val py = -0.14f + t * 0.14f
            val r = 0.09f + 0.095f * sin(t * PI.toFloat() * 0.55f)
            floatArrayOf(sin(theta) * r, py, cos(theta) * r)
        }
    }

    private fun buildParametricSurface(
        rings: Int,
        sectors: Int,
        eval: (t: Float, theta: Float) -> FloatArray
    ): MeshData {
        val verts = FloatArray((rings + 1) * (sectors + 1) * 8)
        var vi = 0
        for (r in 0..rings) {
            val t = r.toFloat() / rings
            for (s in 0..sectors) {
                val u = s.toFloat() / sectors
                val theta = u * 2f * PI.toFloat()
                val p = eval(t, theta)

                val eps = 0.008f
                val tNext = (t + eps).coerceAtMost(1f)
                val tPrev = (t - eps).coerceAtLeast(0f)
                val pT1 = eval(tNext, theta)
                val pT0 = eval(tPrev, theta)
                val pS1 = eval(t, theta + eps)
                val pS0 = eval(t, theta - eps)

                val dTx = pT1[0] - pT0[0]; val dTy = pT1[1] - pT0[1]; val dTz = pT1[2] - pT0[2]
                val dSx = pS1[0] - pS0[0]; val dSy = pS1[1] - pS0[1]; val dSz = pS1[2] - pS0[2]

                var nx = dSy * dTz - dSz * dTy
                var ny = dSz * dTx - dSx * dTz
                var nz = dSx * dTy - dSy * dTx
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                if (len > 1e-6f) {
                    nx /= len; ny /= len; nz /= len
                } else {
                    nx = 0f; ny = 1f; nz = 0f
                }

                verts[vi++] = p[0]
                verts[vi++] = p[1]
                verts[vi++] = p[2]
                verts[vi++] = nx
                verts[vi++] = ny
                verts[vi++] = nz
                verts[vi++] = u
                verts[vi++] = t
            }
        }
        return buildGridMesh(verts, rings, sectors)
    }

    private fun buildGridMesh(verts: FloatArray, rings: Int, sectors: Int): MeshData {
        val stride = sectors + 1
        val indices = ShortArray(rings * sectors * 6)
        var ii = 0
        for (r in 0 until rings) {
            for (s in 0 until sectors) {
                val a = (r * stride + s).toShort()
                val b = ((r + 1) * stride + s).toShort()
                val c = ((r + 1) * stride + (s + 1)).toShort()
                val d = (r * stride + (s + 1)).toShort()
                indices[ii++] = a; indices[ii++] = b; indices[ii++] = d
                indices[ii++] = b; indices[ii++] = c; indices[ii++] = d
            }
        }

        val vb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vb.put(verts).position(0)

        val ib = ByteBuffer.allocateDirect(indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        ib.put(indices).position(0)

        return MeshData(vb, ib, indices.size)
    }

    private fun absFloat(v: Float): Float = if (v < 0f) -v else v
}
