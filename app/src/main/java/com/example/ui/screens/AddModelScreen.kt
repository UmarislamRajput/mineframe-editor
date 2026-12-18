package com.example.ui.screens

import android.graphics.BitmapFactory
import android.opengl.GLSurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.BlockRegistry
import com.example.model.CameraSettings
import com.example.model.ItemType
import com.example.model.LightingPreset
import com.example.model.LightingSettings
import com.example.model.MobType
import com.example.model.PropType
import com.example.model.SceneObject
import com.example.model.SceneObjectType
import com.example.model.TransformTool
import com.example.render3d.MinecraftGLRenderer
import com.example.render3d.RenderSceneSnapshot
import com.example.textures.BlockTextureAtlas
import com.example.textures.SkinManager
import com.example.ui.StudioViewModel
import com.example.ui.components.BackCircleButton
import com.example.ui.components.EmeraldGlowButton
import com.example.ui.components.GlassCard
import com.example.ui.components.ObsidianStudioBackground
import com.example.ui.theme.AxisBlue
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

private data class LibraryItemEntry(
    val id: String,
    val name: String,
    val type: SceneObjectType,
    val subType: String,
    val skinId: String = "steve",
    val isSlim: Boolean = false,
    val colorHint: Int = 0xFF2EE66B.toInt(),
    val assetPath: String? = null,
    val lightPower: Float = 10f
)

/**
 * Add 3D Model Library Screen (Landscape — matches Screenshot 1 Bottom-Left)
 * with searchable category grid and live 3D turntable preview on glowing pedestal.
 */
@Composable
fun AddModelScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onInserted: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val skins by viewModel.skins.collectAsStateWithLifecycle()

    var activeCategory by remember { mutableStateOf(SceneObjectType.BLOCK) }
    var search by remember { mutableStateOf("") }

    val customModelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.importCustomModelFromUri(uri)
            onInserted()
        }
    }

    val allEntries = remember(skins) {
        buildList {
            BlockRegistry.placeableBlocks().forEach { b ->
                add(LibraryItemEntry("blk_${b.id}", b.displayName, SceneObjectType.BLOCK, b.id.toString(), colorHint = b.mapColorArgb))
            }
            // Dynamically index all Minecraft block textures from textures.zip
            runCatching { context.assets.list("default_textures/textures/block") }.getOrNull()
                ?.filter { it.endsWith(".png") }
                ?.sorted()
                ?.forEach { file ->
                    val rawName = file.removeSuffix(".png")
                    val pretty = rawName.split('_').joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                    if (none { it.type == SceneObjectType.BLOCK && it.name.equals(pretty, ignoreCase = true) }) {
                        add(
                            LibraryItemEntry(
                                id = "mcblk_$rawName",
                                name = pretty,
                                type = SceneObjectType.BLOCK,
                                subType = BlockRegistry.STONE.toString(),
                                assetPath = "default_textures/textures/block/$file"
                            )
                        )
                    }
                }
            skins.forEach { s ->
                add(LibraryItemEntry("skin_${s.id}", s.name, SceneObjectType.CHARACTER, s.id, skinId = s.id, isSlim = s.isSlim))
            }
            MobType.entries.forEach { m ->
                add(LibraryItemEntry("mob_${m.name}", m.label, SceneObjectType.MOB, m.name, colorHint = m.primaryColor))
            }
            ItemType.entries.forEach { it ->
                add(LibraryItemEntry("item_${it.name}", it.label, SceneObjectType.ITEM, it.name, colorHint = it.primaryColor))
            }
            // Dynamically index all Minecraft item textures from textures.zip
            runCatching { context.assets.list("default_textures/textures/item") }.getOrNull()
                ?.filter { it.endsWith(".png") }
                ?.sorted()
                ?.forEach { file ->
                    val rawName = file.removeSuffix(".png")
                    val pretty = rawName.split('_').joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                    if (none { it.type == SceneObjectType.ITEM && it.name.equals(pretty, ignoreCase = true) }) {
                        add(
                            LibraryItemEntry(
                                id = "mcitem_$rawName",
                                name = pretty,
                                type = SceneObjectType.ITEM,
                                subType = ItemType.DIAMOND_SWORD.name,
                                assetPath = "default_textures/textures/item/$file"
                            )
                        )
                    }
                }
            PropType.entries.forEach { p ->
                add(LibraryItemEntry("prop_${p.name}", p.label, SceneObjectType.PROP, p.name, colorHint = p.primaryColor))
            }
            add(LibraryItemEntry("light_warm", "Warm Point Light", SceneObjectType.LIGHT, "POINT_WARM", colorHint = 0xFFFFE082.toInt(), lightPower = 12f))
            add(LibraryItemEntry("light_sun", "Bright Studio Light", SceneObjectType.LIGHT, "POINT_WHITE", colorHint = 0xFFFFFFFF.toInt(), lightPower = 24f))
            add(LibraryItemEntry("light_emerald", "Emerald Glow Light", SceneObjectType.LIGHT, "POINT_EMERALD", colorHint = 0xFF2EE66B.toInt(), lightPower = 16f))
            add(LibraryItemEntry("light_moon", "Cool Moonlight", SceneObjectType.LIGHT, "POINT_BLUE", colorHint = 0xFF7DD3FC.toInt(), lightPower = 14f))
        }
    }

    val filtered = remember(allEntries, activeCategory, search) {
        allEntries.filter {
            (search.isNotBlank() || it.type == activeCategory) &&
                (search.isBlank() || it.name.contains(search, ignoreCase = true))
        }
    }

    var selectedEntry by remember(filtered) {
        mutableStateOf(filtered.firstOrNull() ?: allEntries.first())
    }

    // Turntable preview renderer
    val previewRenderer = remember { MinecraftGLRenderer(context) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    var turntableYaw by remember { mutableFloatStateOf(25f) }

    DisposableEffect(Unit) {
        onDispose {
            glViewRef?.onPause()
            glViewRef = null
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30L)
            turntableYaw = (turntableYaw + 1.2f) % 360f
        }
    }

    LaunchedEffect(selectedEntry, turntableYaw) {
        val previewObj = SceneObject(
            id = "preview",
            name = selectedEntry.name,
            type = selectedEntry.type,
            subType = selectedEntry.subType,
            skinId = selectedEntry.skinId,
            slimModel = selectedEntry.isSlim
        )
        val isCompact = selectedEntry.type == SceneObjectType.BLOCK || selectedEntry.type == SceneObjectType.ITEM
        previewRenderer.snapshot = RenderSceneSnapshot(
            meshData = null,
            objects = listOf(previewObj),
            selectedObjectId = null,
            activeTransformTool = TransformTool.SELECT,
            camera = CameraSettings(
                targetX = 0f,
                targetY = if (isCompact) 0.5f else 1.0f,
                targetZ = 0f,
                yaw = turntableYaw,
                pitch = 16f,
                distance = if (isCompact) 3.1f else 4.2f
            ),
            lighting = LightingSettings.fromPreset(LightingPreset.SOFT_STUDIO).copy(shadowEnabled = false),
            showGrid = false
        )
    }

    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BackCircleButton(onClick = onBack)
                Text("Add 3D Model", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Spacer(Modifier.weight(1f))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search models...", color = TextMuted, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CharcoalCard,
                        unfocusedContainerColor = CharcoalCard,
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.width(240.dp).height(46.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            // Category Pills (Blocks, Players, Mobs, Items, Lights, Others + Custom .glb/.gltf/.obj)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryTabPill(Icons.Default.ViewInAr, "Blocks", activeCategory == SceneObjectType.BLOCK) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeCategory = SceneObjectType.BLOCK; search = ""
                }
                CategoryTabPill(Icons.Default.Person, "Players", activeCategory == SceneObjectType.CHARACTER) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeCategory = SceneObjectType.CHARACTER; search = ""
                }
                CategoryTabPill(Icons.Default.Pets, "Mobs", activeCategory == SceneObjectType.MOB) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeCategory = SceneObjectType.MOB; search = ""
                }
                CategoryTabPill(Icons.Default.Handyman, "Items", activeCategory == SceneObjectType.ITEM) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeCategory = SceneObjectType.ITEM; search = ""
                }
                CategoryTabPill(Icons.Default.Lightbulb, "Lights", activeCategory == SceneObjectType.LIGHT) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeCategory = SceneObjectType.LIGHT; search = ""
                }
                CategoryTabPill(Icons.Default.Category, "Others", activeCategory == SceneObjectType.PROP) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeCategory = SceneObjectType.PROP; search = ""
                }
                CategoryTabPill(Icons.Default.UploadFile, "+ .GLB / .OBJ", false) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    customModelLauncher.launch(arrayOf("*/*"))
                }
            }

            Spacer(Modifier.height(10.dp))

            // Main Split: Left 5-col grid + bottom + button, Right 3D turntable preview
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(modifier = Modifier.weight(1.35f).fillMaxHeight()) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 86.dp),
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            val isSel = selectedEntry.id == item.id
                            GlassCard(
                                highlighted = isSel,
                                onClick = { selectedEntry = item },
                                cornerRadius = 12.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    LibraryItemThumbnail(item = item)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        item.name,
                                        fontSize = 10.sp,
                                        color = if (isSel) EmeraldPrimary else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Prominent + Insert button matching Screenshot 1 Bottom-Left
                    EmeraldGlowButton(
                        text = "+ Add ${selectedEntry.name} to Scene",
                        icon = Icons.Default.Add,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.addObjectToScene(
                                type = selectedEntry.type,
                                subType = selectedEntry.subType,
                                name = selectedEntry.name,
                                skinId = selectedEntry.skinId,
                                slim = selectedEntry.isSlim,
                                lightPower = selectedEntry.lightPower
                            )
                            onInserted()
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        testTag = "insert_selected_model_button"
                    )
                }

                // Right Turntable Preview Pane
                GlassCard(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    cornerRadius = 18.dp
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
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
                            }
                        )
                        // Glowing pedestal ring overlay at feet
                        Canvas(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 26.dp)
                                .size(160.dp, 46.dp)
                        ) {
                            drawOval(
                                color = EmeraldPrimary.copy(alpha = 0.65f),
                                style = Stroke(width = 3.5f)
                            )
                            drawOval(
                                color = AxisBlue.copy(alpha = 0.35f),
                                topLeft = Offset(14f, 6f),
                                size = androidx.compose.ui.geometry.Size(size.width - 28f, size.height - 12f),
                                style = Stroke(width = 2f)
                            )
                        }
                        Surface(
                            modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = CharcoalCard.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Text(
                                selectedEntry.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTabPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) AxisBlue else CharcoalCard,
        border = BorderStroke(1.dp, if (selected) Color(0xFF60A5FA) else SubtleBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }
    }
}

@Composable
private fun LibraryItemThumbnail(item: LibraryItemEntry) {
    val context = LocalContext.current
    val atlasVersion by BlockTextureAtlas.atlasVersion.collectAsStateWithLifecycle()
    if (item.assetPath != null) {
        val assetBmp = remember(item.assetPath) {
            runCatching {
                context.assets.open(item.assetPath).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.asImageBitmap()
        }
        if (assetBmp != null) {
            Image(
                bitmap = assetBmp,
                contentDescription = item.name,
                modifier = Modifier.size(44.dp),
                filterQuality = FilterQuality.None
            )
            return
        }
    }
    when (item.type) {
        SceneObjectType.BLOCK -> {
            val bId = item.subType.toShortOrNull() ?: BlockRegistry.GRASS_BLOCK
            val bmp = remember(bId, atlasVersion) { BlockTextureAtlas.getBlockPreviewBitmap(bId).asImageBitmap() }
            Image(
                bitmap = bmp,
                contentDescription = item.name,
                modifier = Modifier.size(44.dp),
                filterQuality = FilterQuality.None
            )
        }
        SceneObjectType.CHARACTER -> {
            val bmp = remember(item.skinId) {
                SkinManager.renderFrontThumbnail(SkinManager.loadSkinBitmap(context, item.skinId)).asImageBitmap()
            }
            Image(
                bitmap = bmp,
                contentDescription = item.name,
                modifier = Modifier.size(38.dp, 46.dp),
                filterQuality = FilterQuality.None
            )
        }
        SceneObjectType.MOB -> {
            val mob = remember(item.subType) { runCatching { MobType.valueOf(item.subType) }.getOrDefault(MobType.CREEPER) }
            val bmp = remember(mob) { BlockTextureAtlas.getMobPreviewBitmap(mob).asImageBitmap() }
            Image(
                bitmap = bmp,
                contentDescription = item.name,
                modifier = Modifier.size(44.dp),
                filterQuality = FilterQuality.None
            )
        }
        SceneObjectType.ITEM -> {
            val itemType = remember(item.subType) { runCatching { ItemType.valueOf(item.subType) }.getOrDefault(ItemType.DIAMOND_SWORD) }
            val bmp = remember(itemType, atlasVersion) { BlockTextureAtlas.getItemPreviewBitmap(itemType).asImageBitmap() }
            Image(
                bitmap = bmp,
                contentDescription = item.name,
                modifier = Modifier.size(44.dp),
                filterQuality = FilterQuality.None
            )
        }
        SceneObjectType.PROP -> {
            val prop = remember(item.subType) { runCatching { PropType.valueOf(item.subType) }.getOrDefault(PropType.CHEST) }
            val bmp = remember(prop) { BlockTextureAtlas.getPropPreviewBitmap(prop).asImageBitmap() }
            Image(
                bitmap = bmp,
                contentDescription = item.name,
                modifier = Modifier.size(44.dp),
                filterQuality = FilterQuality.None
            )
        }
        SceneObjectType.LIGHT -> {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(item.colorHint).copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Lightbulb, contentDescription = item.name, tint = Color(item.colorHint), modifier = Modifier.size(26.dp))
            }
        }
        SceneObjectType.CUSTOM_MODEL -> {
            Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.ViewInAr, contentDescription = item.name, tint = EmeraldPrimary, modifier = Modifier.size(26.dp))
            }
        }
    }
}
