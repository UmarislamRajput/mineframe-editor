package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.example.model.ChunkCoord
import com.example.model.ChunkData
import com.example.model.ImportProgress
import com.example.model.ImportedWorld
import com.example.model.LightingPreset
import com.example.model.SkinAsset
import com.example.model.ThumbnailProject
import com.example.model.ThumbnailTemplate
import android.graphics.Bitmap
import com.example.textures.SkinManager
import com.example.world.MinecraftSeedWorldGenerator
import com.example.world.SeedGenMode
import com.example.world.WorldImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val Context.settingsDataStore by preferencesDataStore(name = "studio_settings")

data class AppPreferences(
    val defaultResolution: String = "1280x720",
    val snapToGrid: Boolean = true,
    val showGridByDefault: Boolean = true,
    val autosaveEnabled: Boolean = true,
    val fontStyle: String = "minecraft_pixel",
    val texturePackName: String? = null
)

class StudioRepository private constructor(private val context: Context) {

    private val db: AppDatabase = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "thumbnail_studio.db"
    ).addMigrations(AppDatabase.MIGRATION_1_2).build()

    private val worldDao = db.worldDao()
    private val projectDao = db.projectDao()
    private val skinDao = db.skinDao()

    val worlds: Flow<List<ImportedWorld>> = worldDao.observeWorlds().map { list ->
        list.map(ProjectSerializer::toWorldModel)
    }

    val projects: Flow<List<ThumbnailProject>> = projectDao.observeProjects().map { list ->
        list.mapNotNull(ProjectSerializer::decodeProject)
    }

    val skins: Flow<List<SkinAsset>> = skinDao.observeSkins().map { list ->
        list.map {
            SkinAsset(
                id = it.id,
                name = it.name,
                filePath = it.filePath,
                isSlim = it.isSlim,
                isFavorite = it.isFavorite,
                isBuiltIn = it.isBuiltIn
            )
        }
    }

    val preferences: Flow<AppPreferences> = context.settingsDataStore.data.map { prefs ->
        AppPreferences(
            defaultResolution = prefs[KEY_RES] ?: "1280x720",
            snapToGrid = prefs[KEY_SNAP] ?: true,
            showGridByDefault = prefs[KEY_GRID] ?: true,
            autosaveEnabled = prefs[KEY_AUTOSAVE] ?: true,
            fontStyle = prefs[KEY_FONT_STYLE] ?: "minecraft_pixel",
            texturePackName = prefs[KEY_TEXTURE_PACK_NAME]
        )
    }

    suspend fun initializeBuiltInSkins() = withContext(Dispatchers.IO) {
        val builtIns = SkinManager.ensureBuiltInSkins(context)
        skinDao.insertAllIgnore(builtIns.map {
            SkinEntity(it.id, it.name, it.filePath, it.isSlim, it.isFavorite, it.isBuiltIn)
        })
    }

    suspend fun importWorldUri(
        uri: Uri,
        onProgress: suspend (ImportProgress) -> Unit
    ): ImportedWorld {
        val world = WorldImporter.importFromUri(context, uri, onProgress)
        worldDao.upsert(ProjectSerializer.toWorldEntity(world))
        return world
    }

    suspend fun importWorldDirectory(
        dir: File,
        onProgress: suspend (ImportProgress) -> Unit
    ): ImportedWorld {
        val world = WorldImporter.importFromDirectory(context, dir, onProgress)
        worldDao.upsert(ProjectSerializer.toWorldEntity(world))
        return world
    }

    suspend fun getWorld(worldId: String): ImportedWorld? {
        return worldDao.getById(worldId)?.let(ProjectSerializer::toWorldModel)
    }

    suspend fun deleteWorld(worldId: String) = withContext(Dispatchers.IO) {
        val w = worldDao.getById(worldId)
        worldDao.deleteById(worldId)
        w?.let { File(it.storageDir).deleteRecursively() }
    }

    suspend fun createWorldFromSeed(
        rawName: String,
        rawSeed: String,
        mode: SeedGenMode = SeedGenMode.MCPE,
        onProgress: suspend (ImportProgress) -> Unit
    ): ImportedWorld = withContext(Dispatchers.IO) {
        val seed = MinecraftSeedWorldGenerator.parseSeed(rawSeed)
        val worldName = rawName.trim().ifEmpty { "Seed $seed" }
        onProgress(ImportProgress("Locating spawn", 0.08f, "Evaluating ${mode.label} biomes for seed $seed..."))
        val (spawnX, spawnY, spawnZ) = MinecraftSeedWorldGenerator.findSpawnPoint(seed, mode)
        val spawnCx = Math.floorDiv(spawnX, 16)
        val spawnCz = Math.floorDiv(spawnZ, 16)

        val worldId = UUID.randomUUID().toString()
        val worldDir = File(context.filesDir, "worlds/$worldId").apply { mkdirs() }
        val chunksDir = File(worldDir, "chunks").apply { mkdirs() }
        val previewsDir = File(worldDir, "previews").apply { mkdirs() }

        // Pre-generate an initial 7x7 chunk area around spawn (49 chunks) while supporting infinite streaming in 2D & 3D
        val radius = 3
        val coords = ArrayList<ChunkCoord>(49)
        for (dz in -radius..radius) {
            for (dx in -radius..radius) {
                coords.add(ChunkCoord(spawnCx + dx, spawnCz + dz))
            }
        }
        val chunkMap = LinkedHashMap<ChunkCoord, ChunkData>(coords.size)
        coords.forEachIndexed { idx, coord ->
            val chunk = MinecraftSeedWorldGenerator.generateChunk(seed, coord.x, coord.z, mode)
            chunkMap[coord] = chunk
            WorldImporter.saveChunkFile(File(chunksDir, "${coord.key()}.chunk"), chunk)
            if (idx % 5 == 0 || idx == coords.lastIndex) {
                val frac = 0.15f + 0.55f * ((idx + 1).toFloat() / coords.size.toFloat())
                onProgress(ImportProgress("Generating Minecraft terrain", frac, "Chunk ${idx + 1} / ${coords.size}"))
            }
        }

        onProgress(ImportProgress("Rendering biome map", 0.78f, "Building 2D seed map..."))
        for ((coord, chunk) in chunkMap) {
            val previewBmp = WorldImporter.renderChunkTopDownBitmap(chunkMap, coord, chunk)
            FileOutputStream(File(previewsDir, "${coord.key()}.png")).use { out ->
                previewBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            previewBmp.recycle()
        }

        val minCx = spawnCx - radius
        val maxCx = spawnCx + radius
        val minCz = spawnCz - radius
        val maxCz = spawnCz + radius
        val overviewPath = File(worldDir, "overview.png").also { outFile ->
            val overviewBmp = WorldImporter.buildOverviewBitmap(chunkMap, minCx, maxCx, minCz, maxCz)
            FileOutputStream(outFile).use { out ->
                overviewBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            overviewBmp.recycle()
        }.absolutePath

        val world = ImportedWorld(
            id = worldId,
            name = worldName,
            format = "Seed Overworld (${mode.label})",
            version = "1.26.23",
            gameMode = "Survival",
            spawnX = spawnX,
            spawnY = spawnY,
            spawnZ = spawnZ,
            chunkCount = coords.size,
            minChunkX = minCx,
            maxChunkX = maxCx,
            minChunkZ = minCz,
            maxChunkZ = maxCz,
            chunkCoords = coords,
            storageDir = worldDir.absolutePath,
            iconPath = overviewPath,
            overviewPath = overviewPath,
            totalBytes = 0L,
            importedAt = System.currentTimeMillis(),
            seed = seed
        )
        worldDao.upsert(ProjectSerializer.toWorldEntity(world))
        onProgress(ImportProgress("Complete", 1.0f, "Seed world ready!"))
        world
    }

    suspend fun loadChunksForWorld(
        world: ImportedWorld,
        coords: List<ChunkCoord>,
        onProgress: suspend (Float, String) -> Unit
    ): Map<ChunkCoord, ChunkData> = withContext(Dispatchers.IO) {
        val chunksDir = File(world.storageDir, "chunks")
        val result = LinkedHashMap<ChunkCoord, ChunkData>()
        coords.forEachIndexed { index, coord ->
            onProgress(
                (index + 1).toFloat() / coords.size.coerceAtLeast(1).toFloat(),
                "Loading chunk (${coord.x}, ${coord.z})..."
            )
            val chunk = loadOrGenerateChunk(world, chunksDir, coord)
            if (chunk != null) result[coord] = chunk
        }
        result
    }

    fun loadOrGenerateChunk(
        world: ImportedWorld,
        chunksDir: File,
        coord: ChunkCoord
    ): ChunkData? {
        val file = File(chunksDir, "${coord.key()}.chunk")
        WorldImporter.loadChunkFile(file)?.let { return it }
        val seed = world.seed ?: return null
        val generated = MinecraftSeedWorldGenerator.generateChunk(seed, coord.x, coord.z, world.seedGenMode())
        runCatching {
            if (!chunksDir.exists()) chunksDir.mkdirs()
            WorldImporter.saveChunkFile(file, generated)
        }
        return generated
    }

    suspend fun saveProject(project: ThumbnailProject) {
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        projectDao.upsert(
            ProjectEntity(
                id = updated.id,
                name = updated.name,
                worldId = updated.worldId,
                worldName = updated.worldName,
                sceneJson = ProjectSerializer.encodeProject(updated),
                previewPath = updated.previewPath,
                isFavorite = updated.isFavorite,
                updatedAt = updated.updatedAt
            )
        )
    }

    suspend fun getProject(id: String): ThumbnailProject? {
        return projectDao.getById(id)?.let(ProjectSerializer::decodeProject)
    }

    suspend fun renameProject(id: String, newName: String) {
        val existing = getProject(id) ?: return
        saveProject(existing.copy(name = newName.trim().ifEmpty { existing.name }))
    }

    suspend fun duplicateProject(id: String): ThumbnailProject? {
        val existing = getProject(id) ?: return null
        val copy = existing.copy(
            id = UUID.randomUUID().toString(),
            name = "${existing.name} (Copy)",
            updatedAt = System.currentTimeMillis()
        )
        saveProject(copy)
        return copy
    }

    suspend fun toggleProjectFavorite(id: String) {
        val existing = getProject(id) ?: return
        saveProject(existing.copy(isFavorite = !existing.isFavorite))
    }

    suspend fun deleteProject(id: String) {
        projectDao.deleteById(id)
    }

    suspend fun importSkinUri(uri: Uri, name: String, isSlim: Boolean): SkinAsset {
        val asset = withContext(Dispatchers.IO) {
            SkinManager.importSkinFromUri(context, uri, name, isSlim)
        }
        skinDao.upsert(SkinEntity(asset.id, asset.name, asset.filePath, asset.isSlim, asset.isFavorite, false))
        return asset
    }

    suspend fun saveCustomSkin(skin: SkinAsset) {
        skinDao.upsert(SkinEntity(skin.id, skin.name, skin.filePath, skin.isSlim, skin.isFavorite, skin.isBuiltIn))
    }

    suspend fun toggleSkinFavorite(skin: SkinAsset) {
        skinDao.upsert(SkinEntity(skin.id, skin.name, skin.filePath, skin.isSlim, !skin.isFavorite, skin.isBuiltIn))
    }

    suspend fun updatePreference(
        defaultResolution: String? = null,
        snapToGrid: Boolean? = null,
        showGridByDefault: Boolean? = null,
        autosaveEnabled: Boolean? = null,
        fontStyle: String? = null,
        texturePackName: String? = null,
        clearTexturePackName: Boolean = false
    ) {
        context.settingsDataStore.edit { p ->
            defaultResolution?.let { p[KEY_RES] = it }
            snapToGrid?.let { p[KEY_SNAP] = it }
            showGridByDefault?.let { p[KEY_GRID] = it }
            autosaveEnabled?.let { p[KEY_AUTOSAVE] = it }
            fontStyle?.let { p[KEY_FONT_STYLE] = it }
            if (clearTexturePackName) {
                p.remove(KEY_TEXTURE_PACK_NAME)
            } else {
                texturePackName?.let { p[KEY_TEXTURE_PACK_NAME] = it }
            }
        }
    }

    val templates: List<ThumbnailTemplate> = listOf(
        ThumbnailTemplate("cinematic_survival", "Survival Adventure", "Crisp daylight & dramatic angle", LightingPreset.BRIGHT_DAY, 42f, 24f, "SURVIVAL DAY 1", 0xFF2EE66B.toInt()),
        ThumbnailTemplate("sunset_build", "Golden Build Showcase", "Warm sunset rim light", LightingPreset.SUNSET, 62f, 20f, "EPIC BASE BUILD", 0xFFF59E0B.toInt()),
        ThumbnailTemplate("night_horror", "Hardcore Night", "High contrast moonlight & fog", LightingPreset.NIGHT, 28f, 18f, "DON'T LOOK BACK", 0xFFEF4444.toInt()),
        ThumbnailTemplate("studio_showcase", "Character Spotlight", "Soft studio lighting close-up", LightingPreset.SOFT_STUDIO, 16f, 14f, "NEW SKIN", 0xFF3B82F6.toInt()),
        ThumbnailTemplate("cinematic_ep", "Cinematic Episode", "Deep shadows & wide FOV", LightingPreset.CINEMATIC, 48f, 22f, "EPISODE #1", 0xFF2EE66B.toInt())
    )

    companion object {
        private val KEY_RES = stringPreferencesKey("default_res")
        private val KEY_SNAP = booleanPreferencesKey("snap_to_grid")
        private val KEY_GRID = booleanPreferencesKey("show_grid")
        private val KEY_AUTOSAVE = booleanPreferencesKey("autosave")
        private val KEY_FONT_STYLE = stringPreferencesKey("font_style")
        private val KEY_TEXTURE_PACK_NAME = stringPreferencesKey("texture_pack_name")

        @Volatile
        private var instance: StudioRepository? = null

        fun get(context: Context): StudioRepository {
            return instance ?: synchronized(this) {
                instance ?: StudioRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
