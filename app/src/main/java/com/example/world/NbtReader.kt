package com.example.world

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

sealed class NbtTag {
    data class ByteTag(val value: Byte) : NbtTag()
    data class ShortTag(val value: Short) : NbtTag()
    data class IntTag(val value: Int) : NbtTag()
    data class LongTag(val value: Long) : NbtTag()
    data class FloatTag(val value: Float) : NbtTag()
    data class DoubleTag(val value: Double) : NbtTag()
    data class ByteArrayTag(val value: ByteArray) : NbtTag()
    data class StringTag(val value: String) : NbtTag()
    data class ListTag(val elementType: Int, val items: List<NbtTag>) : NbtTag()
    data class CompoundTag(val entries: Map<String, NbtTag>) : NbtTag() {
        fun getString(key: String): String? = (entries[key] as? StringTag)?.value
        fun getInt(key: String): Int? = (entries[key] as? IntTag)?.value
        fun getLong(key: String): Long? = (entries[key] as? LongTag)?.value
        fun getByte(key: String): Byte? = (entries[key] as? ByteTag)?.value
        fun getCompound(key: String): CompoundTag? = entries[key] as? CompoundTag
        fun getList(key: String): ListTag? = entries[key] as? ListTag
        fun getByteArray(key: String): ByteArray? = (entries[key] as? ByteArrayTag)?.value
        fun getIntArray(key: String): IntArray? = (entries[key] as? IntArrayTag)?.value
        fun getLongArray(key: String): LongArray? = (entries[key] as? LongArrayTag)?.value
    }
    data class IntArrayTag(val value: IntArray) : NbtTag()
    data class LongArrayTag(val value: LongArray) : NbtTag()
}

object NbtReader {
    private const val TAG_END = 0
    private const val TAG_BYTE = 1
    private const val TAG_SHORT = 2
    private const val TAG_INT = 3
    private const val TAG_LONG = 4
    private const val TAG_FLOAT = 5
    private const val TAG_DOUBLE = 6
    private const val TAG_BYTE_ARRAY = 7
    private const val TAG_STRING = 8
    private const val TAG_LIST = 9
    private const val TAG_COMPOUND = 10
    private const val TAG_INT_ARRAY = 11
    private const val TAG_LONG_ARRAY = 12

    fun readBedrockLevelDat(bytes: ByteArray): NbtTag.CompoundTag? {
        if (bytes.size < 12) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        // Bedrock level.dat begins with 4-byte storage version + 4-byte payload length
        val headerVersion = buf.getInt(0)
        val payloadLen = buf.getInt(4)
        val offset = if (headerVersion in 1..20 && payloadLen > 0 && payloadLen <= bytes.size - 8) 8 else 0
        return readRootCompound(bytes, offset, littleEndian = true)?.first
    }

    fun readRootCompound(
        bytes: ByteArray,
        offset: Int = 0,
        littleEndian: Boolean = true
    ): Pair<NbtTag.CompoundTag, Int>? {
        if (offset >= bytes.size) return null
        val buf = ByteBuffer.wrap(bytes).order(if (littleEndian) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN)
        buf.position(offset)
        val rootType = buf.get().toInt() and 0xFF
        if (rootType != TAG_COMPOUND) return null
        readString(buf) // root name (usually empty)
        val compound = readPayload(buf, TAG_COMPOUND, depth = 0) as? NbtTag.CompoundTag ?: return null
        return compound to buf.position()
    }

    private fun readString(buf: ByteBuffer): String {
        if (buf.remaining() < 2) return ""
        val len = buf.short.toInt() and 0xFFFF
        if (len == 0) return ""
        val safeLen = len.coerceAtMost(buf.remaining())
        val raw = ByteArray(safeLen)
        buf.get(raw)
        return String(raw, StandardCharsets.UTF_8)
    }

    private fun readPayload(buf: ByteBuffer, tagType: Int, depth: Int): NbtTag? {
        if (depth > 64) return null
        return when (tagType) {
            TAG_BYTE -> if (buf.remaining() >= 1) NbtTag.ByteTag(buf.get()) else null
            TAG_SHORT -> if (buf.remaining() >= 2) NbtTag.ShortTag(buf.short) else null
            TAG_INT -> if (buf.remaining() >= 4) NbtTag.IntTag(buf.int) else null
            TAG_LONG -> if (buf.remaining() >= 8) NbtTag.LongTag(buf.long) else null
            TAG_FLOAT -> if (buf.remaining() >= 4) NbtTag.FloatTag(buf.float) else null
            TAG_DOUBLE -> if (buf.remaining() >= 8) NbtTag.DoubleTag(buf.double) else null
            TAG_BYTE_ARRAY -> {
                if (buf.remaining() < 4) return null
                val len = buf.int.coerceIn(0, buf.remaining())
                val arr = ByteArray(len)
                buf.get(arr)
                NbtTag.ByteArrayTag(arr)
            }
            TAG_STRING -> NbtTag.StringTag(readString(buf))
            TAG_LIST -> {
                if (buf.remaining() < 5) return null
                val elemType = buf.get().toInt() and 0xFF
                val count = buf.int.coerceAtLeast(0).coerceAtMost(1_000_000)
                val items = ArrayList<NbtTag>(count.coerceAtMost(1024))
                for (i in 0 until count) {
                    if (!buf.hasRemaining()) break
                    val item = readPayload(buf, elemType, depth + 1) ?: break
                    items.add(item)
                }
                NbtTag.ListTag(elemType, items)
            }
            TAG_COMPOUND -> {
                val map = LinkedHashMap<String, NbtTag>()
                while (buf.hasRemaining()) {
                    val childType = buf.get().toInt() and 0xFF
                    if (childType == TAG_END) break
                    val name = readString(buf)
                    val value = readPayload(buf, childType, depth + 1) ?: break
                    map[name] = value
                }
                NbtTag.CompoundTag(map)
            }
            TAG_INT_ARRAY -> {
                if (buf.remaining() < 4) return null
                val count = buf.int.coerceIn(0, buf.remaining() / 4)
                val arr = IntArray(count) { buf.int }
                NbtTag.IntArrayTag(arr)
            }
            TAG_LONG_ARRAY -> {
                if (buf.remaining() < 4) return null
                val count = buf.int.coerceIn(0, buf.remaining() / 8)
                val arr = LongArray(count) { buf.long }
                NbtTag.LongArrayTag(arr)
            }
            else -> null
        }
    }
}
