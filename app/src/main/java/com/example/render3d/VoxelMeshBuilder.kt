package com.example.render3d

import com.example.model.BlockRegistry
import com.example.model.ChunkCoord
import com.example.model.ChunkData
import com.example.textures.BlockTextureAtlas
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.max
import kotlin.math.min

data class VoxelMeshData(
    val opaqueVertices: FloatBuffer,
    val opaqueIndices: IntBuffer,
    val opaqueIndexCount: Int,
    val translucentVertices: FloatBuffer,
    val translucentIndices: IntBuffer,
    val translucentIndexCount: Int,
    val worldOrigin: Vec3,
    val minLocal: Vec3,
    val maxLocal: Vec3
)

/**
 * Builds face-culled, AO-shaded voxel meshes for up to 5 adjacent Minecraft chunks
 * while preserving exact relative world coordinates and block overrides.
 */
object VoxelMeshBuilder {
    // Vertex stride: pos(3) + normal(3) + uv(2) + ao(1) = 9 floats
    const val FLOATS_PER_VERTEX = 9

    private class MeshAccumulator {
        private var verts = FloatArray(16384 * FLOATS_PER_VERTEX)
        private var vCount = 0
        private var indices = IntArray(24576)
        private var iCount = 0

        fun addQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float,
            u0: Float, v0: Float, u1: Float, v1: Float,
            ao0: Float, ao1: Float, ao2: Float, ao3: Float
        ) {
            ensureVertCapacity(4)
            ensureIndexCapacity(6)
            val base = vCount

            putVert(x0, y0, z0, nx, ny, nz, u0, v1, ao0)
            putVert(x1, y1, z1, nx, ny, nz, u1, v1, ao1)
            putVert(x2, y2, z2, nx, ny, nz, u1, v0, ao2)
            putVert(x3, y3, z3, nx, ny, nz, u0, v0, ao3)

            // Flip quad diagonal based on AO to avoid anisotropy
            if (ao0 + ao2 > ao1 + ao3) {
                indices[iCount++] = base
                indices[iCount++] = base + 1
                indices[iCount++] = base + 2
                indices[iCount++] = base
                indices[iCount++] = base + 2
                indices[iCount++] = base + 3
            } else {
                indices[iCount++] = base + 1
                indices[iCount++] = base + 2
                indices[iCount++] = base + 3
                indices[iCount++] = base + 1
                indices[iCount++] = base + 3
                indices[iCount++] = base
            }
        }

        private fun putVert(
            x: Float, y: Float, z: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float, ao: Float
        ) {
            var p = vCount * FLOATS_PER_VERTEX
            verts[p++] = x; verts[p++] = y; verts[p++] = z
            verts[p++] = nx; verts[p++] = ny; verts[p++] = nz
            verts[p++] = u; verts[p++] = v; verts[p] = ao
            vCount++
        }

        private fun ensureVertCapacity(extra: Int) {
            val needed = (vCount + extra) * FLOATS_PER_VERTEX
            if (needed > verts.size) {
                verts = verts.copyOf(verts.size * 2)
            }
        }

        private fun ensureIndexCapacity(extra: Int) {
            if (iCount + extra > indices.size) {
                indices = indices.copyOf(indices.size * 2)
            }
        }

        fun toBuffers(): Triple<FloatBuffer, IntBuffer, Int> {
            val vBuf = ByteBuffer.allocateDirect(vCount * FLOATS_PER_VERTEX * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
            vBuf.put(verts, 0, vCount * FLOATS_PER_VERTEX)
            vBuf.position(0)

            val iBuf = ByteBuffer.allocateDirect(iCount * 4)
                .order(ByteOrder.nativeOrder())
                .asIntBuffer()
            iBuf.put(indices, 0, iCount)
            iBuf.position(0)
            return Triple(vBuf, iBuf, iCount)
        }
    }

    fun buildWorldMesh(
        chunks: Map<ChunkCoord, ChunkData>,
        blockOverrides: Map<String, Short>,
        fixedOrigin: Vec3? = null
    ): VoxelMeshData {
        if (chunks.isEmpty()) {
            val emptyV = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            val emptyI = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).asIntBuffer()
            return VoxelMeshData(emptyV, emptyI, 0, emptyV, emptyI, 0, Vec3(0f, 64f, 0f), Vec3(-8f, 0f, -8f), Vec3(8f, 16f, 8f))
        }

        // Parse overrides into fast lookup map
        val overrideMap = HashMap<Long, Short>(blockOverrides.size)
        for ((k, bId) in blockOverrides) {
            val parts = k.split(',')
            if (parts.size == 3) {
                val wx = parts[0].toIntOrNull() ?: continue
                val wy = parts[1].toIntOrNull() ?: continue
                val wz = parts[2].toIntOrNull() ?: continue
                overrideMap[packCoord(wx, wy, wz)] = bId
            }
        }

        val minCx = chunks.keys.minOf { it.x }
        val maxCx = chunks.keys.maxOf { it.x }
        val minCz = chunks.keys.minOf { it.z }
        val maxCz = chunks.keys.maxOf { it.z }

        // Determine vertical bounds across selected chunks (trim deep underground bedrock-only layers for crisp island look if huge)
        var globalMinY = chunks.values.minOf { it.minY }
        var globalMaxY = chunks.values.maxOf { it.maxY }

        // Sample average surface height to set a pleasant vertical anchor while keeping deep ocean floors intact
        var surfaceSum = 0L
        var surfaceSamples = 0
        var solidSum = 0L
        var solidSamples = 0
        for (chunk in chunks.values) {
            for (lz in 0 until 16 step 4) {
                for (lx in 0 until 16 step 4) {
                    val (sy, sId) = chunk.surfaceHeightAndBlock(lx, lz)
                    if (sId != BlockRegistry.AIR) {
                        surfaceSum += sy
                        surfaceSamples++
                        if (sId == BlockRegistry.WATER || sId == BlockRegistry.LAVA) {
                            for (wy in sy - 1 downTo chunk.minY) {
                                val subId = chunk.getBlock(lx, wy, lz)
                                if (subId != BlockRegistry.AIR && subId != BlockRegistry.WATER && subId != BlockRegistry.LAVA) {
                                    solidSum += wy
                                    solidSamples++
                                    break
                                }
                            }
                        } else {
                            solidSum += sy
                            solidSamples++
                        }
                    }
                }
            }
        }
        val avgSurfaceY = if (surfaceSamples > 0) (surfaceSum / surfaceSamples).toInt() else 64
        val avgSolidY = if (solidSamples > 0) (solidSum / solidSamples).toInt() else avgSurfaceY
        val targetMinY = min(avgSurfaceY - 24, avgSolidY - 8)
        // Keep deep enough below terrain & seabed so caves/cliffs/ocean floors are preserved without wasting deep bedrock
        val trimmedMinY = if (fixedOrigin != null) {
            max(globalMinY, fixedOrigin.y.toInt())
        } else {
            max(globalMinY, targetMinY)
        }
        globalMaxY = max(globalMaxY, trimmedMinY + 48)
        // Include any overrides outside default bounds
        for ((k, _) in blockOverrides) {
            val wy = k.split(',').getOrNull(1)?.toIntOrNull() ?: continue
            if (wy > globalMaxY) globalMaxY = wy
        }

        val originX = fixedOrigin?.x ?: (((minCx + maxCx + 1) * 16) * 0.5f)
        val originZ = fixedOrigin?.z ?: (((minCz + maxCz + 1) * 16) * 0.5f)
        val originY = fixedOrigin?.y ?: trimmedMinY.toFloat()
        val worldOrigin = Vec3(originX, originY, originZ)

        fun blockAt(wx: Int, wy: Int, wz: Int): Short {
            overrideMap[packCoord(wx, wy, wz)]?.let { return it }
            val cx = Math.floorDiv(wx, 16)
            val cz = Math.floorDiv(wz, 16)
            val chunk = chunks[ChunkCoord(cx, cz)] ?: return BlockRegistry.AIR
            val lx = Math.floorMod(wx, 16)
            val lz = Math.floorMod(wz, 16)
            return chunk.getBlock(lx, wy, lz)
        }

        fun isOpaque(wx: Int, wy: Int, wz: Int): Boolean {
            val id = blockAt(wx, wy, wz)
            if (id == BlockRegistry.AIR) return false
            return !BlockRegistry.get(id).isTransparent
        }

        fun vertexAo(side1: Boolean, side2: Boolean, corner: Boolean): Float {
            val occ = if (side1 && side2) 3 else (if (side1) 1 else 0) + (if (side2) 1 else 0) + (if (corner) 1 else 0)
            return when (occ) {
                0 -> 1.0f
                1 -> 0.86f
                2 -> 0.72f
                else -> 0.58f
            }
        }

        val opaqueAcc = MeshAccumulator()
        val transAcc = MeshAccumulator()
        val tileSpan = 1f / BlockTextureAtlas.GRID_COUNT
        val pad = 0.002f

        var minLx = Float.MAX_VALUE
        var minLy = Float.MAX_VALUE
        var minLz = Float.MAX_VALUE
        var maxLx = -Float.MAX_VALUE
        var maxLy = -Float.MAX_VALUE
        var maxLz = -Float.MAX_VALUE

        for ((coord, chunk) in chunks) {
            val baseWx = coord.x * 16
            val baseWz = coord.z * 16
            val yStart = max(trimmedMinY, chunk.minY)
            val yEnd = min(globalMaxY, chunk.maxY)

            for (wy in yStart..yEnd) {
                for (lz in 0 until 16) {
                    val wz = baseWz + lz
                    for (lx in 0 until 16) {
                        val wx = baseWx + lx
                        val bId = blockAt(wx, wy, wz)
                        if (bId == BlockRegistry.AIR) continue

                        val def = BlockRegistry.get(bId)
                        val x = wx - originX
                        val y = wy - originY
                        val z = wz - originZ

                        minLx = min(minLx, x); minLy = min(minLy, y); minLz = min(minLz, z)
                        maxLx = max(maxLx, x + 1f); maxLy = max(maxLy, y + 1f); maxLz = max(maxLz, z + 1f)

                        if (BlockRegistry.isNonCubeMesh(bId)) {
                            if (bId == BlockRegistry.TORCH) {
                                emitTorchMesh(opaqueAcc, x, y, z, def.sideTile, tileSpan, pad)
                            } else {
                                emitCrossPlantMesh(opaqueAcc, x, y, z, def.sideTile, tileSpan, pad)
                            }
                            continue
                        }

                        val acc = if (def.isTransparent) transAcc else opaqueAcc
                        val topInset = if (def.isLiquid) 0.12f else 0f

                        // +Y Top face
                        val upId = blockAt(wx, wy + 1, wz)
                        val showTop = if (def.isTransparent) upId != bId && !BlockRegistry.get(upId).isSolid else !isOpaque(wx, wy + 1, wz)
                        if (showTop) {
                            val (u0, v0, u1, v1) = tileUv(def.topTile, tileSpan, pad)
                            val yTop = y + 1f - topInset
                            val a0 = vertexAo(isOpaque(wx - 1, wy + 1, wz), isOpaque(wx, wy + 1, wz + 1), isOpaque(wx - 1, wy + 1, wz + 1))
                            val a1 = vertexAo(isOpaque(wx + 1, wy + 1, wz), isOpaque(wx, wy + 1, wz + 1), isOpaque(wx + 1, wy + 1, wz + 1))
                            val a2 = vertexAo(isOpaque(wx + 1, wy + 1, wz), isOpaque(wx, wy + 1, wz - 1), isOpaque(wx + 1, wy + 1, wz - 1))
                            val a3 = vertexAo(isOpaque(wx - 1, wy + 1, wz), isOpaque(wx, wy + 1, wz - 1), isOpaque(wx - 1, wy + 1, wz - 1))
                            acc.addQuad(
                                x, yTop, z + 1f, x + 1f, yTop, z + 1f, x + 1f, yTop, z, x, yTop, z,
                                0f, 1f, 0f, u0, v0, u1, v1, a0, a1, a2, a3
                            )
                        }

                        // -Y Bottom face
                        if (!isOpaque(wx, wy - 1, wz) && !(def.isTransparent && blockAt(wx, wy - 1, wz) == bId)) {
                            val (u0, v0, u1, v1) = tileUv(def.bottomTile, tileSpan, pad)
                            acc.addQuad(
                                x, y, z, x + 1f, y, z, x + 1f, y, z + 1f, x, y, z + 1f,
                                0f, -1f, 0f, u0, v0, u1, v1, 0.7f, 0.7f, 0.7f, 0.7f
                            )
                        }

                        // +Z Front face
                        if (!isOpaque(wx, wy, wz + 1) && !(def.isTransparent && blockAt(wx, wy, wz + 1) == bId)) {
                            val (u0, v0, u1, v1) = tileUv(def.sideTile, tileSpan, pad)
                            val yTop = y + 1f - topInset
                            val a0 = vertexAo(isOpaque(wx - 1, wy, wz + 1), isOpaque(wx, wy - 1, wz + 1), isOpaque(wx - 1, wy - 1, wz + 1))
                            val a1 = vertexAo(isOpaque(wx + 1, wy, wz + 1), isOpaque(wx, wy - 1, wz + 1), isOpaque(wx + 1, wy - 1, wz + 1))
                            val a2 = vertexAo(isOpaque(wx + 1, wy, wz + 1), isOpaque(wx, wy + 1, wz + 1), isOpaque(wx + 1, wy + 1, wz + 1))
                            val a3 = vertexAo(isOpaque(wx - 1, wy, wz + 1), isOpaque(wx, wy + 1, wz + 1), isOpaque(wx - 1, wy + 1, wz + 1))
                            acc.addQuad(
                                x, y, z + 1f, x + 1f, y, z + 1f, x + 1f, yTop, z + 1f, x, yTop, z + 1f,
                                0f, 0f, 1f, u0, v0, u1, v1, a0, a1, a2, a3
                            )
                        }

                        // -Z Back face
                        if (!isOpaque(wx, wy, wz - 1) && !(def.isTransparent && blockAt(wx, wy, wz - 1) == bId)) {
                            val (u0, v0, u1, v1) = tileUv(def.sideTile, tileSpan, pad)
                            val yTop = y + 1f - topInset
                            acc.addQuad(
                                x + 1f, y, z, x, y, z, x, yTop, z, x + 1f, yTop, z,
                                0f, 0f, -1f, u0, v0, u1, v1, 0.9f, 0.9f, 0.95f, 0.95f
                            )
                        }

                        // +X Right face
                        if (!isOpaque(wx + 1, wy, wz) && !(def.isTransparent && blockAt(wx + 1, wy, wz) == bId)) {
                            val (u0, v0, u1, v1) = tileUv(def.sideTile, tileSpan, pad)
                            val yTop = y + 1f - topInset
                            acc.addQuad(
                                x + 1f, y, z + 1f, x + 1f, y, z, x + 1f, yTop, z, x + 1f, yTop, z + 1f,
                                1f, 0f, 0f, u0, v0, u1, v1, 0.92f, 0.92f, 0.98f, 0.98f
                            )
                        }

                        // -X Left face
                        if (!isOpaque(wx - 1, wy, wz) && !(def.isTransparent && blockAt(wx - 1, wy, wz) == bId)) {
                            val (u0, v0, u1, v1) = tileUv(def.sideTile, tileSpan, pad)
                            val yTop = y + 1f - topInset
                            acc.addQuad(
                                x, y, z, x, y, z + 1f, x, yTop, z + 1f, x, yTop, z,
                                -1f, 0f, 0f, u0, v0, u1, v1, 0.88f, 0.88f, 0.94f, 0.94f
                            )
                        }
                    }
                }
            }
        }

        // Also include placed block overrides outside chunk bounds
        for ((k, bId) in blockOverrides) {
            if (bId == BlockRegistry.AIR) continue
            val parts = k.split(',')
            if (parts.size != 3) continue
            val wx = parts[0].toIntOrNull() ?: continue
            val wy = parts[1].toIntOrNull() ?: continue
            val wz = parts[2].toIntOrNull() ?: continue
            val cx = Math.floorDiv(wx, 16)
            val cz = Math.floorDiv(wz, 16)
            val existingChunk = chunks[ChunkCoord(cx, cz)]
            val inChunkY = existingChunk != null && wy in max(trimmedMinY, existingChunk.minY)..min(globalMaxY, existingChunk.maxY)
            if (!inChunkY) {
                val def = BlockRegistry.get(bId)
                val lx = wx - originX
                val ly = wy - originY
                val lz = wz - originZ
                when {
                    bId == BlockRegistry.TORCH -> emitTorchMesh(opaqueAcc, lx, ly, lz, def.sideTile, tileSpan, pad)
                    BlockRegistry.isNonCubeMesh(bId) -> emitCrossPlantMesh(opaqueAcc, lx, ly, lz, def.sideTile, tileSpan, pad)
                    else -> {
                        val acc = if (def.isTransparent) transAcc else opaqueAcc
                        emitStandaloneCube(acc, lx, ly, lz, def.topTile, def.sideTile, def.bottomTile, tileSpan, pad)
                    }
                }
            }
        }

        val (opV, opI, opCount) = opaqueAcc.toBuffers()
        val (trV, trI, trCount) = transAcc.toBuffers()

        return VoxelMeshData(
            opaqueVertices = opV,
            opaqueIndices = opI,
            opaqueIndexCount = opCount,
            translucentVertices = trV,
            translucentIndices = trI,
            translucentIndexCount = trCount,
            worldOrigin = worldOrigin,
            minLocal = if (minLx < Float.MAX_VALUE) Vec3(minLx, minLy, minLz) else Vec3(-8f, 0f, -8f),
            maxLocal = if (maxLx > -Float.MAX_VALUE) Vec3(maxLx, maxLy, maxLz) else Vec3(8f, 16f, 8f)
        )
    }

    private fun emitTorchMesh(
        acc: MeshAccumulator,
        x: Float,
        y: Float,
        z: Float,
        torchTile: Int,
        tileSpan: Float,
        pad: Float
    ) {
        // Slim 2/16-wide, 10/16-tall torch post centered in the block using torch texture UV
        val col = torchTile % BlockTextureAtlas.GRID_COUNT
        val row = torchTile / BlockTextureAtlas.GRID_COUNT
        val u0 = (col + 7f / 16f) * tileSpan + pad * 0.25f
        val u1 = (col + 9f / 16f) * tileSpan - pad * 0.25f
        val vTop = (row + 4f / 16f) * tileSpan + pad * 0.25f
        val vHead = (row + 6f / 16f) * tileSpan
        val vBottom = (row + 16f / 16f) * tileSpan - pad * 0.25f

        val x0 = x + 7f / 16f; val x1 = x + 9f / 16f
        val z0 = z + 7f / 16f; val z1 = z + 9f / 16f
        val y0 = y; val y1 = y + 10f / 16f

        // Top ember cap
        acc.addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, u0, vTop, u1, vHead, 1f, 1f, 1f, 1f)
        // Bottom
        acc.addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, u0, vHead, u1, vBottom, 0.8f, 0.8f, 0.8f, 0.8f)
        // Sides
        acc.addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, u0, vTop, u1, vBottom, 1f, 1f, 1f, 1f)
        acc.addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, u0, vTop, u1, vBottom, 0.95f, 0.95f, 0.95f, 0.95f)
        acc.addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, u0, vTop, u1, vBottom, 0.98f, 0.98f, 0.98f, 0.98f)
        acc.addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, u0, vTop, u1, vBottom, 0.92f, 0.92f, 0.92f, 0.92f)
    }

    private fun emitCrossPlantMesh(
        acc: MeshAccumulator,
        x: Float,
        y: Float,
        z: Float,
        plantTile: Int,
        tileSpan: Float,
        pad: Float
    ) {
        val (u0, v0, u1, v1) = tileUv(plantTile, tileSpan, pad)
        val inset = 0.14f
        val ax0 = x + inset; val ax1 = x + 1f - inset
        val az0 = z + inset; val az1 = z + 1f - inset
        val y0 = y; val y1 = y + 0.88f

        // Diagonal 1 (front & back winding so visible from all angles)
        acc.addQuad(ax0, y0, az0, ax1, y0, az1, ax1, y1, az1, ax0, y1, az0, 0.707f, 0.2f, -0.707f, u0, v0, u1, v1, 0.95f, 0.95f, 1f, 1f)
        acc.addQuad(ax1, y0, az1, ax0, y0, az0, ax0, y1, az0, ax1, y1, az1, -0.707f, 0.2f, 0.707f, u0, v0, u1, v1, 0.95f, 0.95f, 1f, 1f)
        // Diagonal 2 (front & back winding)
        acc.addQuad(ax0, y0, az1, ax1, y0, az0, ax1, y1, az0, ax0, y1, az1, 0.707f, 0.2f, 0.707f, u0, v0, u1, v1, 0.95f, 0.95f, 1f, 1f)
        acc.addQuad(ax1, y0, az0, ax0, y0, az1, ax0, y1, az1, ax1, y1, az0, -0.707f, 0.2f, -0.707f, u0, v0, u1, v1, 0.95f, 0.95f, 1f, 1f)
    }

    private fun emitStandaloneCube(
        acc: MeshAccumulator,
        x: Float,
        y: Float,
        z: Float,
        topTile: Int,
        sideTile: Int,
        bottomTile: Int,
        tileSpan: Float,
        pad: Float
    ) {
        val (tu0, tv0, tu1, tv1) = tileUv(topTile, tileSpan, pad)
        val (su0, sv0, su1, sv1) = tileUv(sideTile, tileSpan, pad)
        val (bu0, bv0, bu1, bv1) = tileUv(bottomTile, tileSpan, pad)
        acc.addQuad(x, y + 1f, z + 1f, x + 1f, y + 1f, z + 1f, x + 1f, y + 1f, z, x, y + 1f, z, 0f, 1f, 0f, tu0, tv0, tu1, tv1, 1f, 1f, 1f, 1f)
        acc.addQuad(x, y, z, x + 1f, y, z, x + 1f, y, z + 1f, x, y, z + 1f, 0f, -1f, 0f, bu0, bv0, bu1, bv1, 0.7f, 0.7f, 0.7f, 0.7f)
        acc.addQuad(x, y, z + 1f, x + 1f, y, z + 1f, x + 1f, y + 1f, z + 1f, x, y + 1f, z + 1f, 0f, 0f, 1f, su0, sv0, su1, sv1, 0.95f, 0.95f, 1f, 1f)
        acc.addQuad(x + 1f, y, z, x, y, z, x, y + 1f, z, x + 1f, y + 1f, z, 0f, 0f, -1f, su0, sv0, su1, sv1, 0.9f, 0.9f, 0.95f, 0.95f)
        acc.addQuad(x + 1f, y, z + 1f, x + 1f, y, z, x + 1f, y + 1f, z, x + 1f, y + 1f, z + 1f, 1f, 0f, 0f, su0, sv0, su1, sv1, 0.92f, 0.92f, 0.98f, 0.98f)
        acc.addQuad(x, y, z, x, y, z + 1f, x, y + 1f, z + 1f, x, y + 1f, z, -1f, 0f, 0f, su0, sv0, su1, sv1, 0.88f, 0.88f, 0.94f, 0.94f)
    }

    private data class UvRect(val u0: Float, val v0: Float, val u1: Float, val v1: Float)

    private fun tileUv(tile: Int, span: Float, pad: Float): UvRect {
        val col = tile % BlockTextureAtlas.GRID_COUNT
        val row = tile / BlockTextureAtlas.GRID_COUNT
        return UvRect(
            col * span + pad,
            row * span + pad,
            (col + 1) * span - pad,
            (row + 1) * span - pad
        )
    }

    private fun packCoord(x: Int, y: Int, z: Int): Long {
        return ((x.toLong() and 0x3FFFFFFL) shl 38) or
            ((z.toLong() and 0x3FFFFFFL) shl 12) or
            (y.toLong() and 0xFFFL)
    }
}
