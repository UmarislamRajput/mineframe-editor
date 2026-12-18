#pragma once

#include <cstdint>
#include <vector>

namespace mineframe {

// Decompresses a Snappy-framed/raw block buffer. Returns empty vector on malformed input.
std::vector<uint8_t> snappyDecompress(const uint8_t* src, size_t srcLen);

} // namespace mineframe
