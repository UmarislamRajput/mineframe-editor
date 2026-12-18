package com.example.world

import com.example.model.BlockRegistry
import com.example.model.ChunkCoord
import com.example.model.ChunkData
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream
import java.util.zip.InflaterInputStream

/**
 * Decodes real Minecraft Bedrock subchunks (v1, v8, v9 + LegacyTerrain) from LevelDB,
 * as well as Java Edition Anvil (.mca) region files when a zipped Java world is imported.
 */
object BedrockChunkDecoder {
    private const val TAG_LEGACY_TERRAIN = 48 // 0x30
    private const val TAG_SUBCHUNK_PREFIX = 47 // 0x2F

    fun isOverworldSubChunkOrTerrainKey(key: ByteArray): Boolean {
        // Overworld keys have 9 or 10 bytes: [cx:4][cz:4][tag:1][subchunkY:1?]
        // Nether/End keys have 13 or 14 bytes: [cx:4][cz:4][dim:4][tag:1][subchunkY:1?]
        if (key.size == 9) {
            val tag = key[8].toInt() and 0xFF
            return tag == TAG_LEGACY_TERRAIN
        }
        if (key.size == 10) {
            val tag = key[8].toInt() and 0xFF
            return tag == TAG_SUBCHUNK_PREFIX
        }
        return false
    }

    fun decodeBedrockDb(
        dbDir: File,
        onChunkProgress: (discoveredCount: Int) -> Unit = {}
    ): Map<ChunkCoord, ChunkData> {
        val entries = LevelDbReader.readDatabaseKeys(dbDir, ::isOverworldSubChunkOrTerrainKey)
        if (entries.isEmpty()) return emptyMap()

        val subchunksByChunk = HashMap<ChunkCoord, MutableMap<Int, ShortArray>>()
        val legacyByChunk = HashMap<ChunkCoord, ShortArray>()

        for ((keyWrap, value) in entries) {
            val key = keyWrap.bytes
            val buf = ByteBuffer.wrap(key).order(ByteOrder.LITTLE_ENDIAN)
            val cx = buf.getInt(0)
            val cz = buf.getInt(4)
            // Sanity guard against bogus non-chunk keys
            if (cx !in -200_000..200_000 || cz !in -200_000..200_000) continue
            val coord = ChunkCoord(cx, cz)
            val tag = key[8].toInt() and 0xFF

            if (tag == TAG_SUBCHUNK_PREFIX && key.size == 10) {
                val defaultSubY = key[9].toInt() // signed byte -4..19
                val decoded = decodeSubChunk(value, defaultSubY)
                if (decoded != null) {
                    val (subY, blocks4096) = decoded
                    val map = subchunksByChunk.getOrPut(coord) { HashMap() }
                    map[subY] = blocks4096
                }
            } else if (tag == TAG_LEGACY_TERRAIN && key.size == 9) {
                val blocks = decodeLegacyTerrain(value)
                if (blocks != null) {
                    legacyByChunk[coord] = blocks
                }
            }
        }

        val result = LinkedHashMap<ChunkCoord, ChunkData>()

        for ((coord, subMap) in subchunksByChunk) {
            if (subMap.isEmpty()) continue
            val minSubY = subMap.keys.min()
            val maxSubY = subMap.keys.max()
            val minY = minSubY * 16
            val maxY = maxSubY * 16 + 15
            val totalHeight = maxY - minY + 1
            val fullBlocks = ShortArray(totalHeight * 256)

            for ((subY, subBlocks) in subMap) {
                val baseY = subY * 16 - minY
                for (lx in 0 until 16) {
                    for (lz in 0 until 16) {
                        for (ly in 0 until 16) {
                            val srcIdx = (lx shl 8) or (lz shl 4) or ly
                            val bId = subBlocks[srcIdx]
                            if (bId != BlockRegistry.AIR) {
                                val dstIdx = (baseY + ly) * 256 + lz * 16 + lx
                                fullBlocks[dstIdx] = bId
                            }
                        }
                    }
                }
            }
            result[coord] = ChunkData(coord, minY, maxY, fullBlocks)
            onChunkProgress(result.size)
        }

        for ((coord, blocks) in legacyByChunk) {
            if (!result.containsKey(coord)) {
                result[coord] = ChunkData(coord, 0, 127, blocks)
                onChunkProgress(result.size)
            }
        }
        return result
    }

    /**
     * Decodes Bedrock SubChunk v1, v8, or v9 into (subchunkY, ShortArray(4096) in XZY order).
     */
    fun decodeSubChunk(data: ByteArray, defaultSubY: Int): Pair<Int, ShortArray>? {
        if (data.size < 2) return null
        val version = data[0].toInt() and 0xFF
        var pos = 1
        var numStorages = 1
        var subY = defaultSubY

        when (version) {
            1 -> {
                numStorages = 1
            }
            8 -> {
                if (pos >= data.size) return null
                numStorages = data[pos++].toInt() and 0xFF
            }
            9 -> {
                if (pos + 1 >= data.size) return null
                numStorages = data[pos++].toInt() and 0xFF
                val parsedY = data[pos++].toInt() // signed byte -128..127
                subY = if (parsedY in -16..32) parsedY else defaultSubY
            }
            else -> return null
        }

        if (numStorages == 0) {
            return subY to ShortArray(4096)
        }
        if (pos >= data.size) return null

        val primary = decodeStorageLayer(data, pos) ?: return null
        val blocks = primary.first
        pos = primary.second

        // Decode Layer 1 (waterlogged blocks in rivers/oceans/caves) when present
        if (numStorages >= 2 && pos < data.size) {
            val waterLayer = decodeStorageLayer(data, pos)?.first
            if (waterLayer != null) {
                for (i in 0 until 4096) {
                    if (blocks[i] == BlockRegistry.AIR && waterLayer[i] != BlockRegistry.AIR) {
                        blocks[i] = waterLayer[i]
                    }
                }
            }
        }

        return subY to blocks
    }

    private fun decodeStorageLayer(data: ByteArray, startPos: Int): Pair<ShortArray, Int>? {
        if (startPos >= data.size) return null
        var pos = startPos
        val header = data[pos++].toInt() and 0xFF
        val isRuntime = (header and 1) != 0
        val bitsPerBlock = header ushr 1
        val blocks = ShortArray(4096)

        // bitsPerBlock == 127 (0x7F) means empty/inherit storage in Bedrock 1.18+
        if (bitsPerBlock == 0x7F) {
            return blocks to pos
        }

        if (bitsPerBlock == 0) {
            if (!isRuntime && pos < data.size) {
                // Handle both direct compound (0x0A...) and 4-byte paletteSize=1 + compound
                val nbtOffset = if ((data[pos].toInt() and 0xFF) == 10) {
                    pos
                } else if (pos + 4 < data.size && (data[pos + 4].toInt() and 0xFF) == 10) {
                    pos + 4
                } else {
                    pos
                }
                val parsed = NbtReader.readRootCompound(data, nbtOffset, littleEndian = true)
                if (parsed != null) {
                    val (compound, nextPos) = parsed
                    pos = nextPos
                    val name = compound.getString("name") ?: "minecraft:air"
                    val id = BlockRegistry.fromMinecraftName(name)
                    if (id != BlockRegistry.AIR) blocks.fill(id)
                }
            } else if (isRuntime && pos < data.size) {
                // Skip ZigZag VarInt32 runtime id if present
                while (pos < data.size) {
                    val b = data[pos++].toInt() and 0xFF
                    if ((b and 0x80) == 0) break
                }
            }
            return blocks to pos
        }

        if (bitsPerBlock !in 1..16) return null
        val blocksPerWord = 32 / bitsPerBlock
        if (blocksPerWord <= 0) return null
        val wordCount = (4096 + blocksPerWord - 1) / blocksPerWord
        val wordsBytes = wordCount * 4
        if (pos + wordsBytes > data.size) return null

        val wordBuf = ByteBuffer.wrap(data, pos, wordsBytes).order(ByteOrder.LITTLE_ENDIAN)
        val words = IntArray(wordCount) { wordBuf.int }
        pos += wordsBytes

        val paletteIds: ShortArray
        if (!isRuntime) {
            if (pos + 4 > data.size) return null
            val paletteSize = ByteBuffer.wrap(data, pos, 4).order(ByteOrder.LITTLE_ENDIAN).int
            pos += 4
            if (paletteSize <= 0 || paletteSize > 4096) return null
            paletteIds = ShortArray(paletteSize) { BlockRegistry.STONE }
            for (i in 0 until paletteSize) {
                val (compound, nextPos) = NbtReader.readRootCompound(data, pos, littleEndian = true) ?: break
                pos = nextPos
                val name = compound.getString("name") ?: "minecraft:air"
                paletteIds[i] = BlockRegistry.fromMinecraftName(name)
            }
        } else {
            // Skip VarInt palette size + ZigZag VarInt entries safely
            var pCount = 0
            var shift = 0
            while (pos < data.size) {
                val b = data[pos++].toInt() and 0xFF
                pCount = pCount or ((b and 0x7F) shl shift)
                if ((b and 0x80) == 0) break
                shift += 7
                if (shift > 28) return null
            }
            val actualCount = (pCount ushr 1) xor -(pCount and 1)
            if (actualCount <= 0 || actualCount > 4096) return null
            paletteIds = ShortArray(actualCount) { BlockRegistry.STONE }
            for (i in 0 until actualCount) {
                while (pos < data.size) {
                    val b = data[pos++].toInt() and 0xFF
                    if ((b and 0x80) == 0) break
                }
            }
        }

        val mask = (1 shl bitsPerBlock) - 1
        for (i in 0 until 4096) {
            val wordIdx = i / blocksPerWord
            val bitOffset = (i % blocksPerWord) * bitsPerBlock
            val paletteIdx = (words[wordIdx] ushr bitOffset) and mask
            if (paletteIdx in paletteIds.indices) {
                blocks[i] = paletteIds[paletteIdx]
            }
        }

        return blocks to pos
    }

    private fun decodeLegacyTerrain(data: ByteArray): ShortArray? {
        if (data.size < 32768) return null
        // Legacy format: 16*16*128 bytes in XZY order
        val out = ShortArray(128 * 256)
        for (lx in 0 until 16) {
            for (lz in 0 until 16) {
                for (ly in 0 until 128) {
                    val srcIdx = (lx shl 11) or (lz shl 7) or ly
                    val legacyId = data[srcIdx].toInt() and 0xFF
                    if (legacyId != 0) {
                        out[ly * 256 + lz * 16 + lx] = BlockRegistry.fromLegacyNumericId(legacyId)
                    }
                }
            }
        }
        return out
    }

    /**
     * Decodes Java Edition Anvil .mca region files (up to a sensible limit) for zipped Java worlds.
     */
    fun decodeJavaRegionFiles(
        regionDir: File,
        maxChunks: Int = 256,
        onChunkProgress: (discoveredCount: Int) -> Unit = {}
    ): Map<ChunkCoord, ChunkData> {
        val mcaFiles = regionDir.listFiles { f -> f.isFile && f.name.endsWith(".mca") }
            ?.sortedBy { it.name } ?: return emptyMap()
        val result = LinkedHashMap<ChunkCoord, ChunkData>()

        for (file in mcaFiles) {
            if (result.size >= maxChunks) break
            RandomAccessFile(file, "r").use { raf ->
                if (raf.length() < 8192) return@use
                val header = ByteArray(4096)
                raf.seek(0)
                raf.readFully(header)
                for (slot in 0 until 1024) {
                    if (result.size >= maxChunks) break
                    val off = slot * 4
                    val sectorOffset = ((header[off].toInt() and 0xFF) shl 16) or
                        ((header[off + 1].toInt() and 0xFF) shl 8) or
                        (header[off + 2].toInt() and 0xFF)
                    val sectorCount = header[off + 3].toInt() and 0xFF
                    if (sectorOffset == 0 || sectorCount == 0) continue

                    val byteOffset = sectorOffset.toLong() * 4096L
                    if (byteOffset + 5 > raf.length()) continue
                    raf.seek(byteOffset)
                    val len = raf.readInt()
                    val compression = raf.readUnsignedByte()
                    if (len <= 1 || len > sectorCount * 4096) continue
                    val compressed = ByteArray(len - 1)
                    raf.readFully(compressed)

                    val rawNbt = when (compression) {
                        1 -> GZIPInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
                        2 -> InflaterInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
                        3 -> compressed
                        else -> continue
                    }
                    val (root, _) = NbtReader.readRootCompound(rawNbt, 0, littleEndian = false) ?: continue
                    val chunk = decodeJavaChunkNbt(root) ?: continue
                    result[chunk.coord] = chunk
                    onChunkProgress(result.size)
                }
            }
        }
        return result
    }

    private fun decodeJavaChunkNbt(root: NbtTag.CompoundTag): ChunkData? {
        val level = root.getCompound("Level") ?: root
        val cx = level.getInt("xPos") ?: return null
        val cz = level.getInt("zPos") ?: return null
        val sections = (level.getList("Sections") ?: level.getList("sections"))?.items ?: return null

        val sectionBlocks = HashMap<Int, ShortArray>()
        for (secTag in sections) {
            val sec = secTag as? NbtTag.CompoundTag ?: continue
            val secY = sec.getByte("Y")?.toInt() ?: continue
            val blockStates = sec.getCompound("block_states")
            if (blockStates != null) {
                val palette = blockStates.getList("palette")?.items ?: continue
                val paletteIds = ShortArray(palette.size) { idx ->
                    val name = (palette[idx] as? NbtTag.CompoundTag)?.getString("Name") ?: "minecraft:air"
                    BlockRegistry.fromMinecraftName(name)
                }
                val dataLongs = blockStates.getLongArray("data")
                val arr = ShortArray(4096)
                if (dataLongs == null || paletteIds.size == 1) {
                    val fillId = paletteIds.firstOrNull() ?: BlockRegistry.AIR
                    if (fillId != BlockRegistry.AIR) arr.fill(fillId)
                } else {
                    val bits = kotlin.math.max(4, 32 - Integer.numberOfLeadingZeros(paletteIds.size - 1))
                    val perLong = 64 / bits
                    val mask = (1L shl bits) - 1L
                    for (i in 0 until 4096) {
                        val longIdx = i / perLong
                        val bitOff = (i % perLong) * bits
                        if (longIdx < dataLongs.size) {
                            val pIdx = ((dataLongs[longIdx] ushr bitOff) and mask).toInt()
                            if (pIdx in paletteIds.indices) arr[i] = paletteIds[pIdx]
                        }
                    }
                }
                sectionBlocks[secY] = arr
            } else {
                val legacyBlocks = sec.getByteArray("Blocks") ?: continue
                val arr = ShortArray(4096) { i ->
                    if (i < legacyBlocks.size) {
                        BlockRegistry.fromLegacyNumericId(legacyBlocks[i].toInt() and 0xFF)
                    } else BlockRegistry.AIR
                }
                sectionBlocks[secY] = arr
            }
        }
        if (sectionBlocks.isEmpty()) return null
        val minSubY = sectionBlocks.keys.min()
        val maxSubY = sectionBlocks.keys.max()
        val minY = minSubY * 16
        val maxY = maxSubY * 16 + 15
        val full = ShortArray((maxY - minY + 1) * 256)
        for ((secY, secArr) in sectionBlocks) {
            val baseY = secY * 16 - minY
            for (ly in 0 until 16) {
                for (lz in 0 until 16) {
                    for (lx in 0 until 16) {
                        val src = ly * 256 + lz * 16 + lx
                        val id = secArr[src]
                        if (id != BlockRegistry.AIR) {
                            full[(baseY + ly) * 256 + lz * 16 + lx] = id
                        }
                    }
                }
            }
        }
        return ChunkData(ChunkCoord(cx, cz), minY, maxY, full)
    }
}
