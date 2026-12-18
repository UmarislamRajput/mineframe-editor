package com.example.textures

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.BlockRegistry
import com.example.model.ItemType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.CookieHandler
import java.net.CookieManager
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.ZipInputStream
import kotlin.math.abs

data class TexturePackInfo(
    val name: String,
    val matchedBlockCount: Int,
    val matchedItemCount: Int
)

/**
 * Unzips and indexes Minecraft Java (.zip) and Bedrock (.mcpack / .zip) texture packs
 * from either local storage URIs or HTTPS / Google Drive share links.
 */
object TexturePackManager {

    private const val BUNDLED_ASSET_ROOT = "default_textures"

    private fun packDir(context: Context): File = File(context.filesDir, "texture_pack/active")

    fun hasActivePack(context: Context): Boolean {
        val dir = packDir(context)
        return dir.isDirectory && (dir.listFiles()?.isNotEmpty() == true)
    }

    fun hasBundledDefaultPack(context: Context): Boolean {
        return runCatching {
            context.assets.open("$BUNDLED_ASSET_ROOT/textures/block/stone.png").close()
            true
        }.getOrDefault(false)
    }

    fun hasAnyPack(context: Context): Boolean = hasActivePack(context) || hasBundledDefaultPack(context)

    fun clearActivePack(context: Context) {
        packDir(context).deleteRecursively()
        BlockTextureAtlas.reloadFromDisk(context)
    }

    suspend fun importFromUri(context: Context, uri: Uri): TexturePackInfo = withContext(Dispatchers.IO) {
        val displayName = queryFileName(context, uri)
            ?.removeSuffix(".zip")
            ?.removeSuffix(".mcpack")
            ?.ifBlank { "Custom Texture Pack" }
            ?: "Custom Texture Pack"

        val targetDir = packDir(context)
        val staging = File(context.cacheDir, "tp_stage_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            var count = 0
            context.contentResolver.openInputStream(uri)?.use { raw ->
                count = unzipFilteredTextures(BufferedInputStream(raw, 64 * 1024), staging)
            } ?: error("Cannot open selected texture archive.")

            if (count == 0) {
                error("No Minecraft textures (.png) found inside this archive.")
            }

            targetDir.deleteRecursively()
            targetDir.parentFile?.mkdirs()
            staging.copyRecursively(targetDir, overwrite = true)

            val info = summarizePack(targetDir, displayName)
            File(targetDir, "pack_name.txt").writeText(info.name)
            BlockTextureAtlas.reloadFromDisk(context)
            info
        } finally {
            staging.deleteRecursively()
        }
    }

    suspend fun importFromUrl(context: Context, rawUrl: String): TexturePackInfo = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            error("Enter a valid HTTPS or Google Drive link.")
        }

        val tempZip = File(context.cacheDir, "tp_dl_${System.currentTimeMillis()}.zip")
        val staging = File(context.cacheDir, "tp_stage_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val resolvedName = downloadArchiveWithDriveSupport(trimmed, tempZip)
            var count = 0
            tempZip.inputStream().use { fis ->
                count = unzipFilteredTextures(BufferedInputStream(fis, 64 * 1024), staging)
            }
            if (count == 0) {
                error("Downloaded file is not a valid Minecraft texture .zip/.mcpack (no textures found).")
            }

            val targetDir = packDir(context)
            targetDir.deleteRecursively()
            targetDir.parentFile?.mkdirs()
            staging.copyRecursively(targetDir, overwrite = true)

            val info = summarizePack(targetDir, resolvedName)
            File(targetDir, "pack_name.txt").writeText(info.name)
            BlockTextureAtlas.reloadFromDisk(context)
            info
        } finally {
            tempZip.delete()
            staging.deleteRecursively()
        }
    }

    fun getActivePackName(context: Context): String? {
        val f = File(packDir(context), "pack_name.txt")
        return if (f.isFile) f.readText().trim().ifEmpty { null } else null
    }

    private fun downloadArchiveWithDriveSupport(rawUrl: String, outFile: File): String {
        val cookieManager = CookieManager()
        CookieHandler.setDefault(cookieManager)

        val driveId = extractGoogleDriveFileId(rawUrl)
        val initialUrl = if (driveId != null) {
            "https://drive.usercontent.google.com/download?id=$driveId&export=download&confirm=t"
        } else rawUrl

        var currentUrl = initialUrl
        var fallbackName = "Downloaded Texture Pack"

        for (attempt in 0..3) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 20_000
                readTimeout = 45_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android) MineFrameEditor/1.0")
            }
            conn.connect()
            val code = conn.responseCode
            val contentType = (conn.contentType ?: "").lowercase()
            val disp = conn.getHeaderField("Content-Disposition")
            extractFilenameFromDisposition(disp)?.let { fallbackName = it }

            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (!loc.isNullOrBlank()) {
                    currentUrl = loc
                    continue
                }
            }

            if (contentType.contains("text/html")) {
                val html = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val nextDriveUrl = extractDriveConfirmUrl(html, driveId)
                if (nextDriveUrl != null) {
                    currentUrl = nextDriveUrl
                    continue
                }
                error("Google Drive link requires public sharing ('Anyone with the link') or direct .zip URL.")
            }

            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { out ->
                    input.copyTo(out, 32 * 1024)
                }
            }
            conn.disconnect()
            return fallbackName.removeSuffix(".zip").removeSuffix(".mcpack").ifBlank { "Minecraft Texture Pack" }
        }
        error("Too many redirects while downloading texture pack.")
    }

    private fun extractGoogleDriveFileId(url: String): String? {
        Regex("drive\\.google\\.com/file/d/([a-zA-Z0-9_-]+)").find(url)?.groupValues?.getOrNull(1)?.let { return it }
        Regex("[?&]id=([a-zA-Z0-9_-]+)").find(url)?.takeIf { url.contains("drive.google.com", ignoreCase = true) }
            ?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    private fun extractDriveConfirmUrl(html: String, driveId: String?): String? {
        val actionMatch = Regex("action=\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
        val confirmMatch = Regex("name=\"confirm\"\\s+value=\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
            ?: Regex("confirm=([0-9A-Za-z_-]+)").find(html)?.groupValues?.getOrNull(1)
        val uuidMatch = Regex("name=\"uuid\"\\s+value=\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
        val id = driveId ?: Regex("name=\"id\"\\s+value=\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
        if (id != null && confirmMatch != null) {
            val base = actionMatch?.replace("&amp;", "&") ?: "https://drive.usercontent.google.com/download"
            val sep = if (base.contains('?')) '&' else '?'
            return buildString {
                append(base)
                append("${sep}id=${URLEncoder.encode(id, "UTF-8")}")
                append("&export=download")
                append("&confirm=${URLEncoder.encode(confirmMatch, "UTF-8")}")
                if (uuidMatch != null) append("&uuid=${URLEncoder.encode(uuidMatch, "UTF-8")}")
            }
        }
        return null
    }

    private fun extractFilenameFromDisposition(disp: String?): String? {
        if (disp == null) return null
        val match = Regex("filename\\*?=(?:UTF-8'')?\"?([^\";]+)\"?").find(disp)
        return match?.groupValues?.getOrNull(1)?.trim()
    }

    private fun unzipFilteredTextures(bufferedIn: BufferedInputStream, targetDir: File): Int {
        var count = 0
        val canonicalRoot = targetDir.canonicalPath
        val zipIn = ZipInputStream(bufferedIn)
        var entry = zipIn.nextEntry
        while (entry != null) {
            val safeName = entry.name.replace('\\', '/').trimStart('/')
            val lower = safeName.lowercase()
            if (!entry.isDirectory && safeName.isNotEmpty() &&
                (lower.endsWith(".png") || lower.endsWith(".mcmeta") || lower.endsWith("manifest.json"))
            ) {
                val outFile = File(targetDir, safeName)
                if (outFile.canonicalPath.startsWith(canonicalRoot + File.separator)) {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { out ->
                        zipIn.copyTo(out, 16 * 1024)
                    }
                    if (lower.endsWith(".png")) count++
                }
            }
            zipIn.closeEntry()
            entry = zipIn.nextEntry
        }
        return count
    }

    class PackLookup internal constructor(
        private val context: Context,
        private val diskIndex: Map<String, File>
    ) {
        fun decode(folders: List<String>, names: List<String>): Bitmap? {
            if (diskIndex.isNotEmpty()) {
                findTextureFile(diskIndex, folders, names)?.let { f ->
                    BitmapFactory.decodeFile(f.absolutePath)?.let { return it }
                }
            }
            for (folder in folders) {
                val assetFolder = when (folder) {
                    "block", "blocks" -> "textures/block"
                    "item", "items" -> "textures/item"
                    "entity" -> "textures/entity"
                    else -> "textures/$folder"
                }
                for (name in names) {
                    val path = "$BUNDLED_ASSET_ROOT/$assetFolder/$name.png"
                    val bmp = runCatching {
                        context.assets.open(path).use { BitmapFactory.decodeStream(it) }
                    }.getOrNull()
                    if (bmp != null) return bmp
                }
            }
            return null
        }

        fun decodeExactAssetOrDisk(relativePath: String): Bitmap? {
            if (diskIndex.isNotEmpty()) {
                val lower = relativePath.lowercase()
                diskIndex[lower]?.let { f ->
                    BitmapFactory.decodeFile(f.absolutePath)?.let { return it }
                }
                val fileName = relativePath.substringAfterLast('/').lowercase()
                diskIndex.entries.firstOrNull { it.key.endsWith("/$fileName") }?.value?.let { f ->
                    BitmapFactory.decodeFile(f.absolutePath)?.let { return it }
                }
            }
            return runCatching {
                context.assets.open("$BUNDLED_ASSET_ROOT/$relativePath").use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }

    fun openLookup(context: Context): PackLookup {
        val dir = packDir(context)
        val index = if (dir.isDirectory) indexPackPngs(dir) else emptyMap()
        return PackLookup(context, index)
    }

    private fun indexPackPngs(dir: File): Map<String, File> {
        if (!dir.isDirectory) return emptyMap()
        val map = HashMap<String, File>(512)
        dir.walkTopDown().forEach { f ->
            if (f.isFile && f.extension.equals("png", ignoreCase = true)) {
                val rel = f.relativeTo(dir).path.replace('\\', '/').lowercase()
                map[rel] = f
                val parentName = f.parentFile?.name?.lowercase() ?: ""
                val key = "$parentName/${f.nameWithoutExtension.lowercase()}"
                if (!map.containsKey(key)) map[key] = f
            }
        }
        return map
    }

    private fun findTextureFile(index: Map<String, File>, folders: List<String>, names: List<String>): File? {
        for (name in names) {
            for ((rel, file) in index) {
                if (folders.any { rel.contains("/$it/$name.png") || rel.startsWith("$it/$name.png") }) {
                    return file
                }
            }
            for (folder in folders) {
                index["$folder/$name"]?.let { return it }
            }
        }
        return null
    }

    private fun summarizePack(dir: File, fallbackName: String): TexturePackInfo {
        val index = indexPackPngs(dir)
        val manifest = File(dir, "manifest.json").takeIf { it.isFile }
            ?: dir.walkTopDown().firstOrNull { it.name.equals("manifest.json", true) }
        val packName = manifest?.let {
            runCatching {
                val text = it.readText()
                Regex("\"name\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.getOrNull(1)
            }.getOrNull()
        }?.takeIf { it.isNotBlank() && !it.startsWith("pack.") } ?: fallbackName

        var blockMatches = 0
        for (tile in 0 until BlockTextureAtlas.GRID_COUNT * BlockTextureAtlas.GRID_COUNT) {
            val (folders, names) = tileCandidates(tile)
            if (names.isNotEmpty() && findTextureFile(index, folders, names) != null) blockMatches++
        }
        var itemMatches = 0
        for (item in ItemType.entries) {
            val (folders, names) = itemCandidates(item)
            if (findTextureFile(index, folders, names) != null) itemMatches++
        }
        return TexturePackInfo(packName, blockMatches, itemMatches)
    }

    fun loadTileBitmap(lookup: PackLookup, tile: Int, tileSize: Int): Bitmap? {
        val (folders, names) = tileCandidates(tile)
        if (names.isEmpty()) return null
        val raw = lookup.decode(folders, names) ?: return null

        // Handle animated vertical strips (e.g., water_still.png / lava_still.png) by taking top square frame
        val frameW = raw.width
        val frameH = if (raw.height > raw.width && raw.height % raw.width == 0) raw.width else raw.height
        val cropped = if (frameH != raw.height) Bitmap.createBitmap(raw, 0, 0, frameW, frameH) else raw
        val scaled = Bitmap.createScaledBitmap(cropped, tileSize, tileSize, false)
        if (cropped !== raw) cropped.recycle()
        raw.recycle()

        if (tile == BlockRegistry.TILE_GRASS_SIDE) {
            lookup.decode(listOf("block", "blocks"), listOf("grass_block_side_overlay", "grass_side_overlay"))?.let { ovRaw ->
                val ovScaled = Bitmap.createScaledBitmap(ovRaw, tileSize, tileSize, false)
                ovRaw.recycle()
                compositeTintedOverlay(scaled, ovScaled, 0xFF6BB843.toInt())
                ovScaled.recycle()
            }
        } else if (
            tile == BlockRegistry.TILE_GRASS_TOP ||
            tile == BlockRegistry.TILE_OAK_LEAVES ||
            tile == BlockRegistry.TILE_SPRUCE_LEAVES ||
            tile == BlockRegistry.TILE_WATER
        ) {
            val tint = when (tile) {
                BlockRegistry.TILE_GRASS_TOP -> 0xFF6BB843.toInt()
                BlockRegistry.TILE_SPRUCE_LEAVES -> 0xFF4B8453.toInt()
                BlockRegistry.TILE_WATER -> 0xFF3F76E4.toInt()
                else -> 0xFF59A93D.toInt()
            }
            if (isMostlyGreyscale(scaled)) {
                applyMultiplyTint(scaled, tint)
            }
        }
        return scaled
    }

    fun loadItemBitmapFromPack(context: Context, item: ItemType, size: Int = 48): Bitmap? {
        val lookup = openLookup(context)
        if (item == ItemType.SHIELD) {
            val planks = lookup.decode(listOf("block", "blocks"), listOf("oak_planks", "planks_oak"))
            val iron = lookup.decode(listOf("block", "blocks"), listOf("iron_block"))
            if (planks != null && iron != null) {
                val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val pScaled = Bitmap.createScaledBitmap(planks, size, size, false)
                val iScaled = Bitmap.createScaledBitmap(iron, size, size, false)
                planks.recycle(); iron.recycle()
                val pad = size / 6
                for (y in pad until size - pad / 2) {
                    for (x in pad * 2 until size - pad * 2) {
                        val border = y == pad || y == size - pad / 2 - 1 || x == pad * 2 || x == size - pad * 2 - 1
                        val boss = x in (size / 2 - 3)..(size / 2 + 2) && y in (size / 2 - 4)..(size / 2 + 4)
                        bmp.setPixel(x, y, if (border || boss) iScaled.getPixel(x, y) else pScaled.getPixel(x, y))
                    }
                }
                pScaled.recycle(); iScaled.recycle()
                return bmp
            }
        }
        val (folders, names) = itemCandidates(item)
        val raw = lookup.decode(folders, names) ?: return null
        val scaled = Bitmap.createScaledBitmap(raw, size, size, false)
        raw.recycle()
        return scaled
    }

    fun loadMobHeadBitmapFromPack(context: Context, mobName: String, size: Int = 48): Bitmap? {
        val lookup = openLookup(context)
        val relPath = when (mobName.uppercase()) {
            "CREEPER" -> "textures/entity/creeper/creeper.png"
            "ZOMBIE" -> "textures/entity/zombie/zombie.png"
            "SKELETON" -> "textures/entity/skeleton/skeleton.png"
            "ENDERMAN" -> "textures/entity/enderman/enderman.png"
            "SPIDER" -> "textures/entity/spider/spider.png"
            "PIG" -> "textures/entity/pig/pig_temperate.png"
            "COW" -> "textures/entity/cow/cow_temperate.png"
            "SHEEP" -> "textures/entity/sheep/sheep.png"
            "CHICKEN" -> "textures/entity/chicken/chicken_temperate.png"
            "STEVE" -> "textures/entity/player/wide/steve.png"
            "ALEX" -> "textures/entity/player/slim/alex.png"
            else -> return null
        }
        val sheet = lookup.decodeExactAssetOrDisk(relPath) ?: return null
        // Vanilla entity head front face in 64x64 / 64x32 skin UV layout: (8, 8) .. (16, 16)
        val unitX = (sheet.width / 8).coerceAtLeast(1)
        val unitY = if (sheet.height == sheet.width) (sheet.height / 8).coerceAtLeast(1) else (sheet.height / 4).coerceAtLeast(1)
        val x0 = unitX.coerceAtMost(sheet.width - 1)
        val y0 = unitY.coerceAtMost(sheet.height - 1)
        val w = unitX.coerceAtMost(sheet.width - x0)
        val h = unitY.coerceAtMost(sheet.height - y0)
        if (w <= 0 || h <= 0) {
            sheet.recycle()
            return null
        }
        val headCrop = Bitmap.createBitmap(sheet, x0, y0, w, h)
        sheet.recycle()
        val scaled = Bitmap.createScaledBitmap(headCrop, size, size, false)
        headCrop.recycle()
        return scaled
    }

    fun loadPropBitmapFromPack(context: Context, propName: String, size: Int = 48): Bitmap? {
        val lookup = openLookup(context)
        val relPath = when (propName.uppercase()) {
            "LANTERN" -> "textures/item/lantern.png"
            "CAMPFIRE" -> "textures/item/campfire.png"
            "ARMOR_STAND" -> "textures/item/armor_stand.png"
            "OAK_DOOR" -> "textures/item/oak_door.png"
            else -> return null
        }
        val raw = lookup.decodeExactAssetOrDisk(relPath) ?: return null
        val scaled = Bitmap.createScaledBitmap(raw, size, size, false)
        raw.recycle()
        return scaled
    }

    private fun isMostlyGreyscale(bmp: Bitmap): Boolean {
        var satSum = 0
        var count = 0
        for (y in 0 until bmp.height step 2) {
            for (x in 0 until bmp.width step 2) {
                val p = bmp.getPixel(x, y)
                if (Color.alpha(p) < 30) continue
                val r = Color.red(p); val g = Color.green(p); val b = Color.blue(p)
                satSum += maxOf(abs(r - g), abs(g - b), abs(r - b))
                count++
            }
        }
        return count > 0 && (satSum / count) < 14
    }

    private fun applyMultiplyTint(bmp: Bitmap, tint: Int) {
        val tr = Color.red(tint) / 255f
        val tg = Color.green(tint) / 255f
        val tb = Color.blue(tint) / 255f
        for (y in 0 until bmp.height) {
            for (x in 0 until bmp.width) {
                val p = bmp.getPixel(x, y)
                val a = Color.alpha(p)
                if (a == 0) continue
                val r = (Color.red(p) * tr).toInt().coerceIn(0, 255)
                val g = (Color.green(p) * tg).toInt().coerceIn(0, 255)
                val b = (Color.blue(p) * tb).toInt().coerceIn(0, 255)
                bmp.setPixel(x, y, Color.argb(a, r, g, b))
            }
        }
    }

    private fun compositeTintedOverlay(base: Bitmap, overlay: Bitmap, tint: Int) {
        val tr = Color.red(tint) / 255f
        val tg = Color.green(tint) / 255f
        val tb = Color.blue(tint) / 255f
        for (y in 0 until base.height) {
            for (x in 0 until base.width) {
                val op = overlay.getPixel(x, y)
                val oa = Color.alpha(op)
                if (oa > 24) {
                    val or = (Color.red(op) * tr).toInt().coerceIn(0, 255)
                    val og = (Color.green(op) * tg).toInt().coerceIn(0, 255)
                    val ob = (Color.blue(op) * tb).toInt().coerceIn(0, 255)
                    base.setPixel(x, y, Color.argb(255, or, og, ob))
                }
            }
        }
    }

    private fun itemCandidates(item: ItemType): Pair<List<String>, List<String>> {
        val folders = listOf("item", "items", "block", "blocks")
        val names = when (item) {
            ItemType.DIAMOND_SWORD -> listOf("diamond_sword")
            ItemType.IRON_SWORD -> listOf("iron_sword")
            ItemType.NETHERITE_SWORD -> listOf("netherite_sword")
            ItemType.DIAMOND_PICKAXE -> listOf("diamond_pickaxe")
            ItemType.IRON_AXE -> listOf("iron_axe")
            ItemType.WOODEN_SHOVEL -> listOf("wooden_shovel", "wood_shovel")
            ItemType.BOW -> listOf("bow", "bow_standby")
            ItemType.SHIELD -> listOf("shield", "shield_base")
            ItemType.GOLDEN_APPLE -> listOf("golden_apple", "apple_golden")
            ItemType.TORCH -> listOf("torch", "torch_on")
            ItemType.TOTEM -> listOf("totem_of_undying", "totem")
        }
        return folders to names
    }

    private fun tileCandidates(tile: Int): Pair<List<String>, List<String>> {
        val folders = listOf("block", "blocks")
        val names = when (tile) {
            BlockRegistry.TILE_GRASS_TOP -> listOf("grass_block_top", "grass_top", "grass_carried")
            BlockRegistry.TILE_GRASS_SIDE -> listOf("grass_block_side", "grass_side", "grass_side_carried")
            BlockRegistry.TILE_DIRT -> listOf("dirt")
            BlockRegistry.TILE_STONE -> listOf("stone")
            BlockRegistry.TILE_COBBLESTONE -> listOf("cobblestone")
            BlockRegistry.TILE_OAK_LOG_SIDE -> listOf("oak_log", "log_oak")
            BlockRegistry.TILE_OAK_LOG_TOP -> listOf("oak_log_top", "log_oak_top")
            BlockRegistry.TILE_OAK_PLANKS -> listOf("oak_planks", "planks_oak")
            BlockRegistry.TILE_OAK_LEAVES -> listOf("oak_leaves", "leaves_oak", "leaves_oak_carried")
            BlockRegistry.TILE_GLASS -> listOf("glass")
            BlockRegistry.TILE_SAND -> listOf("sand")
            BlockRegistry.TILE_GRAVEL -> listOf("gravel")
            BlockRegistry.TILE_WATER -> listOf("water_still", "water_flow")
            BlockRegistry.TILE_LAVA -> listOf("lava_still", "lava_flow")
            BlockRegistry.TILE_COAL_ORE -> listOf("coal_ore")
            BlockRegistry.TILE_IRON_ORE -> listOf("iron_ore")
            BlockRegistry.TILE_GOLD_ORE -> listOf("gold_ore")
            BlockRegistry.TILE_DIAMOND_ORE -> listOf("diamond_ore")
            BlockRegistry.TILE_EMERALD_ORE -> listOf("emerald_ore")
            BlockRegistry.TILE_REDSTONE_ORE -> listOf("redstone_ore")
            BlockRegistry.TILE_BEDROCK -> listOf("bedrock")
            BlockRegistry.TILE_SNOW -> listOf("snow")
            BlockRegistry.TILE_ICE -> listOf("ice")
            BlockRegistry.TILE_BRICKS -> listOf("bricks", "brick")
            BlockRegistry.TILE_STONE_BRICKS -> listOf("stone_bricks", "stonebrick")
            BlockRegistry.TILE_OBSIDIAN -> listOf("obsidian")
            BlockRegistry.TILE_NETHERRACK -> listOf("netherrack")
            BlockRegistry.TILE_GLOWSTONE -> listOf("glowstone")
            BlockRegistry.TILE_BIRCH_LOG_SIDE -> listOf("birch_log", "log_birch")
            BlockRegistry.TILE_BIRCH_PLANKS -> listOf("birch_planks", "planks_birch")
            BlockRegistry.TILE_SPRUCE_LOG_SIDE -> listOf("spruce_log", "log_spruce")
            BlockRegistry.TILE_SPRUCE_LEAVES -> listOf("spruce_leaves", "leaves_spruce")
            BlockRegistry.TILE_SANDSTONE_TOP -> listOf("sandstone_top")
            BlockRegistry.TILE_SANDSTONE_SIDE -> listOf("sandstone", "sandstone_normal")
            BlockRegistry.TILE_TERRACOTTA -> listOf("terracotta", "hardened_clay")
            BlockRegistry.TILE_DEEPSLATE -> listOf("deepslate", "cobbled_deepslate")
            BlockRegistry.TILE_CRAFTING_TOP -> listOf("crafting_table_top")
            BlockRegistry.TILE_CRAFTING_SIDE -> listOf("crafting_table_side", "crafting_table_front")
            BlockRegistry.TILE_FURNACE_FRONT -> listOf("furnace_front", "furnace_front_off")
            BlockRegistry.TILE_FURNACE_SIDE -> listOf("furnace_side")
            BlockRegistry.TILE_BOOKSHELF -> listOf("bookshelf")
            BlockRegistry.TILE_MOSSY_COBBLE -> listOf("mossy_cobblestone", "cobblestone_mossy")
            BlockRegistry.TILE_CLAY -> listOf("clay")
            BlockRegistry.TILE_PODZOL_TOP -> listOf("podzol_top", "dirt_podzol_top")
            BlockRegistry.TILE_PODZOL_SIDE -> listOf("podzol_side", "dirt_podzol_side")
            BlockRegistry.TILE_MYCELIUM_TOP -> listOf("mycelium_top")
            BlockRegistry.TILE_WHITE_WOOL -> listOf("white_wool", "wool_colored_white")
            BlockRegistry.TILE_RED_WOOL -> listOf("red_wool", "wool_colored_red")
            BlockRegistry.TILE_GREEN_WOOL -> listOf("green_wool", "wool_colored_green")
            BlockRegistry.TILE_BLUE_WOOL -> listOf("blue_wool", "wool_colored_blue")
            BlockRegistry.TILE_TNT_SIDE -> listOf("tnt_side")
            BlockRegistry.TILE_TNT_TOP -> listOf("tnt_top")
            BlockRegistry.TILE_PUMPKIN_SIDE -> listOf("pumpkin_side")
            BlockRegistry.TILE_PUMPKIN_TOP -> listOf("pumpkin_top")
            BlockRegistry.TILE_HAY_SIDE -> listOf("hay_block_side")
            BlockRegistry.TILE_GOLD_BLOCK -> listOf("gold_block")
            BlockRegistry.TILE_IRON_BLOCK -> listOf("iron_block")
            BlockRegistry.TILE_DIAMOND_BLOCK -> listOf("diamond_block")
            BlockRegistry.TILE_EMERALD_BLOCK -> listOf("emerald_block")
            BlockRegistry.TILE_SAPLING -> listOf("oak_sapling", "sapling_oak")
            BlockRegistry.TILE_POPPY -> listOf("poppy", "flower_rose")
            BlockRegistry.TILE_TORCH -> listOf("torch", "torch_on")
            BlockRegistry.TILE_DARK_OAK_LOG -> listOf("dark_oak_log", "log_big_oak")
            BlockRegistry.TILE_DARK_OAK_PLANKS -> listOf("dark_oak_planks", "planks_big_oak")
            BlockRegistry.TILE_CHERRY_LEAVES -> listOf("cherry_leaves", "leaves_cherry")
            BlockRegistry.TILE_PINK_PETALS -> listOf("pink_petals")
            else -> emptyList()
        }
        return folders to names
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return File(uri.path ?: "").name
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}
