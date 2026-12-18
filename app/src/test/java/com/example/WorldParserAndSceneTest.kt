package com.example

import com.example.model.BlockRegistry
import com.example.model.BodyPart
import com.example.model.ChunkCoord
import com.example.model.PartTransform
import com.example.model.PoseJoints
import com.example.model.PosePreset
import com.example.render3d.EntityMeshBuilder
import com.example.render3d.Ray
import com.example.render3d.Vec3
import com.example.render3d.VoxelMeshBuilder
import com.example.world.BedrockChunkDecoder
import com.example.world.MinecraftSeedWorldGenerator
import com.example.world.NbtReader
import com.example.world.SeedBiome
import com.example.world.SnappyDecoder
import com.example.world.WorldImporter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

class WorldParserAndSceneTest {

    @Test
    fun parsesLevelDat_decodesBedrockDb_cachesChunks_andBuildsVoxelMesh() {
        val tempDir = Files.createTempDirectory("mcworld_test").toFile()
        try {
            val levelDatBytes = buildMinimalLevelDat("Emerald Valley")
            val nbt = NbtReader.readBedrockLevelDat(levelDatBytes)
            assertNotNull(nbt)
            assertEquals("Emerald Valley", nbt?.getString("LevelName"))
            assertEquals(0, nbt?.getInt("GameType"))

            val dbDir = File(tempDir, "db").apply { mkdirs() }
            FileOutputStream(File(dbDir, "000001.log")).use {
                it.write(buildLevelDbLogWithTwoChunks())
            }

            val chunks = BedrockChunkDecoder.decodeBedrockDb(dbDir) {}
            assertEquals(2, chunks.size)
            assertTrue(chunks.containsKey(ChunkCoord(0, 0)))
            assertTrue(chunks.containsKey(ChunkCoord(1, 0)))

            val c0File = File(tempDir, "0_0.chunk")
            val c1File = File(tempDir, "1_0.chunk")
            WorldImporter.saveChunkFile(c0File, chunks.getValue(ChunkCoord(0, 0)))
            WorldImporter.saveChunkFile(c1File, chunks.getValue(ChunkCoord(1, 0)))

            val c0 = WorldImporter.loadChunkFile(c0File)!!
            val c1 = WorldImporter.loadChunkFile(c1File)!!
            assertEquals(BlockRegistry.GRASS_BLOCK, c0.getBlock(2, 65, 2))
            assertEquals(BlockRegistry.STONE, c0.getBlock(2, 64, 2))
            assertEquals(BlockRegistry.OAK_LOG, c1.getBlock(4, 66, 4))

            val baseMesh = VoxelMeshBuilder.buildWorldMesh(
                mapOf(ChunkCoord(0, 0) to c0, ChunkCoord(1, 0) to c1),
                emptyMap()
            )
            assertTrue(baseMesh.opaqueIndexCount > 0)

            // Verify blockOverrides can add an extra visible block on top of grass
            val editedMesh = VoxelMeshBuilder.buildWorldMesh(
                mapOf(ChunkCoord(0, 0) to c0, ChunkCoord(1, 0) to c1),
                mapOf("2,66,2" to BlockRegistry.DIAMOND_BLOCK)
            )
            assertTrue(editedMesh.opaqueIndexCount > baseMesh.opaqueIndexCount)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun raycastCharacterSkinUv_mapsFrontHeadAndTorsoToExpected64x64Coordinates() {
        val px = 1f / 16f
        // Ray straight at the front center of Head (y = 28*px, +Z -> -Z)
        val headRay = Ray(Vec3(0f, 28f * px, 3f), Vec3(0f, 0f, -1f))
        val headHit = EntityMeshBuilder.raycastCharacterSkinUv(headRay, slim = false)
        assertNotNull(headHit)
        assertEquals("Head", headHit?.partName)
        assertTrue((headHit?.texX ?: -1) in 8..15)
        assertTrue((headHit?.texY ?: -1) in 8..15)

        // Ray straight at the front center of Torso (y = 18*px, +Z -> -Z)
        val torsoRay = Ray(Vec3(0f, 18f * px, 3f), Vec3(0f, 0f, -1f))
        val torsoHit = EntityMeshBuilder.raycastCharacterSkinUv(torsoRay, slim = false)
        assertNotNull(torsoHit)
        assertEquals("Torso", torsoHit?.partName)
        assertTrue((torsoHit?.texX ?: -1) in 20..27)
        assertTrue((torsoHit?.texY ?: -1) in 20..31)

        // Ray at Top of Head (+Y -> -Y)
        val topRay = Ray(Vec3(0f, 4f, 0f), Vec3(0f, -1f, 0f))
        val topHit = EntityMeshBuilder.raycastCharacterSkinUv(topRay, slim = true)
        assertNotNull(topHit)
        assertEquals("Head", topHit?.partName)
        assertTrue((topHit?.texX ?: -1) in 8..15)
        assertTrue((topHit?.texY ?: -1) in 0..7)
    }

    @Test
    fun seedGenerator_isDeterministic_differsBySeed_andProducesBiomes() {
        assertEquals(11223344L, MinecraftSeedWorldGenerator.parseSeed("11223344"))
        val strSeed = MinecraftSeedWorldGenerator.parseSeed("MineFrame")
        assertTrue(strSeed != 0L)

        val chunkA1 = MinecraftSeedWorldGenerator.generateChunk(11223344L, 0, 0)
        val chunkA2 = MinecraftSeedWorldGenerator.generateChunk(11223344L, 0, 0)
        val chunkB = MinecraftSeedWorldGenerator.generateChunk(99887766L, 0, 0)

        assertArrayEquals(chunkA1.blocks, chunkA2.blocks)
        assertFalse(chunkA1.blocks.contentEquals(chunkB.blocks))

        val (sx, sy, sz) = MinecraftSeedWorldGenerator.findSpawnPoint(11223344L)
        assertTrue(sy >= MinecraftSeedWorldGenerator.SEA_LEVEL)
        val spawnBiome = MinecraftSeedWorldGenerator.biomeAt(11223344L, sx, sz)
        assertFalse(spawnBiome == SeedBiome.DEEP_OCEAN)

        val seenBiomes = HashSet<SeedBiome>()
        for (x in -800..800 step 80) {
            for (z in -800..800 step 80) {
                seenBiomes.add(MinecraftSeedWorldGenerator.biomeAt(11223344L, x, z))
            }
        }
        assertTrue("Expected diverse biomes across Overworld, found $seenBiomes", seenBiomes.size >= 4)
    }

    @Test
    fun voxelMeshBuilder_withFixedOrigin_locksOriginAndExpandsOnStreamedChunks() {
        val c0 = MinecraftSeedWorldGenerator.generateChunk(12345L, 0, 0)
        val c1 = MinecraftSeedWorldGenerator.generateChunk(12345L, 1, 0)
        val c2 = MinecraftSeedWorldGenerator.generateChunk(12345L, 2, 0)

        val initialMesh = VoxelMeshBuilder.buildWorldMesh(mapOf(ChunkCoord(0, 0) to c0), emptyMap())
        val lockedOrigin = initialMesh.worldOrigin

        val streamedMesh = VoxelMeshBuilder.buildWorldMesh(
            mapOf(ChunkCoord(0, 0) to c0, ChunkCoord(1, 0) to c1, ChunkCoord(2, 0) to c2),
            emptyMap(),
            fixedOrigin = lockedOrigin
        )
        assertEquals(lockedOrigin, streamedMesh.worldOrigin)
        assertTrue(
            "Expected streamed opaqueIndexCount (${streamedMesh.opaqueIndexCount}) > initial (${initialMesh.opaqueIndexCount}), trans=${streamedMesh.translucentIndexCount}/${initialMesh.translucentIndexCount}, origin=$lockedOrigin",
            streamedMesh.opaqueIndexCount > initialMesh.opaqueIndexCount
        )
    }

    @Test
    fun blockRegistry_and_decoders_handlePlantsTruncatedSnappyAndRuntimeEntries() {
        assertEquals(BlockRegistry.OAK_SAPLING, BlockRegistry.fromMinecraftName("minecraft:wildflowers"))
        assertEquals(BlockRegistry.CHERRY_LEAVES, BlockRegistry.fromMinecraftName("minecraft:cherry_leaves"))
        assertEquals(BlockRegistry.PINK_PETALS, BlockRegistry.fromMinecraftName("minecraft:pink_petals"))

        // Truncated snappy buffer claiming 100 uncompressed bytes with empty payload must return null
        val truncatedSnappy = byteArrayOf(100.toByte())
        assertNull(SnappyDecoder.uncompress(truncatedSnappy))

        // SubChunk with runtime-id storage (flag bit 1) should not crash or drop valid neighbor data
        val runtimeSubChunk = byteArrayOf(
            8, // version 8
            1, // 1 storage layer
            ((1 shl 1) or 1).toByte() // 1-bit per block, runtime flag set
        ) + ByteArray(128) + ByteArray(4) // words + single runtime varint palette size
        // Should return null only if truncated, or non-null if sufficient bytes; verify no exception thrown
        BedrockChunkDecoder.decodeSubChunk(runtimeSubChunk, 4)
    }

    @Test
    fun poseJoints_supportsHalfBendsPerPartTransformsAndPresets() {
        var pose = PoseJoints.fromPreset(PosePreset.RUNNING, phase = 0.25f)
        assertTrue(pose.leftForearmX != 0f)
        assertTrue(pose.rightShinX != 0f)

        pose = pose.withPartTransform(
            BodyPart.RIGHT_FOREARM,
            PartTransform(rotX = -95f, rotY = 12f, rotZ = 0f)
        )
        pose = pose.withPartTransform(
            BodyPart.HEAD,
            PartTransform(posY = 0.25f, rotY = 30f, scaleX = 1.4f, scaleY = 1.4f, scaleZ = 1.4f)
        )
        assertEquals(-95f, pose.getPartTransform(BodyPart.RIGHT_FOREARM).rotX, 0.01f)
        assertEquals(0.25f, pose.getPartTransform(BodyPart.HEAD).posY, 0.01f)
        assertEquals(1.4f, pose.getPartTransform(BodyPart.HEAD).scaleY, 0.01f)
    }

    private fun buildMinimalLevelDat(worldName: String): ByteArray {
        val nbt = ByteArrayOutputStream()
        nbt.write(10); writeShortLE(nbt, 0)
        writeStringTag(nbt, "LevelName", worldName)
        writeIntTag(nbt, "GameType", 0)
        nbt.write(0)

        val payload = nbt.toByteArray()
        val full = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
        full.putInt(10) // StorageVersion
        full.putInt(payload.size)
        full.put(payload)
        return full.array()
    }

    private fun buildLevelDbLogWithTwoChunks(): ByteArray {
        val batch = ByteArrayOutputStream()
        writeLongLE(batch, 1L)
        writeIntLE(batch, 2)

        val key0 = ByteBuffer.allocate(10).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(0).putInt(0).put(47.toByte()).put(4.toByte()).array()
        val val0 = buildSubChunkV8(fillTopBlock = "minecraft:grass_block", underBlock = "minecraft:stone")
        batch.write(1)
        writeVarInt(batch, key0.size); batch.write(key0)
        writeVarInt(batch, val0.size); batch.write(val0)

        val key1 = ByteBuffer.allocate(10).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(1).putInt(0).put(47.toByte()).put(4.toByte()).array()
        val val1 = buildSubChunkV8(fillTopBlock = "minecraft:grass_block", underBlock = "minecraft:stone", extraPillar = true)
        batch.write(1)
        writeVarInt(batch, key1.size); batch.write(key1)
        writeVarInt(batch, val1.size); batch.write(val1)

        val batchBytes = batch.toByteArray()
        val logRecord = ByteBuffer.allocate(7 + batchBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        logRecord.putInt(0)
        logRecord.putShort(batchBytes.size.toShort())
        logRecord.put(1.toByte())
        logRecord.put(batchBytes)
        return logRecord.array()
    }

    private fun buildSubChunkV8(fillTopBlock: String, underBlock: String, extraPillar: Boolean = false): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(8)
        out.write(1)
        out.write(2 shl 1)

        val words = IntArray(256)
        for (x in 0 until 16) {
            for (z in 0 until 16) {
                for (y in 0 until 16) {
                    val paletteIdx = when {
                        extraPillar && x == 4 && z == 4 && y == 2 -> 3
                        y == 1 -> 2
                        y == 0 -> 1
                        else -> 0
                    }
                    val idx = (x shl 8) or (z shl 4) or y
                    val wIdx = idx / 16
                    val shift = (idx % 16) * 2
                    words[wIdx] = words[wIdx] or (paletteIdx shl shift)
                }
            }
        }
        for (w in words) writeIntLE(out, w)

        writeIntLE(out, 4)
        writeBlockNbt(out, "minecraft:air")
        writeBlockNbt(out, underBlock)
        writeBlockNbt(out, fillTopBlock)
        writeBlockNbt(out, "minecraft:oak_log")

        val bytes = out.toByteArray()
        val decoded = BedrockChunkDecoder.decodeSubChunk(bytes, 4)!!
        assertEquals(BlockRegistry.GRASS_BLOCK, decoded.second[(2 shl 8) or (2 shl 4) or 1])
        return bytes
    }

    private fun writeBlockNbt(out: ByteArrayOutputStream, name: String) {
        out.write(10); writeShortLE(out, 0)
        writeStringTag(out, "name", name)
        out.write(0)
    }

    private fun writeStringTag(out: ByteArrayOutputStream, key: String, value: String) {
        out.write(8)
        val kb = key.toByteArray(Charsets.UTF_8)
        writeShortLE(out, kb.size); out.write(kb)
        val vb = value.toByteArray(Charsets.UTF_8)
        writeShortLE(out, vb.size); out.write(vb)
    }

    private fun writeIntTag(out: ByteArrayOutputStream, key: String, value: Int) {
        out.write(3)
        val kb = key.toByteArray(Charsets.UTF_8)
        writeShortLE(out, kb.size); out.write(kb)
        writeIntLE(out, value)
    }

    private fun writeShortLE(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
    }

    private fun writeIntLE(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF); out.write((v ushr 8) and 0xFF); out.write((v ushr 16) and 0xFF); out.write((v ushr 24) and 0xFF)
    }

    private fun writeLongLE(out: ByteArrayOutputStream, v: Long) {
        for (i in 0 until 8) out.write(((v ushr (8 * i)) and 0xFFL).toInt())
    }

    private fun writeVarInt(out: ByteArrayOutputStream, value: Int) {
        var v = value
        while (true) {
            if ((v and 0x7F.inv()) == 0) {
                out.write(v)
                return
            }
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
    }
}
