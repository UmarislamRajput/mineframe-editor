package com.example.world

/**
 * Pure-Kotlin Snappy block decompressor for LevelDB SSTable data blocks.
 */
object SnappyDecoder {
    fun uncompress(input: ByteArray): ByteArray? {
        if (input.isEmpty()) return ByteArray(0)
        var pos = 0
        var uncompressedLen = 0
        var shift = 0
        while (pos < input.size) {
            val b = input[pos++].toInt() and 0xFF
            uncompressedLen = uncompressedLen or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) break
            shift += 7
            if (shift > 28) return null
        }
        if (uncompressedLen < 0 || uncompressedLen > 16 * 1024 * 1024) return null

        val out = ByteArray(uncompressedLen)
        var outPos = 0

        while (pos < input.size && outPos < uncompressedLen) {
            val tag = input[pos++].toInt() and 0xFF
            when (tag and 0x03) {
                0 -> {
                    // Literal
                    var len = (tag ushr 2) + 1
                    if (len > 60) {
                        val extraBytes = len - 60
                        if (pos + extraBytes > input.size) return null
                        var sizeVal = 0
                        for (i in 0 until extraBytes) {
                            sizeVal = sizeVal or ((input[pos++].toInt() and 0xFF) shl (8 * i))
                        }
                        len = sizeVal + 1
                    }
                    if (pos + len > input.size || outPos + len > uncompressedLen) return null
                    System.arraycopy(input, pos, out, outPos, len)
                    pos += len
                    outPos += len
                }
                1 -> {
                    // 1-byte offset copy
                    if (pos >= input.size) return null
                    val length = ((tag ushr 2) and 0x07) + 4
                    val offset = ((tag and 0xE0) shl 3) or (input[pos++].toInt() and 0xFF)
                    if (!copyFromOutput(out, outPos, offset, length)) return null
                    outPos += length
                }
                2 -> {
                    // 2-byte offset copy
                    if (pos + 2 > input.size) return null
                    val length = (tag ushr 2) + 1
                    val offset = (input[pos].toInt() and 0xFF) or ((input[pos + 1].toInt() and 0xFF) shl 8)
                    pos += 2
                    if (!copyFromOutput(out, outPos, offset, length)) return null
                    outPos += length
                }
                3 -> {
                    // 4-byte offset copy
                    if (pos + 4 > input.size) return null
                    val length = (tag ushr 2) + 1
                    val offset = (input[pos].toInt() and 0xFF) or
                        ((input[pos + 1].toInt() and 0xFF) shl 8) or
                        ((input[pos + 2].toInt() and 0xFF) shl 16) or
                        ((input[pos + 3].toInt() and 0xFF) shl 24)
                    pos += 4
                    if (!copyFromOutput(out, outPos, offset, length)) return null
                    outPos += length
                }
            }
        }
        return if (outPos == uncompressedLen) out else null
    }

    private fun copyFromOutput(out: ByteArray, outPos: Int, offset: Int, length: Int): Boolean {
        if (offset <= 0 || offset > outPos || outPos + length > out.size) return false
        var src = outPos - offset
        for (i in 0 until length) {
            out[outPos + i] = out[src++]
        }
        return true
    }
}
