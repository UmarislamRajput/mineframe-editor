#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace mineframe {

enum class SeedMode : int32_t {
    MCPE = 0,
    JAVA = 1
};

enum class SeedBiome : int32_t {
    DEEP_OCEAN = 0,
    OCEAN = 1,
    RIVER = 2,
    BEACH = 3,
    PLAINS = 4,
    MEADOW = 5,
    FOREST = 6,
    TAIGA = 7,
    CHERRY_GROVE = 8,
    DESERT = 9,
    BADLANDS = 10,
    SNOWY_PLAINS = 11,
    JAGGED_PEAKS = 12
};

// Block numeric IDs matching BlockRegistry.kt
enum BlockId : int16_t {
    BLOCK_AIR = 0,
    BLOCK_GRASS = 1,
    BLOCK_DIRT = 2,
    BLOCK_STONE = 3,
    BLOCK_COBBLESTONE = 4,
    BLOCK_OAK_LOG = 5,
    BLOCK_OAK_PLANKS = 6,
    BLOCK_OAK_LEAVES = 7,
    BLOCK_GLASS = 8,
    BLOCK_SAND = 9,
    BLOCK_WATER = 11,
    BLOCK_LAVA = 12,
    BLOCK_COAL_ORE = 13,
    BLOCK_IRON_ORE = 14,
    BLOCK_GOLD_ORE = 15,
    BLOCK_DIAMOND_ORE = 16,
    BLOCK_BEDROCK = 19,
    BLOCK_SNOW = 20,
    BLOCK_ICE = 21,
    BLOCK_STONE_BRICKS = 23,
    BLOCK_OBSIDIAN = 24,
    BLOCK_NETHERRACK = 25,
    BLOCK_GLOWSTONE = 26,
    BLOCK_BIRCH_LOG = 27,
    BLOCK_BIRCH_LEAVES = 7,
    BLOCK_SPRUCE_LOG = 29,
    BLOCK_SPRUCE_LEAVES = 30,
    BLOCK_SANDSTONE = 31,
    BLOCK_TERRACOTTA = 32,
    BLOCK_DEEPSLATE = 33,
    BLOCK_CRAFTING_TABLE = 34,
    BLOCK_MOSSY_COBBLE = 37,
    BLOCK_GOLD_BLOCK = 48,
    BLOCK_DIAMOND_BLOCK = 50,
    BLOCK_POPPY = 53,
    BLOCK_TORCH = 54,
    BLOCK_DARK_OAK_LOG = 55,
    BLOCK_DARK_OAK_PLANKS = 56,
    BLOCK_CHERRY_LOG = 5,
    BLOCK_CHERRY_LEAVES = 57,
    BLOCK_PINK_PETALS = 58
};

constexpr int SEED_SEA_LEVEL = 62;
constexpr int SEED_MIN_Y = -16;
constexpr int SEED_MAX_Y = 144;
constexpr int SEED_HEIGHT = SEED_MAX_Y - SEED_MIN_Y + 1; // 161

struct SpawnPoint {
    int32_t x;
    int32_t y;
    int32_t z;
};

int64_t parseSeed(const std::string& raw);
SeedBiome biomeAt(int64_t seed, SeedMode mode, int32_t wx, int32_t wz);
int32_t surfaceHeightAt(int64_t seed, SeedMode mode, int32_t wx, int32_t wz, SeedBiome* outBiome = nullptr);
SpawnPoint findSpawnPoint(int64_t seed, SeedMode mode);
uint32_t biomeMapColorArgb(SeedBiome biome);

// Fills 16x16 ARGB8888 pixels (row-major: lz * 16 + lx)
void render2DPreviewPixels(int64_t seed, SeedMode mode, int32_t cx, int32_t cz, uint32_t* outArgb256);

// Fills 16 * 16 * SEED_HEIGHT block IDs: index = (ly * 16 + lz) * 16 + lx, where ly = y - SEED_MIN_Y
void generateChunkBlocks(int64_t seed, SeedMode mode, int32_t cx, int32_t cz, std::vector<int16_t>& outBlocks);

// Chunkbase-style structure finder: returns flat [type, cx, cz, ...]
// Every returned structure pin corresponds to an actual 3D structure built in generateChunkBlocks.
std::vector<int32_t> findStructuresInRange(int64_t seed, SeedMode mode, int32_t minCx, int32_t maxCx, int32_t minCz, int32_t maxCz);

} // namespace mineframe
