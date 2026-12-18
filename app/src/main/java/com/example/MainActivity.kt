package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.ThumbnailTemplate
import com.example.ui.StudioViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.ObsidianStudioBackground
import com.example.ui.components.VoxelGrassBlockEmblem
import com.example.ui.screens.AddModelScreen
import com.example.ui.screens.ChunkSelectorScreen
import com.example.ui.screens.CreateThumbnailSetupScreen
import com.example.ui.screens.Editor3DScreen
import com.example.ui.screens.ExportPreviewScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkinEditorScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.WorldEditorScreen
import com.example.ui.screens.WorldLibraryScreen
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ThumbnailMakerTheme

object Routes {
    const val HOME = "home"
    const val WORLD_LIBRARY = "world_library"
    const val PROJECTS = "projects"
    const val TEMPLATES = "templates"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val CHUNK_SELECTOR = "chunk_selector"
    const val CREATE_SETUP = "create_setup"
    const val LOADING_3D = "loading_3d"
    const val EDITOR_3D = "editor_3d"
    const val ADD_MODEL = "add_model"
    const val WORLD_EDITOR = "world_editor"
    const val SKIN_EDITOR = "skin_editor"
    const val EXPORT_PREVIEW = "export_preview"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: StudioViewModel = viewModel()
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            ThumbnailMakerTheme(fontChoice = prefs.fontStyle) {
                val navController = rememberNavController()
                val backEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backEntry?.destination?.route ?: Routes.HOME

                val snackbarHostState = remember { SnackbarHostState() }
                val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
                val selectedWorld by vm.selectedWorldForChunks.collectAsStateWithLifecycle()
                val loading3D by vm.loading3D.collectAsStateWithLifecycle()

                var pendingTemplate by remember { mutableStateOf<ThumbnailTemplate?>(null) }

                // Enforce landscape for 3D scene screens, allow both portrait & landscape in Skin Editor, portrait for Home/Library
                LaunchedEffect(currentRoute) {
                    requestedOrientation = when (currentRoute) {
                        Routes.LOADING_3D,
                        Routes.EDITOR_3D,
                        Routes.ADD_MODEL,
                        Routes.WORLD_EDITOR,
                        Routes.EXPORT_PREVIEW -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        Routes.SKIN_EDITOR -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    }
                }

                LaunchedEffect(toastMessage) {
                    val msg = toastMessage
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        vm.clearToast()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        enterTransition = {
                            slideInHorizontally(initialOffsetX = { it / 6 }, animationSpec = tween(240)) +
                                fadeIn(animationSpec = tween(220))
                        },
                        exitTransition = {
                            slideOutHorizontally(targetOffsetX = { -it / 8 }, animationSpec = tween(220)) +
                                fadeOut(animationSpec = tween(180))
                        },
                        popEnterTransition = {
                            slideInHorizontally(initialOffsetX = { -it / 6 }, animationSpec = tween(240)) +
                                fadeIn(animationSpec = tween(220))
                        },
                        popExitTransition = {
                            slideOutHorizontally(targetOffsetX = { it / 6 }, animationSpec = tween(220)) +
                                fadeOut(animationSpec = tween(180))
                        }
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                viewModel = vm,
                                onOpenWorldLibrary = { navController.navigate(Routes.WORLD_LIBRARY) },
                                onOpenProjects = { navController.navigate(Routes.PROJECTS) },
                                onOpenSkinEditor = { navController.navigate(Routes.SKIN_EDITOR) },
                                onOpenTemplates = { navController.navigate(Routes.TEMPLATES) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onOpenProfile = { navController.navigate(Routes.PROFILE) },
                                onWorldImported = { world ->
                                    vm.openWorldForChunkSelection(world)
                                    navController.navigate(Routes.CHUNK_SELECTOR)
                                },
                                onOpenChunkSelector = { world ->
                                    vm.openWorldForChunkSelection(world)
                                    navController.navigate(Routes.CHUNK_SELECTOR)
                                },
                                onReopenProject = { proj ->
                                    navController.navigate(Routes.LOADING_3D)
                                    vm.reopenProject(
                                        project = proj,
                                        onReady = {
                                            navController.navigate(Routes.EDITOR_3D) {
                                                popUpTo(Routes.LOADING_3D) { inclusive = true }
                                            }
                                        },
                                        onMissingWorld = {
                                            navController.popBackStack()
                                            vm.showToast("Original world for this project was deleted.")
                                        }
                                    )
                                }
                            )
                        }

                        composable(Routes.WORLD_LIBRARY) {
                            WorldLibraryScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() },
                                onSelectWorld = { world ->
                                    vm.openWorldForChunkSelection(world)
                                    navController.navigate(Routes.CHUNK_SELECTOR)
                                }
                            )
                        }

                        composable(Routes.PROJECTS) {
                            ProjectsScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() },
                                onReopenProject = { proj ->
                                    navController.navigate(Routes.LOADING_3D)
                                    vm.reopenProject(
                                        project = proj,
                                        onReady = {
                                            navController.navigate(Routes.EDITOR_3D) {
                                                popUpTo(Routes.LOADING_3D) { inclusive = true }
                                            }
                                        },
                                        onMissingWorld = {
                                            navController.popBackStack()
                                            vm.showToast("Imported world missing from storage.")
                                        }
                                    )
                                }
                            )
                        }

                        composable(Routes.TEMPLATES) {
                            TemplatesScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() },
                                onUseTemplateWithWorld = { tpl ->
                                    pendingTemplate = tpl
                                    navController.navigate(Routes.WORLD_LIBRARY)
                                    vm.showToast("Select a world to apply '${tpl.name}' template.")
                                }
                            )
                        }

                        composable(Routes.PROFILE) {
                            ProfileScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() },
                                onOpenHome = {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(Routes.HOME) { inclusive = true }
                                    }
                                },
                                onOpenLibrary = { navController.navigate(Routes.WORLD_LIBRARY) },
                                onOpenTemplates = { navController.navigate(Routes.TEMPLATES) },
                                onOpenProjects = { navController.navigate(Routes.PROJECTS) },
                                onOpenSkinEditor = { navController.navigate(Routes.SKIN_EDITOR) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.CHUNK_SELECTOR) {
                            val w = selectedWorld
                            if (w != null) {
                                ChunkSelectorScreen(
                                    viewModel = vm,
                                    world = w,
                                    onBack = { navController.popBackStack() },
                                    onOpenSetup = { navController.navigate(Routes.CREATE_SETUP) },
                                    onLoadInto3D = { chunks ->
                                        navController.navigate(Routes.LOADING_3D)
                                        vm.loadSelectedChunksInto3D(
                                            world = w,
                                            chunksToLoad = chunks,
                                            template = pendingTemplate
                                        ) {
                                            pendingTemplate = null
                                            navController.navigate(Routes.EDITOR_3D) {
                                                popUpTo(Routes.LOADING_3D) { inclusive = true }
                                            }
                                        }
                                    }
                                )
                            } else {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            }
                        }

                        composable(Routes.CREATE_SETUP) {
                            val w = selectedWorld
                            if (w != null) {
                                CreateThumbnailSetupScreen(
                                    viewModel = vm,
                                    world = w,
                                    onBack = { navController.popBackStack() },
                                    onOpenSkinEditor = { navController.navigate(Routes.SKIN_EDITOR) },
                                    onOpenTemplates = { navController.navigate(Routes.TEMPLATES) },
                                    onLoadInto3D = { chunks, skinId, tpl ->
                                        navController.navigate(Routes.LOADING_3D)
                                        vm.loadSelectedChunksInto3D(
                                            world = w,
                                            chunksToLoad = chunks,
                                            initialCharacterSkinId = skinId,
                                            template = tpl ?: pendingTemplate
                                        ) {
                                            pendingTemplate = null
                                            navController.navigate(Routes.EDITOR_3D) {
                                                popUpTo(Routes.LOADING_3D) { inclusive = true }
                                            }
                                        }
                                    }
                                )
                            } else {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            }
                        }

                        composable(Routes.LOADING_3D) {
                            Loading3DScreen(stage = loading3D.stage, progress = loading3D.progress)
                        }

                        composable(Routes.EDITOR_3D) {
                            Editor3DScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() },
                                onOpenAddModel = { navController.navigate(Routes.ADD_MODEL) },
                                onOpenWorldEditor = { navController.navigate(Routes.WORLD_EDITOR) },
                                onOpenSkinEditor = { navController.navigate(Routes.SKIN_EDITOR) },
                                onOpenExport = { navController.navigate(Routes.EXPORT_PREVIEW) }
                            )
                        }

                        composable(Routes.ADD_MODEL) {
                            AddModelScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() },
                                onInserted = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.WORLD_EDITOR) {
                            WorldEditorScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.SKIN_EDITOR) {
                            SkinEditorScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.EXPORT_PREVIEW) {
                            ExportPreviewScreen(
                                viewModel = vm,
                                onBackToEditor = { navController.popBackStack() }
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Loading3DScreen(stage: String, progress: Float) {
    ObsidianStudioBackground {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlassCard(modifier = Modifier.fillMaxWidth(0.55f), highlighted = true) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    VoxelGrassBlockEmblem()
                    Text("Loading 3D Scene", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = EmeraldPrimary,
                        trackColor = CharcoalElevated
                    )
                    Text(stage, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        }
    }
}
