package com.example.textures

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.example.model.BlockRegistry
import com.example.model.ItemType
import com.example.model.MobType
import com.example.model.PropType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Generates an 8x8 tile (256x256 px, 32px/tile) pixel-art Minecraft texture atlas.
 * Overlays any imported Java (.zip) or Bedrock (.mcpack) resource pack PNGs cleanly,
 * and provides crisp pixel-art preview thumbnails for Blocks, Items, Mobs, and Props.
 */
object BlockTextureAtlas {
    const val TILE_SIZE = 32
    const val GRID_COUNT = 9
    const val ATLAS_SIZE = TILE_SIZE * GRID_COUNT // 288x288

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var cachedAtlas: Bitmap? = null
    private val blockThumbCache = HashMap<Short, Bitmap>()
    private val itemThumbCache = HashMap<ItemType, Bitmap>()
    private val mobThumbCache = HashMap<MobType, Bitmap>()
    private val propThumbCache = HashMap<PropType, Bitmap>()

    private val _atlasVersion = MutableStateFlow(1)
    val atlasVersion: StateFlow<Int> = _atlasVersion.asStateFlow()

    fun init(context: Context) {
        val app = context.applicationContext
        if (appContext == null) {
            appContext = app
            if (TexturePackManager.hasAnyPack(app)) {
                reloadFromDisk(app)
            }
        }
    }

    fun reloadFromDisk(context: Context? = appContext) {
        if (context != null) appContext = context.applicationContext
        synchronized(this) {
            cachedAtlas = null
            blockThumbCache.clear()
            itemThumbCache.clear()
            mobThumbCache.clear()
            propThumbCache.clear()
            buildAtlasInternal()
            _atlasVersion.value += 1
        }
    }

    fun getAtlasBitmap(): Bitmap {
        cachedAtlas?.let { return it }
        synchronized(this) {
            cachedAtlas?.let { return it }
            return buildAtlasInternal()
        }
    }

    private fun buildAtlasInternal(): Bitmap {
        val bmp = Bitmap.createBitmap(ATLAS_SIZE, ATLAS_SIZE, Bitmap.Config.ARGB_8888)
        val ctx = appContext
        val lookup = if (ctx != null && TexturePackManager.hasAnyPack(ctx)) {
            TexturePackManager.openLookup(ctx)
        } else null

        for (tile in 0 until GRID_COUNT * GRID_COUNT) {
            val tx = (tile % GRID_COUNT) * TILE_SIZE
            val ty = (tile / GRID_COUNT) * TILE_SIZE
            val packTile = if (lookup != null) {
                TexturePackManager.loadTileBitmap(lookup, tile, TILE_SIZE)
            } else null

            if (packTile != null) {
                for (py in 0 until TILE_SIZE) {
                    for (px in 0 until TILE_SIZE) {
                        bmp.setPixel(tx + px, ty + py, packTile.getPixel(px, py))
                    }
                }
                packTile.recycle()
            } else {
                drawProceduralTile(bmp, tx, ty, tile)
            }
        }
        cachedAtlas = bmp
        return bmp
    }

    fun getBlockPreviewBitmap(blockId: Short): Bitmap {
        blockThumbCache[blockId]?.let { return it }
        val atlas = getAtlasBitmap()
        val def = BlockRegistry.get(blockId)
        val preview = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)

        if (BlockRegistry.isNonCubeMesh(blockId)) {
            val ox = (def.sideTile % GRID_COUNT) * TILE_SIZE
            val oy = (def.sideTile / GRID_COUNT) * TILE_SIZE
            for (py in 0 until 48) {
                for (px in 0 until 48) {
                    val u = (px * TILE_SIZE) / 48
                    val v = (py * TILE_SIZE) / 48
                    preview.setPixel(px, py, atlas.getPixel(ox + u, oy + v))
                }
            }
        } else {
            val topTile = def.topTile
            val sideTile = def.sideTile
            val topOx = (topTile % GRID_COUNT) * TILE_SIZE
            val topOy = (topTile / GRID_COUNT) * TILE_SIZE
            val sideOx = (sideTile % GRID_COUNT) * TILE_SIZE
            val sideOy = (sideTile / GRID_COUNT) * TILE_SIZE

            for (py in 0 until 48) {
                for (px in 0 until 48) {
                    val u = (px * TILE_SIZE) / 48
                    val v = (py * TILE_SIZE) / 48
                    val srcColor = if (py < 18) {
                        atlas.getPixel(topOx + u, topOy + v)
                    } else {
                        darken(atlas.getPixel(sideOx + u, sideOy + v), 0.85f)
                    }
                    preview.setPixel(px, py, srcColor)
                }
            }
        }
        blockThumbCache[blockId] = preview
        return preview
    }

    fun getItemPreviewBitmap(item: ItemType): Bitmap {
        itemThumbCache[item]?.let { return it }
        val ctx = appContext
        if (ctx != null && TexturePackManager.hasAnyPack(ctx)) {
            TexturePackManager.loadItemBitmapFromPack(ctx, item, 48)?.let { loaded ->
                itemThumbCache[item] = loaded
                return loaded
            }
        }
        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        val c1 = item.primaryColor
        val c2 = item.handleColor
        fun putPx16(x: Int, y: Int, color: Int) {
            if (x !in 0..15 || y !in 0..15) return
            for (dy in 0..2) for (dx in 0..2) bmp.setPixel(x * 3 + dx, y * 3 + dy, color)
        }
        when (item) {
            ItemType.DIAMOND_SWORD, ItemType.IRON_SWORD, ItemType.NETHERITE_SWORD -> {
                for (i in 0..2) putPx16(2 + i, 13 - i, c2)
                putPx16(4, 9, c2); putPx16(5, 10, c2); putPx16(6, 11, c2)
                for (i in 5..13) {
                    putPx16(i, 15 - i, c1)
                    if (i < 13) putPx16(i + 1, 15 - i, darken(c1, 0.82f))
                }
            }
            ItemType.DIAMOND_PICKAXE -> {
                for (i in 2..10) putPx16(i, 15 - i, c2)
                for (x in 6..13) putPx16(x, 3, c1)
                for (y in 3..10) putPx16(13, y, c1)
                putPx16(12, 4, darken(c1, 0.84f))
            }
            ItemType.IRON_AXE -> {
                for (i in 2..11) putPx16(i, 15 - i, c2)
                for (y in 2..7) for (x in 9..13) putPx16(x, y, c1)
            }
            ItemType.WOODEN_SHOVEL -> {
                for (i in 2..10) putPx16(i, 15 - i, c2)
                for (y in 2..5) for (x in 10..13) putPx16(x, y, c1)
            }
            ItemType.BOW -> {
                for (y in 2..13) putPx16(4, y, c2) // String
                putPx16(5, 2, c1); putPx16(7, 3, c1); putPx16(9, 4, c1)
                putPx16(10, 6, c1); putPx16(10, 9, c1)
                putPx16(9, 11, c1); putPx16(7, 12, c1); putPx16(5, 13, c1)
            }
            ItemType.SHIELD -> {
                for (y in 2..13) for (x in 4..11) {
                    val border = y == 2 || y == 13 || x == 4 || x == 11
                    putPx16(x, y, if (border) c2 else c1)
                }
                for (y in 5..9) putPx16(7, y, c2); putPx16(8, y = 7, c2)
            }
            ItemType.GOLDEN_APPLE -> {
                putPx16(7, 2, c2); putPx16(8, 3, c2)
                for (y in 4..12) for (x in 4..11) {
                    if ((x == 4 || x == 11) && (y == 4 || y == 12)) continue
                    putPx16(x, y, if (x == 6 && y in 5..7) Color.WHITE else c1)
                }
            }
            ItemType.TORCH -> {
                for (y in 6..14) { putPx16(7, y, c2); putPx16(8, y, darken(c2, 0.85f)) }
                for (y in 3..5) { putPx16(7, y, c1); putPx16(8, y, c1) }
                putPx16(7, 2, 0xFFFFF4A8.toInt())
            }
            ItemType.TOTEM -> {
                for (y in 2..5) for (x in 5..10) putPx16(x, y, c1)
                for (y in 6..12) for (x in 6..9) putPx16(x, y, c1)
                for (x in 3..12) { putPx16(x, 7, c1); putPx16(x, 8, c1) }
                putPx16(6, 4, c2); putPx16(9, 4, c2)
            }
        }
        itemThumbCache[item] = bmp
        return bmp
    }

    fun getMobPreviewBitmap(mob: MobType): Bitmap {
        mobThumbCache[mob]?.let { return it }
        val ctx = appContext
        if (ctx != null && TexturePackManager.hasAnyPack(ctx)) {
            TexturePackManager.loadMobHeadBitmapFromPack(ctx, mob.name, 48)?.let { loaded ->
                mobThumbCache[mob] = loaded
                return loaded
            }
        }
        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        val c1 = mob.primaryColor
        val c2 = mob.accentColor
        fun putPx8(x: Int, y: Int, color: Int) {
            if (x !in 0..7 || y !in 0..7) return
            for (dy in 0..5) for (dx in 0..5) bmp.setPixel(x * 6 + dx, y * 6 + dy, color)
        }
        for (y in 0..7) for (x in 0..7) putPx8(x, y, c1)
        when (mob) {
            MobType.CREEPER -> {
                putPx8(1, 2, c2); putPx8(2, 2, c2); putPx8(5, 2, c2); putPx8(6, 2, c2)
                putPx8(3, 4, c2); putPx8(4, 4, c2)
                putPx8(2, 5, c2); putPx8(3, 5, c2); putPx8(4, 5, c2); putPx8(5, 5, c2)
                putPx8(2, 6, c2); putPx8(5, 6, c2)
            }
            MobType.ENDERMAN -> {
                putPx8(1, 3, c2); putPx8(2, 3, Color.WHITE)
                putPx8(5, 3, Color.WHITE); putPx8(6, 3, c2)
            }
            MobType.SKELETON -> {
                putPx8(1, 3, c2); putPx8(2, 3, c2); putPx8(5, 3, c2); putPx8(6, 3, c2)
                for (x in 2..5) putPx8(x, 6, c2)
            }
            MobType.SPIDER -> {
                putPx8(1, 3, c2); putPx8(2, 3, c2); putPx8(5, 3, c2); putPx8(6, 3, c2)
                putPx8(2, 5, 0xFF1A1515.toInt()); putPx8(5, 5, 0xFF1A1515.toInt())
            }
            MobType.PIG -> {
                putPx8(1, 3, Color.BLACK); putPx8(6, 3, Color.BLACK)
                for (y in 4..6) for (x in 2..5) putPx8(x, y, c2)
                putPx8(2, 5, 0xFF7B3E42.toInt()); putPx8(5, 5, 0xFF7B3E42.toInt())
            }
            else -> {
                putPx8(1, 3, 0xFF1C1C1C.toInt()); putPx8(6, 3, 0xFF1C1C1C.toInt())
                for (x in 2..5) putPx8(x, 5, c2)
            }
        }
        mobThumbCache[mob] = bmp
        return bmp
    }

    fun getPropPreviewBitmap(prop: PropType): Bitmap {
        propThumbCache[prop]?.let { return it }
        val ctx = appContext
        if (ctx != null && TexturePackManager.hasAnyPack(ctx)) {
            TexturePackManager.loadPropBitmapFromPack(ctx, prop.name, 48)?.let { loaded ->
                propThumbCache[prop] = loaded
                return loaded
            }
        }
        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        val c = prop.primaryColor
        val canvas = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c }
        when (prop) {
            PropType.CHEST -> {
                canvas.drawRect(8f, 10f, 40f, 38f, p)
                p.color = darken(c, 0.72f)
                canvas.drawRect(8f, 22f, 40f, 25f, p)
                p.color = 0xFFE2E2E2.toInt()
                canvas.drawRect(21f, 20f, 27f, 28f, p)
            }
            PropType.LANTERN -> {
                p.color = 0xFF2B3036.toInt()
                canvas.drawRect(14f, 12f, 34f, 40f, p)
                p.color = c
                canvas.drawRect(18f, 16f, 30f, 34f, p)
            }
            PropType.CAMPFIRE -> {
                p.color = 0xFF6B4828.toInt()
                canvas.drawRect(8f, 30f, 40f, 38f, p)
                p.color = c
                canvas.drawRect(16f, 12f, 32f, 32f, p)
                p.color = 0xFFFFD84D.toInt()
                canvas.drawRect(20f, 18f, 28f, 32f, p)
            }
            PropType.ARMOR_STAND -> {
                p.color = 0xFF7A7A7A.toInt()
                canvas.drawRect(12f, 36f, 36f, 42f, p)
                p.color = c
                canvas.drawRect(21f, 8f, 27f, 36f, p)
                canvas.drawRect(10f, 16f, 38f, 21f, p)
            }
            PropType.OAK_DOOR -> {
                canvas.drawRect(13f, 6f, 35f, 42f, p)
                p.color = darken(c, 0.65f)
                canvas.drawRect(17f, 10f, 31f, 20f, p)
                p.color = 0xFFD9C67A.toInt()
                canvas.drawRect(29f, 24f, 33f, 28f, p)
            }
            PropType.BANNER -> {
                p.color = 0xFF6B4828.toInt()
                canvas.drawRect(22f, 6f, 26f, 42f, p)
                p.color = c
                canvas.drawRect(14f, 8f, 34f, 30f, p)
            }
        }
        propThumbCache[prop] = bmp
        return bmp
    }

    private fun drawProceduralTile(bmp: Bitmap, ox: Int, oy: Int, tile: Int) {
        val scale = TILE_SIZE / 16
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                val n = hash2D(x, y, tile)
                val c = when (tile) {
                    BlockRegistry.TILE_GRASS_TOP -> shadeNoise(0xFF5CA338.toInt(), n, 14)
                    BlockRegistry.TILE_GRASS_SIDE -> {
                        val edge = 3 + (hash2D(x, 0, 99) and 1) + (if (x % 3 == 0) 1 else 0)
                        if (y < edge) shadeNoise(0xFF5CA338.toInt(), n, 12)
                        else shadeNoise(0xFF835B3D.toInt(), n, 15)
                    }
                    BlockRegistry.TILE_DIRT -> shadeNoise(0xFF835B3D.toInt(), n, 16)
                    BlockRegistry.TILE_STONE -> shadeNoise(0xFF7D7D7D.toInt(), n, 14)
                    BlockRegistry.TILE_COBBLESTONE -> {
                        val crack = (x % 5 == 0 && y % 4 < 3) || (y % 4 == 0)
                        if (crack) shadeNoise(0xFF4D4D4D.toInt(), n, 8)
                        else shadeNoise(0xFF797979.toInt(), n, 14)
                    }
                    BlockRegistry.TILE_OAK_LOG_SIDE -> {
                        val stripe = (x % 3 == 0)
                        if (stripe) shadeNoise(0xFF4D3821.toInt(), n, 8) else shadeNoise(0xFF684E31.toInt(), n, 10)
                    }
                    BlockRegistry.TILE_OAK_LOG_TOP -> {
                        val ring = abs(x - 7) + abs(y - 7)
                        if (ring > 10) 0xFF5B4329.toInt()
                        else if (ring % 3 == 0) 0xFF9C7B49.toInt()
                        else 0xFFB8955C.toInt()
                    }
                    BlockRegistry.TILE_OAK_PLANKS -> {
                        val seam = (y % 4 == 0) || (x == 7 && y / 4 % 2 == 0) || (x == 14 && y / 4 % 2 == 1)
                        if (seam) 0xFF785B33.toInt() else shadeNoise(0xFFA7824D.toInt(), n, 8)
                    }
                    BlockRegistry.TILE_OAK_LEAVES -> {
                        if ((n and 7) == 0) Color.argb(235, 38, 86, 28)
                        else shadeNoise(0xFF3E7F2C.toInt(), n, 18)
                    }
                    BlockRegistry.TILE_GLASS -> {
                        val border = x == 0 || y == 0 || x == 15 || y == 15
                        val glint = (x in 2..4 && y in 2..4 && x == y) || (x == 12 && y == 12)
                        when {
                            border -> Color.argb(215, 175, 225, 238)
                            glint -> Color.argb(200, 240, 252, 255)
                            else -> Color.argb(72, 165, 220, 240)
                        }
                    }
                    BlockRegistry.TILE_SAND -> shadeNoise(0xFFDBD29D.toInt(), n, 10)
                    BlockRegistry.TILE_GRAVEL -> shadeNoise(0xFF837D78.toInt(), n, 22)
                    BlockRegistry.TILE_WATER -> {
                        val wave = ((x + y) % 6 == 0)
                        if (wave) Color.argb(195, 76, 148, 240) else Color.argb(185, 44, 108, 214)
                    }
                    BlockRegistry.TILE_LAVA -> {
                        if ((n and 3) == 0) 0xFFFFBA3B.toInt() else shadeNoise(0xFFE05717.toInt(), n, 18)
                    }
                    BlockRegistry.TILE_COAL_ORE -> orePixel(x, y, n, 0xFF232323.toInt())
                    BlockRegistry.TILE_IRON_ORE -> orePixel(x, y, n, 0xFFD4AD8B.toInt())
                    BlockRegistry.TILE_GOLD_ORE -> orePixel(x, y, n, 0xFFF7D544.toInt())
                    BlockRegistry.TILE_DIAMOND_ORE -> orePixel(x, y, n, 0xFF4BEBE4.toInt())
                    BlockRegistry.TILE_EMERALD_ORE -> orePixel(x, y, n, 0xFF2FE066.toInt())
                    BlockRegistry.TILE_REDSTONE_ORE -> orePixel(x, y, n, 0xFFE33229.toInt())
                    BlockRegistry.TILE_BEDROCK -> shadeNoise(0xFF3A3A3A.toInt(), n, 28)
                    BlockRegistry.TILE_SNOW -> shadeNoise(0xFFF0F6F7.toInt(), n, 6)
                    BlockRegistry.TILE_ICE -> {
                        if ((x - y) in -1..1 && x in 3..9) Color.argb(215, 210, 236, 255)
                        else Color.argb(200, 140, 184, 244)
                    }
                    BlockRegistry.TILE_BRICKS -> {
                        val mortar = (y % 4 == 0) || ((x + (y / 4) * 4) % 8 == 0)
                        if (mortar) 0xFFB8B2AA.toInt() else shadeNoise(0xFF96473B.toInt(), n, 12)
                    }
                    BlockRegistry.TILE_STONE_BRICKS -> {
                        val mortar = (y % 8 == 0) || ((x + (y / 8) * 4) % 8 == 0)
                        if (mortar) 0xFF545454.toInt() else shadeNoise(0xFF7B7B7B.toInt(), n, 10)
                    }
                    BlockRegistry.TILE_OBSIDIAN -> shadeNoise(0xFF1F172C.toInt(), n, 12)
                    BlockRegistry.TILE_NETHERRACK -> shadeNoise(0xFF6E3333.toInt(), n, 18)
                    BlockRegistry.TILE_GLOWSTONE -> {
                        if (x == 0 || y == 0 || x == 15 || y == 15) 0xFFA47A36.toInt()
                        else shadeNoise(0xFFF5CA61.toInt(), n, 20)
                    }
                    BlockRegistry.TILE_BIRCH_LOG_SIDE -> {
                        val mark = (y % 5 == 1 && (x + y) % 7 < 3)
                        if (mark) 0xFF3A3936.toInt() else shadeNoise(0xFFE0DDD4.toInt(), n, 7)
                    }
                    BlockRegistry.TILE_BIRCH_PLANKS -> {
                        if (y % 4 == 0) 0xFFA39463.toInt() else shadeNoise(0xFFC9BA84.toInt(), n, 7)
                    }
                    BlockRegistry.TILE_SPRUCE_LOG_SIDE -> {
                        if (x % 3 == 0) 0xFF2D1E10.toInt() else shadeNoise(0xFF3E2915.toInt(), n, 8)
                    }
                    BlockRegistry.TILE_SPRUCE_LEAVES -> shadeNoise(0xFF2B5233.toInt(), n, 14)
                    BlockRegistry.TILE_SANDSTONE_TOP -> shadeNoise(0xFFDFD6A5.toInt(), n, 8)
                    BlockRegistry.TILE_SANDSTONE_SIDE -> {
                        if (y < 3) shadeNoise(0xFFDFD6A5.toInt(), n, 7)
                        else if (y == 4) 0xFFB8AA79.toInt()
                        else shadeNoise(0xFFD5CA94.toInt(), n, 8)
                    }
                    BlockRegistry.TILE_TERRACOTTA -> shadeNoise(0xFF985C43.toInt(), n, 8)
                    BlockRegistry.TILE_DEEPSLATE -> shadeNoise(0xFF47474E.toInt(), n, 14)
                    BlockRegistry.TILE_CRAFTING_TOP -> {
                        if (x in 2..13 && y in 2..13 && (x % 4 == 2 || y % 4 == 2)) 0xFF4A311D.toInt()
                        else shadeNoise(0xFF9E7548.toInt(), n, 7)
                    }
                    BlockRegistry.TILE_CRAFTING_SIDE -> {
                        if (y < 3 || x == 0 || x == 15) 0xFF6B4828.toInt()
                        else if (x in 4..6 && y in 6..12) 0xFF9BA3AB.toInt()
                        else shadeNoise(0xFF9E7548.toInt(), n, 8)
                    }
                    BlockRegistry.TILE_FURNACE_FRONT -> {
                        val mouth = (x in 5..10 && y in 9..13) || (x in 4..11 && y in 3..6)
                        if (mouth) 0xFF242424.toInt() else shadeNoise(0xFF6E6E6E.toInt(), n, 10)
                    }
                    BlockRegistry.TILE_FURNACE_SIDE -> shadeNoise(0xFF6D6D6D.toInt(), n, 10)
                    BlockRegistry.TILE_BOOKSHELF -> {
                        if (y < 2 || y > 13 || y in 7..8) 0xFFA2824E.toInt()
                        else when (x % 4) {
                            0 -> 0xFFB53B34.toInt()
                            1 -> 0xFF396BB3.toInt()
                            2 -> 0xFF4C9949.toInt()
                            else -> 0xFFCFA546.toInt()
                        }
                    }
                    BlockRegistry.TILE_MOSSY_COBBLE -> {
                        if ((n and 3) == 0) shadeNoise(0xFF4A7D38.toInt(), n, 10)
                        else shadeNoise(0xFF707070.toInt(), n, 12)
                    }
                    BlockRegistry.TILE_CLAY -> shadeNoise(0xFF9FA7B3.toInt(), n, 8)
                    BlockRegistry.TILE_PODZOL_TOP -> shadeNoise(0xFF674523.toInt(), n, 14)
                    BlockRegistry.TILE_PODZOL_SIDE -> {
                        if (y < 4) shadeNoise(0xFF674523.toInt(), n, 12)
                        else shadeNoise(0xFF835B3D.toInt(), n, 14)
                    }
                    BlockRegistry.TILE_MYCELIUM_TOP -> shadeNoise(0xFF6D6066.toInt(), n, 12)
                    BlockRegistry.TILE_WHITE_WOOL -> shadeNoise(0xFFECECEC.toInt(), n, 7)
                    BlockRegistry.TILE_RED_WOOL -> shadeNoise(0xFFA82E28.toInt(), n, 8)
                    BlockRegistry.TILE_GREEN_WOOL -> shadeNoise(0xFF4B6D23.toInt(), n, 8)
                    BlockRegistry.TILE_BLUE_WOOL -> shadeNoise(0xFF303F91.toInt(), n, 8)
                    BlockRegistry.TILE_TNT_SIDE -> {
                        if (y in 5..10) 0xFFEDEDED.toInt() else shadeNoise(0xFFC2392B.toInt(), n, 10)
                    }
                    BlockRegistry.TILE_TNT_TOP -> shadeNoise(0xFFC2392B.toInt(), n, 12)
                    BlockRegistry.TILE_PUMPKIN_SIDE -> {
                        if (x % 4 == 0) 0xFFAD5D16.toInt() else shadeNoise(0xFFCF7823.toInt(), n, 8)
                    }
                    BlockRegistry.TILE_PUMPKIN_TOP -> {
                        if (x in 6..9 && y in 6..9) 0xFF6D5828.toInt() else shadeNoise(0xFFCF7823.toInt(), n, 8)
                    }
                    BlockRegistry.TILE_HAY_SIDE -> {
                        if (y == 4 || y == 11) 0xFF9C3028.toInt() else shadeNoise(0xFFC2A333.toInt(), n, 12)
                    }
                    BlockRegistry.TILE_GOLD_BLOCK -> bevelBlock(x, y, 0xFFF7D043.toInt(), 0xFFD4A426.toInt())
                    BlockRegistry.TILE_IRON_BLOCK -> bevelBlock(x, y, 0xFFE2E2E2.toInt(), 0xFFB8B8B8.toInt())
                    BlockRegistry.TILE_DIAMOND_BLOCK -> bevelBlock(x, y, 0xFF5FE8DF.toInt(), 0xFF3BB8B0.toInt())
                    BlockRegistry.TILE_EMERALD_BLOCK -> bevelBlock(x, y, 0xFF3FE070.toInt(), 0xFF23A64C.toInt())
                    // Transparent 2D sprite tiles for non-cube items & plants
                    BlockRegistry.TILE_SAPLING -> {
                        when {
                            x in 7..8 && y in 9..15 -> 0xFF6B4828.toInt()
                            x in 4..11 && y in 3..10 && (abs(x - 7) + abs(y - 6) <= 5) ->
                                shadeNoise(0xFF549C36.toInt(), n, 14)
                            else -> Color.TRANSPARENT
                        }
                    }
                    BlockRegistry.TILE_POPPY -> {
                        when {
                            x == 7 && y in 8..15 -> 0xFF3C8A2C.toInt()
                            x == 6 && y in 11..12 -> 0xFF49A136.toInt()
                            x == 8 && y in 10..11 -> 0xFF49A136.toInt()
                            x in 5..9 && y in 4..7 && !(x == 5 && y == 4) && !(x == 9 && y == 4) ->
                                if (x == 7 && y == 6) 0xFF2E1210.toInt() else 0xFFE3352B.toInt()
                            else -> Color.TRANSPARENT
                        }
                    }
                    BlockRegistry.TILE_TORCH -> {
                        when {
                            x in 7..8 && y in 7..15 -> shadeNoise(0xFF7D5731.toInt(), n, 8)
                            x in 7..8 && y in 5..6 -> 0xFFFFB22E.toInt()
                            x in 7..8 && y == 4 -> 0xFFFFF08A.toInt()
                            else -> Color.TRANSPARENT
                        }
                    }
                    BlockRegistry.TILE_DARK_OAK_LOG -> shadeNoise(0xFF3E2A19.toInt(), n, 9)
                    BlockRegistry.TILE_DARK_OAK_PLANKS -> shadeNoise(0xFF4A311D.toInt(), n, 8)
                    BlockRegistry.TILE_CHERRY_LEAVES -> {
                        if ((n and 7) == 0) Color.argb(235, 224, 126, 174)
                        else shadeNoise(0xFFF39ECB.toInt(), n, 14)
                    }
                    BlockRegistry.TILE_PINK_PETALS -> {
                        when {
                            (x in 4..6 && y in 10..12) || (x in 9..11 && y in 8..10) || (x in 6..8 && y in 5..7) ->
                                shadeNoise(0xFFF6ADD2.toInt(), n, 10)
                            x == 7 && y in 11..15 -> 0xFF499E38.toInt()
                            else -> Color.TRANSPARENT
                        }
                    }
                    else -> shadeNoise(0xFF4A311D.toInt(), n, 8)
                }
                for (sy in 0 until scale) {
                    for (sx in 0 until scale) {
                        bmp.setPixel(ox + x * scale + sx, oy + y * scale + sy, c)
                    }
                }
            }
        }
    }

    private fun orePixel(x: Int, y: Int, n: Int, oreColor: Int): Int {
        val isFlecks = ((x == 3 || x == 4) && (y == 3 || y == 4)) ||
            ((x == 10 || x == 11) && (y == 5 || y == 6)) ||
            ((x == 6 || x == 7) && (y == 10 || y == 11)) ||
            ((x == 12 && y == 12))
        return if (isFlecks) oreColor else shadeNoise(0xFF7D7D7D.toInt(), n, 14)
    }

    private fun bevelBlock(x: Int, y: Int, fill: Int, edge: Int): Int {
        val border = x == 0 || y == 0 || x == 15 || y == 15
        return if (border) edge else fill
    }

    private fun hash2D(x: Int, y: Int, seed: Int): Int {
        var h = x * 374761393 + y * 668265263 + seed * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }

    private fun shadeNoise(base: Int, hash: Int, amplitude: Int): Int {
        val delta = ((hash and 0xFF) % (amplitude * 2 + 1)) - amplitude
        val r = (Color.red(base) + delta).coerceIn(0, 255)
        val g = (Color.green(base) + delta).coerceIn(0, 255)
        val b = (Color.blue(base) + delta).coerceIn(0, 255)
        return Color.argb(Color.alpha(base), r, g, b)
    }

    private fun darken(color: Int, factor: Float): Int {
        return Color.argb(
            Color.alpha(color),
            (Color.red(color) * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        )
    }
}
