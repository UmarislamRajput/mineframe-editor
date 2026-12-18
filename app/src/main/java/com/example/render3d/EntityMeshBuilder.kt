package com.example.render3d

import android.graphics.Color
import android.opengl.Matrix
import com.example.model.BlockRegistry
import com.example.model.ItemType
import com.example.model.MobType
import com.example.model.PoseJoints
import com.example.model.PropType
import com.example.model.SceneObject
import com.example.model.SceneObjectType
import com.example.textures.BlockTextureAtlas
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Generates articulated 3D meshes (pos3 + normal3 + uv2 + color4 = 12 floats/vertex)
 * for Minecraft players (Steve 4px / Alex 3px slim UV), mobs, items, blocks, and props.
 */
object EntityMeshBuilder {
    const val FLOATS_PER_VERTEX = 12

    private class DynMesh {
        private var data = FloatArray(1024 * FLOATS_PER_VERTEX)
        private var count = 0

        fun addBox(
            m: FloatArray,
            cx: Float, cy: Float, cz: Float,
            w: Float, h: Float, d: Float,
            colorArgb: Int,
            uvBox: UvBox? = null
        ) {
            val hw = w * 0.5f
            val hh = h * 0.5f
            val hd = d * 0.5f
            val r = Color.red(colorArgb) / 255f
            val g = Color.green(colorArgb) / 255f
            val b = Color.blue(colorArgb) / 255f
            val a = Color.alpha(colorArgb) / 255f

            val x0 = cx - hw; val x1 = cx + hw
            val y0 = cy - hh; val y1 = cy + hh
            val z0 = cz - hd; val z1 = cz + hd

            // Front (+Z)
            val fUv = uvBox?.front ?: floatArrayOf(0f, 0f, 1f, 1f)
            addQuad(m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, fUv, r, g, b, a)
            // Back (-Z)
            val bUv = uvBox?.back ?: floatArrayOf(0f, 0f, 1f, 1f)
            addQuad(m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, bUv, r, g, b, a)
            // Top (+Y)
            val tUv = uvBox?.top ?: floatArrayOf(0f, 0f, 1f, 1f)
            addQuad(m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, tUv, r, g, b, a)
            // Bottom (-Y)
            val btUv = uvBox?.bottom ?: floatArrayOf(0f, 0f, 1f, 1f)
            addQuad(m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, btUv, r, g, b, a)
            // Right (+X)
            val rUv = uvBox?.right ?: floatArrayOf(0f, 0f, 1f, 1f)
            addQuad(m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, rUv, r, g, b, a)
            // Left (-X)
            val lUv = uvBox?.left ?: floatArrayOf(0f, 0f, 1f, 1f)
            addQuad(m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, lUv, r, g, b, a)
        }

        private fun addQuad(
            m: FloatArray,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float,
            uv: FloatArray,
            r: Float, g: Float, b: Float, a: Float
        ) {
            val n = transformNormal(m, nx, ny, nz)
            val p0 = transformPt(m, x0, y0, z0)
            val p1 = transformPt(m, x1, y1, z1)
            val p2 = transformPt(m, x2, y2, z2)
            val p3 = transformPt(m, x3, y3, z3)

            val u0 = uv[0]; val v0 = uv[1]; val u1 = uv[2]; val v1 = uv[3]
            // Tri 1: 0, 1, 2
            pushVert(p0[0], p0[1], p0[2], n[0], n[1], n[2], u0, v1, r, g, b, a)
            pushVert(p1[0], p1[1], p1[2], n[0], n[1], n[2], u1, v1, r, g, b, a)
            pushVert(p2[0], p2[1], p2[2], n[0], n[1], n[2], u1, v0, r, g, b, a)
            // Tri 2: 0, 2, 3
            pushVert(p0[0], p0[1], p0[2], n[0], n[1], n[2], u0, v1, r, g, b, a)
            pushVert(p2[0], p2[1], p2[2], n[0], n[1], n[2], u1, v0, r, g, b, a)
            pushVert(p3[0], p3[1], p3[2], n[0], n[1], n[2], u0, v0, r, g, b, a)
        }

        fun addDoubleSidedQuad(
            m: FloatArray,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float,
            uv: FloatArray,
            r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f
        ) {
            addQuad(m, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, uv, r, g, b, a)
            addQuad(m, x1, y1, z1, x0, y0, z0, x3, y3, z3, x2, y2, z2, -nx, -ny, -nz, uv, r, g, b, a)
        }

        private fun pushVert(
            x: Float, y: Float, z: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float,
            r: Float, g: Float, b: Float, a: Float
        ) {
            if ((count + 1) * FLOATS_PER_VERTEX > data.size) {
                data = data.copyOf(data.size * 2)
            }
            var p = count * FLOATS_PER_VERTEX
            data[p++] = x; data[p++] = y; data[p++] = z
            data[p++] = nx; data[p++] = ny; data[p++] = nz
            data[p++] = u; data[p++] = v
            data[p++] = r; data[p++] = g; data[p++] = b; data[p] = a
            count++
        }

        fun toBuffer(): Pair<FloatBuffer, Int> {
            val buf = ByteBuffer.allocateDirect(count * FLOATS_PER_VERTEX * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
            buf.put(data, 0, count * FLOATS_PER_VERTEX)
            buf.position(0)
            return buf to count
        }

        private fun transformPt(m: FloatArray, x: Float, y: Float, z: Float): FloatArray {
            val res = FloatArray(4)
            Matrix.multiplyMV(res, 0, m, 0, floatArrayOf(x, y, z, 1f), 0)
            return res
        }

        private fun transformNormal(m: FloatArray, nx: Float, ny: Float, nz: Float): FloatArray {
            val res = FloatArray(4)
            Matrix.multiplyMV(res, 0, m, 0, floatArrayOf(nx, ny, nz, 0f), 0)
            val len = kotlin.math.sqrt(res[0] * res[0] + res[1] * res[1] + res[2] * res[2]).coerceAtLeast(1e-5f)
            return floatArrayOf(res[0] / len, res[1] / len, res[2] / len)
        }
    }

    private data class UvBox(
        val top: FloatArray,
        val bottom: FloatArray,
        val right: FloatArray,
        val front: FloatArray,
        val left: FloatArray,
        val back: FloatArray
    )

    private fun mcSkinUvBox(ox: Int, oy: Int, w: Int, h: Int, d: Int): UvBox {
        fun rect(x: Int, y: Int, rw: Int, rh: Int): FloatArray = floatArrayOf(
            x / 64f + 0.001f,
            y / 64f + 0.001f,
            (x + rw) / 64f - 0.001f,
            (y + rh) / 64f - 0.001f
        )
        return UvBox(
            top = rect(ox + d, oy, w, d),
            bottom = rect(ox + d + w, oy, w, d),
            right = rect(ox, oy + d, d, h),
            front = rect(ox + d, oy + d, w, h),
            left = rect(ox + d + w, oy + d, d, h),
            back = rect(ox + d + w + d, oy + d, w, h)
        )
    }

    private fun mcSkinSplitHalfUvBox(ox: Int, oy: Int, w: Int, h: Int, d: Int, isUpper: Boolean): UvBox {
        fun rect(x: Int, y: Int, rw: Int, rh: Int): FloatArray = floatArrayOf(
            x / 64f + 0.001f,
            y / 64f + 0.001f,
            (x + rw) / 64f - 0.001f,
            (y + rh) / 64f - 0.001f
        )
        val halfH = h / 2
        val rowY = if (isUpper) oy + d else oy + d + halfH
        return UvBox(
            top = if (isUpper) rect(ox + d, oy, w, d) else rect(ox + d, oy + d + halfH, w, 1),
            bottom = if (isUpper) rect(ox + d, oy + d + halfH - 1, w, 1) else rect(ox + d + w, oy, w, d),
            right = rect(ox, rowY, d, halfH),
            front = rect(ox + d, rowY, w, halfH),
            left = rect(ox + d + w, rowY, d, halfH),
            back = rect(ox + d + w + d, rowY, w, halfH)
        )
    }

    /**
     * Builds mesh vertices in object-local coordinates (feet at Y=0, height ~1.875 blocks for Steve).
     */
    fun buildObjectMesh(obj: SceneObject): Pair<FloatBuffer, Int> {
        val mesh = DynMesh()
        val identity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
        val px = 1f / 16f // 1 Minecraft pixel = 1/16 block

        when (obj.type) {
            SceneObjectType.CHARACTER -> buildCharacter(mesh, obj.pose, obj.slimModel, obj.showOuterLayer, px, obj.hiddenParts)
            SceneObjectType.MOB -> {
                val mob = runCatching { MobType.valueOf(obj.subType) }.getOrDefault(MobType.CREEPER)
                buildMob(mesh, identity, mob, px)
            }
            SceneObjectType.ITEM -> {
                val item = runCatching { ItemType.valueOf(obj.subType) }.getOrDefault(ItemType.DIAMOND_SWORD)
                buildItem(mesh, identity, item, px)
            }
            SceneObjectType.BLOCK -> {
                val bId = obj.subType.toShortOrNull() ?: BlockRegistry.GRASS_BLOCK
                val def = BlockRegistry.get(bId)
                val span = 1f / BlockTextureAtlas.GRID_COUNT
                fun tileRect(t: Int): FloatArray {
                    val col = t % BlockTextureAtlas.GRID_COUNT
                    val row = t / BlockTextureAtlas.GRID_COUNT
                    return floatArrayOf(col * span + 0.002f, row * span + 0.002f, (col + 1) * span - 0.002f, (row + 1) * span - 0.002f)
                }
                when {
                    bId == BlockRegistry.TORCH -> {
                        val col = def.sideTile % BlockTextureAtlas.GRID_COUNT
                        val row = def.sideTile / BlockTextureAtlas.GRID_COUNT
                        val stickUv = floatArrayOf(
                            (col + 7f / 16f) * span + 0.001f,
                            (row + 7f / 16f) * span,
                            (col + 9f / 16f) * span - 0.001f,
                            (row + 16f / 16f) * span - 0.001f
                        )
                        val flameUv = floatArrayOf(
                            (col + 7f / 16f) * span + 0.001f,
                            (row + 4f / 16f) * span + 0.001f,
                            (col + 9f / 16f) * span - 0.001f,
                            (row + 6.5f / 16f) * span
                        )
                        mesh.addBox(identity, 0f, 5f * px, 0f, 2f * px, 10f * px, 2f * px, Color.WHITE,
                            UvBox(flameUv, stickUv, stickUv, stickUv, stickUv, stickUv))
                        mesh.addBox(identity, 0f, 11.2f * px, 0f, 2.3f * px, 2.5f * px, 2.3f * px, Color.WHITE,
                            UvBox(flameUv, flameUv, flameUv, flameUv, flameUv, flameUv))
                    }
                    BlockRegistry.isNonCubeMesh(bId) -> {
                        val rect = tileRect(def.sideTile)
                        val inset = 0.36f
                        mesh.addDoubleSidedQuad(identity, -inset, 0f, -inset, inset, 0f, inset, inset, 0.9f, inset, -inset, 0.9f, -inset, 0.707f, 0.2f, -0.707f, rect)
                        mesh.addDoubleSidedQuad(identity, -inset, 0f, inset, inset, 0f, -inset, inset, 0.9f, -inset, -inset, 0.9f, inset, 0.707f, 0.2f, 0.707f, rect)
                    }
                    else -> {
                        val uv = UvBox(
                            top = tileRect(def.topTile),
                            bottom = tileRect(def.bottomTile),
                            right = tileRect(def.sideTile),
                            front = tileRect(def.sideTile),
                            left = tileRect(def.sideTile),
                            back = tileRect(def.sideTile)
                        )
                        mesh.addBox(identity, 0f, 0.5f, 0f, 1f, 1f, 1f, Color.WHITE, uv)
                    }
                }
            }
            SceneObjectType.PROP -> {
                val prop = runCatching { PropType.valueOf(obj.subType) }.getOrDefault(PropType.CHEST)
                buildProp(mesh, identity, prop, px)
            }
            SceneObjectType.LIGHT -> {
                // Glowing Light Element orb + dark iron stand socket
                mesh.addBox(identity, 0f, 0.45f, 0f, 0.42f, 0.42f, 0.42f, obj.lightColorArgb, null)
                mesh.addBox(identity, 0f, 0.16f, 0f, 0.22f, 0.16f, 0.22f, 0xFF282C2E.toInt(), null)
            }
            SceneObjectType.CUSTOM_MODEL -> {
                return CustomModelLoader.loadMeshBuffer(obj.customModelPath)
            }
        }
        return mesh.toBuffer()
    }

    /**
     * Local object-space center of a BodyPart for gizmo placement and ray picking.
     */
    fun bodyPartLocalAnchor(part: com.example.model.BodyPart, pose: PoseJoints): Vec3 {
        val px = 1f / 16f
        return when (part) {
            com.example.model.BodyPart.HEAD -> Vec3(pose.headPosX, 28f * px + pose.headPosY, pose.headPosZ)
            com.example.model.BodyPart.BODY -> Vec3(pose.bodyPosX, 18f * px + pose.bodyPosY, pose.bodyPosZ)
            com.example.model.BodyPart.RIGHT_ARM -> Vec3(-6f * px + pose.rightArmPosX, 19f * px + pose.rightArmPosY, pose.rightArmPosZ)
            com.example.model.BodyPart.RIGHT_FOREARM -> Vec3(-6f * px + pose.rightArmPosX, 14f * px + pose.rightArmPosY, pose.rightArmPosZ)
            com.example.model.BodyPart.LEFT_ARM -> Vec3(6f * px + pose.leftArmPosX, 19f * px + pose.leftArmPosY, pose.leftArmPosZ)
            com.example.model.BodyPart.LEFT_FOREARM -> Vec3(6f * px + pose.leftArmPosX, 14f * px + pose.leftArmPosY, pose.leftArmPosZ)
            com.example.model.BodyPart.RIGHT_LEG -> Vec3(-2f * px + pose.rightLegPosX, 8f * px + pose.rightLegPosY, pose.rightLegPosZ)
            com.example.model.BodyPart.RIGHT_SHIN -> Vec3(-2f * px + pose.rightLegPosX, 3f * px + pose.rightLegPosY, pose.rightLegPosZ)
            com.example.model.BodyPart.LEFT_LEG -> Vec3(2f * px + pose.leftLegPosX, 8f * px + pose.leftLegPosY, pose.leftLegPosZ)
            com.example.model.BodyPart.LEFT_SHIN -> Vec3(2f * px + pose.leftLegPosX, 3f * px + pose.leftLegPosY, pose.leftLegPosZ)
            com.example.model.BodyPart.ALL -> Vec3(0f, 1.0f, 0f)
        }
    }

    private fun buildCharacter(
        mesh: DynMesh,
        pose: PoseJoints,
        slim: Boolean,
        showOuterLayer: Boolean,
        px: Float,
        hiddenParts: Set<String> = emptySet()
    ) {
        val armW = if (slim) 3 else 4
        val root = FloatArray(16).apply {
            Matrix.setIdentityM(this, 0)
            Matrix.translateM(this, 0, pose.bodyPosX, 12f * px + pose.bodyPosY, pose.bodyPosZ)
            Matrix.rotateM(this, 0, pose.bodyY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.bodyX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.bodyZ, 0f, 0f, 1f)
        }

        // Torso / Stomach (8x12x4) + Jacket outer layer (16, 32)
        val torsoM = FloatArray(16).apply {
            System.arraycopy(root, 0, this, 0, 16)
            Matrix.translateM(this, 0, 0f, 6f * px, 0f)
            Matrix.scaleM(
                this, 0,
                pose.bodyScaleX.coerceIn(0.25f, 3f),
                pose.bodyScaleY.coerceIn(0.25f, 3f),
                pose.bodyScaleZ.coerceIn(0.25f, 3f)
            )
            Matrix.translateM(this, 0, 0f, -6f * px, 0f)
        }
        if (!hiddenParts.contains("BODY")) {
            mesh.addBox(torsoM, 0f, 6f * px, 0f, 8f * px, 12f * px, 4f * px, Color.WHITE, mcSkinUvBox(16, 16, 8, 12, 4))
        }
        if (showOuterLayer && !hiddenParts.contains("BODY_LAYER")) {
            mesh.addBox(torsoM, 0f, 6f * px, 0f, 8.6f * px, 12.6f * px, 4.6f * px, Color.WHITE, mcSkinUvBox(16, 32, 8, 12, 4))
        }

        // Head (8x8x8) + Hat outer layer (32, 0)
        val headM = FloatArray(16).apply {
            System.arraycopy(root, 0, this, 0, 16)
            Matrix.translateM(this, 0, pose.headPosX, 12f * px + pose.headPosY, pose.headPosZ)
            Matrix.rotateM(this, 0, pose.headY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.headX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.headZ, 0f, 0f, 1f)
            Matrix.scaleM(
                this, 0,
                pose.headScaleX.coerceIn(0.25f, 3f),
                pose.headScaleY.coerceIn(0.25f, 3f),
                pose.headScaleZ.coerceIn(0.25f, 3f)
            )
        }
        mesh.addBox(headM, 0f, 4f * px, 0f, 8f * px, 8f * px, 8f * px, Color.WHITE, mcSkinUvBox(0, 0, 8, 8, 8))
        if (showOuterLayer) {
            mesh.addBox(headM, 0f, 4f * px, 0f, 8.95f * px, 8.95f * px, 8.95f * px, Color.WHITE, mcSkinUvBox(32, 0, 8, 8, 8))
        }

        // Right Arm (split at elbow into upper 6px + lower forearm 6px) + R-Sleeve outer layer (40, 32)
        val rArmM = FloatArray(16).apply {
            System.arraycopy(root, 0, this, 0, 16)
            Matrix.translateM(this, 0, -(4f + armW * 0.5f) * px + pose.rightArmPosX, 10f * px + pose.rightArmPosY, pose.rightArmPosZ)
            Matrix.rotateM(this, 0, pose.rightArmY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.rightArmX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.rightArmZ, 0f, 0f, 1f)
            Matrix.scaleM(
                this, 0,
                pose.rightArmScaleX.coerceIn(0.25f, 3f),
                pose.rightArmScaleY.coerceIn(0.25f, 3f),
                pose.rightArmScaleZ.coerceIn(0.25f, 3f)
            )
        }
        mesh.addBox(rArmM, 0f, -1f * px, 0f, armW * px, 6f * px, 4f * px, Color.WHITE, mcSkinSplitHalfUvBox(40, 16, armW, 12, 4, true))
        if (showOuterLayer) {
            mesh.addBox(rArmM, 0f, -1f * px, 0f, (armW + 0.55f) * px, 6.3f * px, 4.55f * px, Color.WHITE, mcSkinSplitHalfUvBox(40, 32, armW, 12, 4, true))
        }
        val rForearmM = FloatArray(16).apply {
            System.arraycopy(rArmM, 0, this, 0, 16)
            Matrix.translateM(this, 0, 0f, -4f * px, 0f)
            Matrix.rotateM(this, 0, pose.rightForearmY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.rightForearmX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.rightForearmZ, 0f, 0f, 1f)
        }
        mesh.addBox(rForearmM, 0f, -3f * px, 0f, armW * px, 6f * px, 4f * px, Color.WHITE, mcSkinSplitHalfUvBox(40, 16, armW, 12, 4, false))
        if (showOuterLayer) {
            mesh.addBox(rForearmM, 0f, -3f * px, 0f, (armW + 0.55f) * px, 6.3f * px, 4.55f * px, Color.WHITE, mcSkinSplitHalfUvBox(40, 32, armW, 12, 4, false))
        }

        // Left Arm (split at elbow) + L-Sleeve outer layer (48, 48)
        val lArmM = FloatArray(16).apply {
            System.arraycopy(root, 0, this, 0, 16)
            Matrix.translateM(this, 0, (4f + armW * 0.5f) * px + pose.leftArmPosX, 10f * px + pose.leftArmPosY, pose.leftArmPosZ)
            Matrix.rotateM(this, 0, pose.leftArmY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.leftArmX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.leftArmZ, 0f, 0f, 1f)
            Matrix.scaleM(
                this, 0,
                pose.leftArmScaleX.coerceIn(0.25f, 3f),
                pose.leftArmScaleY.coerceIn(0.25f, 3f),
                pose.leftArmScaleZ.coerceIn(0.25f, 3f)
            )
        }
        mesh.addBox(lArmM, 0f, -1f * px, 0f, armW * px, 6f * px, 4f * px, Color.WHITE, mcSkinSplitHalfUvBox(32, 48, armW, 12, 4, true))
        if (showOuterLayer) {
            mesh.addBox(lArmM, 0f, -1f * px, 0f, (armW + 0.55f) * px, 6.3f * px, 4.55f * px, Color.WHITE, mcSkinSplitHalfUvBox(48, 48, armW, 12, 4, true))
        }
        val lForearmM = FloatArray(16).apply {
            System.arraycopy(lArmM, 0, this, 0, 16)
            Matrix.translateM(this, 0, 0f, -4f * px, 0f)
            Matrix.rotateM(this, 0, pose.leftForearmY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.leftForearmX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.leftForearmZ, 0f, 0f, 1f)
        }
        mesh.addBox(lForearmM, 0f, -3f * px, 0f, armW * px, 6f * px, 4f * px, Color.WHITE, mcSkinSplitHalfUvBox(32, 48, armW, 12, 4, false))
        if (showOuterLayer) {
            mesh.addBox(lForearmM, 0f, -3f * px, 0f, (armW + 0.55f) * px, 6.3f * px, 4.55f * px, Color.WHITE, mcSkinSplitHalfUvBox(48, 48, armW, 12, 4, false))
        }

        // Right Leg (split at knee into upper thigh 6px + lower shin 6px) + R-Pant outer layer (0, 32)
        val rLegM = FloatArray(16).apply {
            Matrix.setIdentityM(this, 0)
            Matrix.translateM(this, 0, -2f * px + pose.rightLegPosX, 12f * px + pose.rightLegPosY, pose.rightLegPosZ)
            Matrix.rotateM(this, 0, pose.rightLegY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.rightLegX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.rightLegZ, 0f, 0f, 1f)
            Matrix.scaleM(
                this, 0,
                pose.rightLegScaleX.coerceIn(0.25f, 3f),
                pose.rightLegScaleY.coerceIn(0.25f, 3f),
                pose.rightLegScaleZ.coerceIn(0.25f, 3f)
            )
        }
        mesh.addBox(rLegM, 0f, -3f * px, 0f, 4f * px, 6f * px, 4f * px, Color.WHITE, mcSkinSplitHalfUvBox(0, 16, 4, 12, 4, true))
        if (showOuterLayer) {
            mesh.addBox(rLegM, 0f, -3f * px, 0f, 4.55f * px, 6.3f * px, 4.55f * px, Color.WHITE, mcSkinSplitHalfUvBox(0, 32, 4, 12, 4, true))
        }
        val rShinM = FloatArray(16).apply {
            System.arraycopy(rLegM, 0, this, 0, 16)
            Matrix.translateM(this, 0, 0f, -6f * px, 0f)
            Matrix.rotateM(this, 0, pose.rightShinY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.rightShinX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.rightShinZ, 0f, 0f, 1f)
        }
        mesh.addBox(rShinM, 0f, -3f * px, 0f, 4f * px, 6f * px, 4f * px, Color.WHITE, mcSkinSplitHalfUvBox(0, 16, 4, 12, 4, false))
        if (showOuterLayer) {
            mesh.addBox(rShinM, 0f, -3f * px, 0f, 4.55f * px, 6.3f * px, 4.55f * px, Color.WHITE, mcSkinSplitHalfUvBox(0, 32, 4, 12, 4, false))
        }

        // Left Leg (split at knee) + L-Pant outer layer (0, 48)
        val lLegM = FloatArray(16).apply {
            Matrix.setIdentityM(this, 0)
            Matrix.translateM(this, 0, 2f * px + pose.leftLegPosX, 12f * px + pose.leftLegPosY, pose.leftLegPosZ)
            Matrix.rotateM(this, 0, pose.leftLegY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.leftLegX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.leftLegZ, 0f, 0f, 1f)
            Matrix.scaleM(
                this, 0,
                pose.leftLegScaleX.coerceIn(0.25f, 3f),
                pose.leftLegScaleY.coerceIn(0.25f, 3f),
                pose.leftLegScaleZ.coerceIn(0.25f, 3f)
            )
        }
        mesh.addBox(lLegM, 0f, -3f * px, 0f, 4f * px, 6f * px, 4f * px, Color.WHITE, mcSkinSplitHalfUvBox(16, 48, 4, 12, 4, true))
        if (showOuterLayer) {
            mesh.addBox(lLegM, 0f, -3f * px, 0f, 4.55f * px, 6.3f * px, 4.55f * px, Color.WHITE, mcSkinSplitHalfUvBox(0, 48, 4, 12, 4, true))
        }
        val lShinM = FloatArray(16).apply {
            System.arraycopy(lLegM, 0, this, 0, 16)
            Matrix.translateM(this, 0, 0f, -6f * px, 0f)
            Matrix.rotateM(this, 0, pose.leftShinY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.leftShinX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.leftShinZ, 0f, 0f, 1f)
        }
        mesh.addBox(lShinM, 0f, -3f * px, 0f, 4f * px, 6f * px, 4f * px, Color.WHITE, mcSkinSplitHalfUvBox(16, 48, 4, 12, 4, false))
        if (showOuterLayer) {
            mesh.addBox(lShinM, 0f, -3f * px, 0f, 4.55f * px, 6.3f * px, 4.55f * px, Color.WHITE, mcSkinSplitHalfUvBox(0, 48, 4, 12, 4, false))
        }
    }

    /**
     * Computes local hand attachment matrix at the character's right forearm grip for held items.
     */
    fun computeRightHandTransform(obj: SceneObject): FloatArray {
        val px = 1f / 16f
        val armW = if (obj.slimModel) 3 else 4
        val pose = obj.pose
        val m = FloatArray(16).apply {
            Matrix.setIdentityM(this, 0)
            Matrix.translateM(this, 0, pose.bodyPosX, 12f * px + pose.bodyPosY, pose.bodyPosZ)
            Matrix.rotateM(this, 0, pose.bodyY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.bodyX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.bodyZ, 0f, 0f, 1f)
            Matrix.translateM(this, 0, -(4f + armW * 0.5f) * px + pose.rightArmPosX, 10f * px + pose.rightArmPosY, pose.rightArmPosZ)
            Matrix.rotateM(this, 0, pose.rightArmY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.rightArmX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.rightArmZ, 0f, 0f, 1f)
            Matrix.scaleM(
                this, 0,
                pose.rightArmScaleX.coerceIn(0.25f, 3f),
                pose.rightArmScaleY.coerceIn(0.25f, 3f),
                pose.rightArmScaleZ.coerceIn(0.25f, 3f)
            )
            Matrix.translateM(this, 0, 0f, -4f * px, 0f)
            Matrix.rotateM(this, 0, pose.rightForearmY, 0f, 1f, 0f)
            Matrix.rotateM(this, 0, pose.rightForearmX, 1f, 0f, 0f)
            Matrix.rotateM(this, 0, pose.rightForearmZ, 0f, 0f, 1f)
            Matrix.translateM(this, 0, 0f, -5.2f * px, 1.2f * px)
            Matrix.rotateM(this, 0, 75f, 1f, 0f, 0f)
            Matrix.scaleM(this, 0, 0.78f, 0.78f, 0.78f)
        }
        return m
    }

    fun buildStandaloneItemMesh(item: ItemType): Pair<FloatBuffer, Int> {
        val mesh = DynMesh()
        val identity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
        buildItem(mesh, identity, item, 1f / 16f)
        return mesh.toBuffer()
    }

    data class SkinHitResult(val texX: Int, val texY: Int, val partName: String)

    private data class CharacterHitBox(
        val partName: String,
        val cx: Float, val cy: Float, val cz: Float,
        val w: Float, val h: Float, val d: Float,
        val uvOx: Int, val uvOy: Int, val uvW: Int, val uvH: Int, val uvD: Int
    )

    /**
     * Raycasts a 3D ray against a neutral-pose character (at charPos/rotY=0) and maps the exact hit face & point
     * onto 64x64 Minecraft skin texture coordinates for direct 3D finger painting.
     */
    fun raycastCharacterSkinUv(
        ray: Ray,
        slim: Boolean,
        charPosX: Float = 0f,
        charPosY: Float = 0f,
        charPosZ: Float = 0f
    ): SkinHitResult? {
        val px = 1f / 16f
        val armW = if (slim) 3 else 4
        val boxes = listOf(
            CharacterHitBox("Head", 0f, 28f * px, 0f, 8f * px, 8f * px, 8f * px, 0, 0, 8, 8, 8),
            CharacterHitBox("Torso", 0f, 18f * px, 0f, 8f * px, 12f * px, 4f * px, 16, 16, 8, 12, 4),
            CharacterHitBox("Right Arm", -(4f + armW * 0.5f) * px, 18f * px, 0f, armW * px, 12f * px, 4f * px, 40, 16, armW, 12, 4),
            CharacterHitBox("Left Arm", (4f + armW * 0.5f) * px, 18f * px, 0f, armW * px, 12f * px, 4f * px, 32, 48, armW, 12, 4),
            CharacterHitBox("Right Leg", -2f * px, 6f * px, 0f, 4f * px, 12f * px, 4f * px, 0, 16, 4, 12, 4),
            CharacterHitBox("Left Leg", 2f * px, 6f * px, 0f, 4f * px, 12f * px, 4f * px, 16, 48, 4, 12, 4)
        )

        val localOrigin = Vec3(ray.origin.x - charPosX, ray.origin.y - charPosY, ray.origin.z - charPosZ)
        val localRay = Ray(localOrigin, ray.direction)

        var bestT = Float.MAX_VALUE
        var bestHit: SkinHitResult? = null

        for (b in boxes) {
            val x0 = b.cx - b.w * 0.5f
            val x1 = b.cx + b.w * 0.5f
            val y0 = b.cy - b.h * 0.5f
            val y1 = b.cy + b.h * 0.5f
            val z0 = b.cz - b.d * 0.5f
            val z1 = b.cz + b.d * 0.5f

            val t = Math3D.rayIntersectsAabb(localRay, Vec3(x0, y0, z0), Vec3(x1, y1, z1)) ?: continue
            if (t >= bestT) continue

            val hx = localOrigin.x + localRay.direction.x * t
            val hy = localOrigin.y + localRay.direction.y * t
            val hz = localOrigin.z + localRay.direction.z * t

            val dFront = kotlin.math.abs(hz - z1)
            val dBack = kotlin.math.abs(hz - z0)
            val dTop = kotlin.math.abs(hy - y1)
            val dBottom = kotlin.math.abs(hy - y0)
            val dRight = kotlin.math.abs(hx - x1)
            val dLeft = kotlin.math.abs(hx - x0)

            val minFace = minOf(dFront, dBack, dTop, dBottom, dRight, dLeft)

            val uvData = when (minFace) {
                dFront -> floatArrayOf(
                    (b.uvOx + b.uvD).toFloat(),
                    (b.uvOy + b.uvD).toFloat(),
                    b.uvW.toFloat(),
                    b.uvH.toFloat(),
                    ((hx - x0) / (x1 - x0)).coerceIn(0f, 0.9999f),
                    (1f - (hy - y0) / (y1 - y0)).coerceIn(0f, 0.9999f)
                )
                dBack -> floatArrayOf(
                    (b.uvOx + b.uvD + b.uvW + b.uvD).toFloat(),
                    (b.uvOy + b.uvD).toFloat(),
                    b.uvW.toFloat(),
                    b.uvH.toFloat(),
                    (1f - (hx - x0) / (x1 - x0)).coerceIn(0f, 0.9999f),
                    (1f - (hy - y0) / (y1 - y0)).coerceIn(0f, 0.9999f)
                )
                dTop -> floatArrayOf(
                    (b.uvOx + b.uvD).toFloat(),
                    b.uvOy.toFloat(),
                    b.uvW.toFloat(),
                    b.uvD.toFloat(),
                    ((hx - x0) / (x1 - x0)).coerceIn(0f, 0.9999f),
                    ((hz - z0) / (z1 - z0)).coerceIn(0f, 0.9999f)
                )
                dBottom -> floatArrayOf(
                    (b.uvOx + b.uvD + b.uvW).toFloat(),
                    b.uvOy.toFloat(),
                    b.uvW.toFloat(),
                    b.uvD.toFloat(),
                    ((hx - x0) / (x1 - x0)).coerceIn(0f, 0.9999f),
                    (1f - (hz - z0) / (z1 - z0)).coerceIn(0f, 0.9999f)
                )
                dRight -> floatArrayOf(
                    b.uvOx.toFloat(),
                    (b.uvOy + b.uvD).toFloat(),
                    b.uvD.toFloat(),
                    b.uvH.toFloat(),
                    (1f - (hz - z0) / (z1 - z0)).coerceIn(0f, 0.9999f),
                    (1f - (hy - y0) / (y1 - y0)).coerceIn(0f, 0.9999f)
                )
                else -> floatArrayOf( // dLeft
                    (b.uvOx + b.uvD + b.uvW).toFloat(),
                    (b.uvOy + b.uvD).toFloat(),
                    b.uvD.toFloat(),
                    b.uvH.toFloat(),
                    ((hz - z0) / (z1 - z0)).coerceIn(0f, 0.9999f),
                    (1f - (hy - y0) / (y1 - y0)).coerceIn(0f, 0.9999f)
                )
            }

            val tx = (uvData[0].toInt() + (uvData[4] * uvData[2]).toInt()).coerceIn(0, 63)
            val ty = (uvData[1].toInt() + (uvData[5] * uvData[3]).toInt()).coerceIn(0, 63)
            bestT = t
            bestHit = SkinHitResult(tx, ty, b.partName)
        }

        return bestHit
    }

    private fun buildMob(mesh: DynMesh, m: FloatArray, mob: MobType, px: Float) {
        val c1 = mob.primaryColor
        val c2 = mob.accentColor
        when (mob) {
            MobType.CREEPER -> {
                mesh.addBox(m, -2f * px, 3f * px, 3f * px, 4f * px, 6f * px, 4f * px, c1)
                mesh.addBox(m, 2f * px, 3f * px, 3f * px, 4f * px, 6f * px, 4f * px, c1)
                mesh.addBox(m, -2f * px, 3f * px, -3f * px, 4f * px, 6f * px, 4f * px, c1)
                mesh.addBox(m, 2f * px, 3f * px, -3f * px, 4f * px, 6f * px, 4f * px, c1)
                mesh.addBox(m, 0f, 12f * px, 0f, 8f * px, 12f * px, 4f * px, c1)
                mesh.addBox(m, 0f, 22f * px, 0f, 8f * px, 8f * px, 8f * px, c1)
                // Eyes & mouth
                mesh.addBox(m, -2f * px, 23f * px, 4.1f * px, 2f * px, 2f * px, 0.3f * px, c2)
                mesh.addBox(m, 2f * px, 23f * px, 4.1f * px, 2f * px, 2f * px, 0.3f * px, c2)
                mesh.addBox(m, 0f, 20.5f * px, 4.1f * px, 3f * px, 2f * px, 0.3f * px, c2)
            }
            MobType.ENDERMAN -> {
                mesh.addBox(m, -2f * px, 12f * px, 0f, 2f * px, 24f * px, 2f * px, c1)
                mesh.addBox(m, 2f * px, 12f * px, 0f, 2f * px, 24f * px, 2f * px, c1)
                mesh.addBox(m, 0f, 30f * px, 0f, 8f * px, 12f * px, 4f * px, c1)
                mesh.addBox(m, -5f * px, 24f * px, 0f, 2f * px, 24f * px, 2f * px, c1)
                mesh.addBox(m, 5f * px, 24f * px, 0f, 2f * px, 24f * px, 2f * px, c1)
                mesh.addBox(m, 0f, 40f * px, 0f, 8f * px, 8f * px, 8f * px, c1)
                mesh.addBox(m, -2f * px, 40f * px, 4.1f * px, 2f * px, 1f * px, 0.3f * px, c2)
                mesh.addBox(m, 2f * px, 40f * px, 4.1f * px, 2f * px, 1f * px, 0.3f * px, c2)
            }
            MobType.PIG, MobType.COW, MobType.SHEEP -> {
                val bodyW = if (mob == MobType.SHEEP) 12f else 10f
                val bodyH = if (mob == MobType.PIG) 8f else 10f
                mesh.addBox(m, -3f * px, 3f * px, 5f * px, 4f * px, 6f * px, 4f * px, c2)
                mesh.addBox(m, 3f * px, 3f * px, 5f * px, 4f * px, 6f * px, 4f * px, c2)
                mesh.addBox(m, -3f * px, 3f * px, -5f * px, 4f * px, 6f * px, 4f * px, c2)
                mesh.addBox(m, 3f * px, 3f * px, -5f * px, 4f * px, 6f * px, 4f * px, c2)
                mesh.addBox(m, 0f, (6f + bodyH * 0.5f) * px, 0f, bodyW * px, bodyH * px, 16f * px, c1)
                mesh.addBox(m, 0f, (8f + bodyH * 0.5f) * px, 10f * px, 8f * px, 8f * px, 8f * px, c2)
            }
            MobType.CHICKEN -> {
                mesh.addBox(m, -1.5f * px, 2.5f * px, 0f, 1.5f * px, 5f * px, 1.5f * px, c2)
                mesh.addBox(m, 1.5f * px, 2.5f * px, 0f, 1.5f * px, 5f * px, 1.5f * px, c2)
                mesh.addBox(m, 0f, 8f * px, 0f, 6f * px, 6f * px, 8f * px, c1)
                mesh.addBox(m, 0f, 13f * px, 4f * px, 4f * px, 6f * px, 4f * px, c1)
                mesh.addBox(m, 0f, 12.5f * px, 7f * px, 4f * px, 2f * px, 2f * px, c2)
            }
            MobType.SPIDER -> {
                mesh.addBox(m, 0f, 5f * px, -4f * px, 10f * px, 8f * px, 12f * px, c1)
                mesh.addBox(m, 0f, 5f * px, 5f * px, 8f * px, 8f * px, 8f * px, c1)
                for (side in listOf(-1f, 1f)) {
                    for (leg in -1..2) {
                        mesh.addBox(m, side * 9f * px, 4f * px, leg * 3f * px, 10f * px, 2f * px, 2f * px, c1)
                    }
                }
                mesh.addBox(m, -2f * px, 6f * px, 9.1f * px, 2f * px, 1.5f * px, 0.3f * px, c2)
                mesh.addBox(m, 2f * px, 6f * px, 9.1f * px, 2f * px, 1.5f * px, 0.3f * px, c2)
            }
            MobType.IRON_GOLEM -> {
                mesh.addBox(m, -4f * px, 8f * px, 0f, 6f * px, 16f * px, 5f * px, c1)
                mesh.addBox(m, 4f * px, 8f * px, 0f, 6f * px, 16f * px, 5f * px, c1)
                mesh.addBox(m, 0f, 24f * px, 0f, 18f * px, 16f * px, 11f * px, c1)
                mesh.addBox(m, -11f * px, 18f * px, 0f, 4f * px, 26f * px, 6f * px, c1)
                mesh.addBox(m, 11f * px, 18f * px, 0f, 4f * px, 26f * px, 6f * px, c1)
                mesh.addBox(m, 0f, 36f * px, 1f * px, 8f * px, 10f * px, 8f * px, c1)
                mesh.addBox(m, 0f, 26f * px, 5.7f * px, 6f * px, 4f * px, 0.5f * px, c2)
            }
            else -> {
                // Zombie, Skeleton, Villager humanoid
                val w = if (mob == MobType.SKELETON) 2f * px else 4f * px
                mesh.addBox(m, -2f * px, 6f * px, 0f, w, 12f * px, w, c2)
                mesh.addBox(m, 2f * px, 6f * px, 0f, w, 12f * px, w, c2)
                mesh.addBox(m, 0f, 18f * px, 0f, 8f * px, 12f * px, 4f * px, c2)
                val armForward = if (mob == MobType.ZOMBIE || mob == MobType.SKELETON) 4f * px else 0f
                val armH = if (mob == MobType.ZOMBIE || mob == MobType.SKELETON) w else 12f * px
                val armD = if (mob == MobType.ZOMBIE || mob == MobType.SKELETON) 12f * px else w
                val armY = if (mob == MobType.ZOMBIE || mob == MobType.SKELETON) 22f * px else 18f * px
                mesh.addBox(m, -6f * px, armY, armForward, w, armH, armD, c1)
                mesh.addBox(m, 6f * px, armY, armForward, w, armH, armD, c1)
                mesh.addBox(m, 0f, 28f * px, 0f, 8f * px, if (mob == MobType.VILLAGER) 10f * px else 8f * px, 8f * px, c1)
            }
        }
    }

    private fun buildItem(mesh: DynMesh, m: FloatArray, item: ItemType, px: Float) {
        val c1 = item.primaryColor
        val c2 = item.handleColor
        when (item) {
            ItemType.DIAMOND_SWORD, ItemType.IRON_SWORD, ItemType.NETHERITE_SWORD -> {
                mesh.addBox(m, 0f, 2.5f * px, 0f, 1.5f * px, 5f * px, 1.5f * px, c2) // Handle
                mesh.addBox(m, 0f, 5.5f * px, 0f, 6f * px, 1.5f * px, 2f * px, c2) // Guard
                mesh.addBox(m, 0f, 12.2f * px, 0f, 2.5f * px, 12f * px, 1.1f * px, c1) // Blade
            }
            ItemType.DIAMOND_PICKAXE -> {
                mesh.addBox(m, 0f, 6f * px, 0f, 1.5f * px, 12f * px, 1.5f * px, c2)
                mesh.addBox(m, 0f, 12.8f * px, 0f, 10f * px, 2f * px, 1.6f * px, c1)
                mesh.addBox(m, -5.2f * px, 11.4f * px, 0f, 1.8f * px, 2.4f * px, 1.4f * px, c1)
                mesh.addBox(m, 5.2f * px, 11.4f * px, 0f, 1.8f * px, 2.4f * px, 1.4f * px, c1)
            }
            ItemType.IRON_AXE -> {
                mesh.addBox(m, 0f, 6f * px, 0f, 1.5f * px, 12f * px, 1.5f * px, c2)
                mesh.addBox(m, 2.7f * px, 11f * px, 0f, 5f * px, 5f * px, 1.6f * px, c1)
            }
            ItemType.WOODEN_SHOVEL -> {
                mesh.addBox(m, 0f, 5.5f * px, 0f, 1.5f * px, 11f * px, 1.5f * px, c2)
                mesh.addBox(m, 0f, 13f * px, 0f, 4.5f * px, 5f * px, 1.2f * px, c1)
            }
            ItemType.BOW -> {
                mesh.addBox(m, 2.2f * px, 8f * px, 0f, 1.4f * px, 12f * px, 1.4f * px, c1)
                mesh.addBox(m, 0.5f * px, 14.5f * px, 0f, 4f * px, 1.6f * px, 1.4f * px, c1)
                mesh.addBox(m, 0.5f * px, 1.5f * px, 0f, 4f * px, 1.6f * px, 1.4f * px, c1)
                mesh.addBox(m, -1.6f * px, 8f * px, 0f, 0.7f * px, 12.5f * px, 0.7f * px, c2)
            }
            ItemType.SHIELD -> {
                mesh.addBox(m, 0f, 8f * px, 0f, 10f * px, 16f * px, 1.5f * px, c1)
                mesh.addBox(m, 0f, 8f * px, 0.95f * px, 8f * px, 14f * px, 0.5f * px, c2)
                mesh.addBox(m, 0f, 8f * px, -1.2f * px, 2f * px, 6f * px, 1.2f * px, c2)
            }
            ItemType.GOLDEN_APPLE -> {
                mesh.addBox(m, 0f, 5.5f * px, 0f, 8f * px, 8f * px, 8f * px, c1)
                mesh.addBox(m, 0f, 10.5f * px, 0f, 1.4f * px, 2.4f * px, 1.4f * px, c2)
                mesh.addBox(m, 1.5f * px, 10.8f * px, 0f, 2.4f * px, 1.2f * px, 1.2f * px, 0xFF4CA832.toInt())
            }
            ItemType.TORCH -> {
                mesh.addBox(m, 0f, 5f * px, 0f, 2f * px, 10f * px, 2f * px, c2)
                mesh.addBox(m, 0f, 11.2f * px, 0f, 2.3f * px, 2.4f * px, 2.3f * px, c1)
                mesh.addBox(m, 0f, 13.0f * px, 0f, 1.4f * px, 1.4f * px, 1.4f * px, 0xFFFFF49C.toInt())
            }
            ItemType.TOTEM -> {
                mesh.addBox(m, 0f, 6f * px, 0f, 5f * px, 8f * px, 2f * px, c1)
                mesh.addBox(m, 0f, 11.5f * px, 0f, 6.5f * px, 5f * px, 2.2f * px, c1)
                mesh.addBox(m, -4.5f * px, 8.5f * px, 0f, 4f * px, 2.2f * px, 1.6f * px, c1)
                mesh.addBox(m, 4.5f * px, 8.5f * px, 0f, 4f * px, 2.2f * px, 1.6f * px, c1)
                mesh.addBox(m, -1.5f * px, 11.5f * px, 1.25f * px, 1.4f * px, 1.4f * px, 0.4f * px, c2)
                mesh.addBox(m, 1.5f * px, 11.5f * px, 1.25f * px, 1.4f * px, 1.4f * px, 0.4f * px, c2)
            }
        }
    }

    private fun buildProp(mesh: DynMesh, m: FloatArray, prop: PropType, px: Float) {
        val c = prop.primaryColor
        when (prop) {
            PropType.CHEST -> {
                mesh.addBox(m, 0f, 7f * px, 0f, 14f * px, 14f * px, 14f * px, c)
                mesh.addBox(m, 0f, 9f * px, 7.2f * px, 2f * px, 4f * px, 1f * px, 0xFFD9D9D9.toInt())
            }
            PropType.ARMOR_STAND -> {
                mesh.addBox(m, 0f, 1f * px, 0f, 12f * px, 2f * px, 12f * px, 0xFF7A7A7A.toInt())
                mesh.addBox(m, 0f, 14f * px, 0f, 2f * px, 24f * px, 2f * px, c)
                mesh.addBox(m, 0f, 20f * px, 0f, 14f * px, 2f * px, 2f * px, c)
            }
            PropType.OAK_DOOR -> {
                mesh.addBox(m, 0f, 16f * px, 0f, 16f * px, 32f * px, 3f * px, c)
            }
            PropType.LANTERN -> {
                mesh.addBox(m, 0f, 4f * px, 0f, 6f * px, 8f * px, 6f * px, 0xFF2B3036.toInt())
                mesh.addBox(m, 0f, 4f * px, 0f, 4f * px, 5f * px, 4f * px, c)
            }
            PropType.CAMPFIRE -> {
                mesh.addBox(m, 0f, 2f * px, -3f * px, 14f * px, 3f * px, 3f * px, 0xFF5C3E22.toInt())
                mesh.addBox(m, 0f, 2f * px, 3f * px, 14f * px, 3f * px, 3f * px, 0xFF5C3E22.toInt())
                mesh.addBox(m, 0f, 6f * px, 0f, 6f * px, 7f * px, 6f * px, c)
            }
            PropType.BANNER -> {
                mesh.addBox(m, 0f, 16f * px, -2f * px, 2f * px, 32f * px, 2f * px, 0xFF6B4828.toInt())
                mesh.addBox(m, 0f, 20f * px, 0.5f * px, 12f * px, 24f * px, 1f * px, c)
            }
        }
    }
}
