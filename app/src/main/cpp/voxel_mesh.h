#pragma once

#include <cstdint>
#include <vector>

namespace mineframe {

// Builds a face-culled triangle mesh (6 vertices per visible face, 9 floats per vertex:
// px, py, pz, nx, ny, nz, u, v, blockId) from a 3D block array.
std::vector<float> buildVoxelMesh(
    const int16_t* blocks,
    int32_t sizeX,
    int32_t sizeY,
    int32_t sizeZ
);

} // namespace mineframe
