package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.StudioRepository
import com.example.export.ExportResult
import com.example.export.ThumbnailExporter
import com.example.model.BlockEdit
import com.example.model.BlockRegistry
import com.example.model.CameraSettings
import com.example.model.ChunkCoord
import com.example.model.ChunkData
import com.example.model.ExportFormat
import com.example.model.ExportSettings
import com.example.model.GraphicOverlayItem
import com.example.model.ImportProgress
import com.example.model.ImportedWorld
import com.example.model.ItemType
import com.example.model.LightingPreset
import com.example.model.LightingSettings
import com.example.model.BodyPart
import com.example.model.MobType
import com.example.model.PartTransform
import com.example.model.PoseJoints
import com.example.model.PosePreset
import com.example.model.PropType
import com.example.model.SceneObject
import com.example.model.SceneObjectType
import com.example.model.SkinAsset
import com.example.model.TextOverlayItem
import com.example.model.ThumbnailProject
import com.example.model.ThumbnailTemplate
import com.example.model.Transform3D
import com.example.model.TransformTool
import com.example.model.WeatherMode
import com.example.model.WorldEditAction
import com.example.model.WorldEditTool
import com.example.render3d.Math3D
import com.example.render3d.MinecraftGLRenderer
import com.example.render3d.RenderSceneSnapshot
import com.example.render3d.Vec3
import com.example.render3d.VoxelMeshBuilder
import com.example.render3d.VoxelMeshData
import com.example.textures.BlockTextureAtlas
import com.example.textures.SkinManager
import com.example.textures.TexturePackManager
import com.example.world.DiscoveredExternalWorld
import com.example.world.MinecraftDirectoryScanner
import com.example.world.MinecraftScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

sealed class ImportUiState {
    data object Idle : ImportUiState()
    data class Importing(val progress: ImportProgress) : ImportUiState()
    data class Error(val message: String) : ImportUiState()
}

data class Loading3DState(
    val isLoading: Boolean = false,
    val stage: String = "Loading terrain",
    val progress: Float = 0f
)

data class EditorState(
    val activeWorld: ImportedWorld? = null,
    val activeProject: ThumbnailProject? = null,
    val loadedChunks: Map<ChunkCoord, ChunkData> = emptyMap(),
    val meshData: VoxelMeshData? = null,
    val selectedObjectId: String? = null,
    val selectedBodyPart: BodyPart = BodyPart.ALL,
    val transformTool: TransformTool = TransformTool.SELECT,
    val snapToGrid: Boolean = true,
    val showGrid: Boolean = true,
    val isFullscreen: Boolean = false,
    val isStreamingChunks: Boolean = false,
    // World Editor state
    val worldEditTool: WorldEditTool = WorldEditTool.SELECT,
    val worldEditSize: Int = 1, // 1=1x1, 2=2x2, 3=3x3
    val worldEditBlockId: Short = BlockRegistry.GRASS_BLOCK,
    val worldEditReplaceTargetId: Short = BlockRegistry.DIRT,
    val worldEditHollow: Boolean = false,
    val selectedVoxelAnchor: Triple<Int, Int, Int>? = null,
    val copiedRegion: List<Pair<Triple<Int, Int, Int>, Short>> = emptyList(),
    val undoStack: List<WorldEditAction> = emptyList(),
    val redoStack: List<WorldEditAction> = emptyList(),
    // Character pose & animation
    val customSavedPoses: Map<String, PoseJoints> = emptyMap()
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = StudioRepository.get(application)

    val worlds: StateFlow<List<ImportedWorld>> = repo.worlds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<ThumbnailProject>> = repo.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val skins: StateFlow<List<SkinAsset>> = repo.skins
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<AppPreferences> = repo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val templates: List<ThumbnailTemplate> = repo.templates

    private val _importState = MutableStateFlow<ImportUiState>(ImportUiState.Idle)
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    private val _betaScanResult = MutableStateFlow<MinecraftScanResult?>(null)
    val betaScanResult: StateFlow<MinecraftScanResult?> = _betaScanResult.asStateFlow()

    private val _selectedWorldForChunks = MutableStateFlow<ImportedWorld?>(null)
    val selectedWorldForChunks: StateFlow<ImportedWorld?> = _selectedWorldForChunks.asStateFlow()

    private val _selectedChunks = MutableStateFlow<List<ChunkCoord>>(emptyList())
    val selectedChunks: StateFlow<List<ChunkCoord>> = _selectedChunks.asStateFlow()

    private val _loading3D = MutableStateFlow(Loading3DState())
    val loading3D: StateFlow<Loading3DState> = _loading3D.asStateFlow()

    private val _editor = MutableStateFlow(EditorState())
    val editor: StateFlow<EditorState> = _editor.asStateFlow()

    private val _exportBusy = MutableStateFlow(false)
    val exportBusy: StateFlow<Boolean> = _exportBusy.asStateFlow()

    private val _lastExport = MutableStateFlow<ExportResult?>(null)
    val lastExport: StateFlow<ExportResult?> = _lastExport.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _texturePackBusy = MutableStateFlow(false)
    val texturePackBusy: StateFlow<Boolean> = _texturePackBusy.asStateFlow()

    private var animationJob: Job? = null
    private var autosaveJob: Job? = null
    private var chunkStreamJob: Job? = null
    private var lastStreamAnchor: Triple<Int, Int, Float>? = null

    init {
        viewModelScope.launch {
            BlockTextureAtlas.init(getApplication())
            repo.initializeBuiltInSkins()
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun resetImportState() {
        _importState.value = ImportUiState.Idle
    }

    fun importWorldFromUri(uri: Uri, onImported: (ImportedWorld) -> Unit) {
        viewModelScope.launch {
            _importState.value = ImportUiState.Importing(ImportProgress("Starting", 0.02f, "Reading world file..."))
            try {
                val world = repo.importWorldUri(uri) { prog ->
                    _importState.value = ImportUiState.Importing(prog)
                }
                _importState.value = ImportUiState.Idle
                openWorldForChunkSelection(world)
                onImported(world)
            } catch (e: Exception) {
                _importState.value = ImportUiState.Error(
                    e.message ?: "Unsupported or corrupted Minecraft world file."
                )
            }
        }
    }

    fun importExternalWorld(external: DiscoveredExternalWorld, onImported: (ImportedWorld) -> Unit) {
        viewModelScope.launch {
            _importState.value = ImportUiState.Importing(ImportProgress("Scanning", 0.05f, "Opening ${external.name}..."))
            try {
                val file = File(external.path)
                val world = if (external.isArchive) {
                    repo.importWorldUri(Uri.fromFile(file)) { prog ->
                        _importState.value = ImportUiState.Importing(prog)
                    }
                } else {
                    repo.importWorldDirectory(file) { prog ->
                        _importState.value = ImportUiState.Importing(prog)
                    }
                }
                _importState.value = ImportUiState.Idle
                openWorldForChunkSelection(world)
                onImported(world)
            } catch (e: Exception) {
                _importState.value = ImportUiState.Error(
                    e.message ?: "Could not read world from storage."
                )
            }
        }
    }

    fun runBetaMinecraftScan() {
        viewModelScope.launch(Dispatchers.IO) {
            _betaScanResult.value = MinecraftDirectoryScanner.scanAccessibleLocations()
        }
    }

    fun createWorldFromSeed(
        rawName: String,
        rawSeed: String,
        mode: com.example.world.SeedGenMode = com.example.world.SeedGenMode.MCPE,
        onCreated: (ImportedWorld) -> Unit
    ) {
        viewModelScope.launch {
            _importState.value = ImportUiState.Importing(ImportProgress("Generating Seed World", 0.05f, "Initializing ${mode.label} seed..."))
            try {
                val world = repo.createWorldFromSeed(rawName, rawSeed, mode) { prog ->
                    _importState.value = ImportUiState.Importing(prog)
                }
                _importState.value = ImportUiState.Idle
                openWorldForChunkSelection(world)
                onCreated(world)
            } catch (e: Exception) {
                _importState.value = ImportUiState.Error(e.message ?: "Failed to generate seed world.")
            }
        }
    }

    fun openWorldForChunkSelection(world: ImportedWorld) {
        _selectedWorldForChunks.value = world
        _selectedChunks.value = emptyList()
    }

    fun toggleChunkSelection(coord: ChunkCoord) {
        val current = _selectedChunks.value.toMutableList()
        if (current.contains(coord)) {
            current.remove(coord)
            _selectedChunks.value = current
        } else {
            if (current.size >= 5) {
                _toastMessage.value = "You can select a maximum of 5 chunks."
                return
            }
            current.add(coord)
            _selectedChunks.value = current
        }
    }

    fun clearSelectedChunks() {
        _selectedChunks.value = emptyList()
    }

    fun selectVisibleChunksWithinLimit(visibleCoords: List<ChunkCoord>) {
        val current = _selectedChunks.value.toMutableList()
        val limit = 5
        for (c in visibleCoords) {
            if (current.size >= limit) break
            if (!current.contains(c)) current.add(c)
        }
        _selectedChunks.value = current
        if (visibleCoords.size > limit) {
            _toastMessage.value = "Selected $limit visible chunks (nearby chunks also stream in 3D)."
        }
    }

    fun deleteWorld(worldId: String) {
        viewModelScope.launch {
            repo.deleteWorld(worldId)
            _toastMessage.value = "World removed from library."
        }
    }

    fun loadSelectedChunksInto3D(
        world: ImportedWorld,
        chunksToLoad: List<ChunkCoord>,
        initialCharacterSkinId: String = "steve",
        template: ThumbnailTemplate? = null,
        onReady: () -> Unit
    ) {
        if (chunksToLoad.isEmpty()) {
            _toastMessage.value = "Select at least 1 chunk to load into 3D."
            return
        }
        viewModelScope.launch {
            chunkStreamJob?.cancel()
            val anchorChunks = chunksToLoad.distinct().take(25)
            _loading3D.value = Loading3DState(true, "Loading initial terrain...", 0.12f)
            val loaded = repo.loadChunksForWorld(world, anchorChunks) { frac, detail ->
                _loading3D.value = Loading3DState(true, "Processing blocks ($detail)", 0.15f + frac * 0.4f)
            }

            _loading3D.value = Loading3DState(true, "Building 3D terrain mesh...", 0.62f)
            val mesh = withContext(Dispatchers.Default) {
                VoxelMeshBuilder.buildWorldMesh(loaded, emptyMap())
            }

            _loading3D.value = Loading3DState(true, "Loading textures & lighting...", 0.80f)
            val surfaceY = estimateCenterSurfaceY(loaded, mesh.worldOrigin)
            val lighting = template?.let { LightingSettings.fromPreset(it.lighting) } ?: LightingSettings()
            val cam = CameraSettings(
                targetX = 0f,
                targetY = surfaceY + 2f,
                targetZ = 0f,
                yaw = template?.cameraYaw ?: 42f,
                pitch = template?.cameraPitch ?: 28f,
                distance = 34f
            )

            val starterCharacter = SceneObject(
                id = UUID.randomUUID().toString(),
                name = "Player (${initialCharacterSkinId})",
                type = SceneObjectType.CHARACTER,
                subType = initialCharacterSkinId,
                skinId = initialCharacterSkinId,
                slimModel = initialCharacterSkinId == "alex",
                transform = Transform3D(posX = 0f, posY = surfaceY, posZ = 0f),
                posePreset = PosePreset.IDLE,
                showOuterLayer = true
            )

            val starterTexts = if (template != null) {
                listOf(
                    TextOverlayItem(
                        id = UUID.randomUUID().toString(),
                        text = template.sampleHeadline,
                        colorArgb = 0xFFFFFFFF.toInt(),
                        outlineArgb = 0xFF0A0D0C.toInt()
                    )
                )
            } else emptyList()

            val prefs = preferences.value
            val (w, h) = parseRes(prefs.defaultResolution)
            val newProject = ThumbnailProject(
                id = UUID.randomUUID().toString(),
                name = "${world.name} Thumbnail",
                worldId = world.id,
                worldName = world.name,
                selectedChunks = anchorChunks,
                sceneObjects = listOf(starterCharacter),
                lighting = lighting,
                camera = cam,
                textOverlays = starterTexts,
                exportSettings = ExportSettings(width = w, height = h, format = ExportFormat.PNG),
                templateName = template?.name,
                worldOriginX = mesh.worldOrigin.x,
                worldOriginY = mesh.worldOrigin.y,
                worldOriginZ = mesh.worldOrigin.z
            )

            _loading3D.value = Loading3DState(true, "Finalizing 3D scene...", 0.94f)
            repo.saveProject(newProject)
            lastStreamAnchor = null
            _editor.value = EditorState(
                activeWorld = world,
                activeProject = newProject,
                loadedChunks = loaded,
                meshData = mesh,
                selectedObjectId = starterCharacter.id,
                selectedBodyPart = BodyPart.ALL,
                snapToGrid = prefs.snapToGrid,
                showGrid = prefs.showGridByDefault
            )
            delay(150)
            _loading3D.value = Loading3DState(false, "Ready", 1f)
            onReady()
            // Stream additional front-of-camera chunks progressively in the background
            scheduleCameraChunkStreaming(immediate = true)
        }
    }

    fun reopenProject(project: ThumbnailProject, onReady: () -> Unit, onMissingWorld: () -> Unit) {
        viewModelScope.launch {
            chunkStreamJob?.cancel()
            val world = repo.getWorld(project.worldId)
            if (world == null) {
                onMissingWorld()
                return@launch
            }
            _loading3D.value = Loading3DState(true, "Restoring world chunks...", 0.25f)
            val loaded = repo.loadChunksForWorld(world, project.selectedChunks) { frac, _ ->
                _loading3D.value = Loading3DState(true, "Generating meshes...", 0.25f + frac * 0.5f)
            }
            val fixedOrigin = if (project.worldOriginX != null && project.worldOriginY != null && project.worldOriginZ != null) {
                Vec3(project.worldOriginX, project.worldOriginY, project.worldOriginZ)
            } else null
            val mesh = withContext(Dispatchers.Default) {
                VoxelMeshBuilder.buildWorldMesh(loaded, project.blockOverrides, fixedOrigin)
            }
            val lockedProject = if (fixedOrigin == null) {
                project.copy(
                    worldOriginX = mesh.worldOrigin.x,
                    worldOriginY = mesh.worldOrigin.y,
                    worldOriginZ = mesh.worldOrigin.z
                ).also { repo.saveProject(it) }
            } else project
            lastStreamAnchor = null
            _editor.value = EditorState(
                activeWorld = world,
                activeProject = lockedProject,
                loadedChunks = loaded,
                meshData = mesh,
                selectedObjectId = lockedProject.sceneObjects.firstOrNull()?.id,
                selectedBodyPart = BodyPart.ALL,
                snapToGrid = preferences.value.snapToGrid,
                showGrid = preferences.value.showGridByDefault
            )
            _loading3D.value = Loading3DState(false, "Ready", 1f)
            onReady()
            scheduleCameraChunkStreaming(immediate = true)
        }
    }

    private fun scheduleCameraChunkStreaming(immediate: Boolean = false) {
        val state = _editor.value
        val world = state.activeWorld ?: return
        val project = state.activeProject ?: return
        val origin = state.meshData?.worldOrigin ?: return

        val cam = project.camera
        val targetCx = floor((origin.x + cam.targetX).toDouble() / 16.0).toInt()
        val targetCz = floor((origin.z + cam.targetZ).toDouble() / 16.0).toInt()
        val prev = lastStreamAnchor
        if (!immediate && prev != null) {
            val yawDiff = abs(((cam.yaw - prev.third + 540f) % 360f) - 180f)
            if (prev.first == targetCx && prev.second == targetCz && yawDiff < 20f) return
        }
        lastStreamAnchor = Triple(targetCx, targetCz, cam.yaw)

        chunkStreamJob?.cancel()
        chunkStreamJob = viewModelScope.launch {
            if (!immediate) delay(220)
            streamFrontChunksInternal(world, project, origin, cam)
        }
    }

    private suspend fun streamFrontChunksInternal(
        world: ImportedWorld,
        projectSnapshot: ThumbnailProject,
        origin: Vec3,
        cam: CameraSettings
    ) {
        val availableSet = world.chunkCoords.toHashSet()
        val hasSeed = world.seed != null
        val camPos = Math3D.computeCameraPosition(
            cam.targetX, cam.targetY, cam.targetZ, cam.yaw, cam.pitch, cam.distance
        )
        val yawRad = Math.toRadians(cam.yaw.toDouble())
        val fwdX = -sin(yawRad).toFloat()
        val fwdZ = -cos(yawRad).toFloat()

        val camWorldX = origin.x + camPos.x
        val camWorldZ = origin.z + camPos.z
        val centerCx = floor((origin.x + cam.targetX).toDouble() / 16.0).toInt()
        val centerCz = floor((origin.z + cam.targetZ).toDouble() / 16.0).toInt()

        val streamRadius = 3 // up to 7x7 = 49 surrounding chunks, prioritized in front of camera
        val candidates = ArrayList<Pair<ChunkCoord, Float>>()
        for (dz in -streamRadius..streamRadius) {
            for (dx in -streamRadius..streamRadius) {
                val c = ChunkCoord(centerCx + dx, centerCz + dz)
                if (!hasSeed && !availableSet.contains(c)) continue
                val wx = c.x * 16f + 8f
                val wz = c.z * 16f + 8f
                val toX = wx - camWorldX
                val toZ = wz - camWorldZ
                val camDist = hypot(toX.toDouble(), toZ.toDouble()).toFloat().coerceAtLeast(1f)
                val targetDist = hypot((dx * 16).toDouble(), (dz * 16).toDouble()).toFloat()
                val aheadDot = (toX * fwdX + toZ * fwdZ) / camDist
                // Lower score = higher priority; chunks directly in front of camera load first!
                val score = targetDist - aheadDot * 34f
                candidates.add(c to score)
            }
        }
        val ordered = candidates.sortedBy { it.second }.map { it.first }.take(28)
        val existingMap = _editor.value.loadedChunks
        val missing = ordered.filter { !existingMap.containsKey(it) }
        if (missing.isEmpty()) return

        _editor.value = _editor.value.copy(isStreamingChunks = true)
        val workingMap = existingMap.toMutableMap()
        val chunksDir = File(world.storageDir, "chunks")

        // Prune far chunks only if cache exceeds 40 chunks so memory remains crisp while exploring
        val keepSet = ordered.toHashSet()
        if (workingMap.size > 40) {
            val iterator = workingMap.keys.iterator()
            while (iterator.hasNext() && workingMap.size > 32) {
                val k = iterator.next()
                if (!keepSet.contains(k) && !projectSnapshot.selectedChunks.contains(k)) {
                    iterator.remove()
                }
            }
        }

        val batchSize = 4
        var idx = 0
        while (idx < missing.size) {
            val batch = missing.subList(idx, (idx + batchSize).coerceAtMost(missing.size))
            var addedAny = false
            withContext(Dispatchers.IO) {
                for (coord in batch) {
                    val c = repo.loadOrGenerateChunk(world, chunksDir, coord)
                    if (c != null) {
                        workingMap[coord] = c
                        addedAny = true
                    }
                }
            }
            if (addedAny) {
                val latestProject = _editor.value.activeProject ?: projectSnapshot
                val rebuilt = withContext(Dispatchers.Default) {
                    VoxelMeshBuilder.buildWorldMesh(workingMap.toMap(), latestProject.blockOverrides, origin)
                }
                _editor.value = _editor.value.copy(
                    loadedChunks = workingMap.toMap(),
                    meshData = rebuilt
                )
            }
            idx += batchSize
        }
        _editor.value = _editor.value.copy(isStreamingChunks = false)
    }

    private fun estimateCenterSurfaceY(chunks: Map<ChunkCoord, ChunkData>, origin: Vec3): Float {
        if (chunks.isEmpty()) return 4f
        val wx = origin.x.toInt()
        val wz = origin.z.toInt()
        val cx = Math.floorDiv(wx, 16)
        val cz = Math.floorDiv(wz, 16)
        val chunk = chunks[ChunkCoord(cx, cz)] ?: chunks.values.first()
        val (sy, _) = chunk.surfaceHeightAndBlock(Math.floorMod(wx, 16), Math.floorMod(wz, 16))
        return (sy + 1f - origin.y).coerceAtLeast(1f)
    }

    fun currentRenderSnapshot(): RenderSceneSnapshot {
        val e = _editor.value
        val p = e.activeProject
        val box = e.selectedVoxelAnchor?.let { (wx, wy, wz) ->
            val orig = e.meshData?.worldOrigin ?: Vec3(0f, 0f, 0f)
            val size = e.worldEditSize.toFloat()
            val minPt = Vec3(wx - orig.x, wy - orig.y, wz - orig.z)
            val maxPt = Vec3(wx + size - orig.x, wy + size - orig.y, wz + size - orig.z)
            minPt to maxPt
        }
        return RenderSceneSnapshot(
            meshData = e.meshData,
            objects = p?.sceneObjects ?: emptyList(),
            selectedObjectId = e.selectedObjectId,
            selectedBodyPart = e.selectedBodyPart,
            activeTransformTool = e.transformTool,
            camera = p?.camera ?: CameraSettings(),
            lighting = p?.lighting ?: LightingSettings(),
            showGrid = e.showGrid,
            worldSelectionBox = box
        )
    }

    fun updateCamera(transform: (CameraSettings) -> CameraSettings) {
        val p = _editor.value.activeProject ?: return
        updateProject(p.copy(camera = transform(p.camera)), autosave = false)
        scheduleCameraChunkStreaming(immediate = false)
    }

    fun resetCamera() {
        val e = _editor.value
        val p = e.activeProject ?: return
        val origin = e.meshData?.worldOrigin ?: Vec3(0f, 64f, 0f)
        val surfaceY = estimateCenterSurfaceY(e.loadedChunks, origin)
        updateProject(
            p.copy(camera = CameraSettings(targetX = 0f, targetY = surfaceY + 2f, targetZ = 0f, yaw = 42f, pitch = 28f, distance = 34f)),
            autosave = true
        )
    }

    fun focusOnSelectedObject() {
        val e = _editor.value
        val p = e.activeProject ?: return
        val sel = p.sceneObjects.find { it.id == e.selectedObjectId } ?: return
        updateProject(
            p.copy(
                camera = p.camera.copy(
                    targetX = sel.transform.posX,
                    targetY = sel.transform.posY + 1.0f * sel.transform.scaleY,
                    targetZ = sel.transform.posZ,
                    distance = 10f
                )
            ),
            autosave = false
        )
    }

    fun toggleGrid() {
        _editor.value = _editor.value.copy(showGrid = !_editor.value.showGrid)
    }

    fun toggleFullscreen() {
        _editor.value = _editor.value.copy(isFullscreen = !_editor.value.isFullscreen)
    }

    fun toggleSnapToGrid() {
        _editor.value = _editor.value.copy(snapToGrid = !_editor.value.snapToGrid)
    }

    fun setTransformTool(tool: TransformTool) {
        _editor.value = _editor.value.copy(transformTool = tool)
    }

    fun selectObject(id: String?) {
        _editor.value = _editor.value.copy(selectedObjectId = id, selectedBodyPart = BodyPart.ALL)
    }

    fun selectBodyPart(part: BodyPart) {
        _editor.value = _editor.value.copy(selectedBodyPart = part)
    }

    fun updateSelectedBodyPartTransform(updater: (PartTransform) -> PartTransform) {
        val e = _editor.value
        val part = e.selectedBodyPart
        if (part == BodyPart.ALL) {
            updateSelectedObjectTransform { t ->
                val mapped = updater(
                    PartTransform(t.posX, t.posY, t.posZ, t.rotX, t.rotY, t.rotZ, t.scaleX, t.scaleY, t.scaleZ)
                )
                t.copy(
                    posX = mapped.posX, posY = mapped.posY, posZ = mapped.posZ,
                    rotX = mapped.rotX, rotY = mapped.rotY, rotZ = mapped.rotZ,
                    scaleX = mapped.scaleX, scaleY = mapped.scaleY, scaleZ = mapped.scaleZ
                )
            }
            return
        }
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId && obj.type == SceneObjectType.CHARACTER) {
                val cur = obj.pose.getPartTransform(part)
                val next = updater(cur)
                obj.copy(posePreset = PosePreset.CUSTOM, pose = obj.pose.withPartTransform(part, next))
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = true)
    }

    fun resetSelectedBodyPart() {
        val e = _editor.value
        val part = e.selectedBodyPart
        if (part == BodyPart.ALL) {
            updateSelectedObjectTransform { it.copy(rotX = 0f, rotY = 0f, rotZ = 0f, scaleX = 1f, scaleY = 1f, scaleZ = 1f) }
        } else {
            val defaultRotZ = when (part) {
                BodyPart.LEFT_ARM -> 4f
                BodyPart.RIGHT_ARM -> -4f
                else -> 0f
            }
            updateSelectedBodyPartTransform { PartTransform(rotZ = defaultRotZ) }
        }
    }

    fun mirrorSelectedCharacterRightToLeft() {
        updateSelectedCharacterPose { j ->
            j.copy(
                leftArmX = j.rightArmX, leftArmY = -j.rightArmY, leftArmZ = -j.rightArmZ,
                leftArmPosX = -j.rightArmPosX, leftArmPosY = j.rightArmPosY, leftArmPosZ = j.rightArmPosZ,
                leftArmScaleX = j.rightArmScaleX, leftArmScaleY = j.rightArmScaleY, leftArmScaleZ = j.rightArmScaleZ,
                leftForearmX = j.rightForearmX, leftForearmY = -j.rightForearmY, leftForearmZ = -j.rightForearmZ,
                leftLegX = j.rightLegX, leftLegY = -j.rightLegY, leftLegZ = -j.rightLegZ,
                leftLegPosX = -j.rightLegPosX, leftLegPosY = j.rightLegPosY, leftLegPosZ = j.rightLegPosZ,
                leftLegScaleX = j.rightLegScaleX, leftLegScaleY = j.rightLegScaleY, leftLegScaleZ = j.rightLegScaleZ,
                leftShinX = j.rightShinX, leftShinY = -j.rightShinY, leftShinZ = -j.rightShinZ
            )
        }
        _toastMessage.value = "Mirrored Right limbs to Left"
    }

    fun toggleCharacterOuterLayer() {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId && obj.type == SceneObjectType.CHARACTER) {
                obj.copy(showOuterLayer = !obj.showOuterLayer)
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = true)
    }

    fun setSelectedCharacterHeldItem(item: ItemType?) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId && obj.type == SceneObjectType.CHARACTER) {
                obj.copy(heldItem = item)
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = true)
    }

    fun snapSelectedObjectToGround() {
        val e = _editor.value
        val p = e.activeProject ?: return
        val sel = p.sceneObjects.find { it.id == e.selectedObjectId } ?: return
        val origin = e.meshData?.worldOrigin ?: Vec3(0f, 64f, 0f)
        val wx = floor((origin.x + sel.transform.posX).toDouble()).toInt()
        val wz = floor((origin.z + sel.transform.posZ).toDouble()).toInt()
        val cx = Math.floorDiv(wx, 16)
        val cz = Math.floorDiv(wz, 16)
        val chunk = e.loadedChunks[ChunkCoord(cx, cz)] ?: return
        val (sy, blockId) = chunk.surfaceHeightAndBlock(Math.floorMod(wx, 16), Math.floorMod(wz, 16))
        if (blockId != BlockRegistry.AIR) {
            val targetLocalY = sy + 1f - origin.y
            updateSelectedObjectTransform { it.copy(posY = targetLocalY) }
            _toastMessage.value = "Snapped to surface (Y=${sy + 1})"
        }
    }

    fun addObjectToScene(
        type: SceneObjectType,
        subType: String,
        name: String,
        skinId: String = "steve",
        slim: Boolean = false,
        lightPower: Float = 10f,
        customModelPath: String? = null
    ) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val cam = p.camera
        val newObj = SceneObject(
            id = UUID.randomUUID().toString(),
            name = name,
            type = type,
            subType = subType,
            skinId = skinId,
            slimModel = slim,
            transform = Transform3D(posX = cam.targetX, posY = (cam.targetY - 1f).coerceAtLeast(0f), posZ = cam.targetZ),
            showOuterLayer = true,
            lightPower = lightPower,
            customModelPath = customModelPath
        )
        updateProject(p.copy(sceneObjects = p.sceneObjects + newObj), autosave = true)
        _editor.value = _editor.value.copy(selectedObjectId = newObj.id, selectedBodyPart = BodyPart.ALL)
    }

    fun cycleTransformTool(): TransformTool {
        val next = when (_editor.value.transformTool) {
            TransformTool.SELECT -> TransformTool.MOVE
            TransformTool.MOVE -> TransformTool.ROTATE
            TransformTool.ROTATE -> TransformTool.SCALE
            TransformTool.SCALE -> TransformTool.SELECT
        }
        setTransformTool(next)
        return next
    }

    fun setSelectedLightPower(power: Float) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val clamped = power.coerceIn(0.5f, 100f)
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId && obj.type == SceneObjectType.LIGHT) {
                obj.copy(lightPower = clamped)
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = true)
    }

    fun setSelectedLightColor(colorArgb: Int) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId && obj.type == SceneObjectType.LIGHT) {
                obj.copy(lightColorArgb = colorArgb)
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = true)
    }

    fun toggleDayNight(): LightingPreset {
        val cur = _editor.value.activeProject?.lighting?.preset ?: LightingPreset.BRIGHT_DAY
        val next = if (cur == LightingPreset.NIGHT) LightingPreset.BRIGHT_DAY else LightingPreset.NIGHT
        updateLighting { curLight -> LightingSettings.fromPreset(next).copy(weather = curLight.weather) }
        _toastMessage.value = if (next == LightingPreset.NIGHT) "Switched to Night" else "Switched to Day"
        return next
    }

    fun cycleWeather(): WeatherMode {
        val cur = _editor.value.activeProject?.lighting?.weather ?: WeatherMode.CLEAR
        val next = when (cur) {
            WeatherMode.CLEAR -> WeatherMode.RAIN
            WeatherMode.RAIN -> WeatherMode.THUNDERSTORM
            WeatherMode.THUNDERSTORM -> WeatherMode.CLEAR
            WeatherMode.MIST -> WeatherMode.RAIN
        }
        updateLighting { it.copy(weather = next) }
        _toastMessage.value = "Weather: ${next.label}"
        return next
    }

    fun importCustomModelFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val (label, path) = withContext(Dispatchers.IO) {
                    com.example.render3d.CustomModelLoader.importModelFromUri(getApplication(), uri)
                }
                addObjectToScene(
                    type = SceneObjectType.CUSTOM_MODEL,
                    subType = label,
                    name = label,
                    customModelPath = path
                )
                _toastMessage.value = "Added 3D Model '$label'"
            } catch (e: Exception) {
                _toastMessage.value = e.message ?: "Failed to load .glb / .gltf / .obj model."
            }
        }
    }

    fun importCustomShaderFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val (name, settings) = withContext(Dispatchers.IO) {
                    com.example.render3d.CustomModelLoader.importShaderPackFromUri(getApplication(), uri)
                }
                updateLighting { settings }
                _toastMessage.value = "Applied shader '$name'"
            } catch (e: Exception) {
                _toastMessage.value = e.message ?: "Failed to import shader pack."
            }
        }
    }

    fun importGallerySkinForSelectedCharacter(uri: Uri) {
        val customName = "Gallery Skin ${(System.currentTimeMillis() % 1000)}"
        importSkinFromUri(uri, customName, false) { asset ->
            setCharacterSkin(asset)
        }
    }

    fun updateSelectedObjectTransform(updater: (Transform3D) -> Transform3D) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId) {
                var t = updater(obj.transform)
                if (e.snapToGrid && e.transformTool == TransformTool.MOVE) {
                    t = t.copy(
                        posX = kotlin.math.round(t.posX * 2f) / 2f,
                        posY = kotlin.math.round(t.posY * 2f) / 2f,
                        posZ = kotlin.math.round(t.posZ * 2f) / 2f
                    )
                }
                obj.copy(transform = t)
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = true)
    }

    fun duplicateSelectedObject() {
        val e = _editor.value
        val p = e.activeProject ?: return
        val sel = p.sceneObjects.find { it.id == e.selectedObjectId } ?: return
        val copy = sel.copy(
            id = UUID.randomUUID().toString(),
            name = "${sel.name} Copy",
            transform = sel.transform.copy(posX = sel.transform.posX + 1.5f)
        )
        updateProject(p.copy(sceneObjects = p.sceneObjects + copy), autosave = true)
        _editor.value = _editor.value.copy(selectedObjectId = copy.id)
    }

    fun deleteSelectedObject() {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val remaining = p.sceneObjects.filterNot { it.id == selId }
        updateProject(p.copy(sceneObjects = remaining), autosave = true)
        _editor.value = _editor.value.copy(selectedObjectId = remaining.firstOrNull()?.id)
    }

    fun updateSelectedCharacterPose(preset: PosePreset? = null, jointsUpdater: ((PoseJoints) -> PoseJoints)? = null) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId) {
                val nextPreset = preset ?: PosePreset.CUSTOM
                val nextJoints = when {
                    preset != null && preset != PosePreset.CUSTOM -> PoseJoints.fromPreset(preset, obj.animationPhase)
                    jointsUpdater != null -> jointsUpdater(obj.pose)
                    else -> obj.pose
                }
                obj.copy(posePreset = nextPreset, pose = nextJoints)
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = true)
    }

    fun toggleBodyPartVisibility(partKey: String) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId) {
                val next = obj.hiddenParts.toMutableSet()
                if (!next.add(partKey)) next.remove(partKey)
                obj.copy(hiddenParts = next)
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = false)
    }

    fun saveCustomPose(name: String) {
        val sel = _editor.value.activeProject?.sceneObjects?.find { it.id == _editor.value.selectedObjectId } ?: return
        _customPoses.value = _customPoses.value + (name.trim().ifEmpty { "Custom ${_customPoses.value.size + 1}" } to sel.pose)
        _toastMessage.value = "Saved pose '$name'"
    }

    private val _customPoses = MutableStateFlow<List<Pair<String, PoseJoints>>>(emptyList())
    val customPoses: StateFlow<List<Pair<String, PoseJoints>>> = _customPoses.asStateFlow()

    fun setCharacterSkin(skin: SkinAsset) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId && obj.type == SceneObjectType.CHARACTER) {
                val hasLayer = SkinManager.hasOuterLayer(SkinManager.loadSkinBitmap(getApplication(), skin.id, skin.filePath))
                obj.copy(skinId = skin.id, slimModel = skin.isSlim, name = skin.name, showOuterLayer = hasLayer || obj.showOuterLayer)
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = true)
    }

    fun toggleCharacterAnimation(playing: Boolean) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId) obj.copy(animationPlaying = playing) else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = false)

        animationJob?.cancel()
        if (playing) {
            animationJob = viewModelScope.launch {
                while (true) {
                    delay(33L)
                    val cur = _editor.value.activeProject ?: break
                    val target = cur.sceneObjects.find { it.id == selId && it.animationPlaying } ?: break
                    val nextPhase = (target.animationPhase + 0.025f) % 1f
                    val preset = if (target.posePreset == PosePreset.IDLE || target.posePreset == PosePreset.CUSTOM) {
                        PosePreset.WALKING
                    } else target.posePreset
                    val nextPose = PoseJoints.fromPreset(preset, nextPhase)
                    val nextObjs = cur.sceneObjects.map {
                        if (it.id == selId) it.copy(animationPhase = nextPhase, posePreset = preset, pose = nextPose) else it
                    }
                    _editor.value = _editor.value.copy(activeProject = cur.copy(sceneObjects = nextObjs))
                }
            }
        }
    }

    fun setAnimationFrozenFrame(phase: Float) {
        toggleCharacterAnimation(false)
        val e = _editor.value
        val p = e.activeProject ?: return
        val selId = e.selectedObjectId ?: return
        val updated = p.sceneObjects.map { obj ->
            if (obj.id == selId) {
                val preset = if (obj.posePreset == PosePreset.IDLE || obj.posePreset == PosePreset.CUSTOM) PosePreset.WALKING else obj.posePreset
                obj.copy(animationPlaying = false, animationPhase = phase, pose = PoseJoints.fromPreset(preset, phase))
            } else obj
        }
        updateProject(p.copy(sceneObjects = updated), autosave = true)
    }

    fun saveCurrentPoseAsCustom(poseName: String) {
        val e = _editor.value
        val sel = e.activeProject?.sceneObjects?.find { it.id == e.selectedObjectId } ?: return
        _editor.value = e.copy(customSavedPoses = e.customSavedPoses + (poseName to sel.pose))
        _toastMessage.value = "Saved pose '$poseName'"
    }

    // --- World Block Editor Operations ---
    fun setWorldEditTool(tool: WorldEditTool) {
        _editor.value = _editor.value.copy(worldEditTool = tool)
    }

    fun cycleWorldEditSize(delta: Int) {
        val next = (_editor.value.worldEditSize + delta).coerceIn(1, 5)
        _editor.value = _editor.value.copy(worldEditSize = next)
    }

    fun setWorldEditBlock(blockId: Short) {
        _editor.value = _editor.value.copy(worldEditBlockId = blockId)
    }

    fun toggleWorldEditHollow() {
        _editor.value = _editor.value.copy(worldEditHollow = !_editor.value.worldEditHollow)
    }

    fun setSelectedVoxel(wx: Int, wy: Int, wz: Int) {
        _editor.value = _editor.value.copy(selectedVoxelAnchor = Triple(wx, wy, wz))
    }

    fun getEffectiveBlock(wx: Int, wy: Int, wz: Int): Short {
        val e = _editor.value
        val key = "$wx,$wy,$wz"
        e.activeProject?.blockOverrides?.get(key)?.let { return it }
        val cx = Math.floorDiv(wx, 16)
        val cz = Math.floorDiv(wz, 16)
        val chunk = e.loadedChunks[ChunkCoord(cx, cz)] ?: return BlockRegistry.AIR
        return chunk.getBlock(Math.floorMod(wx, 16), wy, Math.floorMod(wz, 16))
    }

    fun applyWorldEditAt(wx: Int, wy: Int, wz: Int, normalX: Int = 0, normalY: Int = 1, normalZ: Int = 0) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val size = e.worldEditSize
        val edits = mutableListOf<BlockEdit>()

        when (e.worldEditTool) {
            WorldEditTool.SELECT -> {
                _editor.value = e.copy(selectedVoxelAnchor = Triple(wx, wy, wz))
                return
            }
            WorldEditTool.REMOVE -> {
                for (dx in 0 until size) for (dy in 0 until size) for (dz in 0 until size) {
                    val prev = getEffectiveBlock(wx + dx, wy + dy, wz + dz)
                    if (prev != BlockRegistry.AIR) {
                        edits.add(BlockEdit(wx + dx, wy + dy, wz + dz, prev, BlockRegistry.AIR))
                    }
                }
            }
            WorldEditTool.ADD -> {
                val baseX = wx + normalX
                val baseY = wy + normalY
                val baseZ = wz + normalZ
                for (dx in 0 until size) for (dy in 0 until size) for (dz in 0 until size) {
                    val prev = getEffectiveBlock(baseX + dx, baseY + dy, baseZ + dz)
                    edits.add(BlockEdit(baseX + dx, baseY + dy, baseZ + dz, prev, e.worldEditBlockId))
                }
            }
            WorldEditTool.FILL -> {
                for (dx in 0 until size) for (dy in 0 until size) for (dz in 0 until size) {
                    if (e.worldEditHollow && size >= 3 && dx in 1 until (size - 1) && dy in 1 until (size - 1) && dz in 1 until (size - 1)) continue
                    val prev = getEffectiveBlock(wx + dx, wy + dy, wz + dz)
                    edits.add(BlockEdit(wx + dx, wy + dy, wz + dz, prev, e.worldEditBlockId))
                }
            }
            WorldEditTool.REPLACE -> {
                val targetId = getEffectiveBlock(wx, wy, wz)
                for (dx in 0 until size) for (dy in 0 until size) for (dz in 0 until size) {
                    val prev = getEffectiveBlock(wx + dx, wy + dy, wz + dz)
                    if (prev == targetId && prev != BlockRegistry.AIR) {
                        edits.add(BlockEdit(wx + dx, wy + dy, wz + dz, prev, e.worldEditBlockId))
                    }
                }
            }
            WorldEditTool.PAINT -> {
                for (dx in 0 until size) for (dz in 0 until size) {
                    val prev = getEffectiveBlock(wx + dx, wy, wz + dz)
                    if (prev != BlockRegistry.AIR) {
                        edits.add(BlockEdit(wx + dx, wy, wz + dz, prev, e.worldEditBlockId))
                    }
                }
            }
            WorldEditTool.COPY_PASTE -> {
                if (e.copiedRegion.isEmpty()) {
                    val copied = mutableListOf<Pair<Triple<Int, Int, Int>, Short>>()
                    for (dx in 0 until size) for (dy in 0 until size) for (dz in 0 until size) {
                        val b = getEffectiveBlock(wx + dx, wy + dy, wz + dz)
                        if (b != BlockRegistry.AIR) copied.add(Triple(dx, dy, dz) to b)
                    }
                    _editor.value = e.copy(copiedRegion = copied, selectedVoxelAnchor = Triple(wx, wy, wz))
                    _toastMessage.value = "Copied ${copied.size} blocks. Tap destination to paste."
                    return
                } else {
                    val baseY = wy + 1
                    for ((rel, bId) in e.copiedRegion) {
                        val tx = wx + rel.first
                        val ty = baseY + rel.second
                        val tz = wz + rel.third
                        val prev = getEffectiveBlock(tx, ty, tz)
                        edits.add(BlockEdit(tx, ty, tz, prev, bId))
                    }
                }
            }
        }

        if (edits.isNotEmpty()) {
            commitBlockEdits(edits)
        }
    }

    fun clearCopiedRegion() {
        _editor.value = _editor.value.copy(copiedRegion = emptyList())
    }

    fun confirmSelectedVoxelAction() {
        val anchor = _editor.value.selectedVoxelAnchor ?: return
        applyWorldEditAt(anchor.first, anchor.second, anchor.third)
    }

    private fun commitBlockEdits(edits: List<BlockEdit>) {
        val e = _editor.value
        val p = e.activeProject ?: return
        val nextOverrides = p.blockOverrides.toMutableMap()
        edits.forEach { edit ->
            nextOverrides["${edit.worldX},${edit.worldY},${edit.worldZ}"] = edit.newBlockId
        }
        val nextProject = p.copy(blockOverrides = nextOverrides)
        _editor.value = e.copy(
            activeProject = nextProject,
            undoStack = e.undoStack + WorldEditAction(edits),
            redoStack = emptyList()
        )
        rebuildVoxelMesh(nextProject)
    }

    fun undoWorldEdit() {
        val e = _editor.value
        val p = e.activeProject ?: return
        val action = e.undoStack.lastOrNull() ?: return
        val nextOverrides = p.blockOverrides.toMutableMap()
        action.edits.reversed().forEach { edit ->
            nextOverrides["${edit.worldX},${edit.worldY},${edit.worldZ}"] = edit.previousBlockId
        }
        val nextProject = p.copy(blockOverrides = nextOverrides)
        _editor.value = e.copy(
            activeProject = nextProject,
            undoStack = e.undoStack.dropLast(1),
            redoStack = e.redoStack + action
        )
        rebuildVoxelMesh(nextProject)
    }

    fun redoWorldEdit() {
        val e = _editor.value
        val p = e.activeProject ?: return
        val action = e.redoStack.lastOrNull() ?: return
        val nextOverrides = p.blockOverrides.toMutableMap()
        action.edits.forEach { edit ->
            nextOverrides["${edit.worldX},${edit.worldY},${edit.worldZ}"] = edit.newBlockId
        }
        val nextProject = p.copy(blockOverrides = nextOverrides)
        _editor.value = e.copy(
            activeProject = nextProject,
            undoStack = e.undoStack + action,
            redoStack = e.redoStack.dropLast(1)
        )
        rebuildVoxelMesh(nextProject)
    }

    private fun rebuildVoxelMesh(project: ThumbnailProject) {
        val chunks = _editor.value.loadedChunks
        val fixedOrigin = _editor.value.meshData?.worldOrigin
        viewModelScope.launch {
            val mesh = withContext(Dispatchers.Default) {
                VoxelMeshBuilder.buildWorldMesh(chunks, project.blockOverrides, fixedOrigin)
            }
            _editor.value = _editor.value.copy(meshData = mesh)
            repo.saveProject(project)
        }
    }

    // --- Lighting, Text & Graphics ---
    fun updateLighting(updater: (LightingSettings) -> LightingSettings) {
        val p = _editor.value.activeProject ?: return
        updateProject(p.copy(lighting = updater(p.lighting)), autosave = true)
    }

    fun addOrUpdateTextOverlay(item: TextOverlayItem) {
        val p = _editor.value.activeProject ?: return
        val exists = p.textOverlays.any { it.id == item.id }
        val next = if (exists) p.textOverlays.map { if (it.id == item.id) item else it } else p.textOverlays + item
        updateProject(p.copy(textOverlays = next), autosave = true)
    }

    fun removeTextOverlay(id: String) {
        val p = _editor.value.activeProject ?: return
        updateProject(p.copy(textOverlays = p.textOverlays.filterNot { it.id == id }), autosave = true)
    }

    fun addGraphicOverlay(item: GraphicOverlayItem) {
        val p = _editor.value.activeProject ?: return
        updateProject(p.copy(graphicOverlays = p.graphicOverlays + item), autosave = true)
    }

    fun removeGraphicOverlay(id: String) {
        val p = _editor.value.activeProject ?: return
        updateProject(p.copy(graphicOverlays = p.graphicOverlays.filterNot { it.id == id }), autosave = true)
    }

    fun updateExportSettings(updater: (ExportSettings) -> ExportSettings) {
        val p = _editor.value.activeProject ?: return
        updateProject(p.copy(exportSettings = updater(p.exportSettings)), autosave = true)
    }

    fun saveProjectNow() {
        val p = _editor.value.activeProject ?: return
        viewModelScope.launch {
            repo.saveProject(p)
            _toastMessage.value = "Project saved locally."
        }
    }

    private fun updateProject(project: ThumbnailProject, autosave: Boolean) {
        _editor.value = _editor.value.copy(activeProject = project)
        if (autosave && preferences.value.autosaveEnabled) {
            autosaveJob?.cancel()
            autosaveJob = viewModelScope.launch {
                delay(650)
                repo.saveProject(project)
            }
        }
    }

    // --- Skin System ---
    fun importSkinFromUri(uri: Uri, name: String, isSlim: Boolean, onDone: (SkinAsset) -> Unit) {
        viewModelScope.launch {
            try {
                val asset = repo.importSkinUri(uri, name, isSlim)
                _toastMessage.value = "Imported skin '${asset.name}'"
                onDone(asset)
            } catch (e: Exception) {
                _toastMessage.value = e.message ?: "Failed to import skin PNG."
            }
        }
    }

    fun saveEditedSkin(skin: SkinAsset, editedBitmap: Bitmap, isSlim: Boolean) {
        viewModelScope.launch {
            val savedId = if (skin.isBuiltIn) "custom_${skin.id}_${System.currentTimeMillis() % 10000}" else skin.id
            val savedName = if (skin.isBuiltIn) "${skin.name} Edit" else skin.name
            val path = withContext(Dispatchers.IO) {
                SkinManager.saveSkinBitmap(getApplication(), savedId, editedBitmap)
            }
            val updatedAsset = SkinAsset(
                id = savedId,
                name = savedName,
                filePath = path,
                isSlim = isSlim,
                isFavorite = skin.isFavorite,
                isBuiltIn = false
            )
            repo.saveCustomSkin(updatedAsset)
            // Also update currently selected character if matching
            val p = _editor.value.activeProject
            val selId = _editor.value.selectedObjectId
            if (p != null && selId != null) {
                val nextObjs = p.sceneObjects.map {
                    if (it.id == selId && it.type == SceneObjectType.CHARACTER) {
                        it.copy(skinId = savedId, slimModel = isSlim)
                    } else it
                }
                updateProject(p.copy(sceneObjects = nextObjs), autosave = true)
            }
            _toastMessage.value = "Saved skin '$savedName'"
        }
    }

    fun toggleSkinFavorite(skin: SkinAsset) {
        viewModelScope.launch { repo.toggleSkinFavorite(skin) }
    }

    // --- Export Pipeline ---
    fun generateThumbnailPreview(saveToGallery: Boolean = false) {
        val p = _editor.value.activeProject ?: return
        viewModelScope.launch {
            _exportBusy.value = true
            try {
                val snap = currentRenderSnapshot().copy(
                    selectedObjectId = null, // Hide selection wireframe & gizmos in final render!
                    showGrid = false,
                    worldSelectionBox = null
                )
                val bmp = ThumbnailExporter.renderFinalThumbnail(
                    context = getApplication(),
                    snapshot = snap,
                    textOverlays = p.textOverlays,
                    graphicOverlays = p.graphicOverlays,
                    exportSettings = p.exportSettings
                )
                val previewPath = withContext(Dispatchers.IO) {
                    ThumbnailExporter.saveProjectPreviewBitmap(getApplication(), p.id, bmp)
                }
                val result = ThumbnailExporter.saveAndPrepareShare(
                    context = getApplication(),
                    bitmap = bmp,
                    projectName = p.name,
                    settings = p.exportSettings,
                    saveToGallery = saveToGallery
                )
                _lastExport.value = result
                val updatedProject = p.copy(previewPath = previewPath)
                updateProject(updatedProject, autosave = true)
                repo.saveProject(updatedProject)
                if (saveToGallery) {
                    _toastMessage.value = "Saved ${p.exportSettings.width}x${p.exportSettings.height} ${p.exportSettings.format.label} to Pictures/ThumbnailMaker!"
                }
            } catch (e: Exception) {
                _toastMessage.value = "Render error: ${e.message}"
            } finally {
                _exportBusy.value = false
            }
        }
    }

    fun createShareIntent(): Intent? {
        val res = _lastExport.value ?: return null
        val mime = if (_editor.value.activeProject?.exportSettings?.format == ExportFormat.JPG) "image/jpeg" else "image/png"
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, res.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    // --- Project Management ---
    fun renameProject(id: String, name: String) {
        viewModelScope.launch { repo.renameProject(id, name) }
    }

    fun duplicateProject(id: String) {
        viewModelScope.launch { repo.duplicateProject(id) }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch { repo.deleteProject(id) }
    }

    fun toggleProjectFavorite(id: String) {
        viewModelScope.launch { repo.toggleProjectFavorite(id) }
    }

    fun updatePreferences(
        defaultResolution: String? = null,
        snapToGrid: Boolean? = null,
        showGridByDefault: Boolean? = null,
        autosaveEnabled: Boolean? = null,
        fontStyle: String? = null
    ) {
        viewModelScope.launch {
            repo.updatePreference(defaultResolution, snapToGrid, showGridByDefault, autosaveEnabled, fontStyle)
        }
    }

    fun importTexturePackUri(uri: Uri) {
        viewModelScope.launch {
            _texturePackBusy.value = true
            try {
                val info = TexturePackManager.importFromUri(getApplication(), uri)
                repo.updatePreference(texturePackName = info.name)
                _toastMessage.value = "Applied '${info.name}' (${info.matchedBlockCount} blocks, ${info.matchedItemCount} items)"
            } catch (e: Exception) {
                _toastMessage.value = e.message ?: "Failed to import texture pack."
            } finally {
                _texturePackBusy.value = false
            }
        }
    }

    fun importTexturePackUrl(url: String) {
        viewModelScope.launch {
            _texturePackBusy.value = true
            try {
                val info = TexturePackManager.importFromUrl(getApplication(), url)
                repo.updatePreference(texturePackName = info.name)
                _toastMessage.value = "Applied '${info.name}' (${info.matchedBlockCount} blocks, ${info.matchedItemCount} items)"
            } catch (e: Exception) {
                _toastMessage.value = e.message ?: "Failed to download texture pack."
            } finally {
                _texturePackBusy.value = false
            }
        }
    }

    fun resetTexturePack() {
        viewModelScope.launch(Dispatchers.IO) {
            TexturePackManager.clearActivePack(getApplication())
            repo.updatePreference(clearTexturePackName = true)
            _toastMessage.value = "Restored default pixel textures."
        }
    }

    private fun parseRes(res: String): Pair<Int, Int> {
        val parts = res.split('x')
        return (parts.getOrNull(0)?.toIntOrNull() ?: 1280) to (parts.getOrNull(1)?.toIntOrNull() ?: 720)
    }
}
