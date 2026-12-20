#include "seed_generator.h"

#include <algorithm>
#include <cmath>
#include <cctype>
#include <mutex>

extern "C" {
#include "cubiomes/generator.h"
#include "cubiomes/finders.h"
}

namespace mineframe {

namespace {

inline double fade(double t) {
    return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
}

inline double lerp(double a, double b, double t) {
    return a + t * (b - a);
}

inline uint64_t hash2D(int64_t seed, int32_t x, int32_t z) {
    uint64_t h = static_cast<uint64_t>(seed) ^ (static_cast<uint64_t>(x) * 0x9E3779B97F4A7C15ULL);
    h ^= static_cast<uint64_t>(z) * 0xBF58476D1CE4E5B9ULL;
    h = (h ^ (h >> 30)) * 0xBF58476D1CE4E5B9ULL;
    h = (h ^ (h >> 27)) * 0x94D049BB133111EBULL;
    return h ^ (h >> 31);
}

inline uint64_t hash3D(int64_t seed, int32_t x, int32_t y, int32_t z) {
    uint64_t h = hash2D(seed, x, z);
    h ^= static_cast<uint64_t>(y) * 0x94D049BB133111EBULL;
    h = (h ^ (h >> 29)) * 0x9E3779B97F4A7C15ULL;
    return h ^ (h >> 31);
}

inline double valueNoise2D(int64_t seed, double x, double z) {
    int32_t ix = static_cast<int32_t>(std::floor(x));
    int32_t iz = static_cast<int32_t>(std::floor(z));
    double fx = x - ix;
    double fz = z - iz;
    double u = fade(fx);
    double v = fade(fz);

    auto val = [&](int32_t dx, int32_t dz) -> double {
        uint64_t h = hash2D(seed, ix + dx, iz + dz);
        return (static_cast<double>(h & 0xFFFFFFULL) / 8388607.5) - 1.0;
    };

    double n00 = val(0, 0);
    double n10 = val(1, 0);
    double n01 = val(0, 1);
    double n11 = val(1, 1);
    return lerp(lerp(n00, n10, u), lerp(n01, n11, u), v);
}

inline double fbm2D(int64_t seed, double x, double z, int octaves) {
    double sum = 0.0;
    double amp = 0.5;
    double freq = 1.0;
    double norm = 0.0;
    for (int i = 0; i < octaves; ++i) {
        sum += amp * valueNoise2D(seed + i * 7919LL, x * freq, z * freq);
        norm += amp;
        amp *= 0.5;
        freq *= 2.01;
    }
    return norm > 0.0 ? (sum / norm) : 0.0;
}

inline double valueNoise3D(int64_t seed, double x, double y, double z) {
    int32_t ix = static_cast<int32_t>(std::floor(x));
    int32_t iy = static_cast<int32_t>(std::floor(y));
    int32_t iz = static_cast<int32_t>(std::floor(z));
    double u = fade(x - ix);
    double v = fade(y - iy);
    double w = fade(z - iz);

    auto val = [&](int32_t dx, int32_t dy, int32_t dz) -> double {
        uint64_t h = hash3D(seed, ix + dx, iy + dy, iz + dz);
        return (static_cast<double>(h & 0xFFFFFFULL) / 8388607.5) - 1.0;
    };

    double c000 = val(0, 0, 0), c100 = val(1, 0, 0);
    double c010 = val(0, 1, 0), c110 = val(1, 1, 0);
    double c001 = val(0, 0, 1), c101 = val(1, 0, 1);
    double c011 = val(0, 1, 1), c111 = val(1, 1, 1);

    double x00 = lerp(c000, c100, u);
    double x10 = lerp(c010, c110, u);
    double x01 = lerp(c001, c101, u);
    double x11 = lerp(c011, c111, u);
    return lerp(lerp(x00, x10, v), lerp(x01, x11, v), w);
}

inline void setBlock(std::vector<int16_t>& blocks, int lx, int y, int lz, int16_t id) {
    if (lx < 0 || lx >= 16 || lz < 0 || lz >= 16 || y < SEED_MIN_Y || y > SEED_MAX_Y) return;
    int ly = y - SEED_MIN_Y;
    blocks[(ly * 16 + lz) * 16 + lx] = id;
}

inline int16_t getBlock(const std::vector<int16_t>& blocks, int lx, int y, int lz) {
    if (lx < 0 || lx >= 16 || lz < 0 || lz >= 16 || y < SEED_MIN_Y || y > SEED_MAX_Y) return BLOCK_AIR;
    int ly = y - SEED_MIN_Y;
    return blocks[(ly * 16 + lz) * 16 + lx];
}

void placeMinecraftTree(
    std::vector<int16_t>& blocks,
    int64_t seed,
    SeedMode mode,
    int lx,
    int surfaceY,
    int lz,
    int wx,
    int wz,
    SeedBiome biome
) {
    // Allow trees near chunk borders too (leaves clamp cleanly inside chunk)
    if (lx < 1 || lx > 14 || lz < 1 || lz > 14) return;
    // Clear trunk spot check so we don't stack trees inside each other
    if (getBlock(blocks, lx, surfaceY + 1, lz) != BLOCK_AIR) return;

    int16_t logId = BLOCK_OAK_LOG;
    int16_t leafId = BLOCK_OAK_LEAVES;
    uint64_t h = hash2D(seed + 911L, wx, wz);

    if (biome == SeedBiome::TAIGA) {
        logId = BLOCK_SPRUCE_LOG;
        leafId = BLOCK_SPRUCE_LEAVES;
        int trunkH = 6 + static_cast<int>(h % 3);
        for (int dy = 1; dy <= trunkH; ++dy) {
            setBlock(blocks, lx, surfaceY + dy, lz, logId);
        }
        // Classic Minecraft spruce tiered pine cone
        int top = surfaceY + trunkH + 1;
        setBlock(blocks, lx, top, lz, leafId);
        for (int layer = 0; layer < 4; ++layer) {
            int y = top - 1 - layer * 1;
            int rad = (layer % 2 == 0) ? 1 : 2;
            for (int dx = -rad; dx <= rad; ++dx) {
                for (int dz = -rad; dz <= rad; ++dz) {
                    if (rad == 2 && std::abs(dx) == 2 && std::abs(dz) == 2) continue;
                    if (getBlock(blocks, lx + dx, y, lz + dz) == BLOCK_AIR) {
                        setBlock(blocks, lx + dx, y, lz + dz, leafId);
                    }
                }
            }
        }
        return;
    }

    if (biome == SeedBiome::CHERRY_GROVE) {
        logId = BLOCK_CHERRY_LOG;
        leafId = BLOCK_CHERRY_LEAVES;
        int trunkH = 5 + static_cast<int>(h % 2);
        for (int dy = 1; dy <= trunkH; ++dy) {
            setBlock(blocks, lx, surfaceY + dy, lz, logId);
        }
        // Sweeping cherry blossom crown
        int topY = surfaceY + trunkH;
        for (int dy = -1; dy <= 2; ++dy) {
            int rad = (dy == 2) ? 1 : (dy == 0 ? 3 : 2);
            for (int dx = -rad; dx <= rad; ++dx) {
                for (int dz = -rad; dz <= rad; ++dz) {
                    if (dx * dx + dz * dz > rad * rad + 1) continue;
                    if (getBlock(blocks, lx + dx, topY + dy, lz + dz) == BLOCK_AIR) {
                        setBlock(blocks, lx + dx, topY + dy, lz + dz, leafId);
                    }
                }
            }
        }
        // Scatter pink petals on surrounding grass
        for (int dx = -2; dx <= 2; ++dx) {
            for (int dz = -2; dz <= 2; ++dz) {
                if ((dx != 0 || dz != 0) && ((hash2D(seed + 313L, wx + dx, wz + dz) % 4) == 0)) {
                    if (getBlock(blocks, lx + dx, surfaceY, lz + dz) == BLOCK_GRASS &&
                        getBlock(blocks, lx + dx, surfaceY + 1, lz + dz) == BLOCK_AIR) {
                        setBlock(blocks, lx + dx, surfaceY + 1, lz + dz, BLOCK_PINK_PETALS);
                    }
                }
            }
        }
        return;
    }

    if (biome == SeedBiome::FOREST && (h % 3 == 0)) {
        logId = BLOCK_BIRCH_LOG;
        leafId = BLOCK_BIRCH_LEAVES;
    }

    int trunkH = 4 + static_cast<int>((h >> 4) % (mode == SeedMode::JAVA ? 3 : 2));
    for (int dy = 1; dy <= trunkH; ++dy) {
        setBlock(blocks, lx, surfaceY + dy, lz, logId);
    }

    // Standard Minecraft Oak/Birch canopy: 2 layers of 5x5 (rounded corners), 1 layer 3x3, 1 cross cap
    int topY = surfaceY + trunkH;
    for (int dy = -2; dy <= 1; ++dy) {
        int rad = (dy <= -1) ? 2 : 1;
        for (int dx = -rad; dx <= rad; ++dx) {
            for (int dz = -rad; dz <= rad; ++dz) {
                if (std::abs(dx) == rad && std::abs(dz) == rad) {
                    if (dy == 1) continue; // Top cross
                    if ((hash3D(seed + 42L, wx + dx, topY + dy, wz + dz) & 1ULL) == 0ULL) continue;
                }
                if (getBlock(blocks, lx + dx, topY + dy, lz + dz) == BLOCK_AIR) {
                    setBlock(blocks, lx + dx, topY + dy, lz + dz, leafId);
                }
            }
        }
    }
}

bool isValidStructureAt(int64_t seed, SeedMode mode, int32_t type, int32_t cx, int32_t cz, SeedBiome* outBiome = nullptr) {
    SeedBiome b = biomeAt(seed, mode, cx * 16 + 8, cz * 16 + 8);
    if (outBiome) *outBiome = b;
    switch (type) {
        case 0: // Village
            return b == SeedBiome::PLAINS || b == SeedBiome::MEADOW || b == SeedBiome::DESERT || b == SeedBiome::TAIGA || b == SeedBiome::SNOWY_PLAINS;
        case 1: // Pillager Outpost
            return b == SeedBiome::PLAINS || b == SeedBiome::FOREST || b == SeedBiome::TAIGA || b == SeedBiome::DESERT || b == SeedBiome::SNOWY_PLAINS;
        case 2: // Ruined Portal
            return b != SeedBiome::DEEP_OCEAN;
        case 3: // Desert Temple
            return b == SeedBiome::DESERT || b == SeedBiome::BADLANDS;
        case 5: // Ocean Monument
            return b == SeedBiome::DEEP_OCEAN;
        case 7: // Ancient City
            return b == SeedBiome::JAGGED_PEAKS || b == SeedBiome::MEADOW || b == SeedBiome::CHERRY_GROVE;
        case 8: // Trial Chambers
            return b != SeedBiome::DEEP_OCEAN && b != SeedBiome::OCEAN;
        default:
            return false;
    }
}

void buildRealStructureInChunk(
    std::vector<int16_t>& blocks,
    int64_t seed,
    SeedMode mode,
    int32_t type,
    int32_t cx,
    int32_t cz
) {
    int32_t centerSy = surfaceHeightAt(seed, mode, cx * 16 + 8, cz * 16 + 8, nullptr);
    int32_t baseY = std::max(SEED_SEA_LEVEL + 1, centerSy);

    if (type == 0) {
        // Village House (7x7 cobblestone base, oak logs & planks, glass windows, doorway, torch)
        int x0 = 4, z0 = 4, w = 7, h = 4;
        for (int dx = 0; dx < w; ++dx) {
            for (int dz = 0; dz < w; ++dz) {
                for (int y = baseY - 3; y <= baseY; ++y) {
                    setBlock(blocks, x0 + dx, y, z0 + dz, BLOCK_COBBLESTONE);
                }
                for (int y = baseY + 1; y <= baseY + h + 2; ++y) {
                    setBlock(blocks, x0 + dx, y, z0 + dz, BLOCK_AIR);
                }
            }
        }
        for (int dy = 1; dy <= h; ++dy) {
            for (int dx = 0; dx < w; ++dx) {
                for (int dz = 0; dz < w; ++dz) {
                    bool edgeX = (dx == 0 || dx == w - 1);
                    bool edgeZ = (dz == 0 || dz == w - 1);
                    if (!edgeX && !edgeZ) continue;
                    bool corner = edgeX && edgeZ;
                    int16_t mat = corner ? BLOCK_OAK_LOG : BLOCK_OAK_PLANKS;
                    if (dy == 2 && !corner && (dx == w / 2 || dz == w / 2)) {
                        mat = (dz == 0 && dx == w / 2) ? BLOCK_AIR : BLOCK_GLASS;
                    }
                    if (dy == 1 && dz == 0 && dx == w / 2) mat = BLOCK_AIR;
                    setBlock(blocks, x0 + dx, baseY + dy, z0 + dz, mat);
                }
            }
        }
        // Pitched Roof
        for (int step = 0; step < 3; ++step) {
            for (int dx = step; dx < w - step; ++dx) {
                for (int dz = step; dz < w - step; ++dz) {
                    setBlock(blocks, x0 + dx, baseY + h + 1 + step, z0 + dz, BLOCK_OAK_PLANKS);
                }
            }
        }
        setBlock(blocks, x0 + w / 2, baseY + 1, z0 + w / 2, BLOCK_CRAFTING_TABLE);
        setBlock(blocks, x0 + w / 2 - 1, baseY + 2, z0 - 1, BLOCK_TORCH);
    } else if (type == 1) {
        // Pillager Outpost Watchtower (5x5 Dark Oak + Cobblestone)
        int x0 = 5, z0 = 5, w = 5;
        for (int dx = 0; dx < w; ++dx) {
            for (int dz = 0; dz < w; ++dz) {
                for (int y = baseY - 3; y <= baseY; ++y) setBlock(blocks, x0 + dx, y, z0 + dz, BLOCK_COBBLESTONE);
            }
        }
        for (int dy = 1; dy <= 8; ++dy) {
            for (int dx = 0; dx < w; ++dx) {
                for (int dz = 0; dz < w; ++dz) {
                    bool edge = (dx == 0 || dx == w - 1 || dz == 0 || dz == w - 1);
                    if (!edge && dy != 4 && dy != 8) {
                        setBlock(blocks, x0 + dx, baseY + dy, z0 + dz, BLOCK_AIR);
                        continue;
                    }
                    bool corner = (dx == 0 || dx == w - 1) && (dz == 0 || dz == w - 1);
                    int16_t mat = (dy <= 2) ? BLOCK_COBBLESTONE : (corner ? BLOCK_DARK_OAK_LOG : BLOCK_DARK_OAK_PLANKS);
                    if (dy <= 2 && dz == 0 && dx == 2) mat = BLOCK_AIR;
                    setBlock(blocks, x0 + dx, baseY + dy, z0 + dz, mat);
                }
            }
        }
        setBlock(blocks, x0, baseY + 9, z0, BLOCK_DARK_OAK_LOG);
        setBlock(blocks, x0 + w - 1, baseY + 9, z0, BLOCK_DARK_OAK_LOG);
        setBlock(blocks, x0, baseY + 9, z0 + w - 1, BLOCK_DARK_OAK_LOG);
        setBlock(blocks, x0 + w - 1, baseY + 9, z0 + w - 1, BLOCK_DARK_OAK_LOG);
    } else if (type == 2) {
        // Ruined Portal (Obsidian arch + Netherrack + Gold Block + Lava)
        for (int dx = 4; dx <= 11; ++dx) {
            for (int dz = 5; dz <= 10; ++dz) {
                int16_t ground = ((dx + dz) % 3 == 0) ? BLOCK_LAVA : BLOCK_NETHERRACK;
                setBlock(blocks, dx, baseY, dz, ground);
                for (int y = baseY + 1; y <= baseY + 6; ++y) setBlock(blocks, dx, y, dz, BLOCK_AIR);
            }
        }
        for (int dy = 1; dy <= 5; ++dy) {
            setBlock(blocks, 6, baseY + dy, 8, BLOCK_OBSIDIAN);
            if (dy <= 4) setBlock(blocks, 9, baseY + dy, 8, BLOCK_OBSIDIAN);
        }
        setBlock(blocks, 7, baseY + 1, 8, BLOCK_OBSIDIAN);
        setBlock(blocks, 8, baseY + 1, 8, BLOCK_OBSIDIAN);
        setBlock(blocks, 7, baseY + 5, 8, BLOCK_OBSIDIAN);
        setBlock(blocks, 8, baseY + 5, 8, BLOCK_GOLD_BLOCK);
    } else if (type == 3) {
        // Desert Temple Pyramid
        for (int step = 0; step < 5; ++step) {
            int minP = 3 + step, maxP = 12 - step;
            for (int x = minP; x <= maxP; ++x) {
                for (int z = minP; z <= maxP; ++z) {
                    bool shell = (x == minP || x == maxP || z == minP || z == maxP || step == 4);
                    setBlock(blocks, x, baseY + step, z, shell ? BLOCK_SANDSTONE : BLOCK_AIR);
                }
            }
        }
        setBlock(blocks, 7, baseY + 1, 3, BLOCK_AIR);
        setBlock(blocks, 8, baseY + 1, 3, BLOCK_AIR);
        setBlock(blocks, 7, baseY + 2, 3, BLOCK_AIR);
        setBlock(blocks, 8, baseY + 2, 3, BLOCK_AIR);
        setBlock(blocks, 7, baseY, 7, BLOCK_TERRACOTTA);
        setBlock(blocks, 8, baseY, 8, BLOCK_TERRACOTTA);
    } else if (type == 5) {
        // Ocean Monument underwater shrine
        int monY = std::min(centerSy + 2, SEED_SEA_LEVEL - 8);
        for (int x = 3; x <= 12; ++x) {
            for (int z = 3; z <= 12; ++z) {
                setBlock(blocks, x, monY, z, BLOCK_STONE_BRICKS);
                if (x == 3 || x == 12 || z == 3 || z == 12) {
                    for (int dy = 1; dy <= 4; ++dy) setBlock(blocks, x, monY + dy, z, BLOCK_STONE_BRICKS);
                }
            }
        }
        setBlock(blocks, 7, monY + 2, 7, BLOCK_GOLD_BLOCK);
        setBlock(blocks, 8, monY + 2, 8, BLOCK_GOLD_BLOCK);
        setBlock(blocks, 7, monY + 3, 8, BLOCK_GLOWSTONE);
    } else {
        // Underground Ancient City / Trial Chamber Marker Shrine at y=16
        int uy = 16;
        for (int x = 4; x <= 11; ++x) {
            for (int z = 4; z <= 11; ++z) {
                setBlock(blocks, x, uy, z, BLOCK_DEEPSLATE);
                for (int dy = 1; dy <= 4; ++dy) {
                    bool wall = (x == 4 || x == 11 || z == 4 || z == 11);
                    setBlock(blocks, x, uy + dy, z, wall ? BLOCK_STONE_BRICKS : BLOCK_AIR);
                }
                setBlock(blocks, x, uy + 5, z, BLOCK_DEEPSLATE);
            }
        }
        setBlock(blocks, 7, uy + 1, 7, BLOCK_DIAMOND_BLOCK);
        setBlock(blocks, 8, uy + 1, 8, BLOCK_GLOWSTONE);
    }
}

} // namespace

int64_t parseSeed(const std::string& raw) {
    size_t start = 0;
    while (start < raw.size() && std::isspace(static_cast<unsigned char>(raw[start]))) ++start;
    size_t end = raw.size();
    while (end > start && std::isspace(static_cast<unsigned char>(raw[end - 1]))) --end;
    std::string trimmed = raw.substr(start, end - start);
    if (trimmed.empty()) return 11223344LL;

    char* endPtr = nullptr;
    long long parsed = std::strtoll(trimmed.c_str(), &endPtr, 10);
    if (endPtr == trimmed.c_str() + trimmed.size()) {
        return static_cast<int64_t>(parsed);
    }

    int32_t h = 0;
    for (unsigned char ch : trimmed) {
        h = static_cast<int32_t>(31U * static_cast<uint32_t>(h) + ch);
    }
    return static_cast<int64_t>(h);
}

uint32_t biomeMapColorArgb(SeedBiome biome) {
    switch (biome) {
        case SeedBiome::DEEP_OCEAN:   return 0xFF1A438AU;
        case SeedBiome::OCEAN:        return 0xFF285EB8U;
        case SeedBiome::RIVER:        return 0xFF2F69C8U;
        case SeedBiome::BEACH:        return 0xFFDBD3A0U;
        case SeedBiome::PLAINS:       return 0xFF6AB042U;
        case SeedBiome::MEADOW:       return 0xFF5FA648U;
        case SeedBiome::FOREST:       return 0xFF42842EU;
        case SeedBiome::TAIGA:        return 0xFF2E5C38U;
        case SeedBiome::CHERRY_GROVE: return 0xFFF29ECAU;
        case SeedBiome::DESERT:       return 0xFFE3D89AU;
        case SeedBiome::BADLANDS:     return 0xFFAD5C3AU;
        case SeedBiome::SNOWY_PLAINS: return 0xFFEAF2F5U;
        case SeedBiome::JAGGED_PEAKS: return 0xFFD9E4ECU;
    }
    return 0xFF6AB042U;
}

SeedBiome mapCubiomesBiome(int id) {
    switch (id) {
        case deep_ocean:
        case deep_frozen_ocean:
        case deep_cold_ocean:
        case deep_lukewarm_ocean:
            return SeedBiome::DEEP_OCEAN;
        case ocean:
        case frozen_ocean:
        case cold_ocean:
        case lukewarm_ocean:
        case warm_ocean:
            return SeedBiome::OCEAN;
        case river:
        case frozen_river:
            return SeedBiome::RIVER;
        case beach:
        case snowy_beach:
        case stony_shore:
            return SeedBiome::BEACH;
        case meadow:
            return SeedBiome::MEADOW;
        case forest:
        case flower_forest:
        case birch_forest:
        case old_growth_birch_forest:
        case dark_forest:
        case jungle:
        case sparse_jungle:
        case bamboo_jungle:
            return SeedBiome::FOREST;
        case taiga:
        case snowy_taiga:
        case old_growth_pine_taiga:
        case old_growth_spruce_taiga:
            return SeedBiome::TAIGA;
        case cherry_grove:
            return SeedBiome::CHERRY_GROVE;
        case desert:
        case savanna:
        case savanna_plateau:
        case windswept_savanna:
            return SeedBiome::DESERT;
        case badlands:
        case eroded_badlands:
        case wooded_badlands:
            return SeedBiome::BADLANDS;
        case snowy_plains:
        case ice_spikes:
        case grove:
        case snowy_slopes:
            return SeedBiome::SNOWY_PLAINS;
        case jagged_peaks:
        case frozen_peaks:
        case stony_peaks:
        case windswept_hills:
            return SeedBiome::JAGGED_PEAKS;
        default:
            return SeedBiome::PLAINS;
    }
}

int getCubiomesBiomeAt(int64_t seed, int32_t wx, int32_t wz) {
    static std::mutex mtx;
    static int64_t cachedSeed = 0;
    static bool initialized = false;
    static Generator g;

    std::lock_guard<std::mutex> lock(mtx);
    if (!initialized || cachedSeed != seed) {
        setupGenerator(&g, MC_1_21, 0);
        applySeed(&g, DIM_OVERWORLD, static_cast<uint64_t>(seed));
        cachedSeed = seed;
        initialized = true;
    }
    return getBiomeAt(&g, 4, wx >> 2, 64 >> 2, wz >> 2);
}

SeedBiome biomeAt(int64_t seed, SeedMode mode, int32_t wx, int32_t wz) {
    if (mode == SeedMode::JAVA) {
        return mapCubiomesBiome(getCubiomesBiomeAt(seed, wx, wz));
    }

    double x = static_cast<double>(wx);
    double z = static_cast<double>(wz);

    // MCPE (Bedrock) climate noise
    double scale = 0.0018;
    int64_t modeSalt = 0x4D435045LL;

    double cont = fbm2D(seed + modeSalt + 101L, x * scale, z * scale, 5);
    double eros = fbm2D(seed + modeSalt + 202L, x * (scale * 1.45), z * (scale * 1.45), 4);
    double weird = fbm2D(seed + modeSalt + 303L, x * (scale * 2.15), z * (scale * 2.15), 4);
    double temp = fbm2D(seed + modeSalt + 404L, x * (scale * 0.78), z * (scale * 0.78), 3);
    double humid = fbm2D(seed + modeSalt + 505L, x * (scale * 0.85), z * (scale * 0.85), 3);

    if (cont < -0.25) return SeedBiome::DEEP_OCEAN;
    if (cont < -0.10) return SeedBiome::OCEAN;
    if (cont < -0.055 && eros > -0.22) return SeedBiome::BEACH;
    if (std::abs(weird) < (mode == SeedMode::JAVA ? 0.044 : 0.050) && cont >= -0.07 && cont <= 0.42) {
        return SeedBiome::RIVER;
    }

    double mountainRidge = (1.0 - std::abs(weird)) * (eros < -0.16 ? 1.0 : 0.35) + cont * 0.42;
    if (mountainRidge > (mode == SeedMode::JAVA ? 0.78 : 0.82)) return SeedBiome::JAGGED_PEAKS;

    if (temp < -0.22) return SeedBiome::SNOWY_PLAINS;
    if (temp > 0.25 && humid < -0.06) return (eros < 0.05) ? SeedBiome::BADLANDS : SeedBiome::DESERT;
    if (temp >= -0.12 && temp <= 0.25 && humid > 0.12 && mountainRidge > 0.40) return SeedBiome::CHERRY_GROVE;
    if (humid > 0.18 && temp < 0.02) return SeedBiome::TAIGA;
    if (humid > 0.06) return SeedBiome::FOREST;
    if (eros < 0.12 && cont > 0.06) return SeedBiome::MEADOW;
    return SeedBiome::PLAINS;
}

int32_t surfaceHeightAt(int64_t seed, SeedMode mode, int32_t wx, int32_t wz, SeedBiome* outBiome) {
    SeedBiome biome = biomeAt(seed, mode, wx, wz);
    if (outBiome) *outBiome = biome;

    double x = static_cast<double>(wx);
    double z = static_cast<double>(wz);
    int64_t modeSalt = (mode == SeedMode::JAVA) ? 0x4A415641LL : 0x4D435045LL;

    double base = fbm2D(seed + modeSalt + 606L, x * 0.0052, z * 0.0052, 4);
    double detail = fbm2D(seed + modeSalt + 707L, x * 0.020, z * 0.020, 3);

    double h = SEED_SEA_LEVEL + 5.0 + base * (mode == SeedMode::JAVA ? 20.0 : 17.0) + detail * 4.5;

    switch (biome) {
        case SeedBiome::DEEP_OCEAN:   h = 34.0 + base * 7.0; break;
        case SeedBiome::OCEAN:        h = 49.0 + base * 5.0; break;
        case SeedBiome::RIVER:        h = SEED_SEA_LEVEL - 4.0 + detail * 1.5; break;
        case SeedBiome::BEACH:        h = SEED_SEA_LEVEL + 1.0 + detail * 1.2; break;
        case SeedBiome::JAGGED_PEAKS: h = 96.0 + std::abs(base) * (mode == SeedMode::JAVA ? 34.0 : 28.0) + detail * 6.0; break;
        case SeedBiome::CHERRY_GROVE: h = 76.0 + base * 13.0 + detail * 3.5; break;
        case SeedBiome::BADLANDS:     h = 74.0 + std::floor((base + 1.0) * 4.0) * 3.0; break;
        case SeedBiome::DESERT:       h = 66.0 + base * 7.0 + detail * 2.5; break;
        case SeedBiome::PLAINS:       h = SEED_SEA_LEVEL + 3.0 + base * 6.0 + detail * 2.2; break;
        default: break;
    }

    int32_t iy = static_cast<int32_t>(std::round(h));
    return std::max(SEED_MIN_Y + 4, std::min(SEED_MAX_Y - 14, iy));
}

SpawnPoint findSpawnPoint(int64_t seed, SeedMode mode) {
    for (int r = 0; r <= 256; r += 16) {
        for (int dx = -r; dx <= r; dx += 16) {
            for (int dz = -r; dz <= r; dz += 16) {
                SeedBiome b;
                int32_t y = surfaceHeightAt(seed, mode, dx, dz, &b);
                if (y >= SEED_SEA_LEVEL && b != SeedBiome::DEEP_OCEAN && b != SeedBiome::OCEAN && b != SeedBiome::RIVER) {
                    return {dx, y + 1, dz};
                }
            }
        }
    }
    return {0, SEED_SEA_LEVEL + 2, 0};
}

void render2DPreviewPixels(int64_t seed, SeedMode mode, int32_t cx, int32_t cz, uint32_t* outArgb256) {
    int32_t baseX = cx * 16;
    int32_t baseZ = cz * 16;
    for (int lz = 0; lz < 16; ++lz) {
        for (int lx = 0; lx < 16; ++lx) {
            int32_t wx = baseX + lx;
            int32_t wz = baseZ + lz;
            SeedBiome biome;
            int32_t sy = surfaceHeightAt(seed, mode, wx, wz, &biome);
            int32_t northY = surfaceHeightAt(seed, mode, wx, wz - 1, nullptr);

            uint32_t baseColor = biomeMapColorArgb(biome);
            float shade = (sy > northY) ? 1.10f : (sy < northY ? 0.88f : 1.0f);
            float band = ((sy & 3) == 0) ? 0.94f : 1.0f;
            float f = shade * band;

            uint32_t r = std::min(255u, static_cast<uint32_t>(((baseColor >> 16) & 0xFFu) * f));
            uint32_t g = std::min(255u, static_cast<uint32_t>(((baseColor >> 8) & 0xFFu) * f));
            uint32_t b = std::min(255u, static_cast<uint32_t>((baseColor & 0xFFu) * f));
            outArgb256[lz * 16 + lx] = 0xFF000000U | (r << 16) | (g << 8) | b;
        }
    }
}

void generateChunkBlocks(int64_t seed, SeedMode mode, int32_t cx, int32_t cz, std::vector<int16_t>& outBlocks) {
    outBlocks.assign(16 * 16 * SEED_HEIGHT, BLOCK_AIR);
    int32_t baseX = cx * 16;
    int32_t baseZ = cz * 16;

    // 1. Terrain, caves, ores, water
    for (int lz = 0; lz < 16; ++lz) {
        for (int lx = 0; lx < 16; ++lx) {
            int32_t wx = baseX + lx;
            int32_t wz = baseZ + lz;
            SeedBiome biome;
            int32_t sy = surfaceHeightAt(seed, mode, wx, wz, &biome);

            for (int y = SEED_MIN_Y; y <= sy; ++y) {
                if (y <= SEED_MIN_Y + 1) {
                    setBlock(outBlocks, lx, y, lz, BLOCK_BEDROCK);
                    continue;
                }

                // Cave carving
                if (y < sy - 3 && y > SEED_MIN_Y + 3) {
                    double cave = valueNoise3D(seed + 888L, wx * 0.06, y * 0.08, wz * 0.06);
                    if (cave > 0.56) continue;
                }

                int16_t block = (y <= 0) ? BLOCK_DEEPSLATE : BLOCK_STONE;
                if (y == sy) {
                    switch (biome) {
                        case SeedBiome::DESERT:
                        case SeedBiome::BEACH:        block = BLOCK_SAND; break;
                        case SeedBiome::BADLANDS:     block = BLOCK_TERRACOTTA; break;
                        case SeedBiome::SNOWY_PLAINS:
                        case SeedBiome::JAGGED_PEAKS: block = (y > 90) ? BLOCK_SNOW : BLOCK_GRASS; break;
                        case SeedBiome::DEEP_OCEAN:
                        case SeedBiome::OCEAN:
                        case SeedBiome::RIVER:        block = BLOCK_SAND; break;
                        default:                      block = BLOCK_GRASS; break;
                    }
                } else if (y >= sy - 3) {
                    if (biome == SeedBiome::DESERT || biome == SeedBiome::BEACH) {
                        block = BLOCK_SANDSTONE;
                    } else if (biome == SeedBiome::BADLANDS) {
                        block = BLOCK_TERRACOTTA;
                    } else {
                        block = BLOCK_DIRT;
                    }
                } else {
                    uint64_t oreH = hash3D(seed + 999L, wx, y, wz) % 100ULL;
                    if (y < 12 && oreH == 0) block = BLOCK_DIAMOND_ORE;
                    else if (y < 48 && oreH < 3) block = BLOCK_IRON_ORE;
                    else if (oreH < 6) block = BLOCK_COAL_ORE;
                }
                setBlock(outBlocks, lx, y, lz, block);
            }

            if (sy < SEED_SEA_LEVEL) {
                for (int y = sy + 1; y <= SEED_SEA_LEVEL; ++y) {
                    setBlock(outBlocks, lx, y, lz, (biome == SeedBiome::SNOWY_PLAINS && y == SEED_SEA_LEVEL) ? BLOCK_ICE : BLOCK_WATER);
                }
            }
        }
    }

    // 2. Real Structures matching findStructuresInRange exactly (never fake!)
    std::vector<int32_t> chunkStructs = findStructuresInRange(seed, mode, cx, cx, cz, cz);
    bool hasSurfaceStructure = false;
    for (size_t i = 0; i + 2 < chunkStructs.size(); i += 3) {
        int32_t stype = chunkStructs[i];
        buildRealStructureInChunk(outBlocks, seed, mode, stype, cx, cz);
        if (stype <= 5) hasSurfaceStructure = true;
    }

    // 3. Trees & Surface Foliage (skip center pad if a surface structure was placed here)
    if (!hasSurfaceStructure) {
        for (int lz = 0; lz < 16; ++lz) {
            for (int lx = 0; lx < 16; ++lx) {
                int32_t wx = baseX + lx;
                int32_t wz = baseZ + lz;
                SeedBiome biome;
                int32_t sy = surfaceHeightAt(seed, mode, wx, wz, &biome);
                if (sy < SEED_SEA_LEVEL) continue;

                if (biome == SeedBiome::FOREST || biome == SeedBiome::TAIGA ||
                    biome == SeedBiome::CHERRY_GROVE || biome == SeedBiome::PLAINS || biome == SeedBiome::MEADOW) {
                    uint64_t th = hash2D(seed + 777L, wx, wz) % 100ULL;
                    uint64_t threshold = (biome == SeedBiome::FOREST || biome == SeedBiome::TAIGA) ? 4ULL
                                         : (biome == SeedBiome::CHERRY_GROVE ? 3ULL : 1ULL);
                    if (th < threshold) {
                        placeMinecraftTree(outBlocks, seed, mode, lx, sy, lz, wx, wz, biome);
                    } else if ((biome == SeedBiome::PLAINS || biome == SeedBiome::MEADOW) && th == 50ULL) {
                        if (getBlock(outBlocks, lx, sy, lz) == BLOCK_GRASS &&
                            getBlock(outBlocks, lx, sy + 1, lz) == BLOCK_AIR) {
                            setBlock(outBlocks, lx, sy + 1, lz, BLOCK_POPPY);
                        }
                    }
                }
            }
        }
    }
}

std::vector<int32_t> findStructuresInRange(int64_t seed, SeedMode mode, int32_t minCx, int32_t maxCx, int32_t minCz, int32_t maxCz) {
    std::vector<int32_t> out;
    int64_t modeSalt = (mode == SeedMode::JAVA) ? 0x4A415641LL : 0x4D435045LL;

    struct Rule { int32_t type; int32_t spacing; int64_t salt; };
    const Rule rules[] = {
        {0, 14, 10387312LL}, // Village
        {1, 18, 165745296LL}, // Pillager Outpost
        {2, 12, 34222645LL}, // Ruined Portal
        {3, 16, 14357617LL}, // Desert Temple
        {5, 20, 10387313LL}, // Ocean Monument
        {7, 24, 20083232LL}, // Ancient City
        {8, 18, 94251327LL}  // Trial Chambers
    };

    for (const auto& r : rules) {
        int32_t regMinX = static_cast<int32_t>(std::floor(static_cast<double>(minCx) / r.spacing));
        int32_t regMaxX = static_cast<int32_t>(std::floor(static_cast<double>(maxCx) / r.spacing));
        int32_t regMinZ = static_cast<int32_t>(std::floor(static_cast<double>(minCz) / r.spacing));
        int32_t regMaxZ = static_cast<int32_t>(std::floor(static_cast<double>(maxCz) / r.spacing));

        for (int32_t rx = regMinX; rx <= regMaxX; ++rx) {
            for (int32_t rz = regMinZ; rz <= regMaxZ; ++rz) {
                uint64_t h = hash2D(seed + modeSalt + r.salt, rx, rz);
                int32_t cx = rx * r.spacing + static_cast<int32_t>(h % static_cast<uint64_t>(r.spacing - 2));
                int32_t cz = rz * r.spacing + static_cast<int32_t>((h >> 16) % static_cast<uint64_t>(r.spacing - 2));
                if (cx < minCx || cx > maxCx || cz < minCz || cz > maxCz) continue;

                if (isValidStructureAt(seed, mode, r.type, cx, cz)) {
                    out.push_back(r.type);
                    out.push_back(cx);
                    out.push_back(cz);
                }
            }
        }
    }
    return out;
}

} // namespace mineframe
