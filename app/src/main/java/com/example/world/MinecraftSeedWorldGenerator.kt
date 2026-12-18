package com.example.world

import android.graphics.Bitmap
import com.example.model.BlockRegistry
import com.example.model.ChunkCoord
import com.example.model.ChunkData
import com.example.nativecore.NativeEngine
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

enum class SeedGenMode(val id: Int, val label: String) {
    MCPE(0, "MCPE Gen"),
    JAVA(1, "Java Gen")
}

enum class StructureType(val id: Int, val label: String, val badge: String, val colorArgb: Int) {
    VILLAGE(0, "Village", "V", 0xFF4ADE80.toInt()),
    OUTPOST(1, "Pillager Outpost", "P", 0xFFF87171.toInt()),
    RUINED_PORTAL(2, "Ruined Portal", "R", 0xFFC084FC.toInt()),
    DESERT_TEMPLE(3, "Desert Temple", "D", 0xFFFACC15.toInt()),
    MANSION(4, "Woodland Mansion", "M", 0xFFA16207.toInt()),
    MONUMENT(5, "Ocean Monument", "O", 0xFF38BDF8.toInt()),
    STRONGHOLD(6, "Stronghold", "S", 0xFF94A3B8.toInt()),
    ANCIENT_CITY(7, "Ancient City", "A", 0xFF2DD4BF.toInt()),
    TRIAL_CHAMBERS(8, "Trial Chambers", "T", 0xFFFB923C.toInt())
}

data class StructurePin(
    val type: StructureType,
    val chunkX: Int,
    val chunkZ: Int
)

enum class SeedBiome(val label: String, val mapColorArgb: Int) {
    DEEP_OCEAN("Deep Ocean", 0xFF1A438A.toInt()),
    OCEAN("Ocean", 0xFF285EB8.toInt()),
    RIVER("River", 0xFF2F69C8.toInt()),
    BEACH("Beach", 0xFFDBD3A0.toInt()),
    PLAINS("Plains", 0xFF6AB042.toInt()),
    MEADOW("Meadow", 0xFF5FA648.toInt()),
    FOREST("Forest", 0xFF42842E.toInt()),
    TAIGA("Taiga", 0xFF2E5C38.toInt()),
    CHERRY_GROVE("Cherry Grove", 0xFFF29ECA.toInt()),
    DESERT("Desert", 0xFFE3D89A.toInt()),
    BADLANDS("Badlands", 0xFFAD5C3A.toInt()),
    SNOWY_PLAINS("Snowy Plains", 0xFFEAF2F5.toInt()),
    JAGGED_PEAKS("Frozen Peaks", 0xFFD9E4EC.toInt())
}

/**
 * Deterministic multi-octave Overworld Minecraft seed generator.
 * Produces matching continents, oceans, rivers, cherry groves, meadows, forests,
 * deserts, badlands, snowy peaks, trees, caves, deepslate, and ores from any seed.
 */
object MinecraftSeedWorldGenerator {
    const val SEA_LEVEL = 62
    const val MIN_Y = -16
    const val MAX_Y = 144

    fun findStructuresInRange(
        seed: Long,
        mode: SeedGenMode,
        minCx: Int,
        maxCx: Int,
        minCz: Int,
        maxCz: Int
    ): List<StructurePin> {
        if (!NativeEngine.isLoaded) return emptyList()
        val raw = NativeEngine.nativeFindStructures(seed, mode.id, minCx, maxCx, minCz, maxCz)
        val out = ArrayList<StructurePin>(raw.size / 3)
        var i = 0
        while (i + 2 < raw.size) {
            val typeId = raw[i]
            val cx = raw[i + 1]
            val cz = raw[i + 2]
            val type = StructureType.entries.firstOrNull { it.id == typeId }
            if (type != null) {
                out.add(StructurePin(type, cx, cz))
            }
            i += 3
        }
        return out
    }

    fun parseSeed(raw: String): Long {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return System.currentTimeMillis()
        trimmed.toLongOrNull()?.let { return it }
        var h = 0
        for (ch in trimmed) {
            h = 31 * h + ch.code
        }
        return h.toLong()
    }

    fun render2DPreviewBitmap(seed: Long, cx: Int, cz: Int, mode: SeedGenMode = SeedGenMode.MCPE): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        if (NativeEngine.isLoaded) {
            val pixels = NativeEngine.nativeRender2DPreview(seed, mode.id, cx, cz)
            if (pixels.size == 256) {
                bmp.setPixels(pixels, 0, 16, 0, 0, 16, 16)
                return bmp
            }
        }
        val baseX = cx * 16
        val baseZ = cz * 16
        for (lz in 0 until 16) {
            for (lx in 0 until 16) {
                val wx = baseX + lx
                val wz = baseZ + lz
                val (sy, biome) = surfaceHeightAt(seed, wx, wz)
                val baseColor = biome.mapColorArgb
                val (northY, _) = surfaceHeightAt(seed, wx, wz - 1)
                val shade = when {
                    sy > northY -> 1.10f
                    sy < northY -> 0.88f
                    else -> 1.0f
                }
                val band = if ((sy and 3) == 0) 0.94f else 1.0f
                val f = shade * band
                val r = (android.graphics.Color.red(baseColor) * f).toInt().coerceIn(0, 255)
                val g = (android.graphics.Color.green(baseColor) * f).toInt().coerceIn(0, 255)
                val b = (android.graphics.Color.blue(baseColor) * f).toInt().coerceIn(0, 255)
                bmp.setPixel(lx, lz, android.graphics.Color.rgb(r, g, b))
            }
        }
        return bmp
    }

    fun biomeAt(seed: Long, wx: Int, wz: Int, mode: SeedGenMode = SeedGenMode.MCPE): SeedBiome {
        if (NativeEngine.isLoaded) {
            val id = NativeEngine.nativeBiomeAt(seed, mode.id, wx, wz)
            SeedBiome.entries.getOrNull(id)?.let { return it }
        }
        val x = wx.toDouble()
        val z = wz.toDouble()
        val cont = fbm2D(seed + 101L, x * 0.0022, z * 0.0022, 4)
        val eros = fbm2D(seed + 202L, x * 0.0034, z * 0.0034, 3)
        val weird = fbm2D(seed + 303L, x * 0.0046, z * 0.0046, 3)
        val temp = fbm2D(seed + 404L, x * 0.0018, z * 0.0018, 3)
        val humid = fbm2D(seed + 505L, x * 0.0019, z * 0.0019, 3)

        if (cont < -0.26) return SeedBiome.DEEP_OCEAN
        if (cont < -0.11) return SeedBiome.OCEAN
        if (cont < -0.065 && eros > -0.2) return SeedBiome.BEACH
        if (abs(weird) < 0.048 && cont in -0.08..0.38) return SeedBiome.RIVER

        val mountainRidge = (1.0 - abs(weird)) * (if (eros < -0.18) 1.0 else 0.35) + cont * 0.45
        if (mountainRidge > 0.84) return SeedBiome.JAGGED_PEAKS

        return when {
            temp < -0.24 -> SeedBiome.SNOWY_PLAINS
            temp > 0.28 && humid < -0.08 -> if (eros < 0.05) SeedBiome.BADLANDS else SeedBiome.DESERT
            temp in -0.10..0.24 && humid > 0.14 && mountainRidge > 0.42 -> SeedBiome.CHERRY_GROVE
            humid > 0.22 && temp < 0.0 -> SeedBiome.TAIGA
            humid > 0.08 -> SeedBiome.FOREST
            eros < 0.10 && cont > 0.08 -> SeedBiome.MEADOW
            else -> SeedBiome.PLAINS
        }
    }

    fun surfaceHeightAt(seed: Long, wx: Int, wz: Int, mode: SeedGenMode = SeedGenMode.MCPE): Pair<Int, SeedBiome> {
        if (NativeEngine.isLoaded) {
            val y = NativeEngine.nativeSurfaceHeightAt(seed, mode.id, wx, wz)
            val b = biomeAt(seed, wx, wz, mode)
            return y to b
        }
        val x = wx.toDouble()
        val z = wz.toDouble()
        val cont = fbm2D(seed + 101L, x * 0.0022, z * 0.0022, 4)
        val eros = fbm2D(seed + 202L, x * 0.0034, z * 0.0034, 3)
        val weird = fbm2D(seed + 303L, x * 0.0046, z * 0.0046, 3)
        val detail = fbm2D(seed + 606L, x * 0.021, z * 0.021, 3)
        val biome = biomeAt(seed, wx, wz)

        val baseHeight = when {
            cont < -0.26 -> 42.0 + cont * 22.0
            cont < -0.11 -> 54.0 + (cont + 0.11) * 65.0
            cont < -0.065 -> 62.5 + detail * 2.0
            else -> {
                val land = (cont + 0.065).coerceAtLeast(0.0)
                val hilliness = ((1.0 - eros).coerceAtLeast(0.1)) * 18.0
                val ridge = max(0.0, 1.0 - abs(weird) * 2.2) * (if (eros < -0.1) 28.0 else 8.0)
                63.5 + land * 26.0 + hilliness * (detail * 0.5 + 0.25) + ridge
            }
        }

        val riverCarve = if (biome == SeedBiome.RIVER) {
            val t = (1.0 - abs(weird) / 0.048).coerceIn(0.0, 1.0)
            t * 9.5
        } else 0.0

        val finalY = (baseHeight - riverCarve).toInt().coerceIn(MIN_Y + 6, MAX_Y - 12)
        return finalY to biome
    }

    fun findSpawnPoint(seed: Long, mode: SeedGenMode = SeedGenMode.MCPE): Triple<Int, Int, Int> {
        if (NativeEngine.isLoaded) {
            val coords = NativeEngine.nativeFindSpawnPoint(seed, mode.id)
            if (coords.size == 3) {
                return Triple(coords[0], coords[1], coords[2])
            }
        }
        for (radius in 0..256 step 16) {
            for (angleIdx in 0 until 8) {
                val wx = when (angleIdx % 3) {
                    0 -> radius
                    1 -> -radius
                    else -> 0
                }
                val wz = when (angleIdx / 3) {
                    0 -> 0
                    1 -> radius
                    else -> -radius
                }
                val (y, biome) = surfaceHeightAt(seed, wx, wz)
                if (y >= SEA_LEVEL + 1 && biome != SeedBiome.OCEAN && biome != SeedBiome.DEEP_OCEAN && biome != SeedBiome.RIVER) {
                    return Triple(wx, y + 1, wz)
                }
            }
        }
        val (y, _) = surfaceHeightAt(seed, 0, 0)
        return Triple(0, max(y + 1, SEA_LEVEL + 1), 0)
    }

    fun generateChunk(seed: Long, cx: Int, cz: Int, mode: SeedGenMode = SeedGenMode.MCPE): ChunkData {
        val height = MAX_Y - MIN_Y + 1
        if (NativeEngine.isLoaded) {
            val nativeBlocks = NativeEngine.nativeGenerateChunk(seed, mode.id, cx, cz)
            if (nativeBlocks.size == height * 256) {
                return ChunkData(ChunkCoord(cx, cz), MIN_Y, MAX_Y, nativeBlocks)
            }
        }
        val blocks = ShortArray(height * 256)
        val chunk = ChunkData(ChunkCoord(cx, cz), MIN_Y, MAX_Y, blocks)
        val baseWx = cx * 16
        val baseWz = cz * 16

        val surfaceY = IntArray(256)
        val surfaceBiome = Array(256) { SeedBiome.PLAINS }

        for (lz in 0 until 16) {
            val wz = baseWz + lz
            for (lx in 0 until 16) {
                val wx = baseWx + lx
                val (topY, biome) = surfaceHeightAt(seed, wx, wz)
                surfaceY[lz * 16 + lx] = topY
                surfaceBiome[lz * 16 + lx] = biome

                for (y in MIN_Y..max(topY, SEA_LEVEL)) {
                    val b = if (y <= MIN_Y + 1 + (hash3D(seed, wx, y, wz) and 1)) {
                        BlockRegistry.BEDROCK
                    } else if (y > topY) {
                        if (biome == SeedBiome.JAGGED_PEAKS && y == SEA_LEVEL) BlockRegistry.ICE else BlockRegistry.WATER
                    } else {
                        // Simple deterministic cave worm pockets underground
                        val caveNoise = if (y in (MIN_Y + 3)..(topY - 4)) {
                            abs(fbm2D(seed + 777L + y * 13L, wx * 0.06, wz * 0.06, 2))
                        } else 1.0
                        if (caveNoise < 0.045) {
                            BlockRegistry.AIR
                        } else if (y == topY) {
                            when {
                                topY < SEA_LEVEL - 1 -> if (biome == SeedBiome.DESERT) BlockRegistry.SAND else BlockRegistry.GRAVEL
                                topY <= SEA_LEVEL + 1 && biome != SeedBiome.SNOWY_PLAINS && biome != SeedBiome.BADLANDS -> BlockRegistry.SAND
                                biome == SeedBiome.DESERT -> BlockRegistry.SAND
                                biome == SeedBiome.BADLANDS -> BlockRegistry.TERRACOTTA
                                biome == SeedBiome.SNOWY_PLAINS -> BlockRegistry.SNOW
                                biome == SeedBiome.JAGGED_PEAKS -> if (topY > 98) BlockRegistry.SNOW else BlockRegistry.STONE
                                biome == SeedBiome.TAIGA -> if ((hash3D(seed, wx, 0, wz) and 3) == 0) BlockRegistry.PODZOL else BlockRegistry.GRASS_BLOCK
                                biome == SeedBiome.BEACH -> BlockRegistry.SAND
                                else -> BlockRegistry.GRASS_BLOCK
                            }
                        } else if (y >= topY - 3) {
                            when (biome) {
                                SeedBiome.DESERT, SeedBiome.BEACH -> BlockRegistry.SANDSTONE
                                SeedBiome.BADLANDS -> BlockRegistry.TERRACOTTA
                                SeedBiome.JAGGED_PEAKS -> BlockRegistry.STONE
                                else -> BlockRegistry.DIRT
                            }
                        } else if (y < 0) {
                            pickOreOrStone(seed, wx, y, wz, deepslate = true)
                        } else {
                            pickOreOrStone(seed, wx, y, wz, deepslate = false)
                        }
                    }
                    if (b != BlockRegistry.AIR) {
                        chunk.setBlock(lx, y, lz, b)
                    }
                }

                // Surface foliage (sparse grass/wildflowers/pink petals so 3D looks lush!)
                if (topY > SEA_LEVEL) {
                    val h = hash3D(seed + 888L, wx, topY, wz)
                    when (biome) {
                        SeedBiome.CHERRY_GROVE -> {
                            if ((h and 15) in 0..2) chunk.setBlock(lx, topY + 1, lz, BlockRegistry.PINK_PETALS)
                        }
                        SeedBiome.MEADOW, SeedBiome.PLAINS -> {
                            if ((h and 31) == 0) chunk.setBlock(lx, topY + 1, lz, BlockRegistry.POPPY)
                            else if ((h and 15) == 1) chunk.setBlock(lx, topY + 1, lz, BlockRegistry.OAK_SAPLING)
                        }
                        SeedBiome.FOREST, SeedBiome.TAIGA -> {
                            if ((h and 15) == 2) chunk.setBlock(lx, topY + 1, lz, BlockRegistry.OAK_SAPLING)
                        }
                        else -> Unit
                    }
                }
            }
        }

        // Deterministic trees inside chunk (checking margin 2..13 so canopies fit cleanly in chunk)
        for (lz in 2..13 step 3) {
            for (lx in 2..13 step 3) {
                val wx = baseWx + lx
                val wz = baseWz + lz
                val topY = surfaceY[lz * 16 + lx]
                val biome = surfaceBiome[lz * 16 + lx]
                if (topY <= SEA_LEVEL + 1) continue
                val treeRoll = hash3D(seed + 999L, wx, topY, wz) and 63
                val densityThreshold = when (biome) {
                    SeedBiome.FOREST -> 14
                    SeedBiome.TAIGA -> 12
                    SeedBiome.CHERRY_GROVE -> 10
                    SeedBiome.PLAINS, SeedBiome.MEADOW -> 2
                    else -> -1
                }
                if (treeRoll <= densityThreshold) {
                    placeTree(chunk, lx, topY + 1, lz, biome, treeRoll)
                }
            }
        }

        return chunk
    }

    private fun placeTree(
        chunk: ChunkData,
        lx: Int,
        baseY: Int,
        lz: Int,
        biome: SeedBiome,
        variant: Int
    ) {
        if (baseY + 8 > MAX_Y) return
        val isBirch = biome == SeedBiome.FOREST && (variant and 1) == 1
        val isSpruce = biome == SeedBiome.TAIGA
        val isCherry = biome == SeedBiome.CHERRY_GROVE
        val logId = when {
            isBirch -> BlockRegistry.BIRCH_LOG
            isSpruce -> BlockRegistry.SPRUCE_LOG
            isCherry -> BlockRegistry.DARK_OAK_LOG
            else -> BlockRegistry.OAK_LOG
        }
        val leavesId = when {
            isSpruce -> BlockRegistry.SPRUCE_LEAVES
            isCherry -> BlockRegistry.CHERRY_LEAVES
            else -> BlockRegistry.OAK_LEAVES
        }
        val trunkHeight = if (isSpruce) 6 else 4 + (variant and 1)
        for (dy in 0 until trunkHeight) {
            chunk.setBlock(lx, baseY + dy, lz, logId)
        }
        val top = baseY + trunkHeight
        if (isSpruce) {
            for (dy in -2..1) {
                val r = if (dy == 1) 0 else if (dy == 0) 1 else 2
                for (dz in -r..r) {
                    for (dx in -r..r) {
                        if (dx == 0 && dz == 0 && dy < 0) continue
                        if (abs(dx) + abs(dz) <= r + 1) {
                            chunk.setBlock(lx + dx, top + dy, lz + dz, leavesId)
                        }
                    }
                }
            }
        } else {
            for (dy in -2..1) {
                val r = if (dy == 1) 1 else 2
                for (dz in -r..r) {
                    for (dx in -r..r) {
                        if (dx == 0 && dz == 0 && dy < 0) continue
                        if (abs(dx) == r && abs(dz) == r && (dy == -2 || dy == 1)) continue
                        if (chunk.getBlock(lx + dx, top + dy, lz + dz) == BlockRegistry.AIR) {
                            chunk.setBlock(lx + dx, top + dy, lz + dz, leavesId)
                        }
                    }
                }
            }
        }
    }

    private fun pickOreOrStone(seed: Long, wx: Int, y: Int, wz: Int, deepslate: Boolean): Short {
        val h = hash3D(seed + 555L, wx, y, wz) and 255
        if (h == 0 && y < 12) return BlockRegistry.DIAMOND_ORE
        if (h in 1..3 && y < 28) return BlockRegistry.GOLD_ORE
        if (h in 4..8 && y < 48) return BlockRegistry.IRON_ORE
        if (h in 9..14 && y > 0) return BlockRegistry.COAL_ORE
        if (h == 15 && y < 8) return BlockRegistry.REDSTONE_ORE
        return if (deepslate) BlockRegistry.DEEPSLATE else BlockRegistry.STONE
    }

    private fun fbm2D(seed: Long, x: Double, z: Double, octaves: Int): Double {
        var total = 0.0
        var freq = 1.0
        var amp = 1.0
        var maxAmp = 0.0
        for (o in 0 until octaves) {
            total += valueNoise2D(seed + o * 7919L, x * freq, z * freq) * amp
            maxAmp += amp
            amp *= 0.5
            freq *= 2.02
        }
        return total / maxAmp
    }

    private fun valueNoise2D(seed: Long, x: Double, z: Double): Double {
        val xi = floor(x).toInt()
        val zi = floor(z).toInt()
        val xf = x - xi
        val zf = z - zi
        val u = xf * xf * (3.0 - 2.0 * xf)
        val v = zf * zf * (3.0 - 2.0 * zf)

        val n00 = hashNorm(seed, xi, zi)
        val n10 = hashNorm(seed, xi + 1, zi)
        val n01 = hashNorm(seed, xi, zi + 1)
        val n11 = hashNorm(seed, xi + 1, zi + 1)

        val nx0 = n00 + u * (n10 - n00)
        val nx1 = n01 + u * (n11 - n01)
        return nx0 + v * (nx1 - nx0)
    }

    private fun hashNorm(seed: Long, x: Int, z: Int): Double {
        var h = seed xor (x.toLong() * 341873128712L) xor (z.toLong() * 132897987541L)
        h = (h xor (h ushr 30)) * -4658895280553007687L
        h = (h xor (h ushr 27)) * -7723592293110705685L
        h = h xor (h ushr 31)
        return ((h and 0xFFFF).toDouble() / 32767.5) - 1.0
    }

    private fun hash3D(seed: Long, x: Int, y: Int, z: Int): Int {
        var h = seed xor (x.toLong() * 374761393L) xor (y.toLong() * 668265263L) xor (z.toLong() * 1442695041L)
        h = (h xor (h ushr 27)) * -4658895280553007687L
        return (h xor (h ushr 31)).toInt()
    }
}
