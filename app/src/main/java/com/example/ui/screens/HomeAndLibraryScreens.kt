package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ImportedWorld
import com.example.model.ThumbnailProject
import com.example.model.ThumbnailTemplate
import com.example.ui.ImportUiState
import com.example.ui.StudioViewModel
import com.example.ui.components.BackCircleButton
import com.example.ui.components.CircleIconButton
import com.example.ui.components.EmeraldGlowButton
import com.example.ui.components.GlassCard
import com.example.ui.components.ObsidianStudioBackground
import com.example.ui.components.VoxelGrassBlockEmblem
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CharcoalCard
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HomeNavTab { HOME, LIBRARY, TEMPLATES, PROFILE }

private enum class HomeFilterChip(val label: String) {
    ALL("All"),
    WORLDS("Worlds"),
    UPLOADS("Uploads"),
    FAVORITES("Favorites")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: StudioViewModel,
    onOpenWorldLibrary: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenSkinEditor: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onWorldImported: (ImportedWorld) -> Unit,
    onOpenChunkSelector: (ImportedWorld) -> Unit,
    onReopenProject: (ThumbnailProject) -> Unit
) {
    val worlds by viewModel.worlds.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val betaScan by viewModel.betaScanResult.collectAsStateWithLifecycle()

    var showImportSheet by remember { mutableStateOf(false) }
    var showBetaDialog by remember { mutableStateOf(false) }
    var showSeedDialog by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeChip by remember { mutableStateOf(HomeFilterChip.ALL) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            showImportSheet = false
            viewModel.importWorldFromUri(uri) { imported ->
                onWorldImported(imported)
            }
        }
    }

    val filteredWorlds = remember(worlds, searchQuery, activeChip) {
        worlds.filter { w ->
            (searchQuery.isBlank() || w.name.contains(searchQuery, ignoreCase = true)) &&
                (activeChip != HomeFilterChip.FAVORITES || projects.any { it.worldId == w.id && it.isFavorite })
        }
    }
    val filteredProjects = remember(projects, searchQuery, activeChip) {
        projects.filter { p ->
            (searchQuery.isBlank() || p.name.contains(searchQuery, ignoreCase = true) ||
                p.worldName.contains(searchQuery, ignoreCase = true)) &&
                (activeChip != HomeFilterChip.FAVORITES || p.isFavorite)
        }
    }

    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Top bar matching attached Screenshot 2 Left
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleIconButton(
                    icon = Icons.Default.Menu,
                    contentDescription = "Navigation Menu",
                    onClick = { showMenuSheet = true },
                    testTag = "home_menu_button"
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "MineFrame Editor",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "Create stunning Minecraft thumbnails",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Box {
                    CircleIconButton(
                        icon = Icons.Default.Notifications,
                        contentDescription = "Recent Projects",
                        onClick = onOpenProjects,
                        testTag = "home_notifications_button"
                    )
                    if (projects.isNotEmpty() || worlds.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(7.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ErrorRed)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Search bar + Upload Folder icon matching Screenshot 2 Left
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search worlds or upload...", color = TextMuted, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CharcoalCard,
                            unfocusedContainerColor = CharcoalCard,
                            focusedBorderColor = EmeraldPrimary,
                            unfocusedBorderColor = SubtleBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("home_search_input")
                    )
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showImportSheet = true }
                            .testTag("quick_import_folder_btn"),
                        shape = RoundedCornerShape(14.dp),
                        color = CharcoalCard,
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "Open World File", tint = TextPrimary)
                        }
                    }
                }

                // Filter Chips Row (All, Worlds, Uploads, Favorites, Quick Bolt) matching Screenshot 2 Left
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeFilterChip.entries.forEach { chip ->
                        val selected = activeChip == chip
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) Color.White else CharcoalCard,
                            border = BorderStroke(1.dp, if (selected) Color.White else SubtleBorder),
                            modifier = Modifier.clickable { activeChip = chip }
                        ) {
                            Text(
                                text = chip.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color(0xFF0A0F0D) else TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                showBetaDialog = true
                                viewModel.runBetaMinecraftScan()
                            },
                        shape = CircleShape,
                        color = Color(0xFF102838),
                        border = BorderStroke(1.dp, Color(0xFF2B6CB0))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Bolt, contentDescription = "Quick Scan", tint = Color(0xFF60A5FA), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Featured Large Hero Card matching Screenshot 2 Left ("My World" visual layout)
                val featuredProject = if (activeChip == HomeFilterChip.WORLDS) null else filteredProjects.firstOrNull()
                val featuredWorld = filteredWorlds.firstOrNull()
                HeroFeaturedCard(
                    world = featuredWorld,
                    project = featuredProject,
                    onClickPrimary = {
                        when {
                            featuredProject != null -> onReopenProject(featuredProject)
                            featuredWorld != null -> onOpenChunkSelector(featuredWorld)
                            else -> showImportSheet = true
                        }
                    }
                )

                // Additional Recent Projects / Imported Worlds strip when multiple exist
                if (activeChip != HomeFilterChip.UPLOADS && filteredProjects.size > 1) {
                    Text("Recent Projects", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(filteredProjects.drop(1).take(6), key = { it.id }) { proj ->
                            RecentProjectCard(proj = proj, onClick = { onReopenProject(proj) })
                        }
                    }
                } else if (filteredWorlds.size > 1) {
                    Text("Imported Worlds", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(filteredWorlds.drop(1).take(6), key = { it.id }) { w ->
                            ImportedWorldHighlightCard(world = w, onClick = { onOpenChunkSelector(w) })
                        }
                    }
                }

                // Quick Tools Grid matching reference screenshot (World Selector, Character Editor, Effects, Aspect Ratio)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Quick Tools",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "See All >",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFB8C2C8),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = { showMenuSheet = true })
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickToolTile(
                        label = "World\nSelector",
                        onClick = {
                            if (featuredWorld != null) onOpenChunkSelector(featuredWorld) else onOpenWorldLibrary()
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_tool_world_selector",
                        iconContent = { IsometricCubeGlyph(Modifier.size(26.dp)) }
                    )
                    QuickToolTile(
                        label = "Character\nEditor",
                        onClick = onOpenSkinEditor,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_tool_skins",
                        iconContent = {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = "Character Editor",
                                tint = Color(0xFFF2F6F8),
                                modifier = Modifier.size(27.dp)
                            )
                        }
                    )
                    QuickToolTile(
                        label = "Effects",
                        onClick = onOpenTemplates,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_tool_effects",
                        iconContent = {
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = "Effects",
                                tint = Color(0xFFF2F6F8),
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    )
                    QuickToolTile(
                        label = "Aspect\nRatio",
                        onClick = onOpenSettings,
                        modifier = Modifier.weight(1f),
                        testTag = "quick_tool_settings",
                        iconContent = { AspectCardGlyph(Modifier.size(26.dp)) }
                    )
                }

                Spacer(Modifier.height(6.dp))
            }

            // Bottom Navigation Bar matching Screenshot 2 Left (Home, Library, +, Templates, Profile)
            HomeBottomNavBar(
                selectedTab = HomeNavTab.HOME,
                onHome = {},
                onLibrary = onOpenWorldLibrary,
                onCreateNew = { showImportSheet = true },
                onTemplates = onOpenTemplates,
                onProfile = onOpenProfile
            )
        }

        // Loading / Error overlay during import
        if (importState !is ImportUiState.Idle) {
            ImportOverlayDialog(
                state = importState,
                onDismissError = { viewModel.resetImportState() },
                onPickAnother = {
                    viewModel.resetImportState()
                    filePicker.launch(arrayOf("*/*"))
                }
            )
        }
    }

    if (showImportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CharcoalCard,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Create New Thumbnail", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text(
                    "Import your actual Minecraft world to select chunks and build a 3D scene.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                // Option 1: Select World File
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("option_select_world_file"),
                    highlighted = true,
                    onClick = {
                        filePicker.launch(arrayOf("*/*"))
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldDark),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = EmeraldPrimary)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Select World File", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Browse Downloads, Documents & storage for .mcworld or world .zip archives",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = EmeraldPrimary)
                    }
                }

                // Option 2: Select From Minecraft (BETA)
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("option_select_from_minecraft_beta"),
                    onClick = {
                        showImportSheet = false
                        viewModel.runBetaMinecraftScan()
                        showBetaDialog = true
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CharcoalElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Science, contentDescription = null, tint = AmberWarning)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Select From Minecraft", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = AmberWarning.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        "BETA",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberWarning,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                "Experimental scan of accessible storage locations (Android 11+ Scoped Storage compliant)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
                    }
                }

                // Option 3: Generate Overworld From Seed
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("option_generate_from_seed"),
                    onClick = {
                        showImportSheet = false
                        showSeedDialog = true
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldDark),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = EmeraldPrimary)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Generate From Seed", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Create a Minecraft Overworld from any seed with streaming chunks",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = EmeraldPrimary)
                    }
                }
            }
        }
    }

    if (showSeedDialog) {
        SeedGeneratorDialog(
            onDismiss = { showSeedDialog = false },
            onGenerate = { worldName, seedInput, mode ->
                showSeedDialog = false
                viewModel.createWorldFromSeed(worldName, seedInput, mode, onWorldImported)
            }
        )
    }

    if (showBetaDialog) {
        val scan = betaScan
        AlertDialog(
            onDismissRequest = { showBetaDialog = false },
            containerColor = CharcoalCard,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Science, contentDescription = null, tint = AmberWarning)
                    Spacer(Modifier.width(8.dp))
                    Text("Minecraft World Scan (BETA)", color = TextPrimary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        scan?.explanation ?: "Scanning accessible device directories...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    if (scan != null && scan.accessibleWorlds.isNotEmpty()) {
                        scan.accessibleWorlds.forEach { ext ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    showBetaDialog = false
                                    viewModel.importExternalWorld(ext, onWorldImported)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Public, contentDescription = null, tint = EmeraldPrimary)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ext.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text("${ext.sizeBytes / 1024} KB", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                    }
                                    Text("Import", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                EmeraldGlowButton(
                    text = "Select .mcworld File",
                    onClick = {
                        showBetaDialog = false
                        filePicker.launch(arrayOf("*/*"))
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showBetaDialog = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    if (showMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMenuSheet = false },
            containerColor = CharcoalCard,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("MineFrame Editor", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                DrawerMenuItem(Icons.Default.Layers, "My Projects") { showMenuSheet = false; onOpenProjects() }
                DrawerMenuItem(Icons.Default.Folder, "World Library") { showMenuSheet = false; onOpenWorldLibrary() }
                DrawerMenuItem(Icons.Default.Person, "Character & Skin Library") { showMenuSheet = false; onOpenSkinEditor() }
                DrawerMenuItem(Icons.Default.GridView, "Templates") { showMenuSheet = false; onOpenTemplates() }
                DrawerMenuItem(Icons.Default.Settings, "Settings") { showMenuSheet = false; onOpenSettings() }
            }
        }
    }
}

@Composable
private fun DrawerMenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = EmeraldPrimary)
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
        }
    }
}

@Composable
private fun HeroFeaturedCard(
    world: ImportedWorld?,
    project: ThumbnailProject?,
    onClickPrimary: () -> Unit
) {
    val previewFile = project?.previewPath?.let { File(it) }?.takeIf { it.isFile }
        ?: world?.overviewPath?.let { File(it) }?.takeIf { it.isFile }
    val previewBmp = remember(previewFile?.absolutePath) {
        previewFile?.let { BitmapFactory.decodeFile(it.absolutePath) }
    }

    val title = project?.name ?: world?.name ?: "Import Your World"
    val subtitle = when {
        project != null -> "${project.worldName} • ${project.sceneObjects.size} models"
        world != null -> {
            val sizeMb = String.format(Locale.US, "%.1f MB", (world.totalBytes / (1024f * 1024f)).coerceAtLeast(0.1f))
            "${world.gameMode ?: world.format} • $sizeMb"
        }
        else -> "Tap + or Play to select .mcworld file"
    }
    val badgeText = when {
        project != null -> "${project.selectedChunks.size} Chunks"
        world != null -> "${world.chunkCount} Chunks"
        else -> "No World Loaded"
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(238.dp)
            .testTag("home_featured_hero_card"),
        highlighted = true,
        onClick = onClickPrimary,
        cornerRadius = 22.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (previewBmp != null) {
                Image(
                    bitmap = previewBmp.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.art_home_hero),
                    contentDescription = "Minecraft Thumbnail Studio Showcase",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xCC060A09)),
                            startY = 120f
                        )
                    )
            )

            // Top-right "N Chunks" pill
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xCC111816),
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ViewInAr, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(badgeText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }

            // Bottom-left Title & Metadata + Bottom-right Play Button
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD0DDD6),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClickPrimary),
                    shape = CircleShape,
                    color = Color(0xCC16201D),
                    border = BorderStroke(1.dp, Color(0x66FFFFFF))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Open",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickToolTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    iconContent: @Composable () -> Unit
) {
    val tileShape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .height(92.dp)
            .clip(tileShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xE81F252B), Color(0xEC161B20))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x2EFFFFFF), Color(0x12FFFFFF))
                ),
                shape = tileShape
            )
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            iconContent()
            Spacer(Modifier.height(7.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                lineHeight = 13.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                color = Color(0xFFE9EFF2),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IsometricCubeGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val rx = w * 0.41f
        val ry = h * 0.22f
        val topY = cy - h * 0.44f
        val midY = cy - h * 0.02f
        val botY = cy + h * 0.44f

        val topFace = Path().apply {
            moveTo(cx, topY)
            lineTo(cx + rx, topY + ry)
            lineTo(cx, midY)
            lineTo(cx - rx, topY + ry)
            close()
        }
        val leftFace = Path().apply {
            moveTo(cx - rx, topY + ry)
            lineTo(cx, midY)
            lineTo(cx, botY)
            lineTo(cx - rx, botY - ry)
            close()
        }
        val rightFace = Path().apply {
            moveTo(cx + rx, topY + ry)
            lineTo(cx + rx, botY - ry)
            lineTo(cx, botY)
            lineTo(cx, midY)
            close()
        }
        drawPath(topFace, color = Color(0xFFF4F8FA))
        drawPath(leftFace, color = Color(0xFFDDE5EA))
        drawPath(rightFace, color = Color(0xFFC5D0D8))
        val seamColor = Color(0xFF1A2026)
        val seamW = w * 0.07f
        drawLine(seamColor, Offset(cx - rx, topY + ry), Offset(cx, midY), strokeWidth = seamW, cap = StrokeCap.Round)
        drawLine(seamColor, Offset(cx + rx, topY + ry), Offset(cx, midY), strokeWidth = seamW, cap = StrokeCap.Round)
        drawLine(seamColor, Offset(cx, midY), Offset(cx, botY), strokeWidth = seamW, cap = StrokeCap.Round)
    }
}

@Composable
private fun AspectCardGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padX = w * 0.12f
        val padY = h * 0.18f
        val rw = w - padX * 2f
        val rh = h - padY * 2f
        val cut = Color(0xFF1A2026)
        // Main filled white card
        drawRoundRect(
            color = Color(0xFFF2F6F8),
            topLeft = Offset(padX, padY),
            size = Size(rw, rh),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )
        // Horizontal rule near top
        drawLine(
            color = cut,
            start = Offset(padX + w * 0.06f, padY + rh * 0.30f),
            end = Offset(padX + rw - w * 0.06f, padY + rh * 0.30f),
            strokeWidth = h * 0.075f,
            cap = StrokeCap.Round
        )
        // Small notch near bottom right matching screenshot glyph
        drawRoundRect(
            color = cut,
            topLeft = Offset(padX + rw * 0.62f, padY + rh * 0.66f),
            size = Size(rw * 0.16f, rh * 0.18f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
    }
}

private fun buildCurvedCradlePath(
    w: Float,
    h: Float,
    topOffset: Float,
    corner: Float,
    notchHalfW: Float,
    notchDepth: Float
): Path {
    val cx = w * 0.5f
    val r = corner.coerceAtMost(h * 0.45f)
    val leftEdge = (cx - notchHalfW).coerceAtLeast(r + 4f)
    val rightEdge = (cx + notchHalfW).coerceAtMost(w - r - 4f)
    return Path().apply {
        moveTo(r, topOffset)
        lineTo(leftEdge, topOffset)
        cubicTo(
            cx - notchHalfW * 0.48f, topOffset,
            cx - notchHalfW * 0.46f, topOffset + notchDepth,
            cx, topOffset + notchDepth
        )
        cubicTo(
            cx + notchHalfW * 0.46f, topOffset + notchDepth,
            cx + notchHalfW * 0.48f, topOffset,
            rightEdge, topOffset
        )
        lineTo(w - r, topOffset)
        arcTo(Rect(w - r * 2f, topOffset, w, topOffset + r * 2f), -90f, 90f, false)
        lineTo(w, h - r)
        arcTo(Rect(w - r * 2f, h - r * 2f, w, h), 0f, 90f, false)
        lineTo(r, h)
        arcTo(Rect(0f, h - r * 2f, r * 2f, h), 90f, 90f, false)
        lineTo(0f, topOffset + r)
        arcTo(Rect(0f, topOffset, r * 2f, topOffset + r * 2f), 180f, 90f, false)
        close()
    }
}

@Composable
fun HomeBottomNavBar(
    selectedTab: HomeNavTab,
    onHome: () -> Unit,
    onLibrary: () -> Unit,
    onCreateNew: () -> Unit,
    onTemplates: () -> Unit,
    onProfile: () -> Unit
) {
    val density = LocalDensity.current
    val cornerPx = with(density) { 30.dp.toPx() }
    val topOffsetPx = with(density) { 12.dp.toPx() }
    val notchHalfPx = with(density) { 54.dp.toPx() }
    val notchDepthPx = with(density) { 30.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 4.dp)
            .padding(bottom = 4.dp)
            .height(84.dp)
    ) {
        // Frosted curved cradle dock matching screenshot
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = buildCurvedCradlePath(
                w = size.width,
                h = size.height,
                topOffset = topOffsetPx,
                corner = cornerPx,
                notchHalfW = notchHalfPx,
                notchDepth = notchDepthPx
            )
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xEE222931), Color(0xF613171C)),
                    startY = topOffsetPx,
                    endY = size.height
                )
            )
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x2EFFFFFF), Color(0x18FFFFFF), Color(0x9935E56F), Color(0x16FFFFFF)),
                    start = Offset(0f, topOffsetPx),
                    end = Offset(size.width * 0.45f, size.height)
                ),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        // Tab items row aligned inside the cradle wings
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                icon = if (selectedTab == HomeNavTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                label = "Home",
                selected = selectedTab == HomeNavTab.HOME,
                onClick = onHome,
                modifier = Modifier.weight(1f)
            )
            BottomNavItem(
                icon = if (selectedTab == HomeNavTab.LIBRARY) Icons.Filled.SportsEsports else Icons.Outlined.SportsEsports,
                label = "Library",
                selected = selectedTab == HomeNavTab.LIBRARY,
                onClick = onLibrary,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(74.dp))
            BottomNavItem(
                icon = if (selectedTab == HomeNavTab.TEMPLATES) Icons.Filled.GridView else Icons.Outlined.GridView,
                label = "Templates",
                selected = selectedTab == HomeNavTab.TEMPLATES,
                onClick = onTemplates,
                modifier = Modifier.weight(1f)
            )
            BottomNavItem(
                icon = if (selectedTab == HomeNavTab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                label = "Profile",
                selected = selectedTab == HomeNavTab.PROFILE,
                onClick = onProfile,
                modifier = Modifier.weight(1f)
            )
        }

        // Center glowing white circle + button sitting in the cradle
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-2).dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(76.dp)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x55FFFFFF), Color(0x1EFFFFFF), Color.Transparent)
                    )
                )
            }
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(58.dp)
                    .shadow(16.dp, CircleShape, ambientColor = Color.White, spotColor = Color.White)
                    .clip(CircleShape)
                    .testTag("home_create_plus_button")
                    .clickable(onClick = onCreateNew),
                shape = CircleShape,
                color = Color.White
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Create New Thumbnail",
                        tint = Color(0xFF14181D),
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color.White else Color(0xFFAAB4BC),
            modifier = Modifier.size(23.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            color = if (selected) Color.White else Color(0xFFA2ACB4),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun RecentProjectCard(proj: ThumbnailProject, onClick: () -> Unit) {
    val bmp = remember(proj.previewPath) {
        proj.previewPath?.let { p -> if (File(p).isFile) BitmapFactory.decodeFile(p) else null }
    }
    GlassCard(
        modifier = Modifier
            .width(210.dp)
            .height(145.dp),
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = proj.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CharcoalElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ViewInAr, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(36.dp))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.65f)
            ) {
                Text(
                    "${proj.selectedChunks.size} Chunks",
                    fontSize = 10.sp,
                    color = EmeraldPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(proj.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(proj.worldName, style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 1)
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(EmeraldPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Open", tint = Color(0xFF04180B), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ImportedWorldHighlightCard(world: ImportedWorld, onClick: () -> Unit) {
    val bmp = remember(world.overviewPath) {
        world.overviewPath?.let { p -> if (File(p).isFile) BitmapFactory.decodeFile(p) else null }
    }
    GlassCard(
        modifier = Modifier
            .width(210.dp)
            .height(145.dp),
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = world.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Text(world.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${world.chunkCount} chunks • ${world.format}", style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
            }
        }
    }
}

@Composable
private fun ImportOverlayDialog(
    state: ImportUiState,
    onDismissError: () -> Unit,
    onPickAnother: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            highlighted = true
        ) {
            when (state) {
                is ImportUiState.Importing -> {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoxelGrassBlockEmblem()
                        Text(state.progress.stage, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        LinearProgressIndicator(
                            progress = { state.progress.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = EmeraldPrimary,
                            trackColor = CharcoalElevated
                        )
                        Text(
                            state.progress.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
                is ImportUiState.Error -> {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Import Failed", style = MaterialTheme.typography.titleLarge, color = ErrorRed)
                        Text(state.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismissError) {
                                Text("Close", color = TextSecondary)
                            }
                            Spacer(Modifier.width(8.dp))
                            EmeraldGlowButton(text = "Choose Another", onClick = onPickAnother)
                        }
                    }
                }
                ImportUiState.Idle -> {}
            }
        }
    }
}

@Composable
fun WorldLibraryScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onSelectWorld: (ImportedWorld) -> Unit
) {
    val worlds by viewModel.worlds.collectAsStateWithLifecycle()
    var showSeedDialog by remember { mutableStateOf(false) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importWorldFromUri(uri, onSelectWorld)
        }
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
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("World Library", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("${worlds.size} Minecraft worlds", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CharcoalCard,
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showSeedDialog = true }
                        .testTag("world_library_seed_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Public, contentDescription = "Seed World", tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Seed", style = MaterialTheme.typography.labelLarge, color = EmeraldPrimary)
                    }
                }
                Spacer(Modifier.width(8.dp))
                EmeraldGlowButton(
                    text = "Import",
                    icon = Icons.Default.Add,
                    onClick = { filePicker.launch(arrayOf("*/*")) }
                )
            }

            if (worlds.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    GlassCard(modifier = Modifier.padding(16.dp)) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(44.dp))
                            Text("No Worlds Yet", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text(
                                "Import a .mcworld file or generate an Overworld directly from any Minecraft seed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            EmeraldGlowButton(
                                text = "Select .mcworld File",
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CharcoalElevated,
                                border = BorderStroke(1.dp, EmeraldPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { showSeedDialog = true }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Generate From Seed", style = MaterialTheme.typography.labelLarge, color = EmeraldPrimary)
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(worlds, key = { it.id }) { world ->
                        val iconBmp = remember(world.iconPath) {
                            world.iconPath?.let { if (File(it).isFile) BitmapFactory.decodeFile(it) else null }
                        }
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onSelectWorld(world) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CharcoalElevated)
                                ) {
                                    if (iconBmp != null) {
                                        Image(
                                            bitmap = iconBmp.asImageBitmap(),
                                            contentDescription = world.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Default.Public, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.align(Alignment.Center))
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(world.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        buildString {
                                            append("${world.chunkCount} chunks")
                                            world.version?.let { append(" • v$it") }
                                            world.gameMode?.let { append(" • $it") }
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EmeraldPrimary
                                    )
                                    Text(
                                        "Span X[${world.minChunkX}..${world.maxChunkX}] Z[${world.minChunkZ}..${world.maxChunkZ}]",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                CircleIconButton(
                                    icon = Icons.Default.Delete,
                                    contentDescription = "Delete World",
                                    onClick = { viewModel.deleteWorld(world.id) },
                                    size = 40.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSeedDialog) {
        SeedGeneratorDialog(
            onDismiss = { showSeedDialog = false },
            onGenerate = { worldName, seedInput, mode ->
                showSeedDialog = false
                viewModel.createWorldFromSeed(worldName, seedInput, mode, onSelectWorld)
            }
        )
    }
}

@Composable
private fun SeedGeneratorDialog(
    onDismiss: () -> Unit,
    onGenerate: (worldName: String, seedInput: String, mode: com.example.world.SeedGenMode) -> Unit
) {
    var worldName by remember { mutableStateOf("Overworld Seed") }
    var seedInput by remember { mutableStateOf("11223344") }
    var selectedMode by remember { mutableStateOf(com.example.world.SeedGenMode.MCPE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalCard,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Public, contentDescription = null, tint = EmeraldPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Generate From Seed", color = TextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter any numeric or text seed to generate Minecraft biomes, mountains, rivers, cherry groves, and caves.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = worldName,
                    onValueChange = { worldName = it },
                    label = { Text("World Name", color = TextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("seed_world_name_input")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = seedInput,
                        onValueChange = { seedInput = it },
                        label = { Text("Seed", color = TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldPrimary,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f).testTag("seed_value_input")
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CharcoalElevated,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                seedInput = kotlin.random.Random.nextLong(100000L, 999999999L).toString()
                            }
                            .testTag("seed_random_button")
                    ) {
                        Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Random Seed", tint = EmeraldPrimary)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.example.world.SeedGenMode.entries.forEach { mode ->
                        val active = selectedMode == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) EmeraldPrimary.copy(alpha = 0.20f) else CharcoalElevated,
                            border = BorderStroke(1.dp, if (active) EmeraldPrimary else GlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedMode = mode }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) EmeraldPrimary else TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            EmeraldGlowButton(
                text = "Generate",
                onClick = { onGenerate(worldName, seedInput, selectedMode) },
                testTag = "seed_generate_confirm_button"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun ProjectsScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onReopenProject: (ThumbnailProject) -> Unit
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var filterFavorites by remember { mutableStateOf(false) }
    var renamingProject by remember { mutableStateOf<ThumbnailProject?>(null) }
    var renameText by remember { mutableStateOf("") }

    val displayed = projects.filter { !filterFavorites || it.isFavorite }
    val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("My Projects", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("${projects.size} saved local thumbnail projects", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (filterFavorites) EmeraldDark else CharcoalCard,
                    border = BorderStroke(1.dp, if (filterFavorites) EmeraldPrimary else SubtleBorder),
                    modifier = Modifier.clickable { filterFavorites = !filterFavorites }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = if (filterFavorites) EmeraldPrimary else TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Favorites", style = MaterialTheme.typography.labelLarge, color = if (filterFavorites) EmeraldPrimary else TextSecondary)
                    }
                }
            }

            if (displayed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No saved projects yet.", style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(displayed, key = { it.id }) { proj ->
                        val bmp = remember(proj.previewPath) {
                            proj.previewPath?.let { if (File(it).isFile) BitmapFactory.decodeFile(it) else null }
                        }
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onReopenProject(proj) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(92.dp, 54.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(CharcoalElevated)
                                    ) {
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = proj.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(Icons.Default.ViewInAr, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.align(Alignment.Center))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            "${proj.worldName} • ${proj.selectedChunks.size} chunks • ${proj.sceneObjects.size} objects",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = EmeraldPrimary
                                        )
                                        Text(
                                            "Updated ${dateFormat.format(Date(proj.updatedAt))}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SmallActionChip(
                                        icon = if (proj.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        label = "Fav",
                                        active = proj.isFavorite,
                                        onClick = { viewModel.toggleProjectFavorite(proj.id) }
                                    )
                                    SmallActionChip(
                                        icon = Icons.Default.DriveFileRenameOutline,
                                        label = "Rename",
                                        onClick = { renamingProject = proj; renameText = proj.name }
                                    )
                                    SmallActionChip(
                                        icon = Icons.Default.ContentCopy,
                                        label = "Duplicate",
                                        onClick = { viewModel.duplicateProject(proj.id) }
                                    )
                                    SmallActionChip(
                                        icon = Icons.Default.Delete,
                                        label = "Delete",
                                        onClick = { viewModel.deleteProject(proj.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingProject?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingProject = null },
            containerColor = CharcoalCard,
            title = { Text("Rename Project", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                EmeraldGlowButton(
                    text = "Save",
                    onClick = {
                        viewModel.renameProject(target.id, renameText)
                        renamingProject = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { renamingProject = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SmallActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (active) EmeraldDark else CharcoalElevated,
        border = BorderStroke(1.dp, if (active) EmeraldPrimary else GlassBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = if (active) EmeraldPrimary else TextSecondary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 11.sp, color = if (active) EmeraldPrimary else TextSecondary)
        }
    }
}

@Composable
fun TemplatesScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onUseTemplateWithWorld: (ThumbnailTemplate) -> Unit
) {
    val worlds by viewModel.worlds.collectAsStateWithLifecycle()
    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Templates", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("Lighting, camera angle, and title presets", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(viewModel.templates, key = { it.id }) { tpl ->
                    val tplRes = when (tpl.id) {
                        "cinematic_survival" -> R.drawable.tpl_thumb_1
                        "sunset_build" -> R.drawable.tpl_thumb_2
                        "night_horror" -> R.drawable.tpl_thumb_4
                        "studio_showcase" -> R.drawable.tpl_thumb_3
                        else -> R.drawable.art_world_cabin
                    }
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onUseTemplateWithWorld(tpl) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = tplRes),
                                contentDescription = tpl.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, Color(tpl.accentArgb), RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(tpl.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                Text(
                                    "Lighting: ${tpl.lighting.label} • \"${tpl.sampleHeadline}\"",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldPrimary
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val textureBusy by viewModel.texturePackBusy.collectAsStateWithLifecycle()
    var driveUrlInput by remember { mutableStateOf("") }

    val textureZipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importTexturePackUri(uri)
        }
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
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Text("Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // App Font Selector (Minecraft Pixel default, Studio Sans, Tech Mono)
                GlassCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("App Font", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Switch between Minecraft Pixel typography and clean Studio fonts.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "minecraft_pixel" to "Minecraft Pixel",
                                "studio_sans" to "Studio Sans",
                                "tech_mono" to "Tech Mono"
                            ).forEach { (key, label) ->
                                val selected = prefs.fontStyle == key
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) EmeraldDark else CharcoalElevated,
                                    border = BorderStroke(1.dp, if (selected) EmeraldPrimary else SubtleBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clickable { viewModel.updatePreferences(fontStyle = key) }
                                        .testTag("font_option_$key")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) EmeraldPrimary else TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Minecraft Texture Pack Importer (.zip / .mcpack / Google Drive Link)
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Minecraft Texture Pack", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = prefs.texturePackName?.let { "Active: $it" } ?: "Active: Default Minecraft Pack",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldPrimary
                                )
                            }
                            if (prefs.texturePackName != null) {
                                TextButton(onClick = { viewModel.resetTexturePack() }) {
                                    Text("Reset", color = ErrorRed)
                                }
                            }
                        }

                        EmeraldGlowButton(
                            text = "Import Texture .zip / .mcpack",
                            icon = Icons.Default.CloudUpload,
                            enabled = !textureBusy,
                            onClick = { textureZipPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "import_texture_zip_button"
                        )

                        OutlinedTextField(
                            value = driveUrlInput,
                            onValueChange = { driveUrlInput = it },
                            placeholder = {
                                Text(
                                    "Paste Google Drive or direct .zip URL...",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("texture_drive_url_input")
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (driveUrlInput.isNotBlank() && !textureBusy) EmeraldDark else CharcoalElevated,
                            border = BorderStroke(1.dp, if (driveUrlInput.isNotBlank()) EmeraldPrimary else SubtleBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable(enabled = driveUrlInput.isNotBlank() && !textureBusy) {
                                    viewModel.importTexturePackUrl(driveUrlInput)
                                }
                                .testTag("download_texture_url_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (textureBusy) "Downloading & Extracting Textures..." else "Download & Apply from Link",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (driveUrlInput.isNotBlank()) EmeraldPrimary else TextSecondary
                                )
                            }
                        }

                        if (textureBusy) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = EmeraldPrimary,
                                trackColor = CharcoalElevated
                            )
                        }
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Export Resolution Default", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("1280x720", "1920x1080").forEach { res ->
                                val selected = prefs.defaultResolution == res
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) EmeraldDark else CharcoalElevated,
                                    border = BorderStroke(1.dp, if (selected) EmeraldPrimary else SubtleBorder),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { viewModel.updatePreferences(defaultResolution = res) }
                                ) {
                                    Text(
                                        res,
                                        color = if (selected) EmeraldPrimary else TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                SettingToggleRow(
                    title = "Snap Objects to Block Grid",
                    subtitle = "Aligns moved objects to 0.5-block increments",
                    checked = prefs.snapToGrid,
                    onCheckedChange = { viewModel.updatePreferences(snapToGrid = it) }
                )
                SettingToggleRow(
                    title = "Show 3D Viewport Grid by Default",
                    subtitle = "Displays world grid floor in the 3D Editor",
                    checked = prefs.showGridByDefault,
                    onCheckedChange = { viewModel.updatePreferences(showGridByDefault = it) }
                )
                SettingToggleRow(
                    title = "Autosave Projects",
                    subtitle = "Automatically saves scene edits locally",
                    checked = prefs.autosaveEnabled,
                    onCheckedChange = { viewModel.updatePreferences(autosaveEnabled = it) }
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF04180B),
                    checkedTrackColor = EmeraldPrimary
                )
            )
        }
    }
}

@Composable
fun ProfileScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onOpenHome: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenSkinEditor: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val worlds by viewModel.worlds.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val skins by viewModel.skins.collectAsStateWithLifecycle()

    ObsidianStudioBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Text("Creator Profile", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoxelGrassBlockEmblem(modifier = Modifier.size(56.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("MineFrame Editor", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text(
                                "${worlds.size} Worlds • ${projects.size} Projects • ${skins.size} Skins",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldPrimary
                            )
                        }
                    }
                }

                DrawerMenuItem(Icons.Default.Layers, "My Saved Projects (${projects.size})") { onOpenProjects() }
                DrawerMenuItem(Icons.Default.Folder, "Imported Worlds (${worlds.size})") { onOpenLibrary() }
                DrawerMenuItem(Icons.Default.Person, "Skin Studio (${skins.size} Skins)") { onOpenSkinEditor() }
                DrawerMenuItem(Icons.Default.Settings, "Export & Grid Settings") { onOpenSettings() }
            }

            HomeBottomNavBar(
                selectedTab = HomeNavTab.PROFILE,
                onHome = onOpenHome,
                onLibrary = onOpenLibrary,
                onCreateNew = onOpenLibrary,
                onTemplates = onOpenTemplates,
                onProfile = {}
            )
        }
    }
}
