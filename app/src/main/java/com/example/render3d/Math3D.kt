package com.example.render3d

import android.opengl.Matrix
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }
}

data class Ray(val origin: Vec3, val direction: Vec3)

data class VoxelHit(
    val worldX: Int,
    val worldY: Int,
    val worldZ: Int,
    val normalX: Int,
    val normalY: Int,
    val normalZ: Int
)

object Math3D {

    fun computeCameraPosition(
        targetX: Float,
        targetY: Float,
        targetZ: Float,
        yawDeg: Float,
        pitchDeg: Float,
        distance: Float
    ): Vec3 {
        val yaw = Math.toRadians(yawDeg.toDouble())
        val pitch = Math.toRadians(pitchDeg.coerceIn(-85f, 85f).toDouble())
        val cosP = cos(pitch)
        val cx = targetX + (distance * cosP * sin(yaw)).toFloat()
        val cy = targetY + (distance * sin(pitch)).toFloat()
        val cz = targetZ + (distance * cosP * cos(yaw)).toFloat()
        return Vec3(cx, cy, cz)
    }

    fun screenToRay(
        touchX: Float,
        touchY: Float,
        viewWidth: Int,
        viewHeight: Int,
        viewMatrix: FloatArray,
        projMatrix: FloatArray
    ): Ray? {
        if (viewWidth <= 0 || viewHeight <= 0) return null
        val vp = FloatArray(16)
        val invVp = FloatArray(16)
        Matrix.multiplyMM(vp, 0, projMatrix, 0, viewMatrix, 0)
        if (!Matrix.invertM(invVp, 0, vp, 0)) return null

        val ndcX = (2f * touchX) / viewWidth - 1f
        val ndcY = 1f - (2f * touchY) / viewHeight

        val nearNdc = floatArrayOf(ndcX, ndcY, -1f, 1f)
        val farNdc = floatArrayOf(ndcX, ndcY, 1f, 1f)
        val nearWorld = FloatArray(4)
        val farWorld = FloatArray(4)

        Matrix.multiplyMV(nearWorld, 0, invVp, 0, nearNdc, 0)
        Matrix.multiplyMV(farWorld, 0, invVp, 0, farNdc, 0)
        if (nearWorld[3] == 0f || farWorld[3] == 0f) return null

        val origin = Vec3(
            nearWorld[0] / nearWorld[3],
            nearWorld[1] / nearWorld[3],
            nearWorld[2] / nearWorld[3]
        )
        val farPt = Vec3(
            farWorld[0] / farWorld[3],
            farWorld[1] / farWorld[3],
            farWorld[2] / farWorld[3]
        )
        return Ray(origin, (farPt - origin).normalized())
    }

    fun rayIntersectsAabb(ray: Ray, minPt: Vec3, maxPt: Vec3): Float? {
        var tMin = 0.001f
        var tMax = 500f

        val axes = arrayOf(
            Triple(ray.origin.x, ray.direction.x, minPt.x to maxPt.x),
            Triple(ray.origin.y, ray.direction.y, minPt.y to maxPt.y),
            Triple(ray.origin.z, ray.direction.z, minPt.z to maxPt.z)
        )
        for ((orig, dir, bounds) in axes) {
            if (kotlin.math.abs(dir) < 1e-6f) {
                if (orig < bounds.first || orig > bounds.second) return null
            } else {
                val inv = 1f / dir
                var t1 = (bounds.first - orig) * inv
                var t2 = (bounds.second - orig) * inv
                if (t1 > t2) {
                    val tmp = t1; t1 = t2; t2 = tmp
                }
                tMin = max(tMin, t1)
                tMax = min(tMax, t2)
                if (tMin > tMax) return null
            }
        }
        return tMin
    }

    /**
     * 3D DDA voxel traversal returning the first hit solid block and hit face normal in world coords.
     */
    fun raycastVoxels(
        ray: Ray,
        originOffset: Vec3,
        maxDist: Float = 160f,
        isSolidAtWorld: (wx: Int, wy: Int, wz: Int) -> Boolean
    ): VoxelHit? {
        val start = ray.origin + originOffset
        var x = floor(start.x.toDouble()).toInt()
        var y = floor(start.y.toDouble()).toInt()
        var z = floor(start.z.toDouble()).toInt()

        val dx = ray.direction.x
        val dy = ray.direction.y
        val dz = ray.direction.z

        val stepX = if (dx >= 0f) 1 else -1
        val stepY = if (dy >= 0f) 1 else -1
        val stepZ = if (dz >= 0f) 1 else -1

        val tDeltaX = if (kotlin.math.abs(dx) < 1e-6f) 1e6f else kotlin.math.abs(1f / dx)
        val tDeltaY = if (kotlin.math.abs(dy) < 1e-6f) 1e6f else kotlin.math.abs(1f / dy)
        val tDeltaZ = if (kotlin.math.abs(dz) < 1e-6f) 1e6f else kotlin.math.abs(1f / dz)

        var tMaxX = if (dx >= 0f) ((x + 1f - start.x) * tDeltaX) else ((start.x - x) * tDeltaX)
        var tMaxY = if (dy >= 0f) ((y + 1f - start.y) * tDeltaY) else ((start.y - y) * tDeltaY)
        var tMaxZ = if (dz >= 0f) ((z + 1f - start.z) * tDeltaZ) else ((start.z - z) * tDeltaZ)

        var nx = 0
        var ny = 1
        var nz = 0
        var dist = 0f

        for (step in 0 until 320) {
            if (isSolidAtWorld(x, y, z)) {
                return VoxelHit(x, y, z, nx, ny, nz)
            }
            if (dist > maxDist) break
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    dist = tMaxX
                    x += stepX
                    tMaxX += tDeltaX
                    nx = -stepX; ny = 0; nz = 0
                } else {
                    dist = tMaxZ
                    z += stepZ
                    tMaxZ += tDeltaZ
                    nx = 0; ny = 0; nz = -stepZ
                }
            } else {
                if (tMaxY < tMaxZ) {
                    dist = tMaxY
                    y += stepY
                    tMaxY += tDeltaY
                    nx = 0; ny = -stepY; nz = 0
                } else {
                    dist = tMaxZ
                    z += stepZ
                    tMaxZ += tDeltaZ
                    nx = 0; ny = 0; nz = -stepZ
                }
            }
        }
        return null
    }
}
