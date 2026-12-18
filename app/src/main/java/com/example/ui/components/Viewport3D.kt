package com.example.ui.components

import android.opengl.GLSurfaceView
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.BodyPart
import com.example.model.SceneObject
import com.example.model.SceneObjectType
import com.example.model.TransformTool
import com.example.render3d.Math3D
import com.example.render3d.MinecraftGLRenderer
import com.example.render3d.RenderSceneSnapshot
import com.example.render3d.Vec3
import com.example.render3d.VoxelHit
import com.example.render3d.VoxelMeshData
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Viewport3D(
    snapshot: RenderSceneSnapshot,
    meshData: VoxelMeshData?,
    transformTool: TransformTool,
    selectedObject: SceneObject?,
    modifier: Modifier = Modifier,
    isSolidAtWorld: ((Int, Int, Int) -> Boolean)? = null,
    onOrbitCamera: (dYaw: Float, dPitch: Float) -> Unit = { _, _ -> },
    onZoomPanCamera: (zoomFactor: Float, panX: Float, panY: Float) -> Unit = { _, _, _ -> },
    onTransformSelectedObject: (dx: Float, dy: Float, dz: Float) -> Unit = { _, _, _ -> },
    onSelectObject: (String?) -> Unit = {},
    onSelectBodyPart: (BodyPart) -> Unit = {},
    onVoxelTap: ((VoxelHit) -> Unit)? = null
) {
    val context = LocalContext.current
    val renderer = remember { MinecraftGLRenderer(context) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    var viewSize by remember { mutableStateOf(IntSize(1, 1)) }

    val latestSnapshot by rememberUpdatedState(snapshot)
    val latestTool by rememberUpdatedState(transformTool)
    val latestSelected by rememberUpdatedState(selectedObject)
    val latestIsSolid by rememberUpdatedState(isSolidAtWorld)
    val latestOnOrbit by rememberUpdatedState(onOrbitCamera)
    val latestOnZoomPan by rememberUpdatedState(onZoomPanCamera)
    val latestOnTransform by rememberUpdatedState(onTransformSelectedObject)
    val latestOnSelectObj by rememberUpdatedState(onSelectObject)
    val latestOnSelectPart by rememberUpdatedState(onSelectBodyPart)
    val latestOnVoxelTap by rememberUpdatedState(onVoxelTap)

    LaunchedEffect(snapshot) {
        renderer.snapshot = snapshot
    }

    LaunchedEffect(meshData) {
        renderer.updateWorldMesh(meshData)
    }

    DisposableEffect(Unit) {
        onDispose {
            glViewRef?.onPause()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    var totalDrag = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            val rawZoom = event.calculateZoom()
                            val smoothZoom = (1f + (rawZoom - 1f) * 0.55f).coerceIn(0.85f, 1.18f)
                            val pan = event.calculatePan()
                            totalDrag += pan.getDistance() + kotlin.math.abs(rawZoom - 1f) * 100f
                            latestOnZoomPan(smoothZoom, pan.x * 0.72f, pan.y * 0.72f)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (pressed.size == 1) {
                            val ch = pressed[0]
                            val delta = ch.position - ch.previousPosition
                            totalDrag += delta.getDistance()
                            if (delta.getDistance() > 0.2f) {
                                val sel = latestSelected
                                val tool = latestTool
                                if (sel != null && tool != TransformTool.SELECT) {
                                    latestOnTransform(delta.x, delta.y, 0f)
                                } else {
                                    latestOnOrbit(-delta.x * 0.35f, delta.y * 0.30f)
                                }
                                ch.consume()
                            }
                        }
                    }

                    // Treat short touch as a tap raycast
                    if (totalDrag < 14f) {
                        val vm = FloatArray(16)
                        val pm = FloatArray(16)
                        synchronized(renderer.lastViewMatrix) {
                            System.arraycopy(renderer.lastViewMatrix, 0, vm, 0, 16)
                            System.arraycopy(renderer.lastProjMatrix, 0, pm, 0, 16)
                        }
                        val ray = Math3D.screenToRay(
                            touchX = startPos.x,
                            touchY = startPos.y,
                            viewWidth = viewSize.width,
                            viewHeight = viewSize.height,
                            viewMatrix = vm,
                            projMatrix = pm
                        )
                        if (ray != null) {
                            val voxelCb = latestOnVoxelTap
                            val solidFn = latestIsSolid
                            if (voxelCb != null && solidFn != null) {
                                val origin = latestSnapshot.meshData?.worldOrigin ?: Vec3(0f, 64f, 0f)
                                val hit = Math3D.raycastVoxels(ray, origin, 180f, solidFn)
                                if (hit != null) voxelCb(hit)
                            } else {
                                // Pick nearest SceneObject AABB (and specific BodyPart for Characters!)
                                var bestId: String? = null
                                var bestPart = BodyPart.ALL
                                var bestDist = Float.MAX_VALUE
                                for (obj in latestSnapshot.objects) {
                                    val t = obj.transform
                                    if (obj.type == SceneObjectType.CHARACTER) {
                                        val partBoxes = listOf(
                                            BodyPart.HEAD to Pair(Vec3(-0.32f, 1.50f, -0.32f), Vec3(0.32f, 2.05f, 0.32f)),
                                            BodyPart.BODY to Pair(Vec3(-0.28f, 0.75f, -0.18f), Vec3(0.28f, 1.50f, 0.18f)),
                                            BodyPart.RIGHT_ARM to Pair(Vec3(-0.62f, 0.75f, -0.22f), Vec3(-0.26f, 1.52f, 0.22f)),
                                            BodyPart.LEFT_ARM to Pair(Vec3(0.26f, 0.75f, -0.22f), Vec3(0.62f, 1.52f, 0.22f)),
                                            BodyPart.RIGHT_LEG to Pair(Vec3(-0.30f, 0.0f, -0.22f), Vec3(0.0f, 0.75f, 0.22f)),
                                            BodyPart.LEFT_LEG to Pair(Vec3(0.0f, 0.0f, -0.22f), Vec3(0.30f, 0.75f, 0.22f))
                                        )
                                        val yawRad = Math.toRadians(-t.rotY.toDouble())
                                        val cy = cos(yawRad).toFloat()
                                        val sy = sin(yawRad).toFloat()
                                        for ((part, box) in partBoxes) {
                                            val (bMin, bMax) = box
                                            val rx0 = bMin.x * t.scaleX; val rz0 = bMin.z * t.scaleZ
                                            val rx1 = bMax.x * t.scaleX; val rz1 = bMax.z * t.scaleZ
                                            val wx0 = t.posX + minOf(rx0 * cy - rz0 * sy, rx1 * cy - rz1 * sy) - 0.1f
                                            val wx1 = t.posX + maxOf(rx0 * cy - rz0 * sy, rx1 * cy - rz1 * sy) + 0.1f
                                            val wz0 = t.posZ + minOf(rx0 * sy + rz0 * cy, rx1 * sy + rz1 * cy) - 0.1f
                                            val wz1 = t.posZ + maxOf(rx0 * sy + rz0 * cy, rx1 * sy + rz1 * cy) + 0.1f
                                            val dist = Math3D.rayIntersectsAabb(
                                                ray,
                                                Vec3(wx0, t.posY + bMin.y * t.scaleY, wz0),
                                                Vec3(wx1, t.posY + bMax.y * t.scaleY, wz1)
                                            )
                                            if (dist != null && dist < bestDist) {
                                                bestDist = dist
                                                bestId = obj.id
                                                bestPart = part
                                            }
                                        }
                                    } else {
                                        val hw = 0.65f * maxOf(t.scaleX, t.scaleZ)
                                        val baseH = when (obj.type) {
                                            SceneObjectType.BLOCK,
                                            SceneObjectType.ITEM,
                                            SceneObjectType.LIGHT -> 1.05f
                                            else -> 1.9f
                                        }
                                        val h = baseH * t.scaleY
                                        val dist = Math3D.rayIntersectsAabb(
                                            ray,
                                            Vec3(t.posX - hw, t.posY, t.posZ - hw),
                                            Vec3(t.posX + hw, t.posY + h, t.posZ + hw)
                                        )
                                        if (dist != null && dist < bestDist) {
                                            bestDist = dist
                                            bestId = obj.id
                                            bestPart = BodyPart.ALL
                                        }
                                    }
                                }
                                latestOnSelectObj(bestId)
                                if (bestId != null) {
                                    latestOnSelectPart(bestPart)
                                }
                            }
                        }
                    }
                }
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            }
        )
    }
}

/**
 * Helper computing camera-relative XZ movement from screen drag delta.
 */
fun screenDragToWorldDelta(
    yawDeg: Float,
    dx: Float,
    dy: Float,
    sensitivity: Float = 0.035f
): Triple<Float, Float, Float> {
    val yaw = Math.toRadians(yawDeg.toDouble())
    val rightX = cos(yaw).toFloat()
    val rightZ = -sin(yaw).toFloat()
    return Triple(
        dx * sensitivity * rightX,
        -dy * sensitivity,
        dx * sensitivity * rightZ
    )
}
