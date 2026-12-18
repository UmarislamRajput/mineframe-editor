package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.BodyPart
import com.example.model.CompositionGuide
import com.example.model.GraphicKind
import com.example.model.GraphicOverlayItem
import com.example.model.ItemType
import com.example.model.LightingPreset
import com.example.model.LightingSettings
import com.example.model.PartTransform
import com.example.model.PosePreset
import com.example.model.SceneObject
import com.example.model.SceneObjectType
import com.example.model.TextFontStyle
import com.example.model.TextOverlayItem
import com.example.model.TransformTool
import com.example.model.WeatherMode
import com.example.ui.StudioViewModel
import com.example.ui.components.BackCircleButton
import com.example.ui.components.CircleIconButton
import com.example.ui.components.EmeraldGlowButton
import com.example.ui.components.GlassCard
import com.example.ui.components.ObsidianStudioBackground
import com.example.ui.components.ToolPillButton
import com.example.ui.components.Viewport3D
import com.example.ui.components.XyzAxisIndicator
import com.example.ui.components.screenDragToWorldDelta
import com.example.ui.theme.AxisBlue
import com.example.ui.theme.AxisGreen
import com.example.ui.theme.AxisRed
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.UUID

private enum class EditorSidePanel { NONE, CAMERA, LIGHTING, POSE, TEXT_GRAPHICS, HIERARCHY }

/**
 * Main Landscape 3D Editor (matches Screenshot 1 Top-Right) with Camera, Lighting,
 * XYZ Transform Gizmos, Character Posing, World Editor access, Text/Graphics, and Export.
 */
@Composable
fun Editor3DScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onOpenAddModel: () -> Unit,
    onOpenWorldEditor: () -> Unit,
    onOpenSkinEditor: () -> Unit,
    onOpenExport: () -> Unit
) {
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val project = editor.activeProject
    val selectedObj = project?.sceneObjects?.find { it.id == editor.selectedObjectId }
    val haptic = LocalHapticFeedback.current

    val gallerySkinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.importGallerySkinForSelectedCharacter(uri)
        }
    }
    val customModelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.importCustomModelFromUri(uri)
        }
    }
    val shaderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.importCustomShaderFromUri(uri)
        }
    }
    val texturePackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.importTexturePackUri(uri)
        }
    }

    var activePanel by remember { mutableStateOf(EditorSidePanel.NONE) }
    var showOverflow by remember { mutableStateOf(false) }

    ObsidianStudioBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            // Central Full-Viewport Real-Time OpenGL ES 3.0 Renderer
            Viewport3D(
                snapshot = viewModel.currentRenderSnapshot(),
                meshData = editor.meshData,
                transformTool = editor.transformTool,
                selectedObject = selectedObj,
                onOrbitCamera = { dyaw, dpitch ->
                    viewModel.updateCamera { c ->
                        c.copy(yaw = (c.yaw + dyaw) % 360f, pitch = (c.pitch + dpitch).coerceIn(-85f, 85f))
                    }
                },
                onZoomPanCamera = { zoom, panX, panY ->
                    viewModel.updateCamera { c ->
                        c.copy(
                            distance = (c.distance / zoom).coerceIn(3f, 120f),
                            targetX = c.targetX - panX * 0.03f,
                            targetY = c.targetY + panY * 0.03f
                        )
                    }
                },
                onTransformSelectedObject = { dx, dy, _ ->
                    val yaw = project?.camera?.yaw ?: 0f
                    val isWhole = editor.selectedBodyPart == BodyPart.ALL || selectedObj?.type != SceneObjectType.CHARACTER
                    when (editor.transformTool) {
                        TransformTool.MOVE -> {
                            val sens = if (isWhole) 0.015f else 0.006f
                            val (wx, wy, wz) = screenDragToWorldDelta(yaw, dx, dy, sens)
                            viewModel.updateSelectedBodyPartTransform { t ->
                                t.copy(
                                    posX = if (isWhole) t.posX + wx else (t.posX + wx).coerceIn(-1.5f, 1.5f),
                                    posY = if (isWhole) (t.posY + wy).coerceAtLeast(-20f) else (t.posY + wy).coerceIn(-1.5f, 1.5f),
                                    posZ = if (isWhole) t.posZ + wz else (t.posZ + wz).coerceIn(-1.5f, 1.5f)
                                )
                            }
                        }
                        TransformTool.ROTATE -> {
                            viewModel.updateSelectedBodyPartTransform { t ->
                                t.copy(
                                    rotY = (t.rotY + dx * 0.28f) % 360f,
                                    rotX = (t.rotX + dy * 0.22f).coerceIn(-175f, 175f)
                                )
                            }
                        }
                        TransformTool.SCALE -> {
                            val deltaScale = (-dy * 0.0035f)
                            val minS = if (isWhole) 0.2f else 0.25f
                            val maxS = if (isWhole) 5f else 2.5f
                            viewModel.updateSelectedBodyPartTransform { t ->
                                val s = (t.scaleX + deltaScale).coerceIn(minS, maxS)
                                t.copy(scaleX = s, scaleY = s, scaleZ = s)
                            }
                        }
                        TransformTool.SELECT -> {}
                    }
                },
                onSelectObject = {
                    if (it != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.selectObject(it)
                },
                onSelectBodyPart = { part ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.selectBodyPart(part)
                }
            )

            // Composition Guides Overlay
            val guide = project?.camera?.guide ?: CompositionGuide.NONE
            if (guide != CompositionGuide.NONE) {
                CompositionGuideOverlay(guide = guide)
            }

            // Live Text & Graphics Preview Overlay
            if (project != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    project.textOverlays.forEach { t ->
                        Text(
                            text = t.text,
                            color = Color(t.colorArgb),
                            fontSize = (t.fontSizeSp * 0.65f).sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = (t.yNorm * 140).dp)
                        )
                    }
                }
            }

            // Top Chrome Bar matching Screenshot 1 Top-Right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (editor.isFullscreen) "" else "3D Editor",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                if (!editor.isFullscreen && editor.loadedChunks.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CharcoalCard.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, if (editor.isStreamingChunks) EmeraldPrimary else SubtleBorder)
                    ) {
                        Text(
                            text = if (editor.isStreamingChunks) {
                                "Streaming (${editor.loadedChunks.size})..."
                            } else {
                                "${editor.loadedChunks.size} chunks"
                            },
                            fontSize = 10.sp,
                            color = if (editor.isStreamingChunks) EmeraldPrimary else TextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))

                if (!editor.isFullscreen) {
                    // Undo / Redo pill
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = CharcoalCard.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                            CircleIconButton(
                                icon = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                onClick = { viewModel.undoWorldEdit() },
                                size = 36.dp
                            )
                            CircleIconButton(
                                icon = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                onClick = { viewModel.redoWorldEdit() },
                                size = 36.dp
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    EmeraldGlowButton(
                        text = "+ Add",
                        icon = Icons.Default.Add,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenAddModel()
                        },
                        testTag = "editor_add_object_button"
                    )
                    Spacer(Modifier.width(6.dp))
                    CircleIconButton(
                        icon = Icons.Default.Brightness4,
                        contentDescription = "Day / Night",
                        active = project?.lighting?.preset == LightingPreset.NIGHT,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.toggleDayNight()
                        },
                        size = 38.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    CircleIconButton(
                        icon = Icons.Default.CloudQueue,
                        contentDescription = "Weather",
                        active = project?.lighting?.weather != WeatherMode.CLEAR,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.cycleWeather()
                        },
                        size = 38.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    EmeraldGlowButton(
                        text = "Export",
                        icon = Icons.Default.RocketLaunch,
                        onClick = {
                            viewModel.generateThumbnailPreview(saveToGallery = false)
                            onOpenExport()
                        },
                        testTag = "editor_generate_thumbnail_button"
                    )
                    Spacer(Modifier.width(8.dp))
                }

                CircleIconButton(
                    icon = Icons.Default.Fullscreen,
                    contentDescription = "Toggle Fullscreen",
                    onClick = { viewModel.toggleFullscreen() },
                    active = editor.isFullscreen,
                    size = 40.dp
                )
                Spacer(Modifier.width(6.dp))
                Box {
                    CircleIconButton(
                        icon = Icons.Default.MoreVert,
                        contentDescription = "More Options",
                        onClick = { showOverflow = true },
                        size = 40.dp
                    )
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false },
                        containerColor = CharcoalCard
                    ) {
                        DropdownMenuItem(
                            text = { Text("Save Project", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Save, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; viewModel.saveProjectNow() }
                        )
                        DropdownMenuItem(
                            text = { Text("World Block Editor", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Edit, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; onOpenWorldEditor() }
                        )
                        DropdownMenuItem(
                            text = { Text("Object Hierarchy", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Layers, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; activePanel = EditorSidePanel.HIERARCHY }
                        )
                        DropdownMenuItem(
                            text = { Text("Import 3D Model (.glb/.gltf/.obj)", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.UploadFile, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; customModelLauncher.launch(arrayOf("*/*")) }
                        )
                        DropdownMenuItem(
                            text = { Text("Add Point Light", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Lightbulb, null, tint = EmeraldPrimary) },
                            onClick = {
                                showOverflow = false
                                viewModel.addObjectToScene(SceneObjectType.LIGHT, "POINT_WARM", "Point Light", lightPower = 12f)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Import Shader (MCPE / Java)", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.WbSunny, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; shaderLauncher.launch(arrayOf("*/*")) }
                        )
                        DropdownMenuItem(
                            text = { Text("Import Texture Pack (.zip/.mcpack)", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.PhotoLibrary, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; texturePackLauncher.launch(arrayOf("*/*")) }
                        )
                        DropdownMenuItem(
                            text = { Text("Skin Editor", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.AccessibilityNew, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; onOpenSkinEditor() }
                        )
                    }
                }
            }

            if (!editor.isFullscreen) {
                // XYZ Axis Orientation Indicator top-left below header (Screenshot 1 Top-Right)
                XyzAxisIndicator(
                    yawDeg = project?.camera?.yaw ?: 42f,
                    pitchDeg = project?.camera?.pitch ?: 28f,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(start = 16.dp, top = 66.dp)
                )

                // Right Floating Vertical Dock matching Screenshot 1 Top-Right (Camera, Light, Grid, Reset + World, Pose, Text)
                GlassCard(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp, top = 36.dp),
                    cornerRadius = 18.dp
                ) {
                    Column(
                        modifier = Modifier
                            .padding(6.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ToolPillButton(Icons.Default.CameraAlt, "Camera", activePanel == EditorSidePanel.CAMERA, {
                            activePanel = if (activePanel == EditorSidePanel.CAMERA) EditorSidePanel.NONE else EditorSidePanel.CAMERA
                        })
                        ToolPillButton(Icons.Default.WbSunny, "Light", activePanel == EditorSidePanel.LIGHTING, {
                            activePanel = if (activePanel == EditorSidePanel.LIGHTING) EditorSidePanel.NONE else EditorSidePanel.LIGHTING
                        })
                        ToolPillButton(Icons.Default.GridOn, "Grid", editor.showGrid, {
                            viewModel.toggleGrid()
                        })
                        ToolPillButton(Icons.Default.Refresh, "Reset", false, {
                            viewModel.resetCamera()
                        })
                        ToolPillButton(Icons.Default.Edit, "World", false, onOpenWorldEditor)
                        ToolPillButton(Icons.Default.AccessibilityNew, "Rig", activePanel == EditorSidePanel.POSE, {
                            activePanel = if (activePanel == EditorSidePanel.POSE) EditorSidePanel.NONE else EditorSidePanel.POSE
                        })
                        ToolPillButton(Icons.Default.TextFields, "Text", activePanel == EditorSidePanel.TEXT_GRAPHICS, {
                            activePanel = if (activePanel == EditorSidePanel.TEXT_GRAPHICS) EditorSidePanel.NONE else EditorSidePanel.TEXT_GRAPHICS
                        })
                    }
                }

                // Active Left Side Inspector Panel
                if (activePanel != EditorSidePanel.NONE && project != null) {
                    GlassCard(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 12.dp, top = 56.dp, bottom = 70.dp)
                            .width(308.dp)
                            .fillMaxHeight(0.78f),
                        cornerRadius = 18.dp
                    ) {
                        when (activePanel) {
                            EditorSidePanel.CAMERA -> CameraInspectorPanel(viewModel, project.camera) { activePanel = EditorSidePanel.NONE }
                            EditorSidePanel.LIGHTING -> LightingInspectorPanel(viewModel, project.lighting) { activePanel = EditorSidePanel.NONE }
                            EditorSidePanel.POSE -> PoseInspectorPanel(
                                viewModel = viewModel,
                                selectedObj = selectedObj,
                                selectedPart = editor.selectedBodyPart,
                                onOpenSkinEditor = onOpenSkinEditor
                            ) { activePanel = EditorSidePanel.NONE }
                            EditorSidePanel.TEXT_GRAPHICS -> TextGraphicsInspectorPanel(viewModel, project.textOverlays, project.graphicOverlays) { activePanel = EditorSidePanel.NONE }
                            EditorSidePanel.HIERARCHY -> HierarchyInspectorPanel(viewModel, project.sceneObjects, editor.selectedObjectId) { activePanel = EditorSidePanel.NONE }
                            EditorSidePanel.NONE -> {}
                        }
                    }
                }

                // Bottom Transform Bar when an object is selected
                if (selectedObj != null) {
                    BottomTransformBar(
                        selectedObj = selectedObj,
                        selectedBodyPart = editor.selectedBodyPart,
                        activeTool = editor.transformTool,
                        snapToGrid = editor.snapToGrid,
                        onCycleTool = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.cycleTransformTool()
                        },
                        onOpenRig = { activePanel = EditorSidePanel.POSE },
                        onChangeGallerySkin = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            gallerySkinLauncher.launch("image/*")
                        },
                        onSetLightPower = { viewModel.setSelectedLightPower(it) },
                        onToggleSnap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleSnapToGrid()
                        },
                        onFocus = { viewModel.focusOnSelectedObject() },
                        onDuplicate = { viewModel.duplicateSelectedObject() },
                        onDelete = { viewModel.deleteSelectedObject() },
                        onNudge = { axis, delta ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val isWhole = editor.selectedBodyPart == BodyPart.ALL || selectedObj.type != SceneObjectType.CHARACTER
                            viewModel.updateSelectedBodyPartTransform { t ->
                                when (editor.transformTool) {
                                    TransformTool.MOVE, TransformTool.SELECT -> {
                                        val step = if (isWhole) delta * 0.5f else delta * 0.15f
                                        when (axis) {
                                            0 -> t.copy(posX = t.posX + step)
                                            1 -> t.copy(posY = t.posY + step)
                                            else -> t.copy(posZ = t.posZ + step)
                                        }
                                    }
                                    TransformTool.ROTATE -> when (axis) {
                                        0 -> t.copy(rotX = (t.rotX + delta * 8f) % 360f)
                                        1 -> t.copy(rotY = (t.rotY + delta * 8f) % 360f)
                                        else -> t.copy(rotZ = (t.rotZ + delta * 8f) % 360f)
                                    }
                                    TransformTool.SCALE -> {
                                        val minS = if (isWhole) 0.2f else 0.25f
                                        val maxS = if (isWhole) 5f else 2.5f
                                        val step = delta * 0.08f
                                        when (axis) {
                                            0 -> t.copy(scaleX = (t.scaleX + step).coerceIn(minS, maxS))
                                            1 -> t.copy(scaleY = (t.scaleY + step).coerceIn(minS, maxS))
                                            else -> t.copy(scaleZ = (t.scaleZ + step).coerceIn(minS, maxS))
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompositionGuideOverlay(guide: CompositionGuide) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val c = Color.White.copy(alpha = 0.45f)
        when (guide) {
            CompositionGuide.RULE_OF_THIRDS -> {
                drawLine(c, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.5f)
                drawLine(c, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1.5f)
                drawLine(c, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1.5f)
                drawLine(c, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1.5f)
            }
            CompositionGuide.CENTER -> {
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawLine(c, Offset(cx - 24f, cy), Offset(cx + 24f, cy), 2f)
                drawLine(c, Offset(cx, cy - 24f), Offset(cx, cy + 24f), 2f)
            }
            CompositionGuide.SAFE_AREA -> {
                val padX = size.width * 0.08f
                val padY = size.height * 0.08f
                drawRect(
                    color = c,
                    topLeft = Offset(padX, padY),
                    size = androidx.compose.ui.geometry.Size(size.width - padX * 2, size.height - padY * 2),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                    )
                )
            }
            CompositionGuide.NONE -> {}
        }
    }
}

@Composable
private fun BottomTransformBar(
    selectedObj: SceneObject,
    selectedBodyPart: BodyPart,
    activeTool: TransformTool,
    snapToGrid: Boolean,
    onCycleTool: () -> Unit,
    onOpenRig: () -> Unit,
    onChangeGallerySkin: () -> Unit,
    onSetLightPower: (Float) -> Unit,
    onToggleSnap: () -> Unit,
    onFocus: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onNudge: (axis: Int, delta: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePt = if (selectedObj.type == SceneObjectType.CHARACTER && selectedBodyPart != BodyPart.ALL) {
        selectedObj.pose.getPartTransform(selectedBodyPart)
    } else {
        with(selectedObj.transform) {
            PartTransform(posX, posY, posZ, rotX, rotY, rotZ, scaleX, scaleY, scaleZ)
        }
    }
    val (dispX, dispY, dispZ) = when (activeTool) {
        TransformTool.ROTATE -> Triple(activePt.rotX, activePt.rotY, activePt.rotZ)
        TransformTool.SCALE -> Triple(activePt.scaleX, activePt.scaleY, activePt.scaleZ)
        else -> Triple(activePt.posX, activePt.posY, activePt.posZ)
    }
    val modeIcon = when (activeTool) {
        TransformTool.MOVE -> Icons.Default.OpenWith
        TransformTool.ROTATE -> Icons.Default.RotateRight
        TransformTool.SCALE -> Icons.Default.ZoomOutMap
        TransformTool.SELECT -> Icons.Default.CenterFocusStrong
    }
    val modeLabel = when (activeTool) {
        TransformTool.MOVE -> "Move"
        TransformTool.ROTATE -> "Rotate"
        TransformTool.SCALE -> "Scale"
        TransformTool.SELECT -> "Normal"
    }

    GlassCard(modifier = modifier, cornerRadius = 16.dp) {
        Row(
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selectedObj.type == SceneObjectType.CHARACTER) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldDark,
                    border = BorderStroke(1.dp, EmeraldPrimary),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onOpenRig)
                ) {
                    Text(
                        text = selectedBodyPart.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                TransformToolPill(Icons.Default.PhotoLibrary, "Skin", false, onChangeGallerySkin)
            }
            // Single Cycle Mode Button: Move -> Rotate -> Scale -> Normal
            TransformToolPill(modeIcon, modeLabel, activeTool != TransformTool.SELECT, onCycleTool)

            if (selectedObj.type == SceneObjectType.LIGHT) {
                var powerText by remember(selectedObj.id, selectedObj.lightPower) {
                    mutableStateOf(selectedObj.lightPower.toInt().toString())
                }
                OutlinedTextField(
                    value = powerText,
                    onValueChange = { txt ->
                        powerText = txt.filter { it.isDigit() || it == '.' }
                        powerText.toFloatOrNull()?.let { onSetLightPower(it) }
                    },
                    label = { Text("Power", fontSize = 9.sp, color = TextSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.width(74.dp)
                )
            }

            Spacer(Modifier.width(4.dp))
            // X / Y / Z numeric nudge chips (Red, Green, Blue)
            AxisNudgeChip("X", AxisRed, dispX, { onNudge(0, -0.5f) }, { onNudge(0, 0.5f) })
            AxisNudgeChip("Y", AxisGreen, dispY, { onNudge(1, -0.5f) }, { onNudge(1, 0.5f) })
            AxisNudgeChip("Z", AxisBlue, dispZ, { onNudge(2, -0.5f) }, { onNudge(2, 0.5f) })

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (snapToGrid) EmeraldDark else CharcoalElevated,
                border = BorderStroke(1.dp, if (snapToGrid) EmeraldPrimary else SubtleBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onToggleSnap)
            ) {
                Text("Snap", fontSize = 10.sp, color = if (snapToGrid) EmeraldPrimary else TextSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
            }

            CircleIconButton(Icons.Default.CenterFocusStrong, "Focus", onFocus, size = 34.dp)
            CircleIconButton(Icons.Default.ContentCopy, "Duplicate", onDuplicate, size = 34.dp)
            CircleIconButton(Icons.Default.Delete, "Delete", onDelete, size = 34.dp)
        }
    }
}

@Composable
private fun TransformToolPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmeraldDark else CharcoalElevated,
        border = BorderStroke(1.dp, if (selected) EmeraldPrimary else SubtleBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = if (selected) EmeraldPrimary else TextPrimary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 11.sp, color = if (selected) EmeraldPrimary else TextPrimary)
        }
    }
}

@Composable
private fun AxisNudgeChip(axis: String, color: Color, value: Float, onDec: () -> Unit, onInc: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = CharcoalElevated,
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
    ) {
        Row(modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("-", color = color, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onDec).padding(horizontal = 4.dp))
            Text("$axis:${"%.1f".format(value)}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            Text("+", color = color, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onInc).padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun CameraInspectorPanel(
    viewModel: StudioViewModel,
    cam: com.example.model.CameraSettings,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PanelHeader("Camera & Composition", onClose)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Orthographic", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Switch(checked = cam.orthographic, onCheckedChange = { v -> viewModel.updateCamera { it.copy(orthographic = v) } })
        }
        LabeledSlider("Field of View", cam.fov, 25f..90f) { v -> viewModel.updateCamera { it.copy(fov = v) } }
        LabeledSlider("Distance", cam.distance, 4f..90f) { v -> viewModel.updateCamera { it.copy(distance = v) } }
        LabeledSlider("Yaw", cam.yaw, -180f..180f) { v -> viewModel.updateCamera { it.copy(yaw = v) } }
        LabeledSlider("Pitch", cam.pitch, -80f..80f) { v -> viewModel.updateCamera { it.copy(pitch = v) } }

        Text("Composition Guide", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CompositionGuide.entries) { g ->
                ChipOption(g.label, cam.guide == g) { viewModel.updateCamera { it.copy(guide = g) } }
            }
        }
        Text("Presets", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ChipOption("Hero", false) { viewModel.updateCamera { it.copy(yaw = 32f, pitch = 18f, distance = 20f) } }
            ChipOption("Isometric", false) { viewModel.updateCamera { it.copy(yaw = 45f, pitch = 35f, distance = 36f) } }
            ChipOption("Top", false) { viewModel.updateCamera { it.copy(yaw = 0f, pitch = 82f, distance = 42f) } }
        }
    }
}

@Composable
private fun LightingInspectorPanel(
    viewModel: StudioViewModel,
    light: LightingSettings,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PanelHeader("Lighting & Atmosphere", onClose)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(LightingPreset.entries) { p ->
                ChipOption(p.label, light.preset == p) {
                    viewModel.updateLighting { LightingSettings.fromPreset(p) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Shadows", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Switch(checked = light.shadowEnabled, onCheckedChange = { v -> viewModel.updateLighting { it.copy(shadowEnabled = v) } })
        }
        LabeledSlider("Sun Azimuth", light.sunAzimuth, 0f..360f) { v -> viewModel.updateLighting { it.copy(sunAzimuth = v) } }
        LabeledSlider("Sun Elevation", light.sunElevation, 10f..85f) { v -> viewModel.updateLighting { it.copy(sunElevation = v) } }
        LabeledSlider("Sun Intensity", light.sunIntensity, 0.2f..2f) { v -> viewModel.updateLighting { it.copy(sunIntensity = v) } }
        LabeledSlider("Ambient", light.ambientIntensity, 0.1f..1f) { v -> viewModel.updateLighting { it.copy(ambientIntensity = v) } }
        LabeledSlider("Shadow Softness", light.shadowSoftness, 0f..1f) { v -> viewModel.updateLighting { it.copy(shadowSoftness = v) } }
        LabeledSlider("Brightness", light.brightness, 0.5f..1.5f) { v -> viewModel.updateLighting { it.copy(brightness = v) } }
        LabeledSlider("Contrast", light.contrast, 0.6f..1.6f) { v -> viewModel.updateLighting { it.copy(contrast = v) } }
        LabeledSlider("Fog", light.fogDensity, 0f..0.8f) { v -> viewModel.updateLighting { it.copy(fogDensity = v) } }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeatherMode.entries.forEach { w ->
                ChipOption(w.label, light.weather == w) { viewModel.updateLighting { it.copy(weather = w) } }
            }
        }
    }
}

@Composable
private fun PoseInspectorPanel(
    viewModel: StudioViewModel,
    selectedObj: SceneObject?,
    selectedPart: BodyPart,
    onOpenSkinEditor: () -> Unit,
    onClose: () -> Unit
) {
    var partTransformMode by remember { mutableIntStateOf(0) } // 0=Rotate, 1=Move, 2=Scale

    Column(
        modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PanelHeader("Body & Rig Studio", onClose)
        if (selectedObj == null || selectedObj.type != SceneObjectType.CHARACTER) {
            Text(
                "Select a player character in the 3D scene to pose body parts, half-bend elbows/knees, toggle 3D outer layers, or swap skins.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            return
        }

        // Quick action row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { ChipOption("Edit Skin", false, onOpenSkinEditor) }
            item {
                ChipOption(
                    if (selectedObj.showOuterLayer) "3D Layer: On" else "3D Layer: Off",
                    selectedObj.showOuterLayer
                ) { viewModel.toggleCharacterOuterLayer() }
            }
            item { ChipOption("Mirror R→L", false) { viewModel.mirrorSelectedCharacterRightToLeft() } }
            item { ChipOption("Ground", false) { viewModel.snapSelectedObjectToGround() } }
        }

        val availableSkins by viewModel.skins.collectAsStateWithLifecycle()
        if (availableSkins.isNotEmpty()) {
            Text("Quick Skin Swap", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(availableSkins) { skin ->
                    ChipOption(skin.name, selectedObj.skinId == skin.id) {
                        viewModel.setCharacterSkin(skin)
                    }
                }
            }
        }

        Text("Body Part", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(BodyPart.entries) { part ->
                ChipOption(part.label, selectedPart == part) { viewModel.selectBodyPart(part) }
            }
        }

        // Transform mode tabs + Reset Part
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChipOption("Rotate", partTransformMode == 0) { partTransformMode = 0 }
                ChipOption("Move", partTransformMode == 1) { partTransformMode = 1 }
                ChipOption("Scale", partTransformMode == 2) { partTransformMode = 2 }
            }
            ChipOption("Reset", false) { viewModel.resetSelectedBodyPart() }
        }

        val activePt = if (selectedPart == BodyPart.ALL) {
            with(selectedObj.transform) {
                PartTransform(posX, posY, posZ, rotX, rotY, rotZ, scaleX, scaleY, scaleZ)
            }
        } else {
            selectedObj.pose.getPartTransform(selectedPart)
        }
        val isSubJoint = selectedPart == BodyPart.RIGHT_FOREARM ||
            selectedPart == BodyPart.LEFT_FOREARM ||
            selectedPart == BodyPart.RIGHT_SHIN ||
            selectedPart == BodyPart.LEFT_SHIN

        when (partTransformMode) {
            0 -> {
                LabeledSlider("${selectedPart.label} Pitch (X)", activePt.rotX, -180f..180f) { v ->
                    viewModel.updateSelectedBodyPartTransform { it.copy(rotX = v) }
                }
                LabeledSlider("${selectedPart.label} Yaw (Y)", activePt.rotY, -180f..180f) { v ->
                    viewModel.updateSelectedBodyPartTransform { it.copy(rotY = v) }
                }
                LabeledSlider("${selectedPart.label} Roll (Z)", activePt.rotZ, -180f..180f) { v ->
                    viewModel.updateSelectedBodyPartTransform { it.copy(rotZ = v) }
                }
            }
            1 -> {
                if (isSubJoint) {
                    Text(
                        "Elbows & knees hinge cleanly at the joint. Select Arm, Leg, Head, or Stomach to offset position.",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                } else {
                    val range = if (selectedPart == BodyPart.ALL) -48f..48f else -1.5f..1.5f
                    LabeledSlider("${selectedPart.label} Move X", activePt.posX, range) { v ->
                        viewModel.updateSelectedBodyPartTransform { it.copy(posX = v) }
                    }
                    LabeledSlider("${selectedPart.label} Move Y", activePt.posY, if (selectedPart == BodyPart.ALL) -20f..48f else range) { v ->
                        viewModel.updateSelectedBodyPartTransform { it.copy(posY = v) }
                    }
                    LabeledSlider("${selectedPart.label} Move Z", activePt.posZ, range) { v ->
                        viewModel.updateSelectedBodyPartTransform { it.copy(posZ = v) }
                    }
                }
            }
            else -> {
                if (isSubJoint) {
                    Text(
                        "Forearms and shins inherit limb scale. Select R-Arm, L-Arm, R-Leg, L-Leg, Head, Stomach, or Whole to scale.",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                } else {
                    val range = if (selectedPart == BodyPart.ALL) 0.25f..3.5f else 0.25f..2.5f
                    LabeledSlider("${selectedPart.label} Uniform", (activePt.scaleX + activePt.scaleY + activePt.scaleZ) / 3f, range) { v ->
                        viewModel.updateSelectedBodyPartTransform { it.copy(scaleX = v, scaleY = v, scaleZ = v) }
                    }
                    LabeledSlider("${selectedPart.label} Width (X)", activePt.scaleX, range) { v ->
                        viewModel.updateSelectedBodyPartTransform { it.copy(scaleX = v) }
                    }
                    LabeledSlider("${selectedPart.label} Height (Y)", activePt.scaleY, range) { v ->
                        viewModel.updateSelectedBodyPartTransform { it.copy(scaleY = v) }
                    }
                    LabeledSlider("${selectedPart.label} Depth (Z)", activePt.scaleZ, range) { v ->
                        viewModel.updateSelectedBodyPartTransform { it.copy(scaleZ = v) }
                    }
                }
            }
        }

        // Direct Half-Bend slider whenever an arm or leg limb/joint is selected
        val p = selectedObj.pose
        when (selectedPart) {
            BodyPart.RIGHT_ARM, BodyPart.RIGHT_FOREARM -> {
                LabeledSlider("Right Elbow Half-Bend", p.rightForearmX, -150f..40f) { v ->
                    viewModel.updateSelectedCharacterPose { it.copy(rightForearmX = v) }
                }
            }
            BodyPart.LEFT_ARM, BodyPart.LEFT_FOREARM -> {
                LabeledSlider("Left Elbow Half-Bend", p.leftForearmX, -150f..40f) { v ->
                    viewModel.updateSelectedCharacterPose { it.copy(leftForearmX = v) }
                }
            }
            BodyPart.RIGHT_LEG, BodyPart.RIGHT_SHIN -> {
                LabeledSlider("Right Knee Half-Bend", p.rightShinX, -20f..150f) { v ->
                    viewModel.updateSelectedCharacterPose { it.copy(rightShinX = v) }
                }
            }
            BodyPart.LEFT_LEG, BodyPart.LEFT_SHIN -> {
                LabeledSlider("Left Knee Half-Bend", p.leftShinX, -20f..150f) { v ->
                    viewModel.updateSelectedCharacterPose { it.copy(leftShinX = v) }
                }
            }
            else -> {}
        }

        Text("Held Item", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                ChipOption("None", selectedObj.heldItem == null) {
                    viewModel.setSelectedCharacterHeldItem(null)
                }
            }
            items(ItemType.entries) { item ->
                ChipOption(item.label, selectedObj.heldItem == item) {
                    viewModel.setSelectedCharacterHeldItem(item)
                }
            }
        }

        Text("Poses", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(PosePreset.entries.filter { it != PosePreset.CUSTOM }) { preset ->
                ChipOption(preset.label, selectedObj.posePreset == preset) {
                    viewModel.updateSelectedCharacterPose(preset = preset)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = EmeraldDark,
            border = BorderStroke(1.dp, EmeraldPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { viewModel.saveCurrentPoseAsCustom("Pose ${System.currentTimeMillis() % 100}") }
        ) {
            Text("Save Custom Pose", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
        }
    }
}

@Composable
private fun TextGraphicsInspectorPanel(
    viewModel: StudioViewModel,
    texts: List<TextOverlayItem>,
    graphics: List<GraphicOverlayItem>,
    onClose: () -> Unit
) {
    var draftText by remember { mutableStateOf("EPIC SURVIVAL") }
    var textSize by remember { mutableStateOf(38f) }
    var selectedColor by remember { mutableStateOf(0xFFFFFFFF.toInt()) }
    var selectedStyle by remember { mutableStateOf(TextFontStyle.BLOCK_IMPACT) }

    Column(
        modifier = Modifier.fillMaxSize().padding(14.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PanelHeader("Text & Graphics", onClose)
        OutlinedTextField(
            value = draftText,
            onValueChange = { draftText = it },
            label = { Text("Thumbnail Text", color = TextSecondary) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = EmeraldPrimary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
            modifier = Modifier.fillMaxWidth()
        )
        LabeledSlider("Text Size", textSize, 18f..72f) { textSize = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0xFFFFFFFF.toInt(), 0xFF2EE66B.toInt(), 0xFFFACC15.toInt(), 0xFFEF4444.toInt()).forEach { c ->
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(c))
                        .clickable { selectedColor = c }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextFontStyle.entries.forEach { st ->
                ChipOption(st.label, selectedStyle == st) { selectedStyle = st }
            }
        }
        EmeraldGlowButton(
            text = "+ Add Text Overlay",
            onClick = {
                viewModel.addOrUpdateTextOverlay(
                    TextOverlayItem(
                        id = UUID.randomUUID().toString(),
                        text = draftText,
                        fontSizeSp = textSize,
                        colorArgb = selectedColor,
                        fontStyle = selectedStyle
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        Text("Graphic Stickers", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GraphicKind.entries) { kind ->
                ChipOption("+ ${kind.label}", false) {
                    viewModel.addGraphicOverlay(GraphicOverlayItem(UUID.randomUUID().toString(), kind))
                }
            }
        }
        texts.forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(t.text, color = TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Default.Delete, contentDescription = "Delete Text", tint = ErrorRed, modifier = Modifier.clickable { viewModel.removeTextOverlay(t.id) })
            }
        }
        graphics.forEach { g ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(g.kind.label, color = EmeraldPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Default.Delete, contentDescription = "Delete Graphic", tint = ErrorRed, modifier = Modifier.clickable { viewModel.removeGraphicOverlay(g.id) })
            }
        }
    }
}

@Composable
private fun HierarchyInspectorPanel(
    viewModel: StudioViewModel,
    objects: List<SceneObject>,
    selectedId: String?,
    onClose: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        PanelHeader("Scene Hierarchy (${objects.size})", onClose)
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(objects, key = { it.id }) { obj ->
                val sel = obj.id == selectedId
                GlassCard(highlighted = sel, onClick = { viewModel.selectObject(obj.id) }) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(obj.name, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            Text(obj.type.label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        }
                        if (sel) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.clickable { viewModel.deleteSelectedObject() })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelHeader(title: String, onClose: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text("Done", color = EmeraldPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onClose))
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 11.sp, color = TextSecondary)
            Text("${"%.1f".format(value)}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = EmeraldPrimary, activeTrackColor = EmeraldPrimary)
        )
    }
}

@Composable
private fun ChipOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmeraldDark else CharcoalElevated,
        border = BorderStroke(1.dp, if (selected) EmeraldPrimary else SubtleBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Text(label, fontSize = 11.sp, color = if (selected) EmeraldPrimary else TextPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
    }
}
