package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.BlockRegistry
import com.example.model.TransformTool
import com.example.model.WorldEditTool
import com.example.textures.BlockTextureAtlas
import com.example.ui.StudioViewModel
import com.example.ui.components.BackCircleButton
import com.example.ui.components.CircleIconButton
import com.example.ui.components.GlassCard
import com.example.ui.components.ObsidianStudioBackground
import com.example.ui.components.Viewport3D
import com.example.ui.theme.AxisBlue
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Dedicated World Block Editor Mode (Landscape — matches Screenshot 1 Bottom-Center).
 * Edits a separate scene copy (project.blockOverrides) without modifying the original imported world.
 */
@Composable
fun WorldEditorScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val project = editor.activeProject
    var showBlockPicker by remember { mutableStateOf(false) }

    val selectedBlockDef = BlockRegistry.get(editor.worldEditBlockId)
    val selectedBlockBmp = remember(editor.worldEditBlockId) {
        BlockTextureAtlas.getBlockPreviewBitmap(editor.worldEditBlockId).asImageBitmap()
    }

    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Top bar + Tool Strip matching Screenshot 1 Bottom-Center
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BackCircleButton(onClick = onBack)
                Text("World Editor", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Spacer(Modifier.width(8.dp))

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WorldToolBtn(Icons.Default.NearMe, "Select", editor.worldEditTool == WorldEditTool.SELECT) {
                        viewModel.setWorldEditTool(WorldEditTool.SELECT)
                    }
                    WorldToolBtn(Icons.Default.AutoFixHigh, "Remove", editor.worldEditTool == WorldEditTool.REMOVE) {
                        viewModel.setWorldEditTool(WorldEditTool.REMOVE)
                    }
                    WorldToolBtn(Icons.Default.Add, "Add", editor.worldEditTool == WorldEditTool.ADD) {
                        viewModel.setWorldEditTool(WorldEditTool.ADD)
                    }
                    WorldToolBtn(Icons.Default.FormatColorFill, "Fill", editor.worldEditTool == WorldEditTool.FILL) {
                        viewModel.setWorldEditTool(WorldEditTool.FILL)
                    }
                    WorldToolBtn(Icons.Default.SwapHoriz, "Replace", editor.worldEditTool == WorldEditTool.REPLACE) {
                        viewModel.setWorldEditTool(WorldEditTool.REPLACE)
                    }
                    WorldToolBtn(Icons.Default.Brush, "Paint", editor.worldEditTool == WorldEditTool.PAINT) {
                        viewModel.setWorldEditTool(WorldEditTool.PAINT)
                    }
                    WorldToolBtn(Icons.Default.ContentCopy, "Copy", editor.worldEditTool == WorldEditTool.COPY_PASTE) {
                        viewModel.setWorldEditTool(WorldEditTool.COPY_PASTE)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Main Split: Left 3D Viewport with wireframe cursor + Bottom Undo/Redo/Confirm, Right Inspector
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.7f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    Viewport3D(
                        snapshot = viewModel.currentRenderSnapshot(),
                        meshData = editor.meshData,
                        transformTool = TransformTool.SELECT,
                        selectedObject = null,
                        isSolidAtWorld = { wx, wy, wz ->
                            viewModel.getEffectiveBlock(wx, wy, wz) != BlockRegistry.AIR
                        },
                        onOrbitCamera = { dyaw, dpitch ->
                            viewModel.updateCamera { c ->
                                c.copy(yaw = (c.yaw + dyaw) % 360f, pitch = (c.pitch + dpitch).coerceIn(-85f, 85f))
                            }
                        },
                        onZoomPanCamera = { zoom, panX, panY ->
                            viewModel.updateCamera { c ->
                                c.copy(
                                    distance = (c.distance / zoom).coerceIn(4f, 120f),
                                    targetX = c.targetX - panX * 0.03f,
                                    targetY = c.targetY + panY * 0.03f
                                )
                            }
                        },
                        onVoxelTap = { hit ->
                            viewModel.applyWorldEditAt(
                                wx = hit.worldX,
                                wy = hit.worldY,
                                wz = hit.worldZ,
                                normalX = hit.normalX,
                                normalY = hit.normalY,
                                normalZ = hit.normalZ
                            )
                        }
                    )

                    // Helper badge top-left
                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = CharcoalCard.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        val anchor = editor.selectedVoxelAnchor
                        Text(
                            text = if (anchor != null) {
                                "Block (${anchor.first}, ${anchor.second}, ${anchor.third}) • Scene Copy"
                            } else {
                                "Tap any block in 3D to ${editor.worldEditTool.label.lowercase()} • Scene Copy"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    // Undo / Redo / Clear Selection bottom-left (Screenshot 1 Bottom-Center)
                    Row(
                        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircleIconButton(
                            icon = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo Block Edit",
                            onClick = { viewModel.undoWorldEdit() },
                            active = editor.undoStack.isNotEmpty(),
                            size = 40.dp,
                            testTag = "world_undo_button"
                        )
                        CircleIconButton(
                            icon = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo Block Edit",
                            onClick = { viewModel.redoWorldEdit() },
                            active = editor.redoStack.isNotEmpty(),
                            size = 40.dp,
                            testTag = "world_redo_button"
                        )
                        if (editor.selectedVoxelAnchor != null) {
                            CircleIconButton(
                                icon = Icons.Default.Delete,
                                contentDescription = "Remove Selected Region",
                                onClick = {
                                    editor.selectedVoxelAnchor?.let { (x, y, z) ->
                                        viewModel.setWorldEditTool(WorldEditTool.REMOVE)
                                        viewModel.applyWorldEditAt(x, y, z)
                                    }
                                },
                                size = 40.dp
                            )
                        }
                    }

                    // Confirm green checkmark button bottom-right (Screenshot 1 Bottom-Center)
                    if (editor.selectedVoxelAnchor != null) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.confirmSelectedVoxelAction() },
                            shape = CircleShape,
                            color = EmeraldPrimary
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Check, contentDescription = "Apply Action", tint = Color(0xFF04180B))
                            }
                        }
                    }
                }

                // Right Inspector Panel matching Screenshot 1 Bottom-Center (Size, Block, Mode)
                GlassCard(
                    modifier = Modifier.weight(0.75f).fillMaxHeight(),
                    cornerRadius = 18.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Size < 1x1 >
                        Text("Size", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CharcoalElevated,
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(
                                    Icons.Default.KeyboardArrowLeft,
                                    contentDescription = "Decrease Size",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(24.dp).clickable { viewModel.cycleWorldEditSize(-1) }
                                )
                                Text(
                                    "${editor.worldEditSize}x${editor.worldEditSize}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Icon(
                                    Icons.Default.KeyboardArrowRight,
                                    contentDescription = "Increase Size",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(24.dp).clickable { viewModel.cycleWorldEditSize(1) }
                                )
                            }
                        }

                        // Block selector
                        Text("Block", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CharcoalElevated,
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showBlockPicker = true }
                                .testTag("world_editor_block_picker")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    bitmap = selectedBlockBmp,
                                    contentDescription = selectedBlockDef.displayName,
                                    modifier = Modifier.size(34.dp),
                                    filterQuality = FilterQuality.None
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    selectedBlockDef.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
                            }
                        }

                        // Mode < Normal / Hollow >
                        Text("Mode", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CharcoalElevated,
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleWorldEditHollow() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = null, tint = TextSecondary)
                                Text(
                                    if (editor.worldEditHollow) "Hollow" else "Normal",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
                            }
                        }

                        if (editor.copiedRegion.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldDark,
                                border = BorderStroke(1.dp, EmeraldPrimary),
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.clearCopiedRegion() }
                            ) {
                                Text(
                                    "Copied ${editor.copiedRegion.size} blocks (Tap to clear)",
                                    fontSize = 11.sp,
                                    color = EmeraldPrimary,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))
                        Text(
                            "${project?.blockOverrides?.size ?: 0} modified blocks",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }

    if (showBlockPicker) {
        AlertDialog(
            onDismissRequest = { showBlockPicker = false },
            containerColor = CharcoalCard,
            title = { Text("Choose Block", color = TextPrimary) },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(BlockRegistry.placeableBlocks(), key = { it.id }) { b ->
                        val bmp = remember(b.id) { BlockTextureAtlas.getBlockPreviewBitmap(b.id).asImageBitmap() }
                        val sel = b.id == editor.worldEditBlockId
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) EmeraldDark else CharcoalElevated,
                            border = BorderStroke(1.dp, if (sel) EmeraldPrimary else SubtleBorder),
                            modifier = Modifier.clickable {
                                viewModel.setWorldEditBlock(b.id)
                                showBlockPicker = false
                            }
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(bitmap = bmp, contentDescription = b.displayName, modifier = Modifier.size(34.dp), filterQuality = FilterQuality.None)
                                Text(b.displayName, fontSize = 9.sp, color = TextPrimary, maxLines = 1)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockPicker = false }) {
                    Text("Close", color = EmeraldPrimary)
                }
            }
        )
    }
}

@Composable
private fun WorldToolBtn(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) AxisBlue else CharcoalCard,
        border = BorderStroke(1.dp, if (selected) Color(0xFF60A5FA) else SubtleBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(16.dp))
            Text(label, fontSize = 10.sp, color = TextPrimary, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        }
    }
}
