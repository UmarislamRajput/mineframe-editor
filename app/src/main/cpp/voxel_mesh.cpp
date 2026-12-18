#include "voxel_mesh.h"

namespace mineframe {

namespace {

inline bool isOpaque(int16_t id) {
    // 0 = AIR, 9 = WATER
    return id != 0 && id != 9;
}

struct FaceDef {
    int dx, dy, dz;
    float nx, ny, nz;
    float v[4][3];
};

static const FaceDef kFaces[6] = {
    // +Y (Top)
    {0, 1, 0, 0.0f, 1.0f, 0.0f, {{0, 1, 1}, {1, 1, 1}, {1, 1, 0}, {0, 1, 0}}},
    // -Y (Bottom)
    {0, -1, 0, 0.0f, -1.0f, 0.0f, {{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}}},
    // +X (East)
    {1, 0, 0, 1.0f, 0.0f, 0.0f, {{1, 0, 1}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}}},
    // -X (West)
    {-1, 0, 0, -1.0f, 0.0f, 0.0f, {{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}}},
    // +Z (South)
    {0, 0, 1, 0.0f, 0.0f, 1.0f, {{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}}},
    // -Z (North)
    {0, 0, -1, 0.0f, 0.0f, -1.0f, {{1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {1, 1, 0}}}
};

static const float kQuadUV[4][2] = {
    {0.0f, 1.0f}, {1.0f, 1.0f}, {1.0f, 0.0f}, {0.0f, 0.0f}
};

static const int kTriIdx[6] = {0, 1, 2, 0, 2, 3};

} // namespace

std::vector<float> buildVoxelMesh(
    const int16_t* blocks,
    int32_t sizeX,
    int32_t sizeY,
    int32_t sizeZ
) {
    std::vector<float> verts;
    if (!blocks || sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) return verts;

    auto at = [&](int32_t x, int32_t y, int32_t z) -> int16_t {
        if (x < 0 || x >= sizeX || y < 0 || y >= sizeY || z < 0 || z >= sizeZ) return 0;
        return blocks[(y * sizeZ + z) * sizeX + x];
    };

    for (int32_t y = 0; y < sizeY; ++y) {
        for (int32_t z = 0; z < sizeZ; ++z) {
            for (int32_t x = 0; x < sizeX; ++x) {
                int16_t id = at(x, y, z);
                if (id == 0) continue;

                for (int f = 0; f < 6; ++f) {
                    const FaceDef& fd = kFaces[f];
                    int16_t nb = at(x + fd.dx, y + fd.dy, z + fd.dz);
                    if (isOpaque(nb) || (id == 9 && nb == 9)) continue;

                    for (int t = 0; t < 6; ++t) {
                        int qi = kTriIdx[t];
                        verts.push_back(static_cast<float>(x) + fd.v[qi][0]);
                        verts.push_back(static_cast<float>(y) + fd.v[qi][1]);
                        verts.push_back(static_cast<float>(z) + fd.v[qi][2]);
                        verts.push_back(fd.nx);
                        verts.push_back(fd.ny);
                        verts.push_back(fd.nz);
                        verts.push_back(kQuadUV[qi][0]);
                        verts.push_back(kQuadUV[qi][1]);
                        verts.push_back(static_cast<float>(id));
                    }
                }
            }
        }
    }

    return verts;
}

} // namespace mineframe
