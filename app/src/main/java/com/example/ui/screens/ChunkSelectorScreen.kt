package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.example.R
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ChunkCoord
import com.example.model.ImportedWorld
import com.example.model.ThumbnailTemplate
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.world.MinecraftSeedWorldGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Interactive 2D top-down Minecraft world map and 0/5..5/5 Chunk Selector
 * with mcseedmap-style stepped terrain contours, coordinate axis grid & ruler pills,
 * world spawn compass, and centroid-anchored pinch-to-zoom.
 */
@Composable
fun ChunkSelectorScreen(
    viewModel: StudioViewModel,
    world: ImportedWorld,
    onBack: () -> Unit,
    onOpenSetup: () -> Unit,
    onLoadInto3D: (List<ChunkCoord>) -> Unit
) {
    val selectedChunks by viewModel.selectedChunks.collectAsStateWithLifecycle()
    val chunkPreviews = remember(world.id) { mutableStateMapOf<ChunkCoord, ImageBitmap>() }
    val rawChunkBitmaps = remember(world.id) { mutableStateMapOf<ChunkCoord, Bitmap>() }

    // Load actual cached chunk 16x16 preview bitmaps asynchronously
    LaunchedEffect(world.id) {
        withContext(Dispatchers.IO) {
            val dir = File(world.storageDir, "previews")
            for (coord in world.chunkCoords) {
                val f = File(dir, "${coord.key()}.png")
                if (f.isFile) {
                    BitmapFactory.decodeFile(f.absolutePath)?.let { bmp ->
                        rawChunkBitmaps[coord] = bmp
                        chunkPreviews[coord] = bmp.asImageBitmap()
                    }
                }
            }
        }
    }

    // Center camera on the dense median cluster of discovered chunks (ignoring stray far-away chunks)
    val (anchorChunkX, anchorChunkZ, defaultTilePx) = remember(world.id) {
        if (world.chunkCoords.isEmpty()) {
            Triple(0f, 0f, 44f)
        } else {
            val xs = world.chunkCoords.map { it.x }.sorted()
            val zs = world.chunkCoords.map { it.z }.sorted()
            val medX = xs[xs.size / 2] + 0.5f
            val medZ = zs[zs.size / 2] + 0.5f
            val p10X = xs[(xs.size * 0.1f).toInt().coerceIn(0, xs.lastIndex)]
            val p90X = xs[(xs.size * 0.9f).toInt().coerceIn(0, xs.lastIndex)]
            val p10Z = zs[(zs.size * 0.1f).toInt().coerceIn(0, zs.lastIndex)]
            val p90Z = zs[(zs.size * 0.9f).toInt().coerceIn(0, zs.lastIndex)]
            val span = maxOf(p90X - p10X + 1, p90Z - p10Z + 1).coerceAtLeast(5)
            val fitPx = (360f / span).coerceIn(24f, 68f)
            Triple(medX, medZ, fitPx)
        }
    }

    var zoomPx by remember(world.id) { mutableFloatStateOf(defaultTilePx) }
    var panOffset by remember(world.id) { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var inspectedBlock by remember(world.id) { mutableStateOf<Pair<Int, Int>?>(null) }

    // Dynamically generate 2D preview tiles for seed-backed worlds as the user pans/zooms
    LaunchedEffect(world.id, panOffset, zoomPx, canvasSize, chunkPreviews.size) {
        val seed = world.seed ?: return@LaunchedEffect
        if (canvasSize.width <= 1 || canvasSize.height <= 1 || zoomPx < 6f) return@LaunchedEffect
        delay(20)
        val tilePx = zoomPx
        val originX = canvasSize.width * 0.5f + panOffset.x - anchorChunkX * tilePx
        val originZ = canvasSize.height * 0.5f + panOffset.y - anchorChunkZ * tilePx
        val minVisX = floor((-originX) / tilePx).toInt()
        val maxVisX = floor((canvasSize.width - originX) / tilePx).toInt()
        val minVisZ = floor((-originZ) / tilePx).toInt()
        val maxVisZ = floor((canvasSize.height - originZ) / tilePx).toInt()
        val centerCx = (minVisX + maxVisX) * 0.5f
        val centerCz = (minVisZ + maxVisZ) * 0.5f

        val missing = ArrayList<ChunkCoord>()
        for (cz in minVisZ..maxVisZ) {
            for (cx in minVisX..maxVisX) {
                val c = ChunkCoord(cx, cz)
                if (!chunkPreviews.containsKey(c)) missing.add(c)
            }
        }
        if (missing.isEmpty()) return@LaunchedEffect
        val toRender = missing
            .sortedBy { hypot((it.x - centerCx).toDouble(), (it.z - centerCz).toDouble()) }
            .take(160)
        val generated = withContext(Dispatchers.Default) {
            toRender.map { coord ->
                coord to MinecraftSeedWorldGenerator.render2DPreviewBitmap(seed, coord.x, coord.z, world.seedGenMode())
            }
        }
        for ((coord, bmp) in generated) {
            rawChunkBitmaps[coord] = bmp
            chunkPreviews[coord] = bmp.asImageBitmap()
        }
    }

    val availableSet = remember(world.id) { world.chunkCoords.toHashSet() }
    val selectedSet = remember(selectedChunks) { selectedChunks.toHashSet() }
    val visibleStructures = remember(world.id, world.seed, panOffset, zoomPx, canvasSize) {
        val seed = world.seed
        if (seed == null || canvasSize.width <= 1 || canvasSize.height <= 1 || zoomPx <= 1f) {
            emptyList()
        } else {
            val originX = canvasSize.width * 0.5f + panOffset.x - anchorChunkX * zoomPx
            val originZ = canvasSize.height * 0.5f + panOffset.y - anchorChunkZ * zoomPx
            val minCx = floor((-originX) / zoomPx).toInt() - 2
            val maxCx = floor((canvasSize.width - originX) / zoomPx).toInt() + 2
            val minCz = floor((-originZ) / zoomPx).toInt() - 2
            val maxCz = floor((canvasSize.height - originZ) / zoomPx).toInt() + 2
            MinecraftSeedWorldGenerator.findStructuresInRange(
                seed, world.seedGenMode(), minCx, maxCx, minCz, maxCz
            )
        }
    }
    val context = LocalContext.current
    val structureIcons = remember {
        val map = HashMap<com.example.world.StructureType, Bitmap>()
        val paths = mapOf(
            com.example.world.StructureType.VILLAGE to "default_textures/textures/item/emerald.png",
            com.example.world.StructureType.OUTPOST to "default_textures/textures/item/crossbow_standby.png",
            com.example.world.StructureType.RUINED_PORTAL to "default_textures/textures/block/crying_obsidian.png",
            com.example.world.StructureType.DESERT_TEMPLE to "default_textures/textures/block/chiseled_sandstone.png",
            com.example.world.StructureType.MANSION to "default_textures/textures/item/totem_of_undying.png",
            com.example.world.StructureType.MONUMENT to "default_textures/textures/item/prismarine_shard.png",
            com.example.world.StructureType.STRONGHOLD to "default_textures/textures/item/ender_eye.png",
            com.example.world.StructureType.ANCIENT_CITY to "default_textures/textures/item/echo_shard.png",
            com.example.world.StructureType.TRIAL_CHAMBERS to "default_textures/textures/item/trial_key.png"
        )
        for ((type, path) in paths) {
            runCatching {
                context.assets.open(path).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let { map[type] = it }
        }
        map
    }

    // Determine currently inspected (or map-center) world coordinates and terrain swatch
    val activeWorldXZ = remember(inspectedBlock, zoomPx, panOffset, anchorChunkX, anchorChunkZ) {
        inspectedBlock ?: run {
            val centerBlockX = ((anchorChunkX - panOffset.x / zoomPx) * 16f).roundToInt()
            val centerBlockZ = ((anchorChunkZ - panOffset.y / zoomPx) * 16f).roundToInt()
            centerBlockX to centerBlockZ
        }
    }

    val terrainInfo = remember(activeWorldXZ, rawChunkBitmaps.size) {
        val (wx, wz) = activeWorldXZ
        val cx = Math.floorDiv(wx, 16)
        val cz = Math.floorDiv(wz, 16)
        val lx = Math.floorMod(wx, 16)
        val lz = Math.floorMod(wz, 16)
        val bmp = rawChunkBitmaps[ChunkCoord(cx, cz)]
        if (bmp != null) {
            val px = bmp.getPixel(lx, lz)
            Color(px) to classifyTerrainColor(px)
        } else if (world.seed != null) {
            val (_, biome) = MinecraftSeedWorldGenerator.surfaceHeightAt(world.seed, wx, wz, world.seedGenMode())
            Color(biome.mapColorArgb) to biome.label
        } else {
            Color(0xFF1A221E) to "Unexplored"
        }
    }

    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Select Chunks", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text("Choose up to 5 chunks", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CharcoalCard,
                    border = BorderStroke(1.dp, if (selectedChunks.isNotEmpty()) EmeraldPrimary else SubtleBorder),
                    modifier = Modifier.testTag("chunk_counter_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedChunks.size} / 5",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (selectedChunks.isNotEmpty()) EmeraldPrimary else CharcoalElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = if (selectedChunks.isNotEmpty()) Color(0xFF04180B) else TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            // World metadata + mcseedmap-style Biome/Terrain & Coordinate readout bar
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                cornerRadius = 14.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildString {
                                append(world.name)
                                world.version?.let { append(" • v$it") }
                                world.seed?.let { append(" • Seed $it") }
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldPrimary
                        )
                        Text(
                            text = if (world.seed != null) "Auto-streaming" else "${world.chunkCount} chunks",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    // Centered [Swatch] Terrain   x: ...   z: ... strip matching Screenshots 2 & 3
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(terrainInfo.first)
                                .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(4.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = terrainInfo.second,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                        if (visibleStructures.isNotEmpty()) {
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "• ${visibleStructures.size} structures",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        Text(
                            text = "x:  ${activeWorldXZ.first}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "z:  ${activeWorldXZ.second}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Main 2D SeedMap-Style Chunk Map Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0A0F0D))
                    .border(1.dp, SubtleBorder, RoundedCornerShape(16.dp))
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(world.id) {
                        // Unified multi-touch gesture handler:
                        // - 2-finger pinch-to-zoom anchored at finger centroid + pan
                        // - 1-finger drag pan
                        // - 1-finger tap to select/deselect chunk & inspect coordinate
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            var totalTravel = 0f
                            var multiTouchUsed = false
                            var lastPos = firstDown.position

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    multiTouchUsed = true
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    val newZoom = (zoomPx * zoom).coerceIn(6f, 220f)
                                    val scaleFactor = if (zoomPx > 0f) newZoom / zoomPx else 1f
                                    val screenCenter = Offset(canvasSize.width * 0.5f, canvasSize.height * 0.5f)
                                    val relCentroid = centroid - screenCenter

                                    panOffset = (panOffset - relCentroid) * scaleFactor + relCentroid + pan
                                    zoomPx = newZoom
                                    totalTravel += pan.getDistance() + abs(zoom - 1f) * 120f
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else {
                                    val ch = pressed[0]
                                    val delta = ch.position - ch.previousPosition
                                    lastPos = ch.position
                                    val dist = delta.getDistance()
                                    totalTravel += dist
                                    if (!multiTouchUsed && dist > 0.25f) {
                                        panOffset += delta
                                        ch.consume()
                                    }
                                }
                            }

                            if (!multiTouchUsed && totalTravel < 16f) {
                                val originX = canvasSize.width * 0.5f + panOffset.x - anchorChunkX * zoomPx
                                val originZ = canvasSize.height * 0.5f + panOffset.y - anchorChunkZ * zoomPx
                                val wx = floor((firstDown.position.x - originX) / zoomPx * 16f).toInt()
                                val wz = floor((firstDown.position.y - originZ) / zoomPx * 16f).toInt()
                                inspectedBlock = wx to wz
                                val cx = Math.floorDiv(wx, 16)
                                val cz = Math.floorDiv(wz, 16)
                                val tapped = ChunkCoord(cx, cz)
                                if (world.seed != null || availableSet.contains(tapped)) {
                                    viewModel.toggleChunkSelection(tapped)
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val tilePx = zoomPx
                    val originX = size.width * 0.5f + panOffset.x - anchorChunkX * tilePx
                    val originZ = size.height * 0.5f + panOffset.y - anchorChunkZ * tilePx

                    // Subtle dark cartographic checkerboard backdrop so unexplored space has spatial scale
                    val minVisX = floor((-originX) / tilePx).toInt() - 1
                    val maxVisX = floor((size.width - originX) / tilePx).toInt() + 1
                    val minVisZ = floor((-originZ) / tilePx).toInt() - 1
                    val maxVisZ = floor((size.height - originZ) / tilePx).toInt() + 1

                    for (cz in minVisZ..maxVisZ) {
                        for (cx in minVisX..maxVisX) {
                            val left = originX + cx * tilePx
                            val top = originZ + cz * tilePx
                            val checker = ((cx + cz) and 1) == 0
                            drawRect(
                                color = if (checker) Color(0xFF0D1311) else Color(0xFF0A0F0D),
                                topLeft = Offset(left, top),
                                size = Size(tilePx + 0.5f, tilePx + 0.5f)
                            )
                        }
                    }

                    // Draw discovered or seed-generated chunks seamlessly (integer pixel snapped)
                    for (cz in minVisZ..maxVisZ) {
                        for (cx in minVisX..maxVisX) {
                            val coord = ChunkCoord(cx, cz)
                            val bmp = chunkPreviews[coord]
                            if (bmp == null && !availableSet.contains(coord)) continue
                            val leftPx = (originX + cx * tilePx).roundToInt()
                            val topPx = (originZ + cz * tilePx).roundToInt()
                            val rightPx = (originX + (cx + 1) * tilePx).roundToInt()
                            val bottomPx = (originZ + (cz + 1) * tilePx).roundToInt()
                            val wPx = (rightPx - leftPx).coerceAtLeast(1)
                            val hPx = (bottomPx - topPx).coerceAtLeast(1)

                            if (bmp != null) {
                                drawImage(
                                    image = bmp,
                                    dstOffset = IntOffset(leftPx, topPx),
                                    dstSize = IntSize(wPx, hPx),
                                    filterQuality = FilterQuality.None
                                )
                            } else {
                                drawRect(
                                    color = Color(0xFF1D2C24),
                                    topLeft = Offset(leftPx.toFloat(), topPx.toFloat()),
                                    size = Size(wPx.toFloat(), hPx.toFloat())
                                )
                            }
                        }
                    }

                    // Coordinate Grid Lines matching Screenshots 2 & 3 (50-block or 500-block intervals)
                    val pxPerBlock = tilePx / 16f
                    val gridStepBlocks = when {
                        pxPerBlock >= 6f -> 16
                        pxPerBlock >= 1.5f -> 50
                        pxPerBlock >= 0.45f -> 100
                        else -> 500
                    }

                    val minBlockX = floor((-originX) / pxPerBlock).toInt()
                    val maxBlockX = ceil((size.width - originX) / pxPerBlock).toInt()
                    val minBlockZ = floor((-originZ) / pxPerBlock).toInt()
                    val maxBlockZ = ceil((size.height - originZ) / pxPerBlock).toInt()

                    val firstGridX = floor(minBlockX.toDouble() / gridStepBlocks).toInt() * gridStepBlocks
                    val firstGridZ = floor(minBlockZ.toDouble() / gridStepBlocks).toInt() * gridStepBlocks

                    // Subtle chunk borders when zoomed in enough
                    if (tilePx >= 28f) {
                        for (cx in minVisX..maxVisX) {
                            for (cz in minVisZ..maxVisZ) {
                                val coord = ChunkCoord(cx, cz)
                                if (!chunkPreviews.containsKey(coord) && !availableSet.contains(coord)) continue
                                val l = originX + cx * tilePx
                                val t = originZ + cz * tilePx
                                drawRect(
                                    color = Color(0x28FFFFFF),
                                    topLeft = Offset(l, t),
                                    size = Size(tilePx, tilePx),
                                    style = Stroke(width = 1f)
                                )
                            }
                        }
                    }

                    // Major coordinate grid lines
                    val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        textSize = 11.sp.toPx()
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        textAlign = android.graphics.Paint.Align.CENTER
                    }

                    var gx = firstGridX
                    while (gx <= maxBlockX) {
                        val sx = originX + gx * pxPerBlock
                        val isZero = gx == 0
                        drawLine(
                            color = if (isZero) Color(0x66000000) else Color(0x36000000),
                            start = Offset(sx, 0f),
                            end = Offset(sx, size.height),
                            strokeWidth = if (isZero) 2.2f else 1.3f
                        )
                        gx += gridStepBlocks
                    }

                    var gz = firstGridZ
                    while (gz <= maxBlockZ) {
                        val sz = originZ + gz * pxPerBlock
                        val isZero = gz == 0
                        drawLine(
                            color = if (isZero) Color(0x66000000) else Color(0x36000000),
                            start = Offset(0f, sz),
                            end = Offset(size.width, sz),
                            strokeWidth = if (isZero) 2.2f else 1.3f
                        )
                        gz += gridStepBlocks
                    }

                    // Selected Chunk Emerald Overlay & Checkmark
                    for (coord in selectedChunks) {
                        val left = originX + coord.x * tilePx
                        val top = originZ + coord.z * tilePx
                        if (left + tilePx < 0f || left > size.width || top + tilePx < 0f || top > size.height) continue
                        drawRect(
                            color = Color(0x482EE66B),
                            topLeft = Offset(left, top),
                            size = Size(tilePx, tilePx)
                        )
                        drawRect(
                            color = Color(0xFF2EE66B),
                            topLeft = Offset(left + 1.5f, top + 1.5f),
                            size = Size((tilePx - 3f).coerceAtLeast(1f), (tilePx - 3f).coerceAtLeast(1f)),
                            style = Stroke(width = 4f)
                        )
                        val c = Offset(left + tilePx * 0.5f, top + tilePx * 0.5f)
                        val rad = (tilePx * 0.22f).coerceIn(7f, 16f)
                        drawCircle(Color(0xFF2EE66B), radius = rad, center = c)
                        drawCircle(Color.White, radius = rad, center = c, style = Stroke(width = 2f))
                        // Draw inner check stroke
                        val checkPath = Path().apply {
                            moveTo(c.x - rad * 0.42f, c.y + rad * 0.04f)
                            lineTo(c.x - rad * 0.1f, c.y + rad * 0.36f)
                            lineTo(c.x + rad * 0.45f, c.y - rad * 0.30f)
                        }
                        drawPath(checkPath, color = Color(0xFF04180B), style = Stroke(width = 2.6f))
                    }

                    // Chunkbase-style Structure Pins
                    for (pin in visibleStructures) {
                        val sx = originX + (pin.chunkX + 0.5f) * tilePx
                        val sz = originZ + (pin.chunkZ + 0.5f) * tilePx
                        if (sx < -24f || sx > size.width + 24f || sz < -24f || sz > size.height + 24f) continue
                        val pinRadius = (tilePx * 0.24f).coerceIn(10f, 18f)
                        val center = Offset(sx, sz)
                        drawCircle(Color(0xDD101414), radius = pinRadius + 2f, center = center)
                        drawCircle(Color(pin.type.colorArgb), radius = pinRadius, center = center)
                        drawCircle(Color.White, radius = pinRadius, center = center, style = Stroke(width = 2f))
                        drawIntoCanvas { canvas ->
                            val iconBmp = structureIcons[pin.type]
                            if (iconBmp != null) {
                                val r = pinRadius * 0.72f
                                val dst = android.graphics.RectF(sx - r, sz - r, sx + r, sz + r)
                                canvas.nativeCanvas.drawBitmap(iconBmp, null, dst, null)
                            }
                        }
                    }

                    // World Spawn Compass Marker (matching Screenshots 2 & 3)
                    val spawnScreenX = originX + world.spawnX * pxPerBlock
                    val spawnScreenZ = originZ + world.spawnZ * pxPerBlock
                    if (spawnScreenX in -24f..(size.width + 24f) && spawnScreenZ in -24f..(size.height + 24f)) {
                        val sp = Offset(spawnScreenX, spawnScreenZ)
                        drawCircle(Color(0xDD141818), radius = 16f, center = sp)
                        drawCircle(Color.White, radius = 15f, center = sp, style = Stroke(width = 2.2f))
                        val northPath = Path().apply {
                            moveTo(sp.x, sp.y - 9f)
                            lineTo(sp.x + 4f, sp.y)
                            lineTo(sp.x - 4f, sp.y)
                            close()
                        }
                        val southPath = Path().apply {
                            moveTo(sp.x, sp.y + 9f)
                            lineTo(sp.x + 4f, sp.y)
                            lineTo(sp.x - 4f, sp.y)
                            close()
                        }
                        drawPath(northPath, color = Color(0xFFE53935))
                        drawPath(southPath, color = Color(0xFFD0D7D4))
                    }

                    // Bottom X Coordinate Axis Pills (matching Screenshots 2 & 3: "x = 0", "50", "100")
                    var xLbl = firstGridX
                    while (xLbl <= maxBlockX) {
                        val sx = originX + xLbl * pxPerBlock
                        if (sx in 38f..(size.width - 70f)) {
                            val txt = if (xLbl == 0) "x = 0" else "$xLbl"
                            val tw = labelPaint.measureText(txt) + 22f
                            val pillH = 22.dp.toPx()
                            val pillTop = size.height - pillH - 8.dp.toPx()
                            drawRoundRect(
                                color = Color(0xCC121716),
                                topLeft = Offset(sx - tw * 0.5f, pillTop),
                                size = Size(tw, pillH),
                                cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                txt,
                                sx,
                                pillTop + pillH * 0.68f,
                                labelPaint
                            )
                        }
                        xLbl += gridStepBlocks
                    }

                    // Right Z Coordinate Axis Pills (matching Screenshots 2 & 3: "-50", "z = 0", "50")
                    var zLbl = firstGridZ
                    while (zLbl <= maxBlockZ) {
                        val sz = originZ + zLbl * pxPerBlock
                        if (sz in 26f..(size.height - 46f)) {
                            val txt = if (zLbl == 0) "z = 0" else "$zLbl"
                            val tw = labelPaint.measureText(txt) + 22f
                            val pillH = 22.dp.toPx()
                            val pillLeft = size.width - tw - 8.dp.toPx()
                            drawRoundRect(
                                color = Color(0xCC121716),
                                topLeft = Offset(pillLeft, sz - pillH * 0.5f),
                                size = Size(tw, pillH),
                                cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                txt,
                                pillLeft + tw * 0.5f,
                                sz + pillH * 0.18f,
                                labelPaint
                            )
                        }
                        zLbl += gridStepBlocks
                    }
                }

                // Floating +, -, Reset camera controls at Top-End (cleanly away from bottom/right axis pills)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircleIconButton(
                        icon = Icons.Default.Add,
                        contentDescription = "Zoom In",
                        onClick = { zoomPx = (zoomPx * 1.32f).coerceAtMost(220f) },
                        testTag = "chunk_zoom_in"
                    )
                    CircleIconButton(
                        icon = Icons.Default.Remove,
                        contentDescription = "Zoom Out",
                        onClick = { zoomPx = (zoomPx * 0.76f).coerceAtLeast(6f) },
                        testTag = "chunk_zoom_out"
                    )
                    CircleIconButton(
                        icon = Icons.Default.MyLocation,
                        contentDescription = "Reset Camera",
                        onClick = {
                            zoomPx = defaultTilePx
                            panOffset = Offset.Zero
                            inspectedBlock = null
                        },
                        testTag = "chunk_reset_camera"
                    )
                }
            }

            // Selected chunk coordinate chips + Auto 9 helper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CharcoalCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            val originX = canvasSize.width * 0.5f + panOffset.x - anchorChunkX * zoomPx
                            val originZ = canvasSize.height * 0.5f + panOffset.y - anchorChunkZ * zoomPx
                            val vis = if (world.seed != null) {
                                val minX = floor((-originX) / zoomPx).toInt()
                                val maxX = floor((canvasSize.width - originX) / zoomPx).toInt()
                                val minZ = floor((-originZ) / zoomPx).toInt()
                                val maxZ = floor((canvasSize.height - originZ) / zoomPx).toInt()
                                val midX = (minX + maxX) * 0.5f
                                val midZ = (minZ + maxZ) * 0.5f
                                buildList {
                                    for (cz in minZ..maxZ) {
                                        for (cx in minX..maxX) add(ChunkCoord(cx, cz))
                                    }
                                }.sortedBy { hypot((it.x - midX).toDouble(), (it.z - midZ).toDouble()) }
                            } else {
                                world.chunkCoords.filter { c ->
                                    val sx = originX + (c.x + 0.5f) * zoomPx
                                    val sz = originZ + (c.z + 0.5f) * zoomPx
                                    sx in 0f..canvasSize.width.toFloat() && sz in 0f..canvasSize.height.toFloat()
                                }
                            }
                            viewModel.selectVisibleChunksWithinLimit(vis)
                        }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SelectAll, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Auto 9", fontSize = 11.sp, color = TextPrimary)
                    }
                }

                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(selectedChunks, key = { it.key() }) { c ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EmeraldDark,
                            border = BorderStroke(1.dp, EmeraldPrimary),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { viewModel.toggleChunkSelection(c) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("(${c.x},${c.z})", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Default.Close, contentDescription = "Deselect", tint = EmeraldPrimary, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }

            // Bottom action bar
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.ViewInAr, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${selectedChunks.size} Chunks Selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CharcoalElevated,
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.clickable(enabled = selectedChunks.isNotEmpty()) { onOpenSetup() }
                        ) {
                            Text(
                                "Setup",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selectedChunks.isNotEmpty()) TextPrimary else TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                        EmeraldGlowButton(
                            text = "Load into 3D",
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            enabled = selectedChunks.isNotEmpty(),
                            onClick = { onLoadInto3D(selectedChunks) },
                            testTag = "load_into_3d_button"
                        )
                    }
                }
            }
        }
    }
}

private fun classifyTerrainColor(argb: Int): String {
    val r = android.graphics.Color.red(argb)
    val g = android.graphics.Color.green(argb)
    val b = android.graphics.Color.blue(argb)
    return when {
        b > r + 40 && b > g -> if (b < 155) "Deep Ocean" else "Ocean / River"
        r > 215 && g > 215 && b > 215 -> "Snowy Plains"
        r > 195 && g > 140 && b > 155 -> "Cherry Grove"
        r in 140..205 && g in 65..125 && b < 85 -> "Badlands"
        r > 180 && g > 170 && b < 160 -> "Desert / Sand"
        g > r + 15 && g > b + 15 -> if (g > 135) "Meadow / Plains" else "Forest"
        r > 110 && g in 70..120 && b < 80 -> "Savanna / Wooded"
        abs(r - g) < 18 && abs(g - b) < 18 -> "Stone Peaks"
        else -> "Overworld"
    }
}

/**
 * Create Thumbnail Setup screen (matches attached Screenshot 2 Right) allowing final review of chunks, character, and template before 3D loading.
 */
@Composable
fun CreateThumbnailSetupScreen(
    viewModel: StudioViewModel,
    world: ImportedWorld,
    onBack: () -> Unit,
    onOpenSkinEditor: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onLoadInto3D: (List<ChunkCoord>, String, ThumbnailTemplate?) -> Unit
) {
    val context = LocalContext.current
    val selectedChunks by viewModel.selectedChunks.collectAsStateWithLifecycle()
    val skins by viewModel.skins.collectAsStateWithLifecycle()

    var chosenSkinId by remember { mutableStateOf("steve") }
    var chosenTemplate by remember { mutableStateOf<ThumbnailTemplate?>(viewModel.templates.firstOrNull()) }
    var showSkinPicker by remember { mutableStateOf(false) }

    val chosenSkin = remember(skins, chosenSkinId) {
        skins.find { it.id == chosenSkinId } ?: skins.firstOrNull()
    }
    val chosenSkinThumb = remember(chosenSkin?.id, chosenSkin?.filePath) {
        val id = chosenSkin?.id ?: "steve"
        SkinManager.renderFrontThumbnail(
            SkinManager.loadSkinBitmap(context, id, chosenSkin?.filePath)
        ).asImageBitmap()
    }

    val worldPreviewBmp = remember(world.overviewPath) {
        world.overviewPath?.let { if (File(it).isFile) BitmapFactory.decodeFile(it) else null }
    }

    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BackCircleButton(onClick = onBack)
                Text("Create Thumbnail", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                CircleIconButton(
                    icon = Icons.Default.MoreVert,
                    contentDescription = "Character Studio",
                    onClick = onOpenSkinEditor,
                    size = 42.dp
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // World / Thumbnail preview banner matching Screenshot 2 Right
                GlassCard(modifier = Modifier.fillMaxWidth().height(172.dp), cornerRadius = 20.dp) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.art_setup_banner),
                            contentDescription = world.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (worldPreviewBmp != null) {
                            Image(
                                bitmap = worldPreviewBmp.asImageBitmap(),
                                contentDescription = "World Map",
                                contentScale = ContentScale.Crop,
                                alpha = 0.28f,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Surface(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xCC111816),
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.ViewInAr, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "${selectedChunks.size} Chunks",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // World selector card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onBack,
                    cornerRadius = 16.dp
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        com.example.ui.components.VoxelGrassBlockEmblem(modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("World", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(world.name, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Change", tint = TextSecondary)
                    }
                }

                // Selected Chunks row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ViewInAr, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Select Chunks (Max 25)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${selectedChunks.size} / 5", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(selectedChunks, key = { it.key() }) { c ->
                        val chunkBmp = remember(c.key(), world.seed) {
                            val f = File(world.storageDir, "previews/${c.key()}.png")
                            when {
                                f.isFile -> BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
                                world.seed != null -> MinecraftSeedWorldGenerator.render2DPreviewBitmap(world.seed, c.x, c.z, world.seedGenMode()).asImageBitmap()
                                else -> null
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CharcoalElevated)
                                .border(1.5.dp, EmeraldPrimary, RoundedCornerShape(12.dp))
                        ) {
                            if (chunkBmp != null) {
                                Image(
                                    bitmap = chunkBmp,
                                    contentDescription = "Chunk ${c.x},${c.z}",
                                    contentScale = ContentScale.Crop,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(18.dp)
                                    .clickable { viewModel.toggleChunkSelection(c) },
                                shape = CircleShape,
                                color = Color.White
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.Black, modifier = Modifier.padding(3.dp))
                            }
                            Text(
                                "${c.x},${c.z}",
                                fontSize = 8.sp,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .background(Color.Black.copy(alpha = 0.68f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                // Add Character card matching Screenshot 2 Right
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Character", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showSkinPicker = true },
                    cornerRadius = 16.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CharcoalElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = chosenSkinThumb,
                                contentDescription = chosenSkin?.name ?: "Default Steve",
                                modifier = Modifier.size(34.dp, 48.dp),
                                filterQuality = FilterQuality.None
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (chosenSkinId == "steve") "Default Steve" else (chosenSkin?.name ?: "Default Steve"),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CharcoalElevated,
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.clickable { showSkinPicker = true }
                        ) {
                            Text(
                                "Change",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Choose Template (Optional) matching Screenshot 2 Right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Choose Template (Optional)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        "See All >",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.clickable { onOpenTemplates() }
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(viewModel.templates, key = { it.id }) { tpl ->
                        val isSel = chosenTemplate?.id == tpl.id
                        val tplRes = when (tpl.id) {
                            "cinematic_survival" -> R.drawable.tpl_thumb_1
                            "sunset_build" -> R.drawable.tpl_thumb_2
                            "night_horror" -> R.drawable.tpl_thumb_4
                            "studio_showcase" -> R.drawable.tpl_thumb_3
                            else -> R.drawable.art_world_cabin
                        }
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isSel) 2.dp else 1.dp,
                                    color = if (isSel) Color.White else SubtleBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { chosenTemplate = if (isSel) null else tpl }
                        ) {
                            Image(
                                painter = painterResource(id = tplRes),
                                contentDescription = tpl.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            // White pill Generate Thumbnail CTA matching Screenshot 2 Right
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .height(54.dp)
                    .clip(CircleShape)
                    .clickable(enabled = selectedChunks.isNotEmpty()) {
                        onLoadInto3D(selectedChunks, chosenSkinId, chosenTemplate)
                    }
                    .testTag("setup_load_into_3d_button"),
                shape = CircleShape,
                color = if (selectedChunks.isNotEmpty()) Color.White else CharcoalElevated
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (selectedChunks.isNotEmpty()) Color(0xFF0A0E0C) else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Generate Thumbnail",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (selectedChunks.isNotEmpty()) Color(0xFF0A0E0C) else TextSecondary
                    )
                }
            }
        }
    }

    if (showSkinPicker) {
        AlertDialog(
            onDismissRequest = { showSkinPicker = false },
            containerColor = CharcoalCard,
            title = { Text("Choose Character Skin", color = TextPrimary) },
            text = {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(skins, key = { it.id }) { skin ->
                        val preview = remember(skin.id, skin.filePath) {
                            SkinManager.renderFrontThumbnail(
                                SkinManager.loadSkinBitmap(context, skin.id, skin.filePath)
                            ).asImageBitmap()
                        }
                        val isSel = chosenSkinId == skin.id
                        GlassCard(
                            modifier = Modifier.width(92.dp),
                            highlighted = isSel,
                            onClick = {
                                chosenSkinId = skin.id
                                showSkinPicker = false
                            }
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(
                                    bitmap = preview,
                                    contentDescription = skin.name,
                                    modifier = Modifier.size(44.dp, 62.dp),
                                    filterQuality = FilterQuality.None
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(skin.name, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                EmeraldGlowButton(
                    text = "Open Skin Editor",
                    onClick = {
                        showSkinPicker = false
                        onOpenSkinEditor()
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showSkinPicker = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }
}
