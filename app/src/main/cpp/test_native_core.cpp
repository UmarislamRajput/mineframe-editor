#include <cassert>
#include <iostream>
#include <vector>
#include "seed_generator.h"
#include "snappy_decoder.h"
#include "voxel_mesh.h"

using namespace mineframe;

int main() {
    // 1. Seed parsing
    assert(parseSeed("11223344") == 11223344LL);
    assert(parseSeed("MineFrame") == parseSeed("MineFrame"));
    assert(parseSeed("MineFrame") != parseSeed("OtherSeed"));

    // 2. Determinism & MCPE vs Java mode differences
    std::vector<int16_t> mcpe1, mcpe2, java1;
    generateChunkBlocks(11223344LL, SeedMode::MCPE, 0, 0, mcpe1);
    generateChunkBlocks(11223344LL, SeedMode::MCPE, 0, 0, mcpe2);
    generateChunkBlocks(11223344LL, SeedMode::JAVA, 0, 0, java1);

    assert(mcpe1.size() == 16 * 16 * SEED_HEIGHT);
    assert(mcpe1 == mcpe2);
    assert(mcpe1 != java1);

    // 3. Spawn point above sea level
    SpawnPoint spMcpe = findSpawnPoint(11223344LL, SeedMode::MCPE);
    SpawnPoint spJava = findSpawnPoint(11223344LL, SeedMode::JAVA);
    assert(spMcpe.y >= SEED_SEA_LEVEL);
    assert(spJava.y >= SEED_SEA_LEVEL);

    // 4. 2D preview pixels
    uint32_t pxMcpe[256], pxJava[256];
    render2DPreviewPixels(11223344LL, SeedMode::MCPE, 0, 0, pxMcpe);
    render2DPreviewPixels(11223344LL, SeedMode::JAVA, 0, 0, pxJava);
    assert((pxMcpe[0] & 0xFF000000U) == 0xFF000000U);
    assert((pxJava[0] & 0xFF000000U) == 0xFF000000U);

    // 5. Voxel mesh face culling (1x1x1 solid block -> 6 faces * 6 verts * 9 floats = 324 floats)
    int16_t singleBlock[1] = {BLOCK_STONE};
    auto mesh = buildVoxelMesh(singleBlock, 1, 1, 1);
    assert(mesh.size() == 324);

    // 6. Snappy decompression (uncompressed len=5, literal tag (4<<2)|0 = 0x10, "hello")
    uint8_t snappyStream[] = {0x05, 0x10, 'h', 'e', 'l', 'l', 'o'};
    auto dec = snappyDecompress(snappyStream, sizeof(snappyStream));
    assert(dec.size() == 5);
    assert(std::string(dec.begin(), dec.end()) == "hello");

    // 7. Chunkbase-style structure finder
    auto structs = findStructuresInRange(11223344LL, SeedMode::MCPE, -32, 32, -32, 32);
    assert(!structs.empty() && (structs.size() % 3 == 0));

    std::cout << "All C++ native core tests passed! (Structures found in [-32..32]: "
              << (structs.size() / 3) << ")\n";
    return 0;
}
