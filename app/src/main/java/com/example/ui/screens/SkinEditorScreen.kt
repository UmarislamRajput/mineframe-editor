package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.opengl.GLSurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.CameraSettings
import com.example.model.LightingPreset
import com.example.model.LightingSettings
import com.example.model.SceneObject
import com.example.model.SceneObjectType
import com.example.model.SkinAsset
import com.example.model.Transform3D
import com.example.model.TransformTool
import com.example.render3d.EntityMeshBuilder
import com.example.render3d.Math3D
import com.example.render3d.MinecraftGLRenderer
import com.example.render3d.RenderSceneSnapshot
import com.example.textures.SkinManager
import com.example.ui.StudioViewModel
import com.example.ui.components.BackCircleButton
import com.example.ui.components.CircleIconButton
import com.example.ui.components.EmeraldGlowButton
import com.example.ui.components.GlassCard
import com.example.ui.components.ObsidianStudioBackground
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class SkinRailTab(val label: String, val icon: ImageVector) {
    LIBRARY("Library", Icons.Default.Layers),
    FAVORITES("Favorites", Icons.Default.Favorite),
    IMPORT("Import", Icons.Default.CloudUpload),
    SETTINGS("Model", Icons.Default.Settings)
}

private enum class SkinPartFace(val label: String) {
    FRONT("Front"), BACK("Back"), LEFT("Left"), RIGHT("Right"), TOP("Top"), BOTTOM("Bottom")
}

private enum class PaintTool { PENCIL, ERASER, FILL, EYEDROPPER }

private enum class Interaction3DMode(val label: String) {
    MOVE("Move 3D"),
    PAINT("Color 3D")
}

/**
 * Adaptive Portrait & Landscape Skin Editor with a single interactive 3D character:
 * - Move / Orbit / Pan / Zoom the 3D character directly with fingers
 * - Paint / Color directly onto the 3D character model with fingers (3D raycast -> 64x64 UV)
 * - Full 2D pixel editor, Mirror X, Slim/Classic toggle, and HSV Color Wheel picker
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkinEditorScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val skins by viewModel.skins.collectAsStateWithLifecycle()

    var railTab by remember { mutableStateOf(SkinRailTab.LIBRARY) }
    var search by remember { mutableStateOf("") }
    var selectedSkin by remember(skins) { mutableStateOf(skins.firstOrNull()) }
    var isSlimModel by remember(selectedSkin?.id) { mutableStateOf(selectedSkin?.isSlim ?: false) }

    var preview3D by remember { mutableStateOf(true) }
    var showOuterLayer by remember { mutableStateOf(true) }
    var mode3D by remember { mutableStateOf(Interaction3DMode.MOVE) }
    var previewYaw by remember { mutableFloatStateOf(18f) }
    var previewPitch by remember { mutableFloatStateOf(8f) }
    var previewDistance by remember { mutableFloatStateOf(3.5f) }
    var charOffsetX by remember { mutableFloatStateOf(0f) }
    var charOffsetY by remember { mutableFloatStateOf(0f) }
    var charOffsetZ by remember { mutableFloatStateOf(0f) }

    var activeFace by remember { mutableStateOf(SkinPartFace.FRONT) }
    var activeTool by remember { mutableStateOf(PaintTool.PENCIL) }
    var mirrorX by remember { mutableStateOf(false) }
    var activeColor by remember { mutableIntStateOf(0xFFB82428.toInt()) }
    var canvasVersion by remember { mutableIntStateOf(0) }
    var lastHitPart by remember { mutableStateOf<String?>(null) }

    var showColorPicker by remember { mutableStateOf(false) }
    var showSkinLibrarySheet by remember { mutableStateOf(false) }

    // Mutable 64x64 working skin bitmap + undo/redo snapshots
    var workingBitmap by remember(selectedSkin?.id) {
        val base = selectedSkin?.let { SkinManager.loadSkinBitmap(context, it.id, it.filePath) }
            ?: SkinManager.generateBuiltInSkinBitmap("steve")
        mutableStateOf(base.copy(Bitmap.Config.ARGB_8888, true))
    }
    var undoBmps by remember(selectedSkin?.id) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var redoBmps by remember(selectedSkin?.id) { mutableStateOf<List<Bitmap>>(emptyList()) }

    val previewRenderer = remember { MinecraftGLRenderer(context) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importSkinFromUri(uri, "Custom Skin", isSlimModel) { imported ->
                selectedSkin = imported
            }
        }
    }

    DisposableEffect(selectedSkin?.id) {
        val previewKey = "__editing_${selectedSkin?.id ?: "steve"}"
        onDispose {
            SkinManager.evictCachedSkinBitmap(previewKey)
        }
    }

    DisposableEffect(preview3D) {
        onDispose {
            glViewRef?.onPause()
            glViewRef = null
        }
    }

    // Keep strictly ONE single character in the 3D scene
    LaunchedEffect(
        selectedSkin?.id,
        previewYaw,
        previewPitch,
        previewDistance,
        charOffsetX,
        charOffsetY,
        charOffsetZ,
        isSlimModel,
        showOuterLayer,
        canvasVersion
    ) {
        val id = selectedSkin?.id ?: "steve"
        val previewKey = "__editing_$id"
        SkinManager.updateCachedSkinBitmap(previewKey, workingBitmap)
        glViewRef?.queueEvent {
            previewRenderer.invalidateSkinTexture(previewKey)
        }
        previewRenderer.snapshot = RenderSceneSnapshot(
            meshData = null,
            objects = listOf(
                SceneObject(
                    id = "single_skin_character",
                    name = selectedSkin?.name ?: "Character",
                    type = SceneObjectType.CHARACTER,
                    subType = id,
                    skinId = previewKey,
                    slimModel = isSlimModel,
                    transform = Transform3D(
                        posX = charOffsetX,
                        posY = charOffsetY,
                        posZ = charOffsetZ
                    ),
                    showOuterLayer = showOuterLayer
                )
            ),
            selectedObjectId = null,
            activeTransformTool = TransformTool.SELECT,
            camera = CameraSettings(
                targetX = 0f,
                targetY = 1.0f,
                targetZ = 0f,
                yaw = previewYaw,
                pitch = previewPitch,
                distance = previewDistance
            ),
            lighting = LightingSettings.fromPreset(LightingPreset.SOFT_STUDIO).copy(shadowEnabled = false),
            showGrid = true
        )
    }

    val filteredSkins = remember(skins, railTab, search) {
        skins.filter { s ->
            (railTab != SkinRailTab.FAVORITES || s.isFavorite) &&
                (search.isBlank() || s.name.contains(search, ignoreCase = true))
        }
    }

    fun pushUndo() {
        undoBmps = (undoBmps + workingBitmap.copy(Bitmap.Config.ARGB_8888, false)).takeLast(25)
        redoBmps = emptyList()
    }

    fun applySinglePixel(uvX: Int, uvY: Int) {
        if (uvX !in 0 until 64 || uvY !in 0 until 64) return
        when (activeTool) {
            PaintTool.PENCIL -> workingBitmap.setPixel(uvX, uvY, activeColor)
            PaintTool.ERASER -> workingBitmap.setPixel(uvX, uvY, AndroidColor.TRANSPARENT)
            PaintTool.EYEDROPPER -> {
                val sampled = workingBitmap.getPixel(uvX, uvY)
                if (AndroidColor.alpha(sampled) > 0) activeColor = sampled
            }
            PaintTool.FILL -> {
                val target = workingBitmap.getPixel(uvX, uvY)
                if (target != activeColor) {
                    val q = ArrayDeque<Pair<Int, Int>>()
                    q.add(uvX to uvY)
                    val visited = HashSet<Int>()
                    while (q.isNotEmpty() && visited.size < 256) {
                        val (cx, cy) = q.removeFirst()
                        if (cx !in 0 until 64 || cy !in 0 until 64) continue
                        val k = cy * 64 + cx
                        if (!visited.add(k)) continue
                        if (workingBitmap.getPixel(cx, cy) != target) continue
                        workingBitmap.setPixel(cx, cy, activeColor)
                        q.add(cx + 1 to cy); q.add(cx - 1 to cy); q.add(cx to cy + 1); q.add(cx to cy - 1)
                    }
                }
            }
        }
    }

    fun paintUvPixel(uvX: Int, uvY: Int) {
        applySinglePixel(uvX, uvY)
        if (mirrorX && activeTool != PaintTool.EYEDROPPER) {
            mirroredSkinUv(uvX, uvY, isSlimModel)?.let { (mx, my) ->
                applySinglePixel(mx, my)
            }
        }
        if (activeTool != PaintTool.EYEDROPPER) {
            canvasVersion++
        }
    }

    fun resetViewAndCharacter() {
        previewYaw = 18f
        previewPitch = 8f
        previewDistance = 3.5f
        charOffsetX = 0f
        charOffsetY = 0f
        charOffsetZ = 0f
    }

    val swatches = remember {
        listOf(
            0xFF111315.toInt(), 0xFFFFFFFF.toInt(), 0xFF7B8085.toInt(),
            0xFFB82428.toInt(), 0xFF2EE66B.toInt(), 0xFF00A8B5.toInt(),
            0xFF34438E.toInt(), 0xFFF2C2A1.toInt(), 0xFFFACC15.toInt(),
            0xFFD96D26.toInt()
        )
    }

    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            // Top bar (adapts cleanly to narrow portrait & wide landscape)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BackCircleButton(onClick = onBack)
                Box(
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(EmeraldDark),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ViewInAr, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                }
                Text(
                    "Skin Editor",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1
                )
                Spacer(Modifier.weight(1f))

                CircleIconButton(
                    icon = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    onClick = {
                        val prev = undoBmps.lastOrNull() ?: return@CircleIconButton
                        redoBmps = redoBmps + workingBitmap.copy(Bitmap.Config.ARGB_8888, false)
                        undoBmps = undoBmps.dropLast(1)
                        workingBitmap = prev.copy(Bitmap.Config.ARGB_8888, true)
                        canvasVersion++
                    },
                    size = 34.dp
                )
                CircleIconButton(
                    icon = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    onClick = {
                        val next = redoBmps.lastOrNull() ?: return@CircleIconButton
                        undoBmps = undoBmps + workingBitmap.copy(Bitmap.Config.ARGB_8888, false)
                        redoBmps = redoBmps.dropLast(1)
                        workingBitmap = next.copy(Bitmap.Config.ARGB_8888, true)
                        canvasVersion++
                    },
                    size = 34.dp
                )
                CircleIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Reset Skin",
                    onClick = {
                        val base = selectedSkin?.let { SkinManager.generateBuiltInSkinBitmap(it.id) }
                            ?: SkinManager.generateBuiltInSkinBitmap("steve")
                        pushUndo()
                        workingBitmap = base.copy(Bitmap.Config.ARGB_8888, true)
                        canvasVersion++
                    },
                    size = 34.dp
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldPrimary,
                    modifier = Modifier
                        .clickable {
                            selectedSkin?.let { viewModel.saveEditedSkin(it, workingBitmap, isSlimModel) }
                        }
                        .testTag("skin_save_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Save, null, tint = Color(0xFF04180B), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF04180B))
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Adaptive Portrait & Landscape body
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isLandscape = maxWidth >= maxHeight

                // Reusable 3D + 2D Character Viewport composable block
                @Composable
                fun CharacterViewportPane(paneModifier: Modifier) {
                    var glBoxSize by remember { mutableStateOf(IntSize(1, 1)) }
                    val latestMode by rememberUpdatedState(mode3D)
                    val latestSlim by rememberUpdatedState(isSlimModel)
                    val latestCharX by rememberUpdatedState(charOffsetX)
                    val latestCharY by rememberUpdatedState(charOffsetY)
                    val latestCharZ by rememberUpdatedState(charOffsetZ)

                    GlassCard(modifier = paneModifier, cornerRadius = 16.dp) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (preview3D) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .onSizeChanged { glBoxSize = it }
                                        .pointerInput(Unit) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                var strokePushed = false

                                                fun tryPaintAt(pos: Offset): Boolean {
                                                    val vm = FloatArray(16)
                                                    val pm = FloatArray(16)
                                                    synchronized(previewRenderer.lastViewMatrix) {
                                                        System.arraycopy(previewRenderer.lastViewMatrix, 0, vm, 0, 16)
                                                        System.arraycopy(previewRenderer.lastProjMatrix, 0, pm, 0, 16)
                                                    }
                                                    val ray = Math3D.screenToRay(
                                                        touchX = pos.x,
                                                        touchY = pos.y,
                                                        viewWidth = glBoxSize.width,
                                                        viewHeight = glBoxSize.height,
                                                        viewMatrix = vm,
                                                        projMatrix = pm
                                                    ) ?: return false
                                                    val hit = EntityMeshBuilder.raycastCharacterSkinUv(
                                                        ray = ray,
                                                        slim = latestSlim,
                                                        charPosX = latestCharX,
                                                        charPosY = latestCharY,
                                                        charPosZ = latestCharZ
                                                    ) ?: return false
                                                    if (!strokePushed) {
                                                        pushUndo()
                                                        strokePushed = true
                                                    }
                                                    lastHitPart = "${hit.partName} (${hit.texX}, ${hit.texY})"
                                                    paintUvPixel(hit.texX, hit.texY)
                                                    return true
                                                }

                                                if (latestMode == Interaction3DMode.PAINT) {
                                                    tryPaintAt(down.position)
                                                }

                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val pressed = event.changes.filter { it.pressed }
                                                    if (pressed.isEmpty()) break

                                                    if (pressed.size >= 2) {
                                                        // 2-finger pinch to zoom & drag to move/pan character in 3D
                                                        val zoom = event.calculateZoom()
                                                        val pan = event.calculatePan()
                                                        previewDistance = (previewDistance / zoom).coerceIn(1.8f, 7.5f)
                                                        val yawRad = Math.toRadians(previewYaw.toDouble())
                                                        val rx = kotlin.math.cos(yawRad).toFloat()
                                                        val rz = -kotlin.math.sin(yawRad).toFloat()
                                                        charOffsetX = (charOffsetX + pan.x * 0.005f * rx).coerceIn(-1.5f, 1.5f)
                                                        charOffsetZ = (charOffsetZ + pan.x * 0.005f * rz).coerceIn(-1.5f, 1.5f)
                                                        charOffsetY = (charOffsetY - pan.y * 0.005f).coerceIn(-0.8f, 1.2f)
                                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                                    } else if (pressed.size == 1) {
                                                        val ch = pressed[0]
                                                        val delta = ch.position - ch.previousPosition
                                                        if (latestMode == Interaction3DMode.PAINT) {
                                                            // Color 3D by finger; if off-body drag, gently orbit
                                                            if (!tryPaintAt(ch.position) && delta.getDistance() > 0.2f) {
                                                                previewYaw = (previewYaw - delta.x * 0.45f) % 360f
                                                                previewPitch = (previewPitch + delta.y * 0.35f).coerceIn(-70f, 70f)
                                                            }
                                                            ch.consume()
                                                        } else {
                                                            // Move/Orbit 3D character by finger
                                                            if (delta.getDistance() > 0.2f) {
                                                                previewYaw = (previewYaw - delta.x * 0.48f) % 360f
                                                                previewPitch = (previewPitch + delta.y * 0.38f).coerceIn(-70f, 70f)
                                                                ch.consume()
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
                                                setRenderer(previewRenderer)
                                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                                glViewRef = this
                                            }
                                        },
                                        onRelease = { view ->
                                            view.onPause()
                                            if (glViewRef === view) glViewRef = null
                                        }
                                    )
                                }

                                // Pedestal glow ring
                                Canvas(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 14.dp)
                                        .size(130.dp, 26.dp)
                                ) {
                                    drawOval(EmeraldPrimary.copy(alpha = 0.55f), style = Stroke(width = 2.5f))
                                }

                                // Bottom 3D quick controls
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        CircleIconButton(Icons.AutoMirrored.Filled.RotateLeft, "Rotate Left", { previewYaw -= 30f }, size = 30.dp)
                                        CircleIconButton(Icons.AutoMirrored.Filled.RotateRight, "Rotate Right", { previewYaw += 30f }, size = 30.dp)
                                    }

                                    lastHitPart?.let { hitLabel ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = CharcoalCard.copy(alpha = 0.85f),
                                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                hitLabel,
                                                fontSize = 9.sp,
                                                color = EmeraldPrimary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        CircleIconButton(Icons.Default.ZoomIn, "Zoom In", { previewDistance = (previewDistance - 0.5f).coerceAtLeast(1.8f) }, size = 30.dp)
                                        CircleIconButton(Icons.Default.ZoomOut, "Zoom Out", { previewDistance = (previewDistance + 0.5f).coerceAtMost(7.5f) }, size = 30.dp)
                                        CircleIconButton(Icons.Default.Refresh, "Reset 3D View", { resetViewAndCharacter() }, size = 30.dp)
                                    }
                                }
                            } else {
                                val uvImg = remember(canvasVersion, workingBitmap) { workingBitmap.asImageBitmap() }
                                Image(
                                    bitmap = uvImg,
                                    contentDescription = "64x64 Skin UV Sheet",
                                    modifier = Modifier.align(Alignment.Center).size(190.dp),
                                    filterQuality = FilterQuality.None
                                )
                            }

                            // Top Floating Bar: Move 3D | Color 3D | 2D UV
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isLandscape) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CharcoalCard.copy(alpha = 0.9f),
                                        border = BorderStroke(1.dp, SubtleBorder),
                                        modifier = Modifier.clickable { showSkinLibrarySheet = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Layers, null, tint = EmeraldPrimary, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Skins", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.width(4.dp))
                                }

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = CharcoalCard.copy(alpha = 0.92f),
                                    border = BorderStroke(1.dp, SubtleBorder)
                                ) {
                                    Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        ModeToggleTab(
                                            label = "Move 3D",
                                            icon = Icons.Default.OpenWith,
                                            selected = preview3D && mode3D == Interaction3DMode.MOVE
                                        ) {
                                            preview3D = true
                                            mode3D = Interaction3DMode.MOVE
                                        }
                                        ModeToggleTab(
                                            label = "Color 3D",
                                            icon = Icons.Default.Brush,
                                            selected = preview3D && mode3D == Interaction3DMode.PAINT
                                        ) {
                                            preview3D = true
                                            mode3D = Interaction3DMode.PAINT
                                        }
                                        ModeToggleTab(
                                            label = "2D",
                                            icon = Icons.Default.GridView,
                                            selected = !preview3D
                                        ) {
                                            preview3D = false
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (showOuterLayer) EmeraldDark else CharcoalCard.copy(alpha = 0.9f),
                                        border = BorderStroke(1.dp, if (showOuterLayer) EmeraldPrimary else SubtleBorder),
                                        modifier = Modifier.clickable { showOuterLayer = !showOuterLayer }
                                    ) {
                                        Text(
                                            if (showOuterLayer) "3D On" else "3D Off",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (showOuterLayer) EmeraldPrimary else TextSecondary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                                        )
                                    }
                                    if (!isLandscape) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSlimModel) EmeraldDark else CharcoalCard.copy(alpha = 0.9f),
                                            border = BorderStroke(1.dp, if (isSlimModel) EmeraldPrimary else SubtleBorder),
                                            modifier = Modifier.clickable { isSlimModel = !isSlimModel }
                                        ) {
                                            Text(
                                                if (isSlimModel) "Slim" else "Classic",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSlimModel) EmeraldPrimary else TextPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Reusable 2D Pixel Canvas + Tools + Color Swatches Panel
                @Composable
                fun PixelEditorPane(paneModifier: Modifier) {
                    GlassCard(modifier = paneModifier, cornerRadius = 16.dp) {
                        Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                            // Part Face Tabs: Front, Back, Left, Right, Top, Bottom
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SkinPartFace.entries.forEach { face ->
                                    val sel = activeFace == face
                                    Surface(
                                        modifier = Modifier.weight(1f).clickable { activeFace = face },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (sel) EmeraldPrimary else CharcoalElevated
                                    ) {
                                        Text(
                                            text = face.label,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = if (sel) Color(0xFF04180B) else TextSecondary,
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Interactive 16x32 Pixel Painting Grid mapped to real 64x64 skin UV coordinates
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF101513))
                                        .pointerInput(activeFace, activeTool, activeColor, workingBitmap, isSlimModel, mirrorX) {
                                            detectTapGestures { pos ->
                                                val uv = screenPosToSkinUv(pos, size.width.toFloat(), size.height.toFloat(), activeFace, isSlimModel)
                                                if (uv != null) {
                                                    pushUndo()
                                                    paintUvPixel(uv.first, uv.second)
                                                }
                                            }
                                        }
                                        .pointerInput(activeFace, activeTool, activeColor, workingBitmap, isSlimModel, mirrorX) {
                                            detectDragGestures(
                                                onDragStart = { pushUndo() },
                                                onDrag = { change, _ ->
                                                    val uv = screenPosToSkinUv(change.position, size.width.toFloat(), size.height.toFloat(), activeFace, isSlimModel)
                                                    if (uv != null) paintUvPixel(uv.first, uv.second)
                                                }
                                            )
                                        }
                                ) {
                                    val version = canvasVersion
                                    Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                                        @Suppress("UNUSED_EXPRESSION")
                                        version
                                        val cols = 16
                                        val rows = 32
                                        val cell = minOf(size.width / cols, size.height / rows)
                                        val ox = (size.width - cols * cell) * 0.5f
                                        val oy = (size.height - rows * cell) * 0.5f

                                        for (gy in 0 until rows) {
                                            for (gx in 0 until cols) {
                                                val uv = gridCellToSkinUv(gx, gy, activeFace, isSlimModel)
                                                val left = ox + gx * cell
                                                val top = oy + gy * cell
                                                if (uv != null) {
                                                    val pxColor = workingBitmap.getPixel(uv.first, uv.second)
                                                    if (AndroidColor.alpha(pxColor) > 0) {
                                                        drawRect(Color(pxColor), Offset(left, top), Size(cell, cell))
                                                    } else {
                                                        drawRect(Color(0xFF171D1B), Offset(left, top), Size(cell, cell))
                                                    }
                                                    drawRect(Color(0x22FFFFFF), Offset(left, top), Size(cell, cell), style = Stroke(0.6f))
                                                }
                                            }
                                        }
                                    }
                                }

                                // Vertical Tool Rail (Pencil, Eraser, Fill, Eyedropper, Mirror X)
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    PaintToolBtn(Icons.Default.Edit, "Pencil", activeTool == PaintTool.PENCIL) { activeTool = PaintTool.PENCIL }
                                    PaintToolBtn(Icons.Default.Delete, "Eraser", activeTool == PaintTool.ERASER) { activeTool = PaintTool.ERASER }
                                    PaintToolBtn(Icons.Default.FormatColorFill, "Fill", activeTool == PaintTool.FILL) { activeTool = PaintTool.FILL }
                                    PaintToolBtn(Icons.Default.Colorize, "Eyedropper", activeTool == PaintTool.EYEDROPPER) { activeTool = PaintTool.EYEDROPPER }
                                    PaintToolBtn(Icons.Default.Flip, "Mirror X", mirrorX) { mirrorX = !mirrorX }
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            // Color Swatches + Rainbow HSV Color Picker trigger
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Current active color badge + rainbow wheel
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(activeColor))
                                        .border(
                                            2.dp,
                                            Brush.sweepGradient(
                                                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                                            ),
                                            CircleShape
                                        )
                                        .clickable { showColorPicker = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Palette, contentDescription = "Custom Color Picker", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                                }

                                swatches.forEach { c ->
                                    val isSel = activeColor == c
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(c))
                                            .border(if (isSel) 2.dp else 1.dp, if (isSel) EmeraldPrimary else GlassBorder, CircleShape)
                                            .clickable { activeColor = c }
                                    )
                                }
                            }
                        }
                    }
                }

                if (isLandscape) {
                    // Landscape 4-pane Studio
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 1. Left Rail
                        GlassCard(modifier = Modifier.width(68.dp).fillMaxHeight(), cornerRadius = 16.dp) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                SkinRailTab.entries.forEach { tab ->
                                    val sel = railTab == tab
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (sel) EmeraldDark else Color.Transparent,
                                        border = if (sel) BorderStroke(1.dp, EmeraldPrimary) else null,
                                        modifier = Modifier
                                            .width(56.dp)
                                            .clickable {
                                                railTab = tab
                                                if (tab == SkinRailTab.IMPORT) {
                                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                }
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(tab.icon, contentDescription = tab.label, tint = if (sel) EmeraldPrimary else TextSecondary, modifier = Modifier.size(18.dp))
                                            Text(tab.label, fontSize = 9.sp, color = if (sel) EmeraldPrimary else TextSecondary)
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Skin Library Pane
                        GlassCard(modifier = Modifier.weight(0.85f).fillMaxHeight(), cornerRadius = 16.dp) {
                            SkinLibraryPaneContent(
                                railTab = railTab,
                                search = search,
                                onSearchChange = { search = it },
                                filteredSkins = filteredSkins,
                                selectedSkin = selectedSkin,
                                isSlimModel = isSlimModel,
                                onSelectSkin = { selectedSkin = it },
                                onSetSlim = { isSlimModel = it },
                                onToggleFavorite = { viewModel.toggleSkinFavorite(it) },
                                onImportClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            )
                        }

                        // 3. Center Single-Character 3D / 2D Interactive Pane
                        CharacterViewportPane(Modifier.weight(1.05f).fillMaxHeight())

                        // 4. Right 2D Pixel Canvas + Tool Rail + Colors
                        PixelEditorPane(Modifier.weight(1.2f).fillMaxHeight())
                    }
                } else {
                    // Portrait Vertical 2-Pane Studio (Works comfortably in handheld portrait!)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CharacterViewportPane(Modifier.weight(0.47f).fillMaxWidth())
                        PixelEditorPane(Modifier.weight(0.53f).fillMaxWidth())
                    }
                }
            }
        }
    }

    // Portrait Skin Library + Import + Classic/Slim Modal Sheet
    if (showSkinLibrarySheet) {
        ModalBottomSheet(
            onDismissRequest = { showSkinLibrarySheet = false },
            containerColor = CharcoalCard,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Character Skin Library", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ModelToggleChip("Classic", !isSlimModel) { isSlimModel = false }
                        ModelToggleChip("Slim", isSlimModel) { isSlimModel = true }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    SkinLibraryPaneContent(
                        railTab = SkinRailTab.LIBRARY,
                        search = search,
                        onSearchChange = { search = it },
                        filteredSkins = filteredSkins,
                        selectedSkin = selectedSkin,
                        isSlimModel = isSlimModel,
                        onSelectSkin = {
                            selectedSkin = it
                            showSkinLibrarySheet = false
                        },
                        onSetSlim = { isSlimModel = it },
                        onToggleFavorite = { viewModel.toggleSkinFavorite(it) },
                        onImportClick = {
                            showSkinLibrarySheet = false
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                }
            }
        }
    }

    // Full Custom HSV Color Picker Dialog
    if (showColorPicker) {
        HsvColorPickerDialog(
            initialColor = activeColor,
            onDismiss = { showColorPicker = false },
            onSelectColor = { chosen ->
                activeColor = chosen
                showColorPicker = false
            }
        )
    }
}

@Composable
private fun SkinLibraryPaneContent(
    railTab: SkinRailTab,
    search: String,
    onSearchChange: (String) -> Unit,
    filteredSkins: List<SkinAsset>,
    selectedSkin: SkinAsset?,
    isSlimModel: Boolean,
    onSelectSkin: (SkinAsset) -> Unit,
    onSetSlim: (Boolean) -> Unit,
    onToggleFavorite: (SkinAsset) -> Unit,
    onImportClick: () -> Unit
) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            placeholder = { Text("Search skins...", fontSize = 11.sp, color = TextMuted) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = TextSecondary, modifier = Modifier.size(14.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CharcoalElevated,
                unfocusedContainerColor = CharcoalElevated,
                focusedBorderColor = EmeraldPrimary,
                unfocusedBorderColor = SubtleBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        )
        Spacer(Modifier.height(8.dp))
        if (railTab == SkinRailTab.SETTINGS) {
            Text("Character Model", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModelToggleChip("Classic (4px)", !isSlimModel) { onSetSlim(false) }
                ModelToggleChip("Slim (3px)", isSlimModel) { onSetSlim(true) }
            }
            Spacer(Modifier.height(12.dp))
            selectedSkin?.let { s ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CharcoalElevated,
                    modifier = Modifier.fillMaxWidth().clickable { onToggleFavorite(s) }
                ) {
                    Text(
                        if (s.isFavorite) "Remove from Favorites" else "Add to Favorites",
                        color = EmeraldPrimary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 4.dp)
            ) {
                items(filteredSkins, key = { it.id }) { skin ->
                    val thumb = remember(skin.id, skin.filePath) {
                        SkinManager.renderFrontThumbnail(
                            SkinManager.loadSkinBitmap(context, skin.id, skin.filePath)
                        ).asImageBitmap()
                    }
                    val isSel = selectedSkin?.id == skin.id
                    Box(
                        modifier = Modifier
                            .height(74.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CharcoalElevated)
                            .border(if (isSel) 2.dp else 1.dp, if (isSel) EmeraldPrimary else SubtleBorder, RoundedCornerShape(10.dp))
                            .clickable { onSelectSkin(skin) },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(bitmap = thumb, contentDescription = skin.name, modifier = Modifier.size(44.dp, 62.dp), filterQuality = FilterQuality.None)
                        if (isSel) {
                            Box(
                                modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).size(14.dp).clip(CircleShape).background(EmeraldPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Check, null, tint = Color(0xFF04180B), modifier = Modifier.size(10.dp))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CharcoalElevated,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onImportClick)
                .testTag("import_skin_png_button")
        ) {
            Row(
                modifier = Modifier.padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Add, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import Skin", fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun HsvColorPickerDialog(
    initialColor: Int,
    onDismiss: () -> Unit,
    onSelectColor: (Int) -> Unit
) {
    val initHsv = remember(initialColor) {
        FloatArray(3).apply { AndroidColor.colorToHSV(initialColor, this) }
    }
    var hue by remember { mutableFloatStateOf(initHsv[0]) }
    var sat by remember { mutableFloatStateOf(initHsv[1]) }
    var value by remember { mutableFloatStateOf(initHsv[2]) }
    val currentColor = Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
    val argb = currentColor.toArgb()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalCard,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(currentColor)
                        .border(1.5.dp, GlassBorder, CircleShape)
                )
                Text("Choose Color", color = TextPrimary)
                Spacer(Modifier.weight(1f))
                Text(
                    "#${Integer.toHexString(argb).uppercase().takeLast(6)}",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Saturation / Value 2D pad
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                        .pointerInput(hue) {
                            detectTapGestures { pos ->
                                sat = (pos.x / size.width).coerceIn(0f, 1f)
                                value = (1f - pos.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                        .pointerInput(hue) {
                            detectDragGestures { change, _ ->
                                sat = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(Color.White, radius = 10f, center = Offset(cx, cy), style = Stroke(3f))
                        drawCircle(Color.Black, radius = 12f, center = Offset(cx, cy), style = Stroke(1.5f))
                    }
                }

                // Hue Slider
                Text("Hue (${hue.toInt()}°)", fontSize = 12.sp, color = TextSecondary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                            )
                        )
                )
                Slider(
                    value = hue,
                    onValueChange = { hue = it },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = EmeraldPrimary)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelectColor(argb) }) {
                Text("Use Color", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

private fun gridCellToSkinUv(gx: Int, gy: Int, face: SkinPartFace, slim: Boolean = false): Pair<Int, Int>? {
    val armW = if (slim) 3 else 4
    val rArmMaxGx = armW - 1 // 0..3 classic, 0..2 slim (shifted toward torso: 1..3)
    return when (face) {
        SkinPartFace.FRONT -> when {
            gx in 4..11 && gy in 0..7 -> (8 + (gx - 4)) to (8 + gy)
            gx in 4..11 && gy in 8..19 -> (20 + (gx - 4)) to (20 + (gy - 8))
            !slim && gx in 0..3 && gy in 8..19 -> (44 + gx) to (20 + (gy - 8))
            slim && gx in 1..3 && gy in 8..19 -> (44 + (gx - 1)) to (20 + (gy - 8))
            !slim && gx in 12..15 && gy in 8..19 -> (36 + (gx - 12)) to (52 + (gy - 8))
            slim && gx in 12..14 && gy in 8..19 -> (36 + (gx - 12)) to (52 + (gy - 8))
            gx in 4..7 && gy in 20..31 -> (4 + (gx - 4)) to (20 + (gy - 20))
            gx in 8..11 && gy in 20..31 -> (20 + (gx - 8)) to (52 + (gy - 20))
            else -> null
        }
        SkinPartFace.BACK -> when {
            gx in 4..11 && gy in 0..7 -> (24 + (gx - 4)) to (8 + gy)
            gx in 4..11 && gy in 8..19 -> (32 + (gx - 4)) to (20 + (gy - 8))
            !slim && gx in 0..3 && gy in 8..19 -> (52 + gx) to (20 + (gy - 8))
            slim && gx in 1..3 && gy in 8..19 -> (44 + armW + 4 + (gx - 1)) to (20 + (gy - 8))
            !slim && gx in 12..15 && gy in 8..19 -> (44 + (gx - 12)) to (52 + (gy - 8))
            slim && gx in 12..14 && gy in 8..19 -> (36 + armW + 4 + (gx - 12)) to (52 + (gy - 8))
            gx in 4..7 && gy in 20..31 -> (12 + (gx - 4)) to (20 + (gy - 20))
            gx in 8..11 && gy in 20..31 -> (28 + (gx - 8)) to (52 + (gy - 20))
            else -> null
        }
        SkinPartFace.LEFT -> when {
            gx in 4..11 && gy in 0..7 -> (16 + (gx - 4)) to (8 + gy)
            gx in 6..9 && gy in 8..19 -> (36 + armW + (gx - 6)) to (52 + (gy - 8))
            gx in 6..9 && gy in 20..31 -> (24 + (gx - 6)) to (52 + (gy - 20))
            else -> null
        }
        SkinPartFace.RIGHT -> when {
            gx in 4..11 && gy in 0..7 -> (0 + (gx - 4)) to (8 + gy)
            gx in 6..9 && gy in 8..19 -> (40 + (gx - 6)) to (20 + (gy - 8))
            gx in 6..9 && gy in 20..31 -> (0 + (gx - 6)) to (20 + (gy - 20))
            else -> null
        }
        SkinPartFace.TOP -> if (gx in 4..11 && gy in 4..11) (8 + (gx - 4)) to (0 + (gy - 4)) else null
        SkinPartFace.BOTTOM -> if (gx in 4..11 && gy in 4..11) (16 + (gx - 4)) to (0 + (gy - 4)) else null
    }
}

private fun mirroredSkinUv(x: Int, y: Int, slim: Boolean): Pair<Int, Int>? {
    val armW = if (slim) 3 else 4
    return when {
        // Head front (8..15, 8..15)
        x in 8..15 && y in 8..15 -> (23 - x) to y
        // Head back (24..31, 8..15)
        x in 24..31 && y in 8..15 -> (55 - x) to y
        // Head top (8..15, 0..7) & bottom (16..23, 0..7)
        x in 8..15 && y in 0..7 -> (23 - x) to y
        x in 16..23 && y in 0..7 -> (39 - x) to y
        // Head right (0..7, 8..15) <-> left (16..23, 8..15)
        x in 0..7 && y in 8..15 -> (23 - x) to y
        x in 16..23 && y in 8..15 -> (23 - x) to y
        // Torso front (20..27, 20..31) & back (32..39, 20..31)
        x in 20..27 && y in 20..31 -> (47 - x) to y
        x in 32..39 && y in 20..31 -> (71 - x) to y
        // Right Arm front (44..44+armW-1, 20..31) <-> Left Arm front (36..36+armW-1, 52..63)
        x in 44 until (44 + armW) && y in 20..31 -> (36 + (armW - 1 - (x - 44))) to (y + 32)
        x in 36 until (36 + armW) && y in 52..63 -> (44 + (armW - 1 - (x - 36))) to (y - 32)
        // Right Leg front (4..7, 20..31) <-> Left Leg front (20..23, 52..63)
        x in 4..7 && y in 20..31 -> (23 - (x - 4)) to (y + 32)
        x in 20..23 && y in 52..63 -> (7 - (x - 20)) to (y - 32)
        else -> null
    }
}

private fun screenPosToSkinUv(pos: Offset, width: Float, height: Float, face: SkinPartFace, slim: Boolean): Pair<Int, Int>? {
    val cols = 16
    val rows = 32
    val cell = minOf(width / cols, height / rows)
    val ox = (width - cols * cell) * 0.5f
    val oy = (height - rows * cell) * 0.5f
    val gx = ((pos.x - ox) / cell).toInt()
    val gy = ((pos.y - oy) / cell).toInt()
    return gridCellToSkinUv(gx, gy, face, slim)
}

@Composable
private fun PaintToolBtn(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmeraldDark else CharcoalElevated,
        border = BorderStroke(1.dp, if (selected) EmeraldPrimary else SubtleBorder),
        modifier = Modifier.size(36.dp).clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = if (selected) EmeraldPrimary else TextPrimary, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun ModeToggleTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) EmeraldDark else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, EmeraldPrimary) else null,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (selected) EmeraldPrimary else TextSecondary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (selected) EmeraldPrimary else TextSecondary)
        }
    }
}

@Composable
private fun ModelToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmeraldDark else CharcoalElevated,
        border = BorderStroke(1.dp, if (selected) EmeraldPrimary else SubtleBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(label, fontSize = 11.sp, color = if (selected) EmeraldPrimary else TextPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
    }
}
