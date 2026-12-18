package com.example.world

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Inflater

/**
 * Pure-Kotlin reader for Mojang/Bedrock LevelDB databases (.ldb SSTables + .log WAL files).
 * Supports uncompressed, Snappy, Zlib, and Raw-Deflate compressed LevelDB blocks.
 */
object LevelDbReader {
    private const val TABLE_MAGIC = -2646020591009989801L // 0xdb4775248b80fb57UL as signed Long
    private const val FOOTER_SIZE = 48
    private const val BLOCK_TRAILER_SIZE = 5
    private const val LOG_BLOCK_SIZE = 32768
    private const val LOG_HEADER_SIZE = 7

    private data class KeyValueVersion(val seq: Long, val isPut: Boolean, val value: ByteArray)

    fun readDatabaseKeys(
        dbDir: File,
        keyFilter: (ByteArray) -> Boolean
    ): Map<ByteArrayKey, ByteArray> {
        val latest = HashMap<ByteArrayKey, KeyValueVersion>(4096)
        val files = dbDir.listFiles()?.sortedBy { it.name } ?: return emptyMap()

        // 1. Read .ldb SSTable files
        for (file in files) {
            if (file.isFile && (file.name.endsWith(".ldb") || file.name.endsWith(".sst"))) {
                readLdbFile(file, keyFilter) { internalKey, value ->
                    processInternalKey(internalKey, value, latest)
                }
            }
        }

        // 2. Read .log Write-Ahead-Log files (newer writes often reside here)
        for (file in files) {
            if (file.isFile && file.name.endsWith(".log")) {
                readLogFile(file, keyFilter) { userKey, seq, isPut, value ->
                    val wrappedKey = ByteArrayKey(userKey)
                    val prev = latest[wrappedKey]
                    if (prev == null || seq >= prev.seq) {
                        latest[wrappedKey] = KeyValueVersion(seq, isPut, value)
                    }
                }
            }
        }

        val result = HashMap<ByteArrayKey, ByteArray>(latest.size)
        for ((k, v) in latest) {
            if (v.isPut && v.value.isNotEmpty()) {
                result[k] = v.value
            }
        }
        return result
    }

    private fun processInternalKey(
        internalKey: ByteArray,
        value: ByteArray,
        latest: HashMap<ByteArrayKey, KeyValueVersion>
    ) {
        if (internalKey.size < 8) return
        val userKeyLen = internalKey.size - 8
        val userKey = internalKey.copyOfRange(0, userKeyLen)
        val tagBuf = ByteBuffer.wrap(internalKey, userKeyLen, 8).order(ByteOrder.LITTLE_ENDIAN)
        val tag = tagBuf.long
        val valueType = (tag and 0xFFL).toInt()
        val seq = tag ushr 8
        val wrapped = ByteArrayKey(userKey)
        val prev = latest[wrapped]
        if (prev == null || seq >= prev.seq) {
            latest[wrapped] = KeyValueVersion(seq, valueType == 1, value)
        }
    }

    private fun readLdbFile(
        file: File,
        keyFilter: (ByteArray) -> Boolean,
        onEntry: (internalKey: ByteArray, value: ByteArray) -> Unit
    ) {
        val length = file.length()
        if (length < FOOTER_SIZE) return
        RandomAccessFile(file, "r").use { raf ->
            val footer = ByteArray(FOOTER_SIZE)
            raf.seek(length - FOOTER_SIZE)
            raf.readFully(footer)

            val magic = ByteBuffer.wrap(footer, FOOTER_SIZE - 8, 8).order(ByteOrder.LITTLE_ENDIAN).long
            if (magic != TABLE_MAGIC) return

            var pos = 0
            // Skip metaindex handle
            val (_, afterMeta) = readBlockHandle(footer, pos) ?: return
            pos = afterMeta
            val (indexHandle, _) = readBlockHandle(footer, pos) ?: return

            val indexData = readAndDecompressBlock(raf, indexHandle.offset, indexHandle.size) ?: return
            val dataHandles = ArrayList<BlockHandle>()
            parseBlockEntries(indexData) { _, handleBytes ->
                readBlockHandle(handleBytes, 0)?.let { (handle, _) ->
                    dataHandles.add(handle)
                }
            }

            for (handle in dataHandles) {
                val blockData = readAndDecompressBlock(raf, handle.offset, handle.size) ?: continue
                parseBlockEntries(blockData) { internalKey, value ->
                    val userKeyLen = (internalKey.size - 8).coerceAtLeast(0)
                    if (userKeyLen > 0) {
                        val userKey = internalKey.copyOfRange(0, userKeyLen)
                        if (keyFilter(userKey)) {
                            onEntry(internalKey, value)
                        }
                    }
                }
            }
        }
    }

    private fun readAndDecompressBlock(
        raf: RandomAccessFile,
        offset: Long,
        size: Long
    ): ByteArray? {
        if (offset < 0 || size <= 0 || size > 32 * 1024 * 1024) return null
        val totalSize = size.toInt() + BLOCK_TRAILER_SIZE
        val raw = ByteArray(totalSize)
        raf.seek(offset)
        raf.readFully(raw)

        val payload = raw.copyOfRange(0, size.toInt())
        val compressionType = raw[size.toInt()].toInt() and 0xFF
        return when (compressionType) {
            0 -> payload // No compression
            1 -> SnappyDecoder.uncompress(payload)
            2 -> inflateZlib(payload, nowrap = false)
            4 -> {
                val hasZlibHeader = payload.size >= 2 &&
                    (payload[0].toInt() and 0x0F) == 8 &&
                    ((((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)) % 31) == 0
                if (hasZlibHeader) {
                    inflateZlib(payload, nowrap = false) ?: inflateZlib(payload, nowrap = true)
                } else {
                    inflateZlib(payload, nowrap = true) ?: inflateZlib(payload, nowrap = false)
                }
            }
            else -> null
        }
    }

    private fun inflateZlib(data: ByteArray, nowrap: Boolean): ByteArray? {
        if (data.isEmpty()) return null
        val inflater = Inflater(nowrap)
        return try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream(data.size * 2)
            val buf = ByteArray(8192)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    out.write(buf, 0, count)
                }
            }
            if (!inflater.finished() && out.size() == 0) null else out.toByteArray()
        } catch (_: Exception) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun parseBlockEntries(
        block: ByteArray,
        onEntry: (key: ByteArray, value: ByteArray) -> Unit
    ) {
        if (block.size < 4) return
        val numRestarts = ByteBuffer.wrap(block, block.size - 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
        if (numRestarts < 0 || numRestarts * 4 + 4 > block.size) return
        val dataEnd = block.size - 4 - numRestarts * 4

        var pos = 0
        var prevKey = ByteArray(0)
        while (pos < dataEnd) {
            val (shared, p1) = readVarInt32(block, pos, dataEnd) ?: break
            val (nonShared, p2) = readVarInt32(block, p1, dataEnd) ?: break
            val (valLen, p3) = readVarInt32(block, p2, dataEnd) ?: break
            pos = p3
            if (shared < 0 || nonShared < 0 || valLen < 0 || shared > prevKey.size) break
            if (pos + nonShared + valLen > dataEnd) break

            val key = ByteArray(shared + nonShared)
            if (shared > 0) System.arraycopy(prevKey, 0, key, 0, shared)
            if (nonShared > 0) System.arraycopy(block, pos, key, shared, nonShared)
            pos += nonShared

            val value = ByteArray(valLen)
            if (valLen > 0) System.arraycopy(block, pos, value, 0, valLen)
            pos += valLen

            prevKey = key
            onEntry(key, value)
        }
    }

    private fun readLogFile(
        file: File,
        keyFilter: (ByteArray) -> Boolean,
        onBatchEntry: (userKey: ByteArray, seq: Long, isPut: Boolean, value: ByteArray) -> Unit
    ) {
        val bytes = try {
            file.readBytes()
        } catch (_: Exception) {
            return
        }
        var blockOffset = 0
        val recordStream = ByteArrayOutputStream()

        while (blockOffset < bytes.size) {
            val blockEnd = (blockOffset + LOG_BLOCK_SIZE).coerceAtMost(bytes.size)
            var pos = blockOffset
            while (pos + LOG_HEADER_SIZE <= blockEnd) {
                val len = (bytes[pos + 4].toInt() and 0xFF) or ((bytes[pos + 5].toInt() and 0xFF) shl 8)
                val type = bytes[pos + 6].toInt() and 0xFF
                pos += LOG_HEADER_SIZE
                if (type == 0 || pos + len > blockEnd) break
                when (type) {
                    1 -> { // FULL
                        recordStream.reset()
                        recordStream.write(bytes, pos, len)
                        parseWriteBatch(recordStream.toByteArray(), keyFilter, onBatchEntry)
                        recordStream.reset()
                    }
                    2 -> { // FIRST
                        recordStream.reset()
                        recordStream.write(bytes, pos, len)
                    }
                    3 -> { // MIDDLE
                        recordStream.write(bytes, pos, len)
                    }
                    4 -> { // LAST
                        recordStream.write(bytes, pos, len)
                        parseWriteBatch(recordStream.toByteArray(), keyFilter, onBatchEntry)
                        recordStream.reset()
                    }
                }
                pos += len
            }
            blockOffset += LOG_BLOCK_SIZE
        }
    }

    private fun parseWriteBatch(
        batch: ByteArray,
        keyFilter: (ByteArray) -> Boolean,
        onBatchEntry: (userKey: ByteArray, seq: Long, isPut: Boolean, value: ByteArray) -> Unit
    ) {
        if (batch.size < 12) return
        val header = ByteBuffer.wrap(batch, 0, 12).order(ByteOrder.LITTLE_ENDIAN)
        var seq = header.long
        val count = header.int
        var pos = 12
        var i = 0
        while (pos < batch.size && i < count) {
            val recordType = batch[pos++].toInt() and 0xFF
            val (keyLen, p1) = readVarInt32(batch, pos, batch.size) ?: break
            pos = p1
            if (keyLen < 0 || pos + keyLen > batch.size) break
            val key = batch.copyOfRange(pos, pos + keyLen)
            pos += keyLen

            if (recordType == 1) {
                val (valLen, p2) = readVarInt32(batch, pos, batch.size) ?: break
                pos = p2
                if (valLen < 0 || pos + valLen > batch.size) break
                if (keyFilter(key)) {
                    val value = batch.copyOfRange(pos, pos + valLen)
                    onBatchEntry(key, seq, true, value)
                }
                pos += valLen
            } else if (recordType == 0) {
                if (keyFilter(key)) {
                    onBatchEntry(key, seq, false, ByteArray(0))
                }
            } else {
                break
            }
            seq++
            i++
        }
    }

    private data class BlockHandle(val offset: Long, val size: Long)

    private fun readBlockHandle(data: ByteArray, start: Int): Pair<BlockHandle, Int>? {
        val (offset, p1) = readVarInt64(data, start, data.size) ?: return null
        val (size, p2) = readVarInt64(data, p1, data.size) ?: return null
        return BlockHandle(offset, size) to p2
    }

    private fun readVarInt32(data: ByteArray, start: Int, limit: Int): Pair<Int, Int>? {
        var pos = start
        var result = 0
        var shift = 0
        while (pos < limit) {
            val b = data[pos++].toInt() and 0xFF
            result = result or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) return result to pos
            shift += 7
            if (shift > 28) return null
        }
        return null
    }

    private fun readVarInt64(data: ByteArray, start: Int, limit: Int): Pair<Long, Int>? {
        var pos = start
        var result = 0L
        var shift = 0
        while (pos < limit) {
            val b = (data[pos++].toInt() and 0xFF).toLong()
            result = result or ((b and 0x7FL) shl shift)
            if ((b and 0x80L) == 0L) return result to pos
            shift += 7
            if (shift > 63) return null
        }
        return null
    }
}

class ByteArrayKey(val bytes: ByteArray) {
    private val hash: Int = bytes.contentHashCode()
    override fun equals(other: Any?): Boolean = other is ByteArrayKey && bytes.contentEquals(other.bytes)
    override fun hashCode(): Int = hash
}
