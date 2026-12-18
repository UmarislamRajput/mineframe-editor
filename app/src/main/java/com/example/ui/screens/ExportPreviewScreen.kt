package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ExportFormat
import com.example.ui.StudioViewModel
import com.example.ui.components.BackCircleButton
import com.example.ui.components.EmeraldGlowButton
import com.example.ui.components.GlassCard
import com.example.ui.components.ObsidianStudioBackground
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Final 3D Thumbnail Export & Preview screen (Landscape — matches Screenshot 1 Bottom-Right).
 */
@Composable
fun ExportPreviewScreen(
    viewModel: StudioViewModel,
    onBackToEditor: () -> Unit
) {
    val context = LocalContext.current
    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val exportBusy by viewModel.exportBusy.collectAsStateWithLifecycle()
    val lastExport by viewModel.lastExport.collectAsStateWithLifecycle()

    val settings = editor.activeProject?.exportSettings ?: com.example.model.ExportSettings()
    var customW by remember(settings.width) { mutableStateOf(settings.width.toString()) }
    var customH by remember(settings.height) { mutableStateOf(settings.height.toString()) }

    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BackCircleButton(onClick = onBackToEditor)
                Text("Final Thumbnail Preview", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Spacer(Modifier.weight(1f))
                Text(
                    "${settings.width} × ${settings.height} • ${settings.format.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldPrimary
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Rendered 3D Thumbnail Preview Frame (Screenshot 1 Bottom-Right)
                GlassCard(
                    modifier = Modifier.weight(1.7f).fillMaxHeight(),
                    highlighted = true,
                    cornerRadius = 18.dp
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val bmp = lastExport?.bitmap
                        if (exportBusy) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(color = EmeraldPrimary)
                                Text("Rendering 3D scene with shadows & overlays...", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        } else if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Rendered 3D Thumbnail",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .aspectRatio(settings.width.toFloat() / settings.height.coerceAtLeast(1))
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Text("Tap Export to render final thumbnail.", color = TextSecondary)
                        }
                    }
                }

                // Export Settings Panel
                GlassCard(
                    modifier = Modifier.weight(0.9f).fillMaxHeight(),
                    cornerRadius = 18.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Resolution", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportChoiceChip("1280×720", settings.width == 1280 && settings.height == 720) {
                                viewModel.updateExportSettings { it.copy(width = 1280, height = 720) }
                                viewModel.generateThumbnailPreview(false)
                            }
                            ExportChoiceChip("1920×1080", settings.width == 1920 && settings.height == 1080) {
                                viewModel.updateExportSettings { it.copy(width = 1920, height = 1080) }
                                viewModel.generateThumbnailPreview(false)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = customW,
                                onValueChange = { customW = it.filter(Char::isDigit) },
                                label = { Text("W", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = EmeraldPrimary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                            )
                            OutlinedTextField(
                                value = customH,
                                onValueChange = { customH = it.filter(Char::isDigit) },
                                label = { Text("H", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = EmeraldPrimary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CharcoalElevated,
                                border = BorderStroke(1.dp, EmeraldPrimary),
                                modifier = Modifier.clickable {
                                    val w = (customW.toIntOrNull() ?: 1280).coerceIn(320, 3840)
                                    val h = (customH.toIntOrNull() ?: 720).coerceIn(240, 2160)
                                    viewModel.updateExportSettings { it.copy(width = w, height = h) }
                                    viewModel.generateThumbnailPreview(false)
                                }
                            ) {
                                Text("Apply", fontSize = 11.sp, color = EmeraldPrimary, modifier = Modifier.padding(10.dp))
                            }
                        }

                        Text("Format", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportFormat.entries.forEach { fmt ->
                                ExportChoiceChip(fmt.label, settings.format == fmt) {
                                    viewModel.updateExportSettings { it.copy(format = fmt) }
                                    viewModel.generateThumbnailPreview(false)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom Action Bar matching Screenshot 1 Bottom-Right: Save, Share, Export
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = !exportBusy) {
                            viewModel.generateThumbnailPreview(saveToGallery = true)
                        }
                        .testTag("export_save_device_button")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.Download, null, tint = TextPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Save", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = !exportBusy && lastExport != null) {
                            viewModel.createShareIntent()?.let { intent ->
                                context.startActivity(Intent.createChooser(intent, "Share Minecraft Thumbnail"))
                            }
                        }
                        .testTag("export_share_button")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.Share, null, tint = TextPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Share", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                }

                EmeraldGlowButton(
                    text = "Export",
                    icon = Icons.Default.RocketLaunch,
                    enabled = !exportBusy,
                    onClick = { viewModel.generateThumbnailPreview(saveToGallery = true) },
                    modifier = Modifier.weight(1.2f),
                    testTag = "export_final_button"
                )
            }
        }
    }
}

@Composable
private fun ExportChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmeraldDark else CharcoalElevated,
        border = BorderStroke(1.dp, if (selected) EmeraldPrimary else SubtleBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) EmeraldPrimary else TextPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
