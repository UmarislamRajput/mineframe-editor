package com.example.render3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.model.BodyPart
import com.example.model.CameraSettings
import com.example.model.LightingPreset
import com.example.model.LightingSettings
import com.example.model.SceneObject
import com.example.model.SceneObjectType
import com.example.model.TransformTool
import com.example.model.WeatherMode
import com.example.textures.BlockTextureAtlas
import com.example.textures.SkinManager
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import javax.microedition.khronos.egl.EGLConfig as KhronosConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

data class RenderSceneSnapshot(
    val meshData: VoxelMeshData?,
    val objects: List<SceneObject>,
    val selectedObjectId: String?,
    val selectedBodyPart: BodyPart = BodyPart.ALL,
    val activeTransformTool: TransformTool,
    val camera: CameraSettings,
    val lighting: LightingSettings,
    val showGrid: Boolean,
    val worldSelectionBox: Pair<Vec3, Vec3>? = null
)

/**
 * Real-time OpenGL ES 3.0 Renderer for Minecraft worlds, characters, shadow mapping, gizmos, and offscreen 1080p export.
 */
class MinecraftGLRenderer(
    private val context: Context
) : GLSurfaceView.Renderer {

    @Volatile
    var snapshot: RenderSceneSnapshot = RenderSceneSnapshot(
        meshData = null,
        objects = emptyList(),
        selectedObjectId = null,
        activeTransformTool = TransformTool.SELECT,
        camera = CameraSettings(),
        lighting = LightingSettings(),
        showGrid = true
    )

    @Volatile
    private var pendingMeshData: VoxelMeshData? = null

    @Volatile
    var viewportWidth: Int = 1280
        private set
    @Volatile
    var viewportHeight: Int = 720
        private set

    val lastViewMatrix = FloatArray(16)
    val lastProjMatrix = FloatArray(16)

    private var mainProgram = 0
    private var shadowProgram = 0
    private var lineProgram = 0

    private var atlasTextureId = 0
    private var uploadedAtlasVersion = -1
    private var whiteTextureId = 0
    private val skinTextures = HashMap<String, Int>()

    private var shadowFbo = 0
    private var shadowDepthTex = 0
    private val shadowSize = 1024

    // GPU buffers for terrain
    private var opaqueVbo = 0
    private var opaqueIbo = 0
    private var opaqueIndexCount = 0
    private var transVbo = 0
    private var transIbo = 0
    private var transIndexCount = 0

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val lightViewMatrix = FloatArray(16)
    private val lightProjMatrix = FloatArray(16)
    private val lightVpMatrix = FloatArray(16)

    fun updateWorldMesh(mesh: VoxelMeshData?) {
        pendingMeshData = mesh
    }

    override fun onSurfaceCreated(gl: GL10?, config: KhronosConfig?) {
        skinTextures.clear()
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        mainProgram = compileProgram(MAIN_VS, MAIN_FS)
        shadowProgram = compileProgram(SHADOW_VS, SHADOW_FS)
        lineProgram = compileProgram(LINE_VS, LINE_FS)

        BlockTextureAtlas.init(context)
        atlasTextureId = uploadTexture(BlockTextureAtlas.getAtlasBitmap())
        uploadedAtlasVersion = BlockTextureAtlas.atlasVersion.value
        val whiteBmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        whiteTextureId = uploadTexture(whiteBmp)
        whiteBmp.recycle()

        initShadowFbo()
        val buffers = IntArray(4)
        GLES30.glGenBuffers(4, buffers, 0)
        opaqueVbo = buffers[0]
        opaqueIbo = buffers[1]
        transVbo = buffers[2]
        transIbo = buffers[3]

        snapshot.meshData?.let { uploadMeshToGpu(it) }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val currentAtlasVersion = BlockTextureAtlas.atlasVersion.value
        if (currentAtlasVersion != uploadedAtlasVersion) {
            if (atlasTextureId != 0) {
                GLES30.glDeleteTextures(1, intArrayOf(atlasTextureId), 0)
            }
            atlasTextureId = uploadTexture(BlockTextureAtlas.getAtlasBitmap())
            uploadedAtlasVersion = currentAtlasVersion
        }
        pendingMeshData?.let { mesh ->
            uploadMeshToGpu(mesh)
            pendingMeshData = null
        }
        renderFrame(viewportWidth, viewportHeight, snapshot)
        synchronized(lastViewMatrix) {
            System.arraycopy(viewMatrix, 0, lastViewMatrix, 0, 16)
            System.arraycopy(projMatrix, 0, lastProjMatrix, 0, 16)
        }
    }

    fun renderFrame(width: Int, height: Int, state: RenderSceneSnapshot) {
        val cam = state.camera
        val light = state.lighting
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()

        val camPos = Math3D.computeCameraPosition(
            cam.targetX, cam.targetY, cam.targetZ,
            cam.yaw, cam.pitch, cam.distance
        )
        Matrix.setLookAtM(
            viewMatrix, 0,
            camPos.x, camPos.y, camPos.z,
            cam.targetX, cam.targetY, cam.targetZ,
            0f, 1f, 0f
        )

        if (cam.orthographic) {
            val halfH = cam.distance * 0.42f
            val halfW = halfH * aspect
            Matrix.orthoM(projMatrix, 0, -halfW, halfW, -halfH, halfH, 0.5f, 400f)
        } else {
            Matrix.perspectiveM(projMatrix, 0, cam.fov.coerceIn(22f, 95f), aspect, 0.4f, 400f)
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val azRad = Math.toRadians(light.sunAzimuth.toDouble())
        val elRad = Math.toRadians(light.sunElevation.coerceIn(8f, 88f).toDouble())
        val sunDir = Vec3(
            (cos(elRad) * sin(azRad)).toFloat(),
            sin(elRad).toFloat(),
            (cos(elRad) * cos(azRad)).toFloat()
        ).normalized()

        // 1. Directional Shadow Pass
        if (light.shadowEnabled && shadowFbo != 0) {
            val sunPos = Vec3(cam.targetX, cam.targetY, cam.targetZ) + sunDir * 60f
            Matrix.setLookAtM(
                lightViewMatrix, 0,
                sunPos.x, sunPos.y, sunPos.z,
                cam.targetX, cam.targetY, cam.targetZ,
                0f, 1f, 0f
            )
            Matrix.orthoM(lightProjMatrix, 0, -45f, 45f, -45f, 45f, 5f, 160f)
            Matrix.multiplyMM(lightVpMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
            GLES30.glViewport(0, 0, shadowSize, shadowSize)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glCullFace(GLES30.GL_FRONT)
            drawShadowGeometry(state)
            GLES30.glCullFace(GLES30.GL_BACK)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        }

        // 2. Main Scene Pass
        GLES30.glViewport(0, 0, width, height)
        val sky = skyColorForLighting(light)
        GLES30.glClearColor(sky[0], sky[1], sky[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        GLES30.glUseProgram(mainProgram)
        setMainUniforms(light, sunDir, sky, camPos, state.objects)

        // Draw opaque terrain
        if (opaqueIndexCount > 0) {
            val identity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(mainProgram, "uModel"), 1, false, identity, 0)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uUseVertexColor"), 0f)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTextureId)
            drawVboTerrain(opaqueVbo, opaqueIbo, opaqueIndexCount)
        }

        // Draw placed 3D objects (Characters, Mobs, Blocks, Items, Props)
        for (obj in state.objects) {
            drawSceneObject(obj)
        }

        // Draw translucent water/glass pass
        if (transIndexCount > 0) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)
            val identity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(mainProgram, "uModel"), 1, false, identity, 0)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uUseVertexColor"), 0f)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTextureId)
            drawVboTerrain(transVbo, transIbo, transIndexCount)
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        // Draw Rain / Thunderstorm streaks in 3D space
        if (light.weather == WeatherMode.RAIN || light.weather == WeatherMode.THUNDERSTORM) {
            drawWeatherRain(camPos, light.weather == WeatherMode.THUNDERSTORM)
        }

        // Draw Grid floor, Selection wireframes, and 3D Transform Gizmos
        if (state.showGrid) {
            drawGridLines()
        }
        state.worldSelectionBox?.let { (minPt, maxPt) ->
            drawWireBox(minPt, maxPt, floatArrayOf(1f, 1f, 1f, 0.9f))
        }
        state.objects.find { it.id == state.selectedObjectId }?.let { sel ->
            drawSelectionAndGizmo(sel, state.selectedBodyPart, state.activeTransformTool)
        }
    }

    private fun setMainUniforms(
        light: LightingSettings,
        sunDir: Vec3,
        sky: FloatArray,
        camPos: Vec3,
        objects: List<SceneObject>
    ) {
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(mainProgram, "uVP"), 1, false, vpMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(mainProgram, "uLightVP"), 1, false, lightVpMatrix, 0)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(mainProgram, "uSunDir"), sunDir.x, sunDir.y, sunDir.z)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(mainProgram, "uSkyColor"), sky[0], sky[1], sky[2])
        GLES30.glUniform3f(GLES30.glGetUniformLocation(mainProgram, "uCamPos"), camPos.x, camPos.y, camPos.z)

        val stormMult = if (light.weather == WeatherMode.THUNDERSTORM) 0.55f else if (light.weather == WeatherMode.RAIN) 0.78f else 1.0f
        val flash = if (light.weather == WeatherMode.THUNDERSTORM && (System.currentTimeMillis() % 4800L) < 120L) 0.65f else 0f
        GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uSunIntensity"), light.sunIntensity * stormMult + flash)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uAmbient"), light.ambientIntensity + flash * 0.4f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uShadowEnabled"), if (light.shadowEnabled) 1f else 0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uShadowSoftness"), light.shadowSoftness)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uBrightness"), light.brightness)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uContrast"), light.contrast)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uFogDensity"), light.fogDensity + if (light.weather == WeatherMode.THUNDERSTORM) 0.25f else if (light.weather == WeatherMode.RAIN) 0.12f else 0f)

        // Upload up to 4 dynamic SceneObjectType.LIGHT point lights
        val lights = objects.filter { it.type == SceneObjectType.LIGHT }.take(4)
        val count = lights.size
        GLES30.glUniform1i(GLES30.glGetUniformLocation(mainProgram, "uPointLightCount"), count)
        val posArr = FloatArray(12)
        val colArr = FloatArray(12)
        val powArr = FloatArray(4)
        for (i in 0 until count) {
            val l = lights[i]
            posArr[i * 3] = l.transform.posX
            posArr[i * 3 + 1] = l.transform.posY + 0.45f
            posArr[i * 3 + 2] = l.transform.posZ
            colArr[i * 3] = Color.red(l.lightColorArgb) / 255f
            colArr[i * 3 + 1] = Color.green(l.lightColorArgb) / 255f
            colArr[i * 3 + 2] = Color.blue(l.lightColorArgb) / 255f
            powArr[i] = l.lightPower.coerceIn(0f, 100f)
        }
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(mainProgram, "uPointLightPos"), 4, posArr, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(mainProgram, "uPointLightColor"), 4, colArr, 0)
        GLES30.glUniform1fv(GLES30.glGetUniformLocation(mainProgram, "uPointLightPower"), 4, powArr, 0)

        val sunTint = when (light.preset) {
            LightingPreset.SUNSET -> floatArrayOf(1.0f, 0.72f, 0.45f)
            LightingPreset.NIGHT -> floatArrayOf(0.55f, 0.68f, 1.0f)
            LightingPreset.DRAMATIC -> floatArrayOf(1.0f, 0.90f, 0.78f)
            else -> floatArrayOf(1.0f, 0.98f, 0.92f)
        }
        GLES30.glUniform3f(GLES30.glGetUniformLocation(mainProgram, "uSunColor"), sunTint[0], sunTint[1], sunTint[2])

        GLES30.glUniform1i(GLES30.glGetUniformLocation(mainProgram, "uTexture"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(mainProgram, "uShadowMap"), 1)
    }

    private fun drawShadowGeometry(state: RenderSceneSnapshot) {
        GLES30.glUseProgram(shadowProgram)
        if (opaqueIndexCount > 0) {
            val identity = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
            val mvp = FloatArray(16)
            Matrix.multiplyMM(mvp, 0, lightVpMatrix, 0, identity, 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(shadowProgram, "uLightMVP"), 1, false, mvp, 0)

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, opaqueVbo)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, opaqueIbo)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, VoxelMeshBuilder.FLOATS_PER_VERTEX * 4, 0)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, opaqueIndexCount, GLES30.GL_UNSIGNED_INT, 0)
            GLES30.glDisableVertexAttribArray(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
        }
        for (obj in state.objects) {
            val model = modelMatrixForObject(obj)
            val mvp = FloatArray(16)
            Matrix.multiplyMM(mvp, 0, lightVpMatrix, 0, model, 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(shadowProgram, "uLightMVP"), 1, false, mvp, 0)
            val (buf, vCount) = EntityMeshBuilder.buildObjectMesh(obj)
            if (vCount > 0) {
                val posBuf = buf.duplicate().apply { position(0) }
                GLES30.glEnableVertexAttribArray(0)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, EntityMeshBuilder.FLOATS_PER_VERTEX * 4, posBuf)
                GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vCount)
                GLES30.glDisableVertexAttribArray(0)
            }
            if (obj.type == SceneObjectType.CHARACTER && obj.heldItem != null) {
                val handLocal = EntityMeshBuilder.computeRightHandTransform(obj)
                val itemModel = FloatArray(16)
                val itemMvp = FloatArray(16)
                Matrix.multiplyMM(itemModel, 0, model, 0, handLocal, 0)
                Matrix.multiplyMM(itemMvp, 0, lightVpMatrix, 0, itemModel, 0)
                GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(shadowProgram, "uLightMVP"), 1, false, itemMvp, 0)
                val (iBuf, iCount) = EntityMeshBuilder.buildStandaloneItemMesh(obj.heldItem)
                if (iCount > 0) {
                    val iPos = iBuf.duplicate().apply { position(0) }
                    GLES30.glEnableVertexAttribArray(0)
                    GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, EntityMeshBuilder.FLOATS_PER_VERTEX * 4, iPos)
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, iCount)
                    GLES30.glDisableVertexAttribArray(0)
                }
            }
        }
    }

    private fun drawVboTerrain(vbo: Int, ibo: Int, count: Int) {
        val stride = VoxelMeshBuilder.FLOATS_PER_VERTEX * 4
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 8 * 4)
        GLES30.glDisableVertexAttribArray(4)
        GLES30.glVertexAttrib4f(4, 1f, 1f, 1f, 1f)

        GLES30.glDrawElements(GLES30.GL_TRIANGLES, count, GLES30.GL_UNSIGNED_INT, 0)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glDisableVertexAttribArray(3)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun drawSceneObject(obj: SceneObject) {
        val model = modelMatrixForObject(obj)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(mainProgram, "uModel"), 1, false, model, 0)

        val texId = when (obj.type) {
            SceneObjectType.CHARACTER -> getOrUploadSkinTexture(obj.skinId)
            SceneObjectType.BLOCK -> atlasTextureId
            else -> whiteTextureId
        }
        val useVColor = if (obj.type == SceneObjectType.CHARACTER || obj.type == SceneObjectType.BLOCK) 0f else 1f
        GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uUseVertexColor"), useVColor)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)

        val (buf, vCount) = EntityMeshBuilder.buildObjectMesh(obj)
        if (vCount > 0) {
            if (obj.type == SceneObjectType.CHARACTER) {
                GLES30.glDisable(GLES30.GL_CULL_FACE)
            }
            drawEntityBuffer(buf, vCount)
            if (obj.type == SceneObjectType.CHARACTER) {
                GLES30.glEnable(GLES30.GL_CULL_FACE)
            }
        }

        if (obj.type == SceneObjectType.CHARACTER && obj.heldItem != null) {
            val handLocal = EntityMeshBuilder.computeRightHandTransform(obj)
            val itemModel = FloatArray(16)
            Matrix.multiplyMM(itemModel, 0, model, 0, handLocal, 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(mainProgram, "uModel"), 1, false, itemModel, 0)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(mainProgram, "uUseVertexColor"), 1f)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, whiteTextureId)
            val (itemBuf, itemCount) = EntityMeshBuilder.buildStandaloneItemMesh(obj.heldItem)
            if (itemCount > 0) {
                drawEntityBuffer(itemBuf, itemCount)
            }
        }
    }

    private fun drawEntityBuffer(buf: FloatBuffer, vCount: Int) {
        val stride = EntityMeshBuilder.FLOATS_PER_VERTEX * 4
        val posBuf = buf.duplicate().apply { position(0) }
        val normBuf = buf.duplicate().apply { position(3) }
        val uvBuf = buf.duplicate().apply { position(6) }
        val colBuf = buf.duplicate().apply { position(8) }

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, posBuf)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, normBuf)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, uvBuf)
        GLES30.glDisableVertexAttribArray(3)
        GLES30.glVertexAttrib1f(3, 1f)
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 4, GLES30.GL_FLOAT, false, stride, colBuf)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vCount)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glDisableVertexAttribArray(4)
    }

    private fun drawGridLines() {
        val lines = ArrayList<Float>()
        val half = 32
        val y = -0.02f
        for (i in -half..half step 2) {
            lines.add(i.toFloat()); lines.add(y); lines.add(-half.toFloat())
            lines.add(i.toFloat()); lines.add(y); lines.add(half.toFloat())
            lines.add(-half.toFloat()); lines.add(y); lines.add(i.toFloat())
            lines.add(half.toFloat()); lines.add(y); lines.add(i.toFloat())
        }
        drawLineArray(lines.toFloatArray(), floatArrayOf(0.24f, 0.34f, 0.30f, 0.45f), 1.5f)
    }

    private fun drawWireBox(minPt: Vec3, maxPt: Vec3, color: FloatArray) {
        val x0 = minPt.x; val y0 = minPt.y; val z0 = minPt.z
        val x1 = maxPt.x; val y1 = maxPt.y; val z1 = maxPt.z
        val pts = floatArrayOf(
            x0, y0, z0, x1, y0, z0, x1, y0, z0, x1, y0, z1,
            x1, y0, z1, x0, y0, z1, x0, y0, z1, x0, y0, z0,
            x0, y1, z0, x1, y1, z0, x1, y1, z0, x1, y1, z1,
            x1, y1, z1, x0, y1, z1, x0, y1, z1, x0, y1, z0,
            x0, y0, z0, x0, y1, z0, x1, y0, z0, x1, y1, z0,
            x1, y0, z1, x1, y1, z1, x0, y0, z1, x0, y1, z1
        )
        drawLineArray(pts, color, 3f)
    }

    private fun drawSelectionAndGizmo(obj: SceneObject, bodyPart: BodyPart, tool: TransformTool) {
        val t = obj.transform
        val half = 0.7f * maxOf(t.scaleX, t.scaleZ)
        drawWireBox(
            Vec3(t.posX - half, t.posY, t.posZ - half),
            Vec3(t.posX + half, t.posY + 2.0f * t.scaleY, t.posZ + half),
            floatArrayOf(0.18f, 0.90f, 0.42f, 0.95f)
        )

        val c = if (obj.type == SceneObjectType.CHARACTER && bodyPart != BodyPart.ALL) {
            val local = EntityMeshBuilder.bodyPartLocalAnchor(bodyPart, obj.pose)
            val m = modelMatrixForObject(obj)
            val worldPt = FloatArray(4)
            Matrix.multiplyMV(worldPt, 0, m, 0, floatArrayOf(local.x, local.y, local.z, 1f), 0)
            Vec3(worldPt[0], worldPt[1], worldPt[2])
        } else {
            Vec3(t.posX, t.posY + 1.0f * t.scaleY, t.posZ)
        }

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        val len = if (tool == TransformTool.SELECT) 1.4f else 2.6f
        val red = floatArrayOf(0.98f, 0.28f, 0.28f, 1f)
        val green = floatArrayOf(0.18f, 0.94f, 0.45f, 1f)
        val blue = floatArrayOf(0.28f, 0.62f, 1.00f, 1f)

        // X Axis Line + Tip
        drawLineArray(floatArrayOf(c.x, c.y, c.z, c.x + len, c.y, c.z), red, 6f)
        // Y Axis Line + Tip
        drawLineArray(floatArrayOf(c.x, c.y, c.z, c.x, c.y + len, c.z), green, 6f)
        // Z Axis Line + Tip
        drawLineArray(floatArrayOf(c.x, c.y, c.z, c.x, c.y, c.z + len), blue, 6f)

        when (tool) {
            TransformTool.MOVE -> {
                // Arrowheads
                val tip = 0.26f
                drawLineArray(floatArrayOf(
                    c.x + len, c.y, c.z, c.x + len - tip, c.y + tip * 0.5f, c.z,
                    c.x + len, c.y, c.z, c.x + len - tip, c.y - tip * 0.5f, c.z
                ), red, 5f)
                drawLineArray(floatArrayOf(
                    c.x, c.y + len, c.z, c.x + tip * 0.5f, c.y + len - tip, c.z,
                    c.x, c.y + len, c.z, c.x - tip * 0.5f, c.y + len - tip, c.z
                ), green, 5f)
                drawLineArray(floatArrayOf(
                    c.x, c.y, c.z + len, c.x + tip * 0.5f, c.y, c.z + len - tip,
                    c.x, c.y, c.z + len, c.x - tip * 0.5f, c.y, c.z + len - tip
                ), blue, 5f)
            }
            TransformTool.ROTATE -> {
                // Orthogonal rotation arc rings around center
                val r = 1.45f
                val segs = 20
                val ringX = ArrayList<Float>(segs * 6)
                val ringY = ArrayList<Float>(segs * 6)
                val ringZ = ArrayList<Float>(segs * 6)
                for (i in 0 until segs) {
                    val a0 = (i.toDouble() / segs) * Math.PI * 2.0
                    val a1 = ((i + 1).toDouble() / segs) * Math.PI * 2.0
                    ringX.add(c.x); ringX.add(c.y + (r * sin(a0)).toFloat()); ringX.add(c.z + (r * cos(a0)).toFloat())
                    ringX.add(c.x); ringX.add(c.y + (r * sin(a1)).toFloat()); ringX.add(c.z + (r * cos(a1)).toFloat())

                    ringY.add(c.x + (r * cos(a0)).toFloat()); ringY.add(c.y); ringY.add(c.z + (r * sin(a0)).toFloat())
                    ringY.add(c.x + (r * cos(a1)).toFloat()); ringY.add(c.y); ringY.add(c.z + (r * sin(a1)).toFloat())

                    ringZ.add(c.x + (r * cos(a0)).toFloat()); ringZ.add(c.y + (r * sin(a0)).toFloat()); ringZ.add(c.z)
                    ringZ.add(c.x + (r * cos(a1)).toFloat()); ringZ.add(c.y + (r * sin(a1)).toFloat()); ringZ.add(c.z)
                }
                drawLineArray(ringX.toFloatArray(), red, 3.5f)
                drawLineArray(ringY.toFloatArray(), green, 3.5f)
                drawLineArray(ringZ.toFloatArray(), blue, 3.5f)
            }
            TransformTool.SCALE -> {
                val s = 0.16f
                drawWireBox(Vec3(c.x + len - s, c.y - s, c.z - s), Vec3(c.x + len + s, c.y + s, c.z + s), red)
                drawWireBox(Vec3(c.x - s, c.y + len - s, c.z - s), Vec3(c.x + s, c.y + len + s, c.z + s), green)
                drawWireBox(Vec3(c.x - s, c.y - s, c.z + len - s), Vec3(c.x + s, c.y + s, c.z + len + s), blue)
            }
            TransformTool.SELECT -> {}
        }
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawWeatherRain(camPos: Vec3, thunder: Boolean) {
        val phase = ((System.currentTimeMillis() % 1000L) / 1000f)
        val lines = ArrayList<Float>(120 * 6)
        val drops = if (thunder) 110 else 65
        for (i in 0 until drops) {
            val h1 = ((i * 73856093) xor 19349663) and 0xFFFF
            val h2 = ((i * 83492791) xor 297121507) and 0xFFFF
            val rx = camPos.x + ((h1 % 260) / 10f - 13f)
            val rz = camPos.z + ((h2 % 260) / 10f - 13f)
            val ry = camPos.y + 8f - ((phase * 18f + (i % 14)) % 18f)
            lines.add(rx); lines.add(ry); lines.add(rz)
            lines.add(rx - 0.08f); lines.add(ry - 1.15f); lines.add(rz)
        }
        val color = if (thunder) floatArrayOf(0.75f, 0.85f, 1.0f, 0.65f) else floatArrayOf(0.65f, 0.82f, 0.98f, 0.50f)
        drawLineArray(lines.toFloatArray(), color, 2.2f)
    }

    private fun drawLineArray(pts: FloatArray, color: FloatArray, width: Float) {
        GLES30.glUseProgram(lineProgram)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(lineProgram, "uVP"), 1, false, vpMatrix, 0)
        GLES30.glUniform4fv(GLES30.glGetUniformLocation(lineProgram, "uColor"), 1, color, 0)
        GLES30.glLineWidth(width)
        val buf = ByteBuffer.allocateDirect(pts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(pts).position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, buf)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, pts.size / 3)
        GLES30.glDisableVertexAttribArray(0)
    }

    private fun modelMatrixForObject(obj: SceneObject): FloatArray {
        val m = FloatArray(16)
        val t = obj.transform
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, t.posX, t.posY, t.posZ)
        Matrix.rotateM(m, 0, t.rotY, 0f, 1f, 0f)
        Matrix.rotateM(m, 0, t.rotX, 1f, 0f, 0f)
        Matrix.rotateM(m, 0, t.rotZ, 0f, 0f, 1f)
        Matrix.scaleM(m, 0, t.scaleX, t.scaleY, t.scaleZ)
        return m
    }

    private fun getOrUploadSkinTexture(skinId: String): Int {
        skinTextures[skinId]?.let { return it }
        val bmp = SkinManager.loadSkinBitmap(context, skinId)
        val id = uploadTexture(bmp)
        skinTextures[skinId] = id
        return id
    }

    fun invalidateSkinTexture(skinId: String) {
        skinTextures.remove(skinId)?.let { texId ->
            GLES30.glDeleteTextures(1, intArrayOf(texId), 0)
        }
    }

    private fun uploadMeshToGpu(mesh: VoxelMeshData) {
        opaqueIndexCount = mesh.opaqueIndexCount
        if (opaqueIndexCount > 0) {
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, opaqueVbo)
            mesh.opaqueVertices.position(0)
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.opaqueVertices.capacity() * 4, mesh.opaqueVertices, GLES30.GL_STATIC_DRAW)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, opaqueIbo)
            mesh.opaqueIndices.position(0)
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, mesh.opaqueIndices.capacity() * 4, mesh.opaqueIndices, GLES30.GL_STATIC_DRAW)
        }

        transIndexCount = mesh.translucentIndexCount
        if (transIndexCount > 0) {
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, transVbo)
            mesh.translucentVertices.position(0)
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, mesh.translucentVertices.capacity() * 4, mesh.translucentVertices, GLES30.GL_STATIC_DRAW)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, transIbo)
            mesh.translucentIndices.position(0)
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, mesh.translucentIndices.capacity() * 4, mesh.translucentIndices, GLES30.GL_STATIC_DRAW)
        }

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun uploadTexture(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        return ids[0]
    }

    private fun initShadowFbo() {
        val fbos = IntArray(1)
        val tex = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, tex, 0)
        shadowFbo = fbos[0]
        shadowDepthTex = tex[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
            shadowSize, shadowSize, 0,
            GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowDepthTex, 0)
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun skyColorForLighting(light: LightingSettings): FloatArray {
        val base = when (light.preset) {
            LightingPreset.BRIGHT_DAY -> floatArrayOf(0.28f, 0.56f, 0.88f)
            LightingPreset.SUNSET -> floatArrayOf(0.58f, 0.30f, 0.22f)
            LightingPreset.NIGHT -> floatArrayOf(0.03f, 0.05f, 0.11f)
            LightingPreset.DRAMATIC -> floatArrayOf(0.11f, 0.14f, 0.18f)
            LightingPreset.SOFT_STUDIO -> floatArrayOf(0.08f, 0.11f, 0.10f)
            LightingPreset.CINEMATIC -> floatArrayOf(0.12f, 0.24f, 0.34f)
        }
        return when (light.weather) {
            WeatherMode.RAIN -> floatArrayOf(base[0] * 0.58f, base[1] * 0.62f, base[2] * 0.70f)
            WeatherMode.THUNDERSTORM -> floatArrayOf(base[0] * 0.28f, base[1] * 0.30f, base[2] * 0.38f)
            else -> base
        }
    }

    private fun compileProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val sh = GLES30.glCreateShader(type)
        GLES30.glShaderSource(sh, src)
        GLES30.glCompileShader(sh)
        return sh
    }

    companion object {
        /**
         * Renders the exact 3D scene offscreen at the requested export resolution (e.g., 1280x720 or 1920x1080)
         * using a dedicated EGL14 Pbuffer OpenGL ES 3.0 context.
         */
        fun renderOffscreenBitmap(
            context: Context,
            width: Int,
            height: Int,
            snapshot: RenderSceneSnapshot
        ): Bitmap {
            val safeW = width.coerceIn(320, 3840)
            val safeH = height.coerceIn(240, 2160)

            val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            EGL14.eglInitialize(display, version, 0, version, 1)

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 24,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0)
            val eglConfig = configs[0] ?: error("No EGL config for offscreen export")

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
            val eglCtx: EGLContext = EGL14.eglCreateContext(display, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            val surfAttribs = intArrayOf(EGL14.EGL_WIDTH, safeW, EGL14.EGL_HEIGHT, safeH, EGL14.EGL_NONE)
            val eglSurf: EGLSurface = EGL14.eglCreatePbufferSurface(display, eglConfig, surfAttribs, 0)
            EGL14.eglMakeCurrent(display, eglSurf, eglSurf, eglCtx)

            try {
                val renderer = MinecraftGLRenderer(context)
                renderer.snapshot = snapshot
                renderer.onSurfaceCreated(null, null)
                renderer.onSurfaceChanged(null, safeW, safeH)
                renderer.renderFrame(safeW, safeH, snapshot)

                val buf = ByteBuffer.allocateDirect(safeW * safeH * 4).order(ByteOrder.nativeOrder())
                GLES30.glReadPixels(0, 0, safeW, safeH, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf)
                buf.rewind()

                val rawBmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
                rawBmp.copyPixelsFromBuffer(buf)

                // Flip vertically (OpenGL bottom-left origin -> Android top-left origin)
                val matrix = android.graphics.Matrix().apply { postScale(1f, -1f, safeW / 2f, safeH / 2f) }
                val flipped = Bitmap.createBitmap(rawBmp, 0, 0, safeW, safeH, matrix, false)
                rawBmp.recycle()
                return flipped
            } finally {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                EGL14.eglDestroySurface(display, eglSurf)
                EGL14.eglDestroyContext(display, eglCtx)
            }
        }

        private const val SHADOW_VS = """#version 300 es
            layout(location = 0) in vec3 aPos;
            uniform mat4 uLightMVP;
            void main() {
                gl_Position = uLightMVP * vec4(aPos, 1.0);
            }
        """

        private const val SHADOW_FS = """#version 300 es
            precision mediump float;
            void main() {}
        """

        private const val LINE_VS = """#version 300 es
            layout(location = 0) in vec3 aPos;
            uniform mat4 uVP;
            void main() {
                gl_Position = uVP * vec4(aPos, 1.0);
            }
        """

        private const val LINE_FS = """#version 300 es
            precision mediump float;
            uniform vec4 uColor;
            out vec4 fragColor;
            void main() {
                fragColor = uColor;
            }
        """

        private const val MAIN_VS = """#version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec2 aUv;
            layout(location = 3) in float aAo;
            layout(location = 4) in vec4 aColor;

            uniform mat4 uModel;
            uniform mat4 uVP;
            uniform mat4 uLightVP;

            out vec3 vWorldPos;
            out vec3 vNormal;
            out vec2 vUv;
            out float vAo;
            out vec4 vColor;
            out vec4 vLightSpacePos;

            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = mat3(uModel) * aNormal;
                vUv = aUv;
                vAo = aAo;
                vColor = aColor;
                vLightSpacePos = uLightVP * wp;
                gl_Position = uVP * wp;
            }
        """

        private const val MAIN_FS = """#version 300 es
            precision highp float;

            in vec3 vWorldPos;
            in vec3 vNormal;
            in vec2 vUv;
            in float vAo;
            in vec4 vColor;
            in vec4 vLightSpacePos;

            uniform sampler2D uTexture;
            uniform sampler2D uShadowMap;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyColor;
            uniform vec3 uCamPos;
            uniform float uSunIntensity;
            uniform float uAmbient;
            uniform float uShadowEnabled;
            uniform float uShadowSoftness;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uFogDensity;
            uniform float uUseVertexColor;
            uniform int uPointLightCount;
            uniform vec3 uPointLightPos[4];
            uniform vec3 uPointLightColor[4];
            uniform float uPointLightPower[4];

            out vec4 fragColor;

            float calcShadow(vec4 lightPos, vec3 normal) {
                if (uShadowEnabled < 0.5) return 0.0;
                vec3 proj = lightPos.xyz / lightPos.w;
                proj = proj * 0.5 + 0.5;
                if (proj.z > 1.0 || proj.x < 0.0 || proj.x > 1.0 || proj.y < 0.0 || proj.y > 1.0) return 0.0;
                float bias = max(0.0025 * (1.0 - dot(normal, uSunDir)), 0.0008);
                float texel = (1.0 + uShadowSoftness * 1.5) / 1024.0;
                float shadow = 0.0;
                for (int x = -1; x <= 1; x++) {
                    for (int y = -1; y <= 1; y++) {
                        float d = texture(uShadowMap, proj.xy + vec2(float(x), float(y)) * texel).r;
                        shadow += (proj.z - bias > d) ? 1.0 : 0.0;
                    }
                }
                return (shadow / 9.0) * 0.65;
            }

            void main() {
                vec4 tex = texture(uTexture, vUv);
                vec4 albedo = mix(tex, vColor, uUseVertexColor);
                if (albedo.a < 0.08) discard;

                vec3 n = normalize(vNormal);
                float ndl = max(dot(n, normalize(uSunDir)), 0.0);
                float shadow = calcShadow(vLightSpacePos, n);
                vec3 lit = albedo.rgb * (uAmbient * vAo + ndl * uSunIntensity * (1.0 - shadow) * uSunColor * vAo);

                // Dynamic Point Lights (SceneObjectType.LIGHT)
                for (int i = 0; i < 4; i++) {
                    if (i >= uPointLightCount) break;
                    vec3 toL = uPointLightPos[i] - vWorldPos;
                    float d = length(toL);
                    float range = max(2.0, uPointLightPower[i] * 1.5);
                    if (d < range) {
                        vec3 ldir = toL / max(d, 0.001);
                        float att = clamp(1.0 - (d / range), 0.0, 1.0);
                        att = att * att * (uPointLightPower[i] * 0.16);
                        float pndl = max(dot(n, ldir), 0.25);
                        lit += albedo.rgb * uPointLightColor[i] * pndl * att;
                    }
                }

                // Brightness & contrast
                lit = (lit - 0.5) * uContrast + 0.5;
                lit *= uBrightness;

                // Distance fog
                float dist = length(uCamPos - vWorldPos);
                float fogFactor = clamp(1.0 - exp(-pow(dist * uFogDensity * 0.025, 2.0)), 0.0, 0.82);
                vec3 finalRgb = mix(clamp(lit, 0.0, 1.0), uSkyColor, fogFactor);

                fragColor = vec4(finalRgb, albedo.a);
            }
        """
    }
}
