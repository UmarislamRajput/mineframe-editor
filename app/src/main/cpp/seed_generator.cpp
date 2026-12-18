#include "seed_generator.h"

#include <algorithm>
#include <cmath>
#include <cctype>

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
        freq *= 2.02;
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

void placeTree(std::vector<int16_t>& blocks, int64_t seed, SeedMode mode, int lx, int surfaceY, int lz, SeedBiome biome) {
    if (lx < 2 || lx > 13 || lz < 2 || lz > 13) return;
    int16_t logId = BLOCK_OAK_LOG;
    int16_t leafId = BLOCK_OAK_LEAVES;
    int trunkH = 4 + static_cast<int>(hash2D(seed + 911L, lx, lz) % 3);

    if (biome == SeedBiome::TAIGA) {
        logId = BLOCK_SPRUCE_LOG;
        leafId = BLOCK_SPRUCE_LEAVES;
        trunkH += (mode == SeedMode::JAVA ? 2 : 1);
    } else if (biome == SeedBiome::CHERRY_GROVE) {
        logId = BLOCK_CHERRY_LOG;
        leafId = BLOCK_CHERRY_LEAVES;
        trunkH += 1;
    } else if (biome == SeedBiome::FOREST && (hash2D(seed + 517L, lx, lz) % 3 == 0)) {
        logId = BLOCK_BIRCH_LOG;
        leafId = BLOCK_BIRCH_LEAVES;
    }

    for (int dy = 1; dy <= trunkH; ++dy) {
        setBlock(blocks, lx, surfaceY + dy, lz, logId);
    }

    int topY = surfaceY + trunkH;
    for (int dy = -2; dy <= 1; ++dy) {
        int rad = (dy == 1) ? 1 : 2;
        for (int dx = -rad; dx <= rad; ++dx) {
            for (int dz = -rad; dz <= rad; ++dz) {
                if (std::abs(dx) == rad && std::abs(dz) == rad && dy == 1) continue;
                int bx = lx + dx;
                int bz = lz + dz;
                int by = topY + dy;
                if (getBlock(blocks, bx, by, bz) == BLOCK_AIR) {
                    setBlock(blocks, bx, by, bz, leafId);
                }
            }
        }
    }
}

} // namespace

int64_t parseSeed(const std::string& raw) {
    size_t start = 0;
    while (start < raw.size() && std::isspace(static_cast<unsigned char>(raw[start]))) ++start;
    size_t end = raw.size();
    while (end > start && std::isspace(static_cast<unsigned char>(raw[end - 1]))) --end;
    std::string trimmed = raw.substr(start, end - start);
    if (trimmed.empty()) return 123456789LL;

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

SeedBiome biomeAt(int64_t seed, SeedMode mode, int32_t wx, int32_t wz) {
    double x = static_cast<double>(wx);
    double z = static_cast<double>(wz);

    // Java Edition uses slightly broader continentalness & sharper weirdness ridges;
    // MCPE (Bedrock) uses warmer/more varied local climate transitions.
    double scale = (mode == SeedMode::JAVA) ? 0.0019 : 0.0024;
    int64_t modeSalt = (mode == SeedMode::JAVA) ? 0x4A415641LL : 0x4D435045LL;

    double cont = fbm2D(seed + modeSalt + 101L, x * scale, z * scale, 4);
    double eros = fbm2D(seed + modeSalt + 202L, x * (scale * 1.5), z * (scale * 1.5), 3);
    double weird = fbm2D(seed + modeSalt + 303L, x * (scale * 2.1), z * (scale * 2.1), 3);
    double temp = fbm2D(seed + modeSalt + 404L, x * (scale * 0.85), z * (scale * 0.85), 3);
    double humid = fbm2D(seed + modeSalt + 505L, x * (scale * 0.90), z * (scale * 0.90), 3);

    if (cont < -0.26) return SeedBiome::DEEP_OCEAN;
    if (cont < -0.11) return SeedBiome::OCEAN;
    if (cont < -0.065 && eros > -0.2) return SeedBiome::BEACH;
    if (std::abs(weird) < (mode == SeedMode::JAVA ? 0.042 : 0.052) && cont >= -0.08 && cont <= 0.38) {
        return SeedBiome::RIVER;
    }

    double mountainRidge = (1.0 - std::abs(weird)) * (eros < -0.18 ? 1.0 : 0.35) + cont * 0.45;
    if (mountainRidge > (mode == SeedMode::JAVA ? 0.80 : 0.86)) return SeedBiome::JAGGED_PEAKS;

    if (temp < -0.24) return SeedBiome::SNOWY_PLAINS;
    if (temp > 0.28 && humid < -0.08) return (eros < 0.05) ? SeedBiome::BADLANDS : SeedBiome::DESERT;
    if (temp >= -0.10 && temp <= 0.24 && humid > 0.14 && mountainRidge > 0.42) return SeedBiome::CHERRY_GROVE;
    if (humid > 0.22 && temp < 0.0) return SeedBiome::TAIGA;
    if (humid > 0.08) return SeedBiome::FOREST;
    if (eros < 0.10 && cont > 0.08) return SeedBiome::MEADOW;
    return SeedBiome::PLAINS;
}

int32_t surfaceHeightAt(int64_t seed, SeedMode mode, int32_t wx, int32_t wz, SeedBiome* outBiome) {
    SeedBiome biome = biomeAt(seed, mode, wx, wz);
    if (outBiome) *outBiome = biome;

    double x = static_cast<double>(wx);
    double z = static_cast<double>(wz);
    int64_t modeSalt = (mode == SeedMode::JAVA) ? 0x4A415641LL : 0x4D435045LL;

    double base = fbm2D(seed + modeSalt + 606L, x * 0.006, z * 0.006, 4);
    double detail = fbm2D(seed + modeSalt + 707L, x * 0.022, z * 0.022, 3);

    double h = SEED_SEA_LEVEL + 4.0 + base * (mode == SeedMode::JAVA ? 22.0 : 18.0) + detail * 5.0;

    switch (biome) {
        case SeedBiome::DEEP_OCEAN:   h = 34.0 + base * 7.0; break;
        case SeedBiome::OCEAN:        h = 48.0 + base * 6.0; break;
        case SeedBiome::RIVER:        h = SEED_SEA_LEVEL - 4.0 + detail * 2.0; break;
        case SeedBiome::BEACH:        h = SEED_SEA_LEVEL + 1.0 + detail * 1.5; break;
        case SeedBiome::JAGGED_PEAKS: h = 98.0 + std::abs(base) * (mode == SeedMode::JAVA ? 36.0 : 28.0) + detail * 7.0; break;
        case SeedBiome::CHERRY_GROVE: h = 76.0 + base * 14.0 + detail * 4.0; break;
        case SeedBiome::BADLANDS:     h = 74.0 + std::floor((base + 1.0) * 4.0) * 3.0; break;
        case SeedBiome::DESERT:       h = 66.0 + base * 8.0 + detail * 3.0; break;
        default: break;
    }

    int32_t iy = static_cast<int32_t>(std::round(h));
    return std::max(SEED_MIN_Y + 4, std::min(SEED_MAX_Y - 12, iy));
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
                        case SeedBiome::JAGGED_PEAKS: block = (y > 95) ? BLOCK_SNOW : BLOCK_GRASS; break;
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

            // Trees
            if (sy >= SEED_SEA_LEVEL && (biome == SeedBiome::FOREST || biome == SeedBiome::TAIGA ||
                biome == SeedBiome::CHERRY_GROVE || biome == SeedBiome::PLAINS || biome == SeedBiome::MEADOW)) {
                uint64_t th = hash2D(seed + 777L, wx, wz) % 100ULL;
                uint64_t threshold = (biome == SeedBiome::FOREST || biome == SeedBiome::TAIGA) ? 3ULL : 1ULL;
                if (th < threshold) {
                    placeTree(outBlocks, seed, mode, lx, sy, lz, biome);
                }
            }
        }
    }
}

std::vector<int32_t> findStructuresInRange(int64_t seed, SeedMode mode, int32_t minCx, int32_t maxCx, int32_t minCz, int32_t maxCz) {
    std::vector<int32_t> out;
    int64_t modeSalt = (mode == SeedMode::JAVA) ? 0x4A415641LL : 0x4D435045LL;

    // Region-grid placement matching Minecraft's spacing/separation model
    struct Rule { int32_t type; int32_t spacing; int64_t salt; };
    const Rule rules[] = {
        {0, 12, 10387312LL}, // Village
        {1, 16, 165745296LL}, // Pillager Outpost
        {2, 10, 34222645LL}, // Ruined Portal
        {3, 14, 14357617LL}, // Desert Temple
        {5, 18, 10387313LL}, // Ocean Monument
        {7, 20, 20083232LL}, // Ancient City
        {8, 16, 94251327LL}  // Trial Chambers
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

                SeedBiome b = biomeAt(seed, mode, cx * 16 + 8, cz * 16 + 8);
                bool valid = true;
                if (r.type == 0 && (b == SeedBiome::OCEAN || b == SeedBiome::DEEP_OCEAN)) valid = false;
                if (r.type == 3 && b != SeedBiome::DESERT) valid = false;
                if (r.type == 5 && b != SeedBiome::DEEP_OCEAN) valid = false;
                if (valid) {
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
