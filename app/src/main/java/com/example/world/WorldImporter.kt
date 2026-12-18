package com.example.world

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.BlockRegistry
import com.example.model.ChunkCoord
import com.example.model.ChunkData
import com.example.model.ImportProgress
import com.example.model.ImportedWorld
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min

class WorldImportException(message: String) : Exception(message)

object WorldImporter {

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        onProgress: suspend (ImportProgress) -> Unit
    ): ImportedWorld = withContext(Dispatchers.IO) {
        val displayName = queryFileName(context, uri) ?: "Imported World"
        val lowerName = displayName.lowercase()

        onProgress(ImportProgress("Validating file", 0.05f, "Checking $displayName..."))

        val worldId = UUID.randomUUID().toString()
        val worldDir = File(context.filesDir, "worlds/$worldId").apply { mkdirs() }
        val extractDir = File(worldDir, "raw").apply { mkdirs() }

        try {
            var totalUnzippedBytes = 0L
            var entryCount = 0

            val canonicalDest = extractDir.canonicalPath
            context.contentResolver.openInputStream(uri)?.use { rawIn ->
                val buffered = BufferedInputStream(rawIn, 64 * 1024)
                val zipIn = ZipInputStream(buffered)
                var entry = zipIn.nextEntry
                while (entry != null) {
                    val safeName = entry.name.replace('\\', '/').trimStart('/')
                    val target = File(extractDir, safeName)
                    val isSafe = safeName.isNotEmpty() &&
                        target.canonicalPath.startsWith(canonicalDest + File.separator)
                    if (isSafe) {
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            FileOutputStream(target).use { out ->
                                val buf = ByteArray(16 * 1024)
                                var read = zipIn.read(buf)
                                while (read != -1) {
                                    out.write(buf, 0, read)
                                    totalUnzippedBytes += read
                                    read = zipIn.read(buf)
                                }
                            }
                            entryCount++
                            if (entryCount % 10 == 0) {
                                onProgress(
                                    ImportProgress(
                                        "Extracting world archive",
                                        0.18f,
                                        "Extracted $entryCount files..."
                                    )
                                )
                            }
                        }
                    }
                    zipIn.closeEntry()
                    entry = zipIn.nextEntry
                }
            } ?: throw WorldImportException("Unable to open the selected file. Please check file access permissions.")

            if (entryCount == 0) {
                val hint = if (!lowerName.endsWith(".mcworld") && !lowerName.endsWith(".zip")) {
                    "Unsupported file format ($displayName). Please select a valid .mcworld or zipped Minecraft world archive."
                } else {
                    "The selected archive appears empty or corrupted."
                }
                throw WorldImportException(hint)
            }

            importExtractedDirectory(
                worldId = worldId,
                fallbackName = displayName.removeSuffix(".mcworld").removeSuffix(".zip"),
                worldDir = worldDir,
                extractDir = extractDir,
                totalBytes = totalUnzippedBytes,
                onProgress = onProgress
            )
        } catch (e: WorldImportException) {
            worldDir.deleteRecursively()
            throw e
        } catch (e: Exception) {
            worldDir.deleteRecursively()
            throw WorldImportException("Failed to import world: ${e.message ?: "Corrupted or unsupported archive"}")
        }
    }

    suspend fun importFromDirectory(
        context: Context,
        sourceDir: File,
        onProgress: suspend (ImportProgress) -> Unit
    ): ImportedWorld = withContext(Dispatchers.IO) {
        val worldId = UUID.randomUUID().toString()
        val worldDir = File(context.filesDir, "worlds/$worldId").apply { mkdirs() }
        val extractDir = File(worldDir, "raw").apply { mkdirs() }
        try {
            onProgress(ImportProgress("Scanning folder", 0.1f, "Copying world data..."))
            var totalBytes = 0L
            sourceDir.walkTopDown().forEach { f ->
                if (f.isFile) {
                    val rel = f.relativeTo(sourceDir).path
                    val dst = File(extractDir, rel)
                    dst.parentFile?.mkdirs()
                    f.copyTo(dst, overwrite = true)
                    totalBytes += f.length()
                }
            }
            importExtractedDirectory(
                worldId = worldId,
                fallbackName = sourceDir.name,
                worldDir = worldDir,
                extractDir = extractDir,
                totalBytes = totalBytes,
                onProgress = onProgress
            )
        } catch (e: WorldImportException) {
            worldDir.deleteRecursively()
            throw e
        } catch (e: Exception) {
            worldDir.deleteRecursively()
            throw WorldImportException("Failed to import world folder: ${e.message}")
        }
    }

    private suspend fun importExtractedDirectory(
        worldId: String,
        fallbackName: String,
        worldDir: File,
        extractDir: File,
        totalBytes: Long,
        onProgress: suspend (ImportProgress) -> Unit
    ): ImportedWorld {
        onProgress(ImportProgress("Identifying format", 0.25f, "Inspecting level.dat and chunk database..."))

        // Some .mcworld zips wrap contents inside one top-level folder
        val rootDir = findWorldRoot(extractDir)
            ?: throw WorldImportException("No valid Minecraft world structure found (missing level.dat, db/, or region/).")

        val levelNameFile = File(rootDir, "levelname.txt")
        val levelDatFile = File(rootDir, "level.dat")
        val dbDir = File(rootDir, "db")
        val regionDir = File(rootDir, "region")

        val isBedrock = dbDir.isDirectory && dbDir.listFiles()?.isNotEmpty() == true
        val isJava = !isBedrock && regionDir.isDirectory && regionDir.listFiles()?.any { it.name.endsWith(".mca") } == true

        if (!isBedrock && !isJava) {
            throw WorldImportException("World database not found. Expected Bedrock 'db/' or Java 'region/' folder.")
        }

        // Parse metadata strictly from actual files without inventing anything
        var worldName = if (levelNameFile.isFile) {
            levelNameFile.readText(Charsets.UTF_8).trim().ifEmpty { fallbackName }
        } else fallbackName
        var version: String? = null
        var gameMode: String? = null
        var seed: Long? = null
        var spawnX = 0
        var spawnY = 64
        var spawnZ = 0

        if (levelDatFile.isFile) {
            val bytes = levelDatFile.readBytes()
            val nbt = if (isBedrock) {
                NbtReader.readBedrockLevelDat(bytes)
            } else {
                val gunzipped = try {
                    GZIPInputStream(bytes.inputStream()).use { it.readBytes() }
                } catch (_: Exception) { bytes }
                NbtReader.readRootCompound(gunzipped, 0, littleEndian = false)?.first?.getCompound("Data")
                    ?: NbtReader.readRootCompound(gunzipped, 0, littleEndian = false)?.first
            }

            if (nbt != null) {
                nbt.getString("LevelName")?.takeIf { it.isNotBlank() }?.let { worldName = it }
                spawnX = nbt.getInt("SpawnX") ?: spawnX
                spawnY = nbt.getInt("SpawnY") ?: spawnY
                spawnZ = nbt.getInt("SpawnZ") ?: spawnZ
                seed = nbt.getLong("RandomSeed")
                    ?: nbt.getCompound("WorldGenSettings")?.getLong("seed")

                val gt = nbt.getInt("GameType")
                gameMode = when (gt) {
                    0 -> "Survival"
                    1 -> "Creative"
                    2 -> "Adventure"
                    3 -> "Spectator"
                    else -> null
                }

                val verList = nbt.getList("lastOpenedWithVersion")
                    ?: nbt.getList("MinimumCompatibleClientVersion")
                if (verList != null && verList.items.isNotEmpty()) {
                    val parts = verList.items.mapNotNull { (it as? NbtTag.IntTag)?.value }
                    if (parts.isNotEmpty()) {
                        version = parts.take(3).joinToString(".")
                    }
                } else {
                    nbt.getCompound("Version")?.getString("Name")?.let { version = it }
                }
            }
        }

        onProgress(ImportProgress("Scanning chunks", 0.42f, "Decoding terrain and block palettes..."))

        val chunks: Map<ChunkCoord, ChunkData> = if (isBedrock) {
            BedrockChunkDecoder.decodeBedrockDb(dbDir) { count ->
                // Lightweight progress callback on background thread
            }
        } else {
            BedrockChunkDecoder.decodeJavaRegionFiles(regionDir)
        }

        if (chunks.isEmpty()) {
            throw WorldImportException(
                "World metadata was found, but no decodable Overworld chunks were present in this archive."
            )
        }

        onProgress(ImportProgress("Saving chunk cache", 0.72f, "Found ${chunks.size} chunks. Caching previews..."))

        val chunksDir = File(worldDir, "chunks").apply { mkdirs() }
        val previewsDir = File(worldDir, "previews").apply { mkdirs() }

        val minCx = chunks.keys.minOf { it.x }
        val maxCx = chunks.keys.maxOf { it.x }
        val minCz = chunks.keys.minOf { it.z }
        val maxCz = chunks.keys.maxOf { it.z }

        // Save each chunk + generate seamless 16x16 contour-relieved preview
        var saved = 0
        for ((coord, chunkData) in chunks) {
            saveChunkFile(File(chunksDir, "${coord.key()}.chunk"), chunkData)
            val previewBmp = renderChunkTopDownBitmap(chunks, coord, chunkData)
            FileOutputStream(File(previewsDir, "${coord.key()}.png")).use { out ->
                previewBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            previewBmp.recycle()
            saved++
            if (saved % 25 == 0) {
                val frac = 0.72f + 0.18f * (saved.toFloat() / chunks.size.toFloat())
                onProgress(ImportProgress("Generating chunk previews", frac, "Processed $saved / ${chunks.size} chunks"))
            }
        }

        onProgress(ImportProgress("Building 2D overview", 0.92f, "Rendering 2D world map..."))

        val overviewPath = File(worldDir, "overview.png").also { outFile ->
            val overviewBmp = buildOverviewBitmap(chunks, minCx, maxCx, minCz, maxCz)
            FileOutputStream(outFile).use { out ->
                overviewBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            overviewBmp.recycle()
        }.absolutePath

        val iconFile = File(rootDir, "world_icon.jpeg").takeIf { it.isFile }
            ?: File(rootDir, "world_icon.png").takeIf { it.isFile }
        val savedIconPath = iconFile?.let { src ->
            val dst = File(worldDir, "world_icon.png")
            src.copyTo(dst, overwrite = true)
            dst.absolutePath
        } ?: overviewPath

        // Remove temporary raw extracted LevelDB files now that chunk cache + overview are persisted
        extractDir.deleteRecursively()

        onProgress(ImportProgress("Complete", 1.0f, "World ready!"))

        return ImportedWorld(
            id = worldId,
            name = worldName,
            format = if (isBedrock) "Bedrock .mcworld" else "Java Region",
            version = version,
            gameMode = gameMode,
            spawnX = spawnX,
            spawnY = spawnY,
            spawnZ = spawnZ,
            chunkCount = chunks.size,
            minChunkX = minCx,
            maxChunkX = maxCx,
            minChunkZ = minCz,
            maxChunkZ = maxCz,
            chunkCoords = chunks.keys.sortedWith(compareBy<ChunkCoord> { it.z }.thenBy { it.x }),
            storageDir = worldDir.absolutePath,
            iconPath = savedIconPath,
            overviewPath = overviewPath,
            totalBytes = totalBytes,
            importedAt = System.currentTimeMillis(),
            seed = seed
        )
    }

    private fun findWorldRoot(dir: File): File? {
        if (File(dir, "db").isDirectory || File(dir, "region").isDirectory) {
            return dir
        }
        val children = dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith("__") } ?: return null
        for (child in children) {
            findWorldRoot(child)?.let { return it }
        }
        if (File(dir, "level.dat").isFile) return dir
        return null
    }

    fun saveChunkFile(file: File, chunk: ChunkData) {
        DataOutputStream(GZIPOutputStream(BufferedOutputStream(FileOutputStream(file)))).use { dos ->
            dos.writeInt(chunk.coord.x)
            dos.writeInt(chunk.coord.z)
            dos.writeInt(chunk.minY)
            dos.writeInt(chunk.maxY)
            dos.writeInt(chunk.blocks.size)
            for (b in chunk.blocks) {
                dos.writeShort(b.toInt())
            }
        }
    }

    fun loadChunkFile(file: File): ChunkData? {
        if (!file.isFile) return null
        return try {
            DataInputStream(GZIPInputStream(BufferedInputStream(FileInputStream(file)))).use { dis ->
                val cx = dis.readInt()
                val cz = dis.readInt()
                val minY = dis.readInt()
                val maxY = dis.readInt()
                val len = dis.readInt()
                val arr = ShortArray(len) { dis.readShort() }
                ChunkData(ChunkCoord(cx, cz), minY, maxY, arr)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun mapSurfaceHeightAndBlock(chunk: ChunkData, lx: Int, lz: Int): Pair<Int, Short> {
        for (y in chunk.maxY downTo chunk.minY) {
            val id = chunk.getBlock(lx, y, lz)
            if (id != BlockRegistry.AIR) {
                if (BlockRegistry.isNonCubeMesh(id)) {
                    // Use solid ground beneath single-block flowers/grass/torches so meadows stay green on 2D map
                    for (sub in (y - 1) downTo (y - 3).coerceAtLeast(chunk.minY)) {
                        val under = chunk.getBlock(lx, sub, lz)
                        if (under != BlockRegistry.AIR && !BlockRegistry.isNonCubeMesh(under)) {
                            return sub to under
                        }
                    }
                }
                return y to id
            }
        }
        return chunk.minY to BlockRegistry.AIR
    }

    private fun sampleSurfaceAcrossChunks(
        chunks: Map<ChunkCoord, ChunkData>,
        wx: Int,
        wz: Int
    ): Pair<Int, Short> {
        val cx = Math.floorDiv(wx, 16)
        val cz = Math.floorDiv(wz, 16)
        val c = chunks[ChunkCoord(cx, cz)] ?: return 64 to BlockRegistry.AIR
        return mapSurfaceHeightAndBlock(c, Math.floorMod(wx, 16), Math.floorMod(wz, 16))
    }

    fun renderChunkTopDownBitmap(
        chunks: Map<ChunkCoord, ChunkData>,
        coord: ChunkCoord,
        chunk: ChunkData
    ): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val baseWx = coord.x * 16
        val baseWz = coord.z * 16

        for (lz in 0 until 16) {
            val wz = baseWz + lz
            for (lx in 0 until 16) {
                val wx = baseWx + lx
                val (y, blockId) = mapSurfaceHeightAndBlock(chunk, lx, lz)
                if (blockId == BlockRegistry.AIR) {
                    bmp.setPixel(lx, lz, Color.rgb(22, 28, 25))
                    continue
                }

                if (blockId == BlockRegistry.WATER) {
                    // Water bathymetry shading by depth below water surface
                    var depth = 0
                    var scanY = y - 1
                    while (scanY >= chunk.minY && depth < 14) {
                        val under = chunk.getBlock(lx, scanY, lz)
                        if (under != BlockRegistry.WATER && under != BlockRegistry.AIR) break
                        depth++
                        scanY--
                    }
                    val depthDark = (depth * 5).coerceIn(0, 62)
                    val r = (40 - depthDark * 0.45f).toInt().coerceIn(8, 255)
                    val g = (118 - depthDark * 0.9f).toInt().coerceIn(28, 255)
                    val b = (224 - depthDark * 0.65f).toInt().coerceIn(115, 255)
                    bmp.setPixel(lx, lz, Color.rgb(r, g, b))
                    continue
                }

                val baseColor = BlockRegistry.get(blockId).mapColorArgb
                val (northY, northId) = sampleSurfaceAcrossChunks(chunks, wx, wz - 1)
                val (westY, westId) = sampleSurfaceAcrossChunks(chunks, wx - 1, wz)

                val dN = if (northId != BlockRegistry.AIR) (y - northY).coerceIn(-4, 4) else 0
                val dW = if (westId != BlockRegistry.AIR) (y - westY).coerceIn(-4, 4) else 0
                var shade = (dN + dW) * 8

                // Crisp stepped topographic contour edge every 3 blocks of elevation (cubiomes / mcseedmap look)
                val band = Math.floorDiv(y, 3)
                val bandN = if (northId != BlockRegistry.AIR) Math.floorDiv(northY, 3) else band
                val bandW = if (westId != BlockRegistry.AIR) Math.floorDiv(westY, 3) else band
                if (band != bandN || band != bandW) {
                    shade -= 16
                }

                val altBoost = ((y - 64) / 6).coerceIn(-12, 18)
                val r = (Color.red(baseColor) + shade + altBoost).coerceIn(0, 255)
                val g = (Color.green(baseColor) + shade + altBoost).coerceIn(0, 255)
                val b = (Color.blue(baseColor) + shade + altBoost).coerceIn(0, 255)
                bmp.setPixel(lx, lz, Color.rgb(r, g, b))
            }
        }
        return bmp
    }

    fun buildOverviewBitmap(
        chunks: Map<ChunkCoord, ChunkData>,
        minCx: Int,
        maxCx: Int,
        minCz: Int,
        maxCz: Int
    ): Bitmap {
        val spanX = (maxCx - minCx + 1).coerceIn(1, 64)
        val spanZ = (maxCz - minCz + 1).coerceIn(1, 64)
        val cellPx = max(4, min(16, 512 / max(spanX, spanZ)))
        val bmp = Bitmap.createBitmap(spanX * cellPx, spanZ * cellPx, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(16, 21, 19))
        for ((coord, chunk) in chunks) {
            val ox = coord.x - minCx
            val oz = coord.z - minCz
            if (ox !in 0 until spanX || oz !in 0 until spanZ) continue
            for (pz in 0 until cellPx) {
                val lz = (pz * 16) / cellPx
                for (px in 0 until cellPx) {
                    val lx = (px * 16) / cellPx
                    val (y, id) = mapSurfaceHeightAndBlock(chunk, lx, lz)
                    if (id != BlockRegistry.AIR) {
                        val base = BlockRegistry.get(id).mapColorArgb
                        val alt = ((y - 64) / 5).coerceIn(-18, 22)
                        val r = (Color.red(base) + alt).coerceIn(0, 255)
                        val g = (Color.green(base) + alt).coerceIn(0, 255)
                        val b = (Color.blue(base) + alt).coerceIn(0, 255)
                        bmp.setPixel(ox * cellPx + px, oz * cellPx + pz, Color.rgb(r, g, b))
                    }
                }
            }
        }
        return bmp
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }
}
