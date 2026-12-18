#include "snappy_decoder.h"

#include <algorithm>
#include <cstring>

namespace mineframe {

std::vector<uint8_t> snappyDecompress(const uint8_t* src, size_t srcLen) {
    if (!src || srcLen == 0) return {};

    size_t pos = 0;
    uint32_t expectedLen = 0;
    uint32_t shift = 0;
    while (pos < srcLen && shift < 32) {
        uint8_t b = src[pos++];
        expectedLen |= static_cast<uint32_t>(b & 0x7Fu) << shift;
        if ((b & 0x80u) == 0) break;
        shift += 7;
    }

    if (expectedLen == 0 || expectedLen > 32u * 1024u * 1024u) {
        return {};
    }

    std::vector<uint8_t> out;
    out.reserve(expectedLen);

    while (pos < srcLen && out.size() < expectedLen) {
        uint8_t tag = src[pos++];
        uint8_t type = tag & 0x03u;

        if (type == 0) {
            uint32_t len = (tag >> 2) + 1u;
            if (len > 60u) {
                uint32_t extraBytes = len - 60u;
                if (pos + extraBytes > srcLen) return {};
                len = 0;
                for (uint32_t i = 0; i < extraBytes; ++i) {
                    len |= static_cast<uint32_t>(src[pos++]) << (8u * i);
                }
                len += 1u;
            }
            if (pos + len > srcLen || out.size() + len > expectedLen) return {};
            out.insert(out.end(), src + pos, src + pos + len);
            pos += len;
        } else {
            uint32_t len = 0;
            uint32_t offset = 0;
            if (type == 1) {
                if (pos >= srcLen) return {};
                len = ((tag >> 2) & 0x07u) + 4u;
                offset = (static_cast<uint32_t>(tag & 0xE0u) << 3) | src[pos++];
            } else if (type == 2) {
                if (pos + 2 > srcLen) return {};
                len = (tag >> 2) + 1u;
                offset = static_cast<uint32_t>(src[pos]) | (static_cast<uint32_t>(src[pos + 1]) << 8);
                pos += 2;
            } else {
                if (pos + 4 > srcLen) return {};
                len = (tag >> 2) + 1u;
                offset = static_cast<uint32_t>(src[pos]) |
                         (static_cast<uint32_t>(src[pos + 1]) << 8) |
                         (static_cast<uint32_t>(src[pos + 2]) << 16) |
                         (static_cast<uint32_t>(src[pos + 3]) << 24);
                pos += 4;
            }

            if (offset == 0 || offset > out.size() || out.size() + len > expectedLen) {
                return {};
            }
            size_t copyStart = out.size() - offset;
            for (uint32_t i = 0; i < len; ++i) {
                out.push_back(out[copyStart + i]);
            }
        }
    }

    return out;
}

} // namespace mineframe
