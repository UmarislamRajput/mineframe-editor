package com.example.model

enum class BlockCategory(val label: String) {
    NATURAL("Natural"),
    BUILDING("Building"),
    WOOD("Wood"),
    ORES("Ores"),
    DECOR("Decor"),
    PLANTS("Plants")
}

data class BlockDefinition(
    val id: Short,
    val minecraftId: String,
    val displayName: String,
    val category: BlockCategory,
    val topTile: Int,
    val sideTile: Int,
    val bottomTile: Int,
    val mapColorArgb: Int,
    val isSolid: Boolean = true,
    val isTransparent: Boolean = false,
    val isLiquid: Boolean = false,
    val isEmissive: Boolean = false
)

object BlockRegistry {
    const val AIR: Short = 0
    const val GRASS_BLOCK: Short = 1
    const val DIRT: Short = 2
    const val STONE: Short = 3
    const val COBBLESTONE: Short = 4
    const val OAK_LOG: Short = 5
    const val OAK_PLANKS: Short = 6
    const val OAK_LEAVES: Short = 7
    const val GLASS: Short = 8
    const val SAND: Short = 9
    const val GRAVEL: Short = 10
    const val WATER: Short = 11
    const val LAVA: Short = 12
    const val COAL_ORE: Short = 13
    const val IRON_ORE: Short = 14
    const val GOLD_ORE: Short = 15
    const val DIAMOND_ORE: Short = 16
    const val EMERALD_ORE: Short = 17
    const val REDSTONE_ORE: Short = 18
    const val BEDROCK: Short = 19
    const val SNOW: Short = 20
    const val ICE: Short = 21
    const val BRICKS: Short = 22
    const val STONE_BRICKS: Short = 23
    const val OBSIDIAN: Short = 24
    const val NETHERRACK: Short = 25
    const val GLOWSTONE: Short = 26
    const val BIRCH_LOG: Short = 27
    const val BIRCH_PLANKS: Short = 28
    const val SPRUCE_LOG: Short = 29
    const val SPRUCE_LEAVES: Short = 30
    const val SANDSTONE: Short = 31
    const val TERRACOTTA: Short = 32
    const val DEEPSLATE: Short = 33
    const val CRAFTING_TABLE: Short = 34
    const val FURNACE: Short = 35
    const val BOOKSHELF: Short = 36
    const val MOSSY_COBBLESTONE: Short = 37
    const val CLAY: Short = 38
    const val PODZOL: Short = 39
    const val MYCELIUM: Short = 40
    const val WHITE_WOOL: Short = 41
    const val RED_WOOL: Short = 42
    const val GREEN_WOOL: Short = 43
    const val BLUE_WOOL: Short = 44
    const val TNT: Short = 45
    const val PUMPKIN: Short = 46
    const val HAY_BLOCK: Short = 47
    const val GOLD_BLOCK: Short = 48
    const val IRON_BLOCK: Short = 49
    const val DIAMOND_BLOCK: Short = 50
    const val EMERALD_BLOCK: Short = 51
    const val OAK_SAPLING: Short = 52
    const val POPPY: Short = 53
    const val TORCH: Short = 54
    const val DARK_OAK_LOG: Short = 55
    const val DARK_OAK_PLANKS: Short = 56
    const val CHERRY_LEAVES: Short = 57
    const val PINK_PETALS: Short = 58

    // Tile indices inside 8x8 atlas (0..63)
    const val TILE_GRASS_TOP = 0
    const val TILE_GRASS_SIDE = 1
    const val TILE_DIRT = 2
    const val TILE_STONE = 3
    const val TILE_COBBLESTONE = 4
    const val TILE_OAK_LOG_SIDE = 5
    const val TILE_OAK_LOG_TOP = 6
    const val TILE_OAK_PLANKS = 7
    const val TILE_OAK_LEAVES = 8
    const val TILE_GLASS = 9
    const val TILE_SAND = 10
    const val TILE_GRAVEL = 11
    const val TILE_WATER = 12
    const val TILE_LAVA = 13
    const val TILE_COAL_ORE = 14
    const val TILE_IRON_ORE = 15
    const val TILE_GOLD_ORE = 16
    const val TILE_DIAMOND_ORE = 17
    const val TILE_EMERALD_ORE = 18
    const val TILE_REDSTONE_ORE = 19
    const val TILE_BEDROCK = 20
    const val TILE_SNOW = 21
    const val TILE_ICE = 22
    const val TILE_BRICKS = 23
    const val TILE_STONE_BRICKS = 24
    const val TILE_OBSIDIAN = 25
    const val TILE_NETHERRACK = 26
    const val TILE_GLOWSTONE = 27
    const val TILE_BIRCH_LOG_SIDE = 28
    const val TILE_BIRCH_PLANKS = 29
    const val TILE_SPRUCE_LOG_SIDE = 30
    const val TILE_SPRUCE_LEAVES = 31
    const val TILE_SANDSTONE_TOP = 32
    const val TILE_SANDSTONE_SIDE = 33
    const val TILE_TERRACOTTA = 34
    const val TILE_DEEPSLATE = 35
    const val TILE_CRAFTING_TOP = 36
    const val TILE_CRAFTING_SIDE = 37
    const val TILE_FURNACE_FRONT = 38
    const val TILE_FURNACE_SIDE = 39
    const val TILE_BOOKSHELF = 40
    const val TILE_MOSSY_COBBLE = 41
    const val TILE_CLAY = 42
    const val TILE_PODZOL_TOP = 43
    const val TILE_PODZOL_SIDE = 44
    const val TILE_MYCELIUM_TOP = 45
    const val TILE_WHITE_WOOL = 46
    const val TILE_RED_WOOL = 47
    const val TILE_GREEN_WOOL = 48
    const val TILE_BLUE_WOOL = 49
    const val TILE_TNT_SIDE = 50
    const val TILE_TNT_TOP = 51
    const val TILE_PUMPKIN_SIDE = 52
    const val TILE_PUMPKIN_TOP = 53
    const val TILE_HAY_SIDE = 54
    const val TILE_GOLD_BLOCK = 55
    const val TILE_IRON_BLOCK = 56
    const val TILE_DIAMOND_BLOCK = 57
    const val TILE_EMERALD_BLOCK = 58
    const val TILE_SAPLING = 59
    const val TILE_POPPY = 60
    const val TILE_TORCH = 61
    const val TILE_DARK_OAK_LOG = 62
    const val TILE_DARK_OAK_PLANKS = 63
    const val TILE_CHERRY_LEAVES = 64
    const val TILE_PINK_PETALS = 65

    val definitions: List<BlockDefinition> = listOf(
        BlockDefinition(AIR, "minecraft:air", "Air", BlockCategory.NATURAL, 0, 0, 0, 0x00000000, isSolid = false, isTransparent = true),
        BlockDefinition(GRASS_BLOCK, "minecraft:grass_block", "Grass Block", BlockCategory.NATURAL, TILE_GRASS_TOP, TILE_GRASS_SIDE, TILE_DIRT, 0xFF5D9B3B.toInt()),
        BlockDefinition(DIRT, "minecraft:dirt", "Dirt", BlockCategory.NATURAL, TILE_DIRT, TILE_DIRT, TILE_DIRT, 0xFF866043.toInt()),
        BlockDefinition(STONE, "minecraft:stone", "Stone", BlockCategory.NATURAL, TILE_STONE, TILE_STONE, TILE_STONE, 0xFF7D7D7D.toInt()),
        BlockDefinition(COBBLESTONE, "minecraft:cobblestone", "Cobblestone", BlockCategory.BUILDING, TILE_COBBLESTONE, TILE_COBBLESTONE, TILE_COBBLESTONE, 0xFF6B6B6B.toInt()),
        BlockDefinition(OAK_LOG, "minecraft:oak_log", "Oak Log", BlockCategory.WOOD, TILE_OAK_LOG_TOP, TILE_OAK_LOG_SIDE, TILE_OAK_LOG_TOP, 0xFF6B5133.toInt()),
        BlockDefinition(OAK_PLANKS, "minecraft:oak_planks", "Oak Planks", BlockCategory.WOOD, TILE_OAK_PLANKS, TILE_OAK_PLANKS, TILE_OAK_PLANKS, 0xFFA2824E.toInt()),
        BlockDefinition(OAK_LEAVES, "minecraft:oak_leaves", "Oak Leaves", BlockCategory.PLANTS, TILE_OAK_LEAVES, TILE_OAK_LEAVES, TILE_OAK_LEAVES, 0xFF3E7A2B.toInt(), isTransparent = true),
        BlockDefinition(GLASS, "minecraft:glass", "Glass", BlockCategory.BUILDING, TILE_GLASS, TILE_GLASS, TILE_GLASS, 0xFFADD8E6.toInt(), isTransparent = true),
        BlockDefinition(SAND, "minecraft:sand", "Sand", BlockCategory.NATURAL, TILE_SAND, TILE_SAND, TILE_SAND, 0xFFDBD3A0.toInt()),
        BlockDefinition(GRAVEL, "minecraft:gravel", "Gravel", BlockCategory.NATURAL, TILE_GRAVEL, TILE_GRAVEL, TILE_GRAVEL, 0xFF837E7A.toInt()),
        BlockDefinition(WATER, "minecraft:water", "Water", BlockCategory.NATURAL, TILE_WATER, TILE_WATER, TILE_WATER, 0xFF2F69C8.toInt(), isSolid = false, isTransparent = true, isLiquid = true),
        BlockDefinition(LAVA, "minecraft:lava", "Lava", BlockCategory.NATURAL, TILE_LAVA, TILE_LAVA, TILE_LAVA, 0xFFDF5B18.toInt(), isSolid = false, isLiquid = true, isEmissive = true),
        BlockDefinition(COAL_ORE, "minecraft:coal_ore", "Coal Ore", BlockCategory.ORES, TILE_COAL_ORE, TILE_COAL_ORE, TILE_COAL_ORE, 0xFF565656.toInt()),
        BlockDefinition(IRON_ORE, "minecraft:iron_ore", "Iron Ore", BlockCategory.ORES, TILE_IRON_ORE, TILE_IRON_ORE, TILE_IRON_ORE, 0xFF8E8277.toInt()),
        BlockDefinition(GOLD_ORE, "minecraft:gold_ore", "Gold Ore", BlockCategory.ORES, TILE_GOLD_ORE, TILE_GOLD_ORE, TILE_GOLD_ORE, 0xFFBFA848.toInt()),
        BlockDefinition(DIAMOND_ORE, "minecraft:diamond_ore", "Diamond Ore", BlockCategory.ORES, TILE_DIAMOND_ORE, TILE_DIAMOND_ORE, TILE_DIAMOND_ORE, 0xFF4ECBC6.toInt()),
        BlockDefinition(EMERALD_ORE, "minecraft:emerald_ore", "Emerald Ore", BlockCategory.ORES, TILE_EMERALD_ORE, TILE_EMERALD_ORE, TILE_EMERALD_ORE, 0xFF32B859.toInt()),
        BlockDefinition(REDSTONE_ORE, "minecraft:redstone_ore", "Redstone Ore", BlockCategory.ORES, TILE_REDSTONE_ORE, TILE_REDSTONE_ORE, TILE_REDSTONE_ORE, 0xFFA33B3B.toInt()),
        BlockDefinition(BEDROCK, "minecraft:bedrock", "Bedrock", BlockCategory.NATURAL, TILE_BEDROCK, TILE_BEDROCK, TILE_BEDROCK, 0xFF3C3C3C.toInt()),
        BlockDefinition(SNOW, "minecraft:snow", "Snow Block", BlockCategory.NATURAL, TILE_SNOW, TILE_SNOW, TILE_SNOW, 0xFFEEF5F6.toInt()),
        BlockDefinition(ICE, "minecraft:ice", "Ice", BlockCategory.NATURAL, TILE_ICE, TILE_ICE, TILE_ICE, 0xFF8DB5F0.toInt(), isTransparent = true),
        BlockDefinition(BRICKS, "minecraft:bricks", "Bricks", BlockCategory.BUILDING, TILE_BRICKS, TILE_BRICKS, TILE_BRICKS, 0xFF964A3D.toInt()),
        BlockDefinition(STONE_BRICKS, "minecraft:stone_bricks", "Stone Bricks", BlockCategory.BUILDING, TILE_STONE_BRICKS, TILE_STONE_BRICKS, TILE_STONE_BRICKS, 0xFF767676.toInt()),
        BlockDefinition(OBSIDIAN, "minecraft:obsidian", "Obsidian", BlockCategory.BUILDING, TILE_OBSIDIAN, TILE_OBSIDIAN, TILE_OBSIDIAN, 0xFF1F1C29.toInt()),
        BlockDefinition(NETHERRACK, "minecraft:netherrack", "Netherrack", BlockCategory.NATURAL, TILE_NETHERRACK, TILE_NETHERRACK, TILE_NETHERRACK, 0xFF6B3232.toInt()),
        BlockDefinition(GLOWSTONE, "minecraft:glowstone", "Glowstone", BlockCategory.DECOR, TILE_GLOWSTONE, TILE_GLOWSTONE, TILE_GLOWSTONE, 0xFFE6BA58.toInt(), isEmissive = true),
        BlockDefinition(BIRCH_LOG, "minecraft:birch_log", "Birch Log", BlockCategory.WOOD, TILE_OAK_LOG_TOP, TILE_BIRCH_LOG_SIDE, TILE_OAK_LOG_TOP, 0xFFD9D5CA.toInt()),
        BlockDefinition(BIRCH_PLANKS, "minecraft:birch_planks", "Birch Planks", BlockCategory.WOOD, TILE_BIRCH_PLANKS, TILE_BIRCH_PLANKS, TILE_BIRCH_PLANKS, 0xFFC5B682.toInt()),
        BlockDefinition(SPRUCE_LOG, "minecraft:spruce_log", "Spruce Log", BlockCategory.WOOD, TILE_OAK_LOG_TOP, TILE_SPRUCE_LOG_SIDE, TILE_OAK_LOG_TOP, 0xFF3E2914.toInt()),
        BlockDefinition(SPRUCE_LEAVES, "minecraft:spruce_leaves", "Spruce Leaves", BlockCategory.PLANTS, TILE_SPRUCE_LEAVES, TILE_SPRUCE_LEAVES, TILE_SPRUCE_LEAVES, 0xFF2B5233.toInt(), isTransparent = true),
        BlockDefinition(SANDSTONE, "minecraft:sandstone", "Sandstone", BlockCategory.BUILDING, TILE_SANDSTONE_TOP, TILE_SANDSTONE_SIDE, TILE_SANDSTONE_SIDE, 0xFFDAD09C.toInt()),
        BlockDefinition(TERRACOTTA, "minecraft:terracotta", "Terracotta", BlockCategory.BUILDING, TILE_TERRACOTTA, TILE_TERRACOTTA, TILE_TERRACOTTA, 0xFF985C43.toInt()),
        BlockDefinition(DEEPSLATE, "minecraft:deepslate", "Deepslate", BlockCategory.NATURAL, TILE_DEEPSLATE, TILE_DEEPSLATE, TILE_DEEPSLATE, 0xFF4C4C52.toInt()),
        BlockDefinition(CRAFTING_TABLE, "minecraft:crafting_table", "Crafting Table", BlockCategory.DECOR, TILE_CRAFTING_TOP, TILE_CRAFTING_SIDE, TILE_OAK_PLANKS, 0xFF916741.toInt()),
        BlockDefinition(FURNACE, "minecraft:furnace", "Furnace", BlockCategory.DECOR, TILE_FURNACE_SIDE, TILE_FURNACE_FRONT, TILE_FURNACE_SIDE, 0xFF6B6B6B.toInt()),
        BlockDefinition(BOOKSHELF, "minecraft:bookshelf", "Bookshelf", BlockCategory.DECOR, TILE_OAK_PLANKS, TILE_BOOKSHELF, TILE_OAK_PLANKS, 0xFF8C6239.toInt()),
        BlockDefinition(MOSSY_COBBLESTONE, "minecraft:mossy_cobblestone", "Mossy Cobblestone", BlockCategory.BUILDING, TILE_MOSSY_COBBLE, TILE_MOSSY_COBBLE, TILE_MOSSY_COBBLE, 0xFF5D7652.toInt()),
        BlockDefinition(CLAY, "minecraft:clay", "Clay", BlockCategory.NATURAL, TILE_CLAY, TILE_CLAY, TILE_CLAY, 0xFF9CA4B0.toInt()),
        BlockDefinition(PODZOL, "minecraft:podzol", "Podzol", BlockCategory.NATURAL, TILE_PODZOL_TOP, TILE_PODZOL_SIDE, TILE_DIRT, 0xFF684724.toInt()),
        BlockDefinition(MYCELIUM, "minecraft:mycelium", "Mycelium", BlockCategory.NATURAL, TILE_MYCELIUM_TOP, TILE_DIRT, TILE_DIRT, 0xFF6C5F65.toInt()),
        BlockDefinition(WHITE_WOOL, "minecraft:white_wool", "White Wool", BlockCategory.DECOR, TILE_WHITE_WOOL, TILE_WHITE_WOOL, TILE_WHITE_WOOL, 0xFFEAEAEA.toInt()),
        BlockDefinition(RED_WOOL, "minecraft:red_wool", "Red Wool", BlockCategory.DECOR, TILE_RED_WOOL, TILE_RED_WOOL, TILE_RED_WOOL, 0xFFA52C26.toInt()),
        BlockDefinition(GREEN_WOOL, "minecraft:green_wool", "Green Wool", BlockCategory.DECOR, TILE_GREEN_WOOL, TILE_GREEN_WOOL, TILE_GREEN_WOOL, 0xFF496A22.toInt()),
        BlockDefinition(BLUE_WOOL, "minecraft:blue_wool", "Blue Wool", BlockCategory.DECOR, TILE_BLUE_WOOL, TILE_BLUE_WOOL, TILE_BLUE_WOOL, 0xFF2E3C8C.toInt()),
        BlockDefinition(TNT, "minecraft:tnt", "TNT", BlockCategory.DECOR, TILE_TNT_TOP, TILE_TNT_SIDE, TILE_TNT_TOP, 0xFFB83D2D.toInt()),
        BlockDefinition(PUMPKIN, "minecraft:pumpkin", "Pumpkin", BlockCategory.PLANTS, TILE_PUMPKIN_TOP, TILE_PUMPKIN_SIDE, TILE_PUMPKIN_TOP, 0xFFC77322.toInt()),
        BlockDefinition(HAY_BLOCK, "minecraft:hay_block", "Hay Bale", BlockCategory.DECOR, TILE_HAY_SIDE, TILE_HAY_SIDE, TILE_HAY_SIDE, 0xFFB99C2E.toInt()),
        BlockDefinition(GOLD_BLOCK, "minecraft:gold_block", "Gold Block", BlockCategory.ORES, TILE_GOLD_BLOCK, TILE_GOLD_BLOCK, TILE_GOLD_BLOCK, 0xFFF5CC3D.toInt()),
        BlockDefinition(IRON_BLOCK, "minecraft:iron_block", "Iron Block", BlockCategory.ORES, TILE_IRON_BLOCK, TILE_IRON_BLOCK, TILE_IRON_BLOCK, 0xFFD9D9D9.toInt()),
        BlockDefinition(DIAMOND_BLOCK, "minecraft:diamond_block", "Diamond Block", BlockCategory.ORES, TILE_DIAMOND_BLOCK, TILE_DIAMOND_BLOCK, TILE_DIAMOND_BLOCK, 0xFF56DFD7.toInt()),
        BlockDefinition(EMERALD_BLOCK, "minecraft:emerald_block", "Emerald Block", BlockCategory.ORES, TILE_EMERALD_BLOCK, TILE_EMERALD_BLOCK, TILE_EMERALD_BLOCK, 0xFF39D268.toInt()),
        BlockDefinition(OAK_SAPLING, "minecraft:oak_sapling", "Oak Sapling", BlockCategory.PLANTS, TILE_SAPLING, TILE_SAPLING, TILE_SAPLING, 0xFF4F8E32.toInt(), isSolid = false, isTransparent = true),
        BlockDefinition(POPPY, "minecraft:poppy", "Poppy", BlockCategory.PLANTS, TILE_POPPY, TILE_POPPY, TILE_POPPY, 0xFFD2372C.toInt(), isSolid = false, isTransparent = true),
        BlockDefinition(TORCH, "minecraft:torch", "Torch", BlockCategory.DECOR, TILE_TORCH, TILE_TORCH, TILE_TORCH, 0xFFFFD15C.toInt(), isSolid = false, isTransparent = true, isEmissive = true),
        BlockDefinition(DARK_OAK_LOG, "minecraft:dark_oak_log", "Dark Oak Log", BlockCategory.WOOD, TILE_OAK_LOG_TOP, TILE_DARK_OAK_LOG, TILE_OAK_LOG_TOP, 0xFF3D2A19.toInt()),
        BlockDefinition(DARK_OAK_PLANKS, "minecraft:dark_oak_planks", "Dark Oak Planks", BlockCategory.WOOD, TILE_DARK_OAK_PLANKS, TILE_DARK_OAK_PLANKS, TILE_DARK_OAK_PLANKS, 0xFF4A311D.toInt()),
        BlockDefinition(CHERRY_LEAVES, "minecraft:cherry_leaves", "Cherry Leaves", BlockCategory.PLANTS, TILE_CHERRY_LEAVES, TILE_CHERRY_LEAVES, TILE_CHERRY_LEAVES, 0xFFF29ECA.toInt(), isTransparent = true),
        BlockDefinition(PINK_PETALS, "minecraft:pink_petals", "Pink Petals", BlockCategory.PLANTS, TILE_PINK_PETALS, TILE_PINK_PETALS, TILE_PINK_PETALS, 0xFFF5A9D0.toInt(), isSolid = false, isTransparent = true)
    )

    private val byIdMap: Map<Short, BlockDefinition> = definitions.associateBy { it.id }

    private val nameToIdMap: Map<String, Short> = buildMap {
        definitions.forEach { put(it.minecraftId, it.id) }
        // Common Bedrock & Java aliases
        put("minecraft:grass", GRASS_BLOCK)
        put("minecraft:short_grass", OAK_SAPLING)
        put("minecraft:tallgrass", OAK_SAPLING)
        put("minecraft:tall_grass", OAK_SAPLING)
        put("minecraft:fern", OAK_SAPLING)
        put("minecraft:flowing_water", WATER)
        put("minecraft:flowing_lava", LAVA)
        put("minecraft:log", OAK_LOG)
        put("minecraft:log2", DARK_OAK_LOG)
        put("minecraft:planks", OAK_PLANKS)
        put("minecraft:leaves", OAK_LEAVES)
        put("minecraft:leaves2", SPRUCE_LEAVES)
        put("minecraft:jungle_leaves", OAK_LEAVES)
        put("minecraft:birch_leaves", OAK_LEAVES)
        put("minecraft:dark_oak_leaves", SPRUCE_LEAVES)
        put("minecraft:acacia_leaves", OAK_LEAVES)
        put("minecraft:azalea_leaves", OAK_LEAVES)
        put("minecraft:jungle_log", OAK_LOG)
        put("minecraft:acacia_log", OAK_LOG)
        put("minecraft:spruce_planks", DARK_OAK_PLANKS)
        put("minecraft:jungle_planks", OAK_PLANKS)
        put("minecraft:acacia_planks", OAK_PLANKS)
        put("minecraft:oak_stairs", OAK_PLANKS)
        put("minecraft:oak_slab", OAK_PLANKS)
        put("minecraft:oak_fence", OAK_PLANKS)
        put("minecraft:cobblestone_wall", COBBLESTONE)
        put("minecraft:stonebrick", STONE_BRICKS)
        put("minecraft:mossy_stone_bricks", MOSSY_COBBLESTONE)
        put("minecraft:coarse_dirt", DIRT)
        put("minecraft:rooted_dirt", DIRT)
        put("minecraft:grass_path", PODZOL)
        put("minecraft:dirt_path", PODZOL)
        put("minecraft:farmland", PODZOL)
        put("minecraft:snow_layer", SNOW)
        put("minecraft:powder_snow", SNOW)
        put("minecraft:packed_ice", ICE)
        put("minecraft:blue_ice", ICE)
        put("minecraft:red_sand", SAND)
        put("minecraft:red_sandstone", TERRACOTTA)
        put("minecraft:hardened_clay", TERRACOTTA)
        put("minecraft:stained_hardened_clay", TERRACOTTA)
        put("minecraft:deepslate_coal_ore", COAL_ORE)
        put("minecraft:deepslate_iron_ore", IRON_ORE)
        put("minecraft:deepslate_gold_ore", GOLD_ORE)
        put("minecraft:deepslate_diamond_ore", DIAMOND_ORE)
        put("minecraft:deepslate_emerald_ore", EMERALD_ORE)
        put("minecraft:deepslate_redstone_ore", REDSTONE_ORE)
        put("minecraft:lit_redstone_ore", REDSTONE_ORE)
        put("minecraft:copper_ore", IRON_ORE)
        put("minecraft:tuff", DEEPSLATE)
        put("minecraft:andesite", STONE)
        put("minecraft:diorite", BIRCH_LOG)
        put("minecraft:granite", TERRACOTTA)
        put("minecraft:calcite", SNOW)
        put("minecraft:wool", WHITE_WOOL)
        put("minecraft:lit_pumpkin", PUMPKIN)
        put("minecraft:carved_pumpkin", PUMPKIN)
        put("minecraft:chest", OAK_PLANKS)
        put("minecraft:barrel", OAK_PLANKS)
        put("minecraft:oak_door", OAK_PLANKS)
        put("minecraft:glass_pane", GLASS)
        put("minecraft:stained_glass", GLASS)
        put("minecraft:yellow_flower", OAK_SAPLING)
        put("minecraft:dandelion", OAK_SAPLING)
        put("minecraft:red_flower", POPPY)
        put("minecraft:sugar_cane", OAK_SAPLING)
        put("minecraft:reeds", OAK_SAPLING)
        put("minecraft:cactus", GREEN_WOOL)
        put("minecraft:cave_air", AIR)
        put("minecraft:void_air", AIR)
        put("minecraft:structure_void", AIR)
        // Underwater plants -> treat as Water on surface/3D so oceans/rivers never leave gaps
        put("minecraft:seagrass", WATER)
        put("minecraft:tall_seagrass", WATER)
        put("minecraft:kelp", WATER)
        put("minecraft:kelp_plant", WATER)
        put("minecraft:bubble_column", WATER)
        put("minecraft:sea_pickle", WATER)
        // Modern 1.20 - 1.26 terrain & foliage blocks
        put("minecraft:cherry_log", DARK_OAK_LOG)
        put("minecraft:cherry_wood", DARK_OAK_LOG)
        put("minecraft:cherry_planks", BIRCH_PLANKS)
        put("minecraft:cherry_leaves", CHERRY_LEAVES)
        put("minecraft:cherry_sapling", PINK_PETALS)
        put("minecraft:pink_petals", PINK_PETALS)
        put("minecraft:wildflowers", OAK_SAPLING)
        put("minecraft:leaf_litter", PODZOL)
        put("minecraft:bush", OAK_LEAVES)
        put("minecraft:firefly_bush", OAK_LEAVES)
        put("minecraft:short_dry_grass", SANDSTONE)
        put("minecraft:tall_dry_grass", SANDSTONE)
        put("minecraft:cactus_flower", PINK_PETALS)
        put("minecraft:mangrove_log", DARK_OAK_LOG)
        put("minecraft:mangrove_wood", DARK_OAK_LOG)
        put("minecraft:mangrove_roots", OAK_LOG)
        put("minecraft:muddy_mangrove_roots", PODZOL)
        put("minecraft:mangrove_leaves", OAK_LEAVES)
        put("minecraft:mud", DEEPSLATE)
        put("minecraft:packed_mud", TERRACOTTA)
        put("minecraft:mud_bricks", TERRACOTTA)
        put("minecraft:pale_oak_log", BIRCH_LOG)
        put("minecraft:pale_oak_planks", BIRCH_PLANKS)
        put("minecraft:pale_oak_leaves", CLAY)
        put("minecraft:pale_moss_block", CLAY)
        put("minecraft:pale_moss_carpet", CLAY)
        put("minecraft:moss_block", GRASS_BLOCK)
        put("minecraft:moss_carpet", GRASS_BLOCK)
        put("minecraft:azalea", OAK_SAPLING)
        put("minecraft:flowering_azalea", POPPY)
        put("minecraft:azalea_leaves_flowered", OAK_LEAVES)
        put("minecraft:bamboo_block", OAK_SAPLING)
        put("minecraft:bamboo", OAK_SAPLING)
        put("minecraft:bamboo_planks", BIRCH_PLANKS)
        put("minecraft:cobbled_deepslate", DEEPSLATE)
        put("minecraft:polished_deepslate", DEEPSLATE)
        put("minecraft:deepslate_bricks", DEEPSLATE)
        put("minecraft:deepslate_tiles", DEEPSLATE)
        put("minecraft:dripstone_block", DIRT)
        put("minecraft:pointed_dripstone", STONE)
        put("minecraft:amethyst_block", OBSIDIAN)
        put("minecraft:smooth_basalt", DEEPSLATE)
        put("minecraft:basalt", DEEPSLATE)
        put("minecraft:blackstone", OBSIDIAN)
        put("minecraft:copper_block", TERRACOTTA)
        put("minecraft:raw_copper_block", TERRACOTTA)
        put("minecraft:sculk", OBSIDIAN)
        put("minecraft:sculk_vein", OBSIDIAN)
        put("minecraft:waterlily", OAK_LEAVES)
        put("minecraft:lily_pad", OAK_LEAVES)
        put("minecraft:vine", OAK_LEAVES)
        put("minecraft:glow_lichen", STONE)
        put("minecraft:wall_torch", TORCH)
        put("minecraft:soul_torch", TORCH)
        put("minecraft:soul_wall_torch", TORCH)
        put("minecraft:lantern", TORCH)
        put("minecraft:soul_lantern", TORCH)
        put("minecraft:redstone_torch", TORCH)
    }

    // Legacy numeric IDs (Bedrock LegacyTerrain / pre-1.13 Java)
    private val legacyIdMap: Map<Int, Short> = mapOf(
        0 to AIR,
        1 to STONE,
        2 to GRASS_BLOCK,
        3 to DIRT,
        4 to COBBLESTONE,
        5 to OAK_PLANKS,
        6 to OAK_SAPLING,
        7 to BEDROCK,
        8 to WATER,
        9 to WATER,
        10 to LAVA,
        11 to LAVA,
        12 to SAND,
        13 to GRAVEL,
        14 to GOLD_ORE,
        15 to IRON_ORE,
        16 to COAL_ORE,
        17 to OAK_LOG,
        18 to OAK_LEAVES,
        20 to GLASS,
        24 to SANDSTONE,
        31 to OAK_SAPLING,
        35 to WHITE_WOOL,
        37 to POPPY,
        38 to POPPY,
        41 to GOLD_BLOCK,
        42 to IRON_BLOCK,
        45 to BRICKS,
        46 to TNT,
        47 to BOOKSHELF,
        48 to MOSSY_COBBLESTONE,
        49 to OBSIDIAN,
        50 to TORCH,
        56 to DIAMOND_ORE,
        57 to DIAMOND_BLOCK,
        58 to CRAFTING_TABLE,
        60 to PODZOL,
        61 to FURNACE,
        62 to FURNACE,
        73 to REDSTONE_ORE,
        78 to SNOW,
        79 to ICE,
        80 to SNOW,
        82 to CLAY,
        86 to PUMPKIN,
        87 to NETHERRACK,
        89 to GLOWSTONE,
        98 to STONE_BRICKS,
        110 to MYCELIUM,
        129 to EMERALD_ORE,
        133 to EMERALD_BLOCK,
        159 to TERRACOTTA,
        161 to SPRUCE_LEAVES,
        162 to DARK_OAK_LOG,
        170 to HAY_BLOCK,
        172 to TERRACOTTA,
        174 to ICE
    )

    fun fromMinecraftName(rawName: String): Short {
        val normalized = if (rawName.contains(':')) rawName.lowercase() else "minecraft:${rawName.lowercase()}"
        nameToIdMap[normalized]?.let { return it }
        val shortName = normalized.substringAfter(':')
        return when {
            shortName == "air" || shortName == "cave_air" || shortName == "void_air" || shortName == "structure_void" -> AIR
            shortName.contains("water") || shortName.contains("kelp") || shortName.contains("seagrass") || shortName.contains("coral") -> WATER
            shortName.contains("lava") -> LAVA
            shortName.contains("cherry_leaves") || shortName.contains("cherry_blossom") -> CHERRY_LEAVES
            shortName.contains("petals") -> PINK_PETALS
            shortName.contains("leaves") || shortName.contains("foliage") || shortName.contains("bush") -> OAK_LEAVES
            shortName.contains("log") || shortName.contains("wood") || shortName.contains("stem") -> OAK_LOG
            shortName.contains("plank") -> OAK_PLANKS
            shortName.contains("grass") || shortName.contains("moss") -> GRASS_BLOCK
            shortName.contains("dirt") || shortName.contains("podzol") || shortName.contains("mud") -> DIRT
            shortName.contains("sandstone") -> SANDSTONE
            shortName.contains("red_sand") -> TERRACOTTA
            shortName.contains("sand") -> SAND
            shortName.contains("gravel") -> GRAVEL
            shortName.contains("cobble") -> COBBLESTONE
            shortName.contains("brick") -> STONE_BRICKS
            shortName.contains("deepslate") || shortName.contains("basalt") || shortName.contains("tuff") -> DEEPSLATE
            shortName.contains("glass") -> GLASS
            shortName.contains("snow") -> SNOW
            shortName.contains("ice") -> ICE
            shortName.contains("ore") -> IRON_ORE
            shortName.contains("terracotta") || shortName.contains("concrete") || shortName.contains("copper") -> TERRACOTTA
            shortName.contains("wool") -> WHITE_WOOL
            shortName.contains("flower") || shortName.contains("fern") || shortName.contains("sapling") -> OAK_SAPLING
            shortName.contains("torch") || shortName.contains("lantern") -> TORCH
            shortName.contains("oak") || shortName.contains("spruce") || shortName.contains("birch") || shortName.contains("acacia") || shortName.contains("jungle") -> OAK_PLANKS
            else -> STONE
        }
    }

    fun fromLegacyNumericId(id: Int): Short = legacyIdMap[id] ?: if (id == 0) AIR else STONE

    fun get(id: Short): BlockDefinition = byIdMap[id] ?: definitions.first()

    fun placeableBlocks(): List<BlockDefinition> = definitions.filter { it.id != AIR }

    fun isNonCubeMesh(id: Short): Boolean = id == TORCH || id == POPPY || id == OAK_SAPLING || id == PINK_PETALS
}
