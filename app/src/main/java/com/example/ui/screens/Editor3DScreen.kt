package com.example.ui.screens

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.BodyPart
import com.example.model.CompositionGuide
import com.example.model.ItemType
import com.example.model.LightingPreset
import com.example.model.LightingSettings
import com.example.model.PartTransform
import com.example.model.PosePreset
import com.example.model.SceneObject
import com.example.model.SceneObjectType
import com.example.model.TransformTool
import com.example.model.WeatherMode
import com.example.ui.StudioViewModel
import com.example.ui.components.Viewport3D
import com.example.ui.components.screenDragToWorldDelta
import com.example.ui.theme.AxisBlue
import com.example.ui.theme.AxisGreen
import com.example.ui.theme.AxisRed
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val StudioBg = Color(0xFF141517)
private val StudioPanel = Color(0xFF1B1D20)
private val StudioSurface = Color(0xFF23262A)
private val StudioBorder = Color(0xFF2E3238)

private enum class StudioTab { OUTLINER, POSE, LIGHTING, CAMERA }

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
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var activeTab by remember { mutableStateOf(StudioTab.OUTLINER) }
    var panelOpen by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Top Toolbar
        if (!editor.isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(StudioPanel)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ToolbarIconBtn(Icons.Default.Menu, "Toggle Panel", active = panelOpen) {
                    panelOpen = !panelOpen
                }
                ToolbarIconBtn(Icons.Default.Home, "Home", onClick = onBack)
                ToolbarIconBtn(Icons.AutoMirrored.Filled.Undo, "Undo") { viewModel.undoWorldEdit() }
                ToolbarIconBtn(Icons.AutoMirrored.Filled.Redo, "Redo") { viewModel.redoWorldEdit() }

                Spacer(Modifier.weight(1f))

                ToolbarIconBtn(Icons.Default.Refresh, "Reset Camera") { viewModel.resetCamera() }
                ToolbarIconBtn(Icons.Default.GridOn, "Grid", active = editor.showGrid) { viewModel.toggleGrid() }
                ToolbarIconBtn(
                    Icons.Default.Brightness4,
                    "Day / Night",
                    active = project?.lighting?.preset == LightingPreset.NIGHT
                ) { viewModel.toggleDayNight() }
                ToolbarIconBtn(
                    Icons.Default.CloudQueue,
                    "Weather",
                    active = project?.lighting?.weather != WeatherMode.CLEAR
                ) { viewModel.cycleWeather() }
                ToolbarIconBtn(Icons.Default.Fullscreen, "Fullscreen") { viewModel.toggleFullscreen() }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("editor_generate_thumbnail_button")
                        .clickable {
                            viewModel.generateThumbnailPreview(saveToGallery = false)
                            onOpenExport()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = "Export", tint = Color(0xFF04180B), modifier = Modifier.size(15.dp))
                        Text("Export", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF04180B))
                    }
                }

                Box {
                    ToolbarIconBtn(Icons.Default.MoreVert, "More") { showOverflow = true }
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false },
                        containerColor = StudioSurface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Save Project", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Save, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; viewModel.saveProjectNow() }
                        )
                        DropdownMenuItem(
                            text = { Text("Export Thumbnail", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.RocketLaunch, null, tint = EmeraldPrimary) },
                            onClick = {
                                showOverflow = false
                                viewModel.generateThumbnailPreview(saveToGallery = false)
                                onOpenExport()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("World Block Editor", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Edit, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; onOpenWorldEditor() }
                        )
                        DropdownMenuItem(
                            text = { Text("Import 3D Model (.glb/.gltf/.obj)", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.UploadFile, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; customModelLauncher.launch(arrayOf("*/*")) }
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
                            leadingIcon = { Icon(Icons.Default.Palette, null, tint = EmeraldPrimary) },
                            onClick = { showOverflow = false; onOpenSkinEditor() }
                        )
                    }
                }
            }
            HorizontalDivider(color = StudioBorder, thickness = 1.dp)
        }

        // Main Responsive Content Area
        if (isLandscape) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Viewport Area
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    ViewportWithOverlays(
                        viewModel = viewModel,
                        editor = editor,
                        project = project,
                        selectedObj = selectedObj,
                        onOpenAddModel = onOpenAddModel,
                        onOpenGallerySkin = { gallerySkinLauncher.launch("image/*") }
                    )
                }

                // Right Collapsible Inspector + Far-Right Tab Rail (swipe left to open, swipe right to close)
                if (!editor.isFullscreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    if (dragAmount < -18f) panelOpen = true
                                    else if (dragAmount > 18f) panelOpen = false
                                }
                            }
                    ) {
                        AnimatedVisibility(visible = panelOpen) {
                            Row(modifier = Modifier.fillMaxHeight()) {
                                Box(
                                    modifier = Modifier
                                        .width(268.dp)
                                        .fillMaxHeight()
                                        .background(StudioPanel)
                                ) {
                                    InspectorPanelContent(
                                        activeTab = activeTab,
                                        viewModel = viewModel,
                                        project = project,
                                        selectedObj = selectedObj,
                                        selectedBodyPart = editor.selectedBodyPart,
                                        onOpenSkinEditor = onOpenSkinEditor,
                                        onOpenGallerySkin = { gallerySkinLauncher.launch("image/*") }
                                    )
                                }
                                HorizontalDivider(modifier = Modifier.fillMaxHeight().width(1.dp), color = StudioBorder)
                            }
                        }

                        RightTabRail(
                            activeTab = activeTab,
                            panelOpen = panelOpen,
                            onSelectTab = { tab ->
                                if (activeTab == tab && panelOpen) {
                                    panelOpen = false
                                } else {
                                    activeTab = tab
                                    panelOpen = true
                                }
                            }
                        )
                    }
                }
            }
        } else {
            // Portrait Layout: Viewport on Top, Inspector Panel on Bottom
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    ViewportWithOverlays(
                        viewModel = viewModel,
                        editor = editor,
                        project = project,
                        selectedObj = selectedObj,
                        onOpenAddModel = onOpenAddModel,
                        onOpenGallerySkin = { gallerySkinLauncher.launch("image/*") }
                    )
                }
                if (!editor.isFullscreen && panelOpen) {
                    HorizontalDivider(color = StudioBorder, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .background(StudioPanel)
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            InspectorPanelContent(
                                activeTab = activeTab,
                                viewModel = viewModel,
                                project = project,
                                selectedObj = selectedObj,
                                selectedBodyPart = editor.selectedBodyPart,
                                onOpenSkinEditor = onOpenSkinEditor,
                                onOpenGallerySkin = { gallerySkinLauncher.launch("image/*") }
                            )
                        }
                        RightTabRail(
                            activeTab = activeTab,
                            panelOpen = panelOpen,
                            onSelectTab = { activeTab = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewportWithOverlays(
    viewModel: StudioViewModel,
    editor: com.example.ui.EditorState,
    project: com.example.model.ThumbnailProject?,
    selectedObj: SceneObject?,
    onOpenAddModel: () -> Unit,
    onOpenGallerySkin: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Box(modifier = Modifier.fillMaxSize()) {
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

        val guide = project?.camera?.guide ?: CompositionGuide.NONE
        if (guide != CompositionGuide.NONE) {
            CompositionGuideOverlay(guide = guide)
        }

        // Fullscreen exit button
        if (editor.isFullscreen) {
            ToolbarIconBtn(
                icon = Icons.Default.Fullscreen,
                contentDescription = "Exit Fullscreen",
                active = true,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
            ) { viewModel.toggleFullscreen() }
            return
        }

        // Left Floating Tool Dock: Green + button, Move, Rotate, Scale, Orbit, Skin
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EmeraldPrimary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .testTag("editor_add_object_button")
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenAddModel()
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, contentDescription = "Add Element", tint = Color(0xFF04180B), modifier = Modifier.size(24.dp))
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioPanel.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, StudioBorder)
            ) {
                Column(
                    modifier = Modifier.padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DockToolBtn(Icons.Default.CenterFocusStrong, "Orbit", editor.transformTool == TransformTool.SELECT) {
                        viewModel.setTransformTool(TransformTool.SELECT)
                    }
                    DockToolBtn(Icons.Default.OpenWith, "Move", editor.transformTool == TransformTool.MOVE) {
                        viewModel.setTransformTool(TransformTool.MOVE)
                    }
                    DockToolBtn(Icons.Default.RotateRight, "Rotate", editor.transformTool == TransformTool.ROTATE) {
                        viewModel.setTransformTool(TransformTool.ROTATE)
                    }
                    DockToolBtn(Icons.Default.ZoomOutMap, "Scale", editor.transformTool == TransformTool.SCALE) {
                        viewModel.setTransformTool(TransformTool.SCALE)
                    }
                    if (selectedObj?.type == SceneObjectType.CHARACTER) {
                        DockToolBtn(Icons.Default.PhotoLibrary, "Skin", false) {
                            onOpenGallerySkin()
                        }
                    }
                }
            }
        }

        // Camera Zoom Quick Pills (Top-Right of Viewport)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StudioPanel.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, StudioBorder),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ToolbarIconBtn(Icons.Default.ZoomIn, "Zoom In") {
                    viewModel.updateCamera { it.copy(distance = (it.distance * 0.85f).coerceIn(3f, 120f)) }
                }
                ToolbarIconBtn(Icons.Default.ZoomOut, "Zoom Out") {
                    viewModel.updateCamera { it.copy(distance = (it.distance * 1.18f).coerceIn(3f, 120f)) }
                }
            }
        }

        // Compact Bottom Transform Bar when an object is selected
        if (selectedObj != null) {
            CompactBottomTransformBar(
                selectedObj = selectedObj,
                selectedBodyPart = editor.selectedBodyPart,
                activeTool = editor.transformTool,
                onCycleTool = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.cycleTransformTool()
                },
                onSetLightPower = { viewModel.setSelectedLightPower(it) },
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
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun RightTabRail(
    activeTab: StudioTab,
    panelOpen: Boolean,
    onSelectTab: (StudioTab) -> Unit
) {
    Column(
        modifier = Modifier
            .width(48.dp)
            .fillMaxHeight()
            .background(StudioPanel)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RailTabBtn(Icons.Default.Layers, "Outliner", panelOpen && activeTab == StudioTab.OUTLINER) {
            onSelectTab(StudioTab.OUTLINER)
        }
        RailTabBtn(Icons.Default.AccessibilityNew, "Pose", panelOpen && activeTab == StudioTab.POSE) {
            onSelectTab(StudioTab.POSE)
        }
        RailTabBtn(Icons.Default.WbSunny, "Light", panelOpen && activeTab == StudioTab.LIGHTING) {
            onSelectTab(StudioTab.LIGHTING)
        }
        RailTabBtn(Icons.Default.CameraAlt, "Camera", panelOpen && activeTab == StudioTab.CAMERA) {
            onSelectTab(StudioTab.CAMERA)
        }
    }
}

@Composable
private fun InspectorPanelContent(
    activeTab: StudioTab,
    viewModel: StudioViewModel,
    project: com.example.model.ThumbnailProject?,
    selectedObj: SceneObject?,
    selectedBodyPart: BodyPart,
    onOpenSkinEditor: () -> Unit,
    onOpenGallerySkin: () -> Unit
) {
    if (project == null) return
    when (activeTab) {
        StudioTab.OUTLINER -> OutlinerPanel(
            viewModel = viewModel,
            objects = project.sceneObjects,
            selectedObj = selectedObj,
            selectedBodyPart = selectedBodyPart
        )
        StudioTab.POSE -> PoseEditorPanel(
            viewModel = viewModel,
            selectedObj = selectedObj,
            selectedPart = selectedBodyPart,
            onOpenSkinEditor = onOpenSkinEditor,
            onOpenGallerySkin = onOpenGallerySkin
        )
        StudioTab.LIGHTING -> LightingInspectorPanel(viewModel, project.lighting)
        StudioTab.CAMERA -> CameraInspectorPanel(viewModel, project.camera)
    }
}

@Composable
private fun OutlinerPanel(
    viewModel: StudioViewModel,
    objects: List<SceneObject>,
    selectedObj: SceneObject?,
    selectedBodyPart: BodyPart
) {
    var waistExpanded by remember { mutableStateOf(true) }
    var headExpanded by remember { mutableStateOf(true) }
    var bodyExpanded by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        Text("Outliner", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (selectedObj?.type == SceneObjectType.CHARACTER) {
                item {
                    OutlinerRow(
                        label = "Waist",
                        depth = 0,
                        isFolder = true,
                        expanded = waistExpanded,
                        selected = selectedBodyPart == BodyPart.ALL,
                        visible = true,
                        onToggleExpand = { waistExpanded = !waistExpanded },
                        onClick = { viewModel.selectBodyPart(BodyPart.ALL) },
                        onToggleVisibility = {}
                    )
                }
                if (waistExpanded) {
                    item {
                        OutlinerRow(
                            label = "Head",
                            depth = 1,
                            isFolder = true,
                            expanded = headExpanded,
                            selected = selectedBodyPart == BodyPart.HEAD,
                            visible = !selectedObj.hiddenParts.contains("HEAD"),
                            onToggleExpand = { headExpanded = !headExpanded },
                            onClick = { viewModel.selectBodyPart(BodyPart.HEAD) },
                            onToggleVisibility = { viewModel.toggleBodyPartVisibility("HEAD") }
                        )
                    }
                    if (headExpanded) {
                        item {
                            OutlinerRow(
                                label = "Hat Layer",
                                depth = 2,
                                isFolder = false,
                                expanded = false,
                                selected = false,
                                visible = selectedObj.showOuterLayer && !selectedObj.hiddenParts.contains("HAT_LAYER"),
                                onToggleExpand = {},
                                onClick = { viewModel.selectBodyPart(BodyPart.HEAD) },
                                onToggleVisibility = { viewModel.toggleBodyPartVisibility("HAT_LAYER") }
                            )
                        }
                    }
                    item {
                        OutlinerRow(
                            label = "Body",
                            depth = 1,
                            isFolder = true,
                            expanded = bodyExpanded,
                            selected = selectedBodyPart == BodyPart.BODY,
                            visible = !selectedObj.hiddenParts.contains("BODY"),
                            onToggleExpand = { bodyExpanded = !bodyExpanded },
                            onClick = { viewModel.selectBodyPart(BodyPart.BODY) },
                            onToggleVisibility = { viewModel.toggleBodyPartVisibility("BODY") }
                        )
                    }
                    if (bodyExpanded) {
                        item {
                            OutlinerRow(
                                label = "Body Layer",
                                depth = 2,
                                isFolder = false,
                                expanded = false,
                                selected = false,
                                visible = selectedObj.showOuterLayer && !selectedObj.hiddenParts.contains("BODY_LAYER"),
                                onToggleExpand = {},
                                onClick = { viewModel.selectBodyPart(BodyPart.BODY) },
                                onToggleVisibility = { viewModel.toggleBodyPartVisibility("BODY_LAYER") }
                            )
                        }
                    }
                    val limbs = listOf(
                        Triple("Right Arm", BodyPart.RIGHT_ARM, "RIGHT_ARM"),
                        Triple("Left Arm", BodyPart.LEFT_ARM, "LEFT_ARM"),
                        Triple("Right Leg", BodyPart.RIGHT_LEG, "RIGHT_LEG"),
                        Triple("Left Leg", BodyPart.LEFT_LEG, "LEFT_LEG")
                    )
                    items(limbs) { (label, part, key) ->
                        OutlinerRow(
                            label = label,
                            depth = 1,
                            isFolder = false,
                            expanded = false,
                            selected = selectedBodyPart == part,
                            visible = !selectedObj.hiddenParts.contains(key),
                            onToggleExpand = {},
                            onClick = { viewModel.selectBodyPart(part) },
                            onToggleVisibility = { viewModel.toggleBodyPartVisibility(key) }
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = StudioBorder)
                    Spacer(Modifier.height(6.dp))
                }
            }

            items(objects, key = { it.id }) { obj ->
                OutlinerRow(
                    label = obj.name,
                    depth = 0,
                    isFolder = false,
                    expanded = false,
                    selected = obj.id == selectedObj?.id,
                    visible = true,
                    onToggleExpand = {},
                    onClick = { viewModel.selectObject(obj.id) },
                    onToggleVisibility = {}
                )
            }
        }
    }
}

@Composable
private fun OutlinerRow(
    label: String,
    depth: Int,
    isFolder: Boolean,
    expanded: Boolean,
    selected: Boolean,
    visible: Boolean,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit,
    onToggleVisibility: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) EmeraldDark.copy(alpha = 0.7f) else StudioSurface.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
            .padding(start = (6 + depth * 14).dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isFolder) {
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(16.dp).clickable(onClick = onToggleExpand)
            )
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = if (isFolder) Icons.Default.Folder else Icons.Default.ViewInAr,
            contentDescription = null,
            tint = if (selected) EmeraldPrimary else Color(0xFF56B4E9),
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) EmeraldPrimary else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
            contentDescription = "Toggle Visibility",
            tint = if (visible) TextSecondary else TextSecondary.copy(alpha = 0.35f),
            modifier = Modifier.size(16.dp).clickable(onClick = onToggleVisibility)
        )
    }
}

@Composable
private fun PoseEditorPanel(
    viewModel: StudioViewModel,
    selectedObj: SceneObject?,
    selectedPart: BodyPart,
    onOpenSkinEditor: () -> Unit,
    onOpenGallerySkin: () -> Unit
) {
    val customPoses by viewModel.customPoses.collectAsStateWithLifecycle()
    var showSaveDialog by remember { mutableStateOf(false) }
    var customPoseName by remember { mutableStateOf("My Pose") }

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Pose", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            if (selectedObj?.type == SceneObjectType.CHARACTER) {
                ChipOption("+ Save Pose", false) { showSaveDialog = true }
            }
        }

        if (selectedObj == null || selectedObj.type != SceneObjectType.CHARACTER) {
            Text(
                "Select a character in the 3D scene or Outliner to edit poses and body rotations.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            return
        }

        Text("Presets", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(PosePreset.entries.filter { it != PosePreset.CUSTOM }) { preset ->
                ChipOption(preset.label, selectedObj.posePreset == preset) {
                    viewModel.updateSelectedCharacterPose(preset = preset)
                }
            }
        }

        if (customPoses.isNotEmpty()) {
            Text("Saved Custom Poses", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(customPoses) { (name, joints) ->
                    ChipOption(name, false) {
                        viewModel.updateSelectedCharacterPose(preset = PosePreset.CUSTOM) { joints }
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

        val activePt = if (selectedPart == BodyPart.ALL) {
            with(selectedObj.transform) {
                PartTransform(posX, posY, posZ, rotX, rotY, rotZ, scaleX, scaleY, scaleZ)
            }
        } else {
            selectedObj.pose.getPartTransform(selectedPart)
        }

        LabeledSlider("${selectedPart.label} Pitch (X)", activePt.rotX, -180f..180f) { v ->
            viewModel.updateSelectedBodyPartTransform { it.copy(rotX = v) }
        }
        LabeledSlider("${selectedPart.label} Yaw (Y)", activePt.rotY, -180f..180f) { v ->
            viewModel.updateSelectedBodyPartTransform { it.copy(rotY = v) }
        }
        LabeledSlider("${selectedPart.label} Roll (Z)", activePt.rotZ, -180f..180f) { v ->
            viewModel.updateSelectedBodyPartTransform { it.copy(rotZ = v) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ChipOption("Reset Part", false) { viewModel.resetSelectedBodyPart() }
            ChipOption("Gallery Skin", false, onOpenGallerySkin)
            ChipOption("Skin Editor", false, onOpenSkinEditor)
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = StudioSurface,
            title = { Text("Save Custom Pose", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = customPoseName,
                    onValueChange = { customPoseName = it },
                    label = { Text("Pose Name", color = TextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveCustomPose(customPoseName)
                    showSaveDialog = false
                }) { Text("Save", color = EmeraldPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun CameraInspectorPanel(
    viewModel: StudioViewModel,
    cam: com.example.model.CameraSettings
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Camera", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Orthographic", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Switch(checked = cam.orthographic, onCheckedChange = { v -> viewModel.updateCamera { it.copy(orthographic = v) } })
        }
        LabeledSlider("Field of View", cam.fov, 25f..90f) { v -> viewModel.updateCamera { it.copy(fov = v) } }
        LabeledSlider("Distance", cam.distance, 4f..90f) { v -> viewModel.updateCamera { it.copy(distance = v) } }
        LabeledSlider("Yaw", cam.yaw, -180f..180f) { v -> viewModel.updateCamera { it.copy(yaw = v) } }
        LabeledSlider("Pitch", cam.pitch, -80f..80f) { v -> viewModel.updateCamera { it.copy(pitch = v) } }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ChipOption("Hero", false) { viewModel.updateCamera { it.copy(yaw = 32f, pitch = 18f, distance = 20f) } }
            ChipOption("Isometric", false) { viewModel.updateCamera { it.copy(yaw = 45f, pitch = 35f, distance = 36f) } }
            ChipOption("Reset", false) { viewModel.resetCamera() }
        }
    }
}

@Composable
private fun LightingInspectorPanel(
    viewModel: StudioViewModel,
    light: LightingSettings
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Lighting", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeatherMode.entries.forEach { w ->
                ChipOption(w.label, light.weather == w) { viewModel.updateLighting { it.copy(weather = w) } }
            }
        }
    }
}

@Composable
private fun CompactBottomTransformBar(
    selectedObj: SceneObject,
    selectedBodyPart: BodyPart,
    activeTool: TransformTool,
    onCycleTool: () -> Unit,
    onSetLightPower: (Float) -> Unit,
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
    val modeLabel = when (activeTool) {
        TransformTool.MOVE -> "Move"
        TransformTool.ROTATE -> "Rotate"
        TransformTool.SCALE -> "Scale"
        TransformTool.SELECT -> "Transform"
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = StudioPanel.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChipOption(modeLabel, activeTool != TransformTool.SELECT, onCycleTool)
            if (selectedObj.type == SceneObjectType.LIGHT) {
                var powerText by remember(selectedObj.id, selectedObj.lightPower) {
                    mutableStateOf(selectedObj.lightPower.toInt().toString())
                }
                OutlinedTextField(
                    value = powerText,
                    onValueChange = { txt ->
                        powerText = txt.filter { it.isDigit() || it == '.' }
                        powerText.toFloatOrNull()?.let(onSetLightPower)
                    },
                    label = { Text("Power", fontSize = 9.sp, color = TextSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = StudioBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.width(70.dp)
                )
            }
            AxisNudgeChip("X", AxisRed, dispX, { onNudge(0, -0.5f) }, { onNudge(0, 0.5f) })
            AxisNudgeChip("Y", AxisGreen, dispY, { onNudge(1, -0.5f) }, { onNudge(1, 0.5f) })
            AxisNudgeChip("Z", AxisBlue, dispZ, { onNudge(2, -0.5f) }, { onNudge(2, 0.5f) })
            ToolbarIconBtn(Icons.Default.ContentCopy, "Duplicate", onClick = onDuplicate)
            ToolbarIconBtn(Icons.Default.Delete, "Delete", onClick = onDelete)
        }
    }
}

@Composable
private fun ToolbarIconBtn(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) EmeraldDark else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) EmeraldPrimary else TextPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun DockToolBtn(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) EmeraldDark else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) EmeraldPrimary else TextSecondary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun RailTabBtn(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) EmeraldPrimary else StudioSurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color(0xFF04180B) else TextSecondary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun AxisNudgeChip(axis: String, color: Color, value: Float, onDec: () -> Unit, onInc: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = StudioSurface,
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
private fun CompositionGuideOverlay(guide: CompositionGuide) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val c = Color.White.copy(alpha = 0.35f)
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
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 11.sp, color = TextSecondary)
            Text("%.1f".format(value), fontSize = 11.sp, color = EmeraldPrimary)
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
        color = if (selected) EmeraldDark else StudioSurface,
        border = BorderStroke(1.dp, if (selected) EmeraldPrimary else StudioBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (selected) EmeraldPrimary else TextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
