package com.example.render3d

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.model.LightingPreset
import com.example.model.LightingSettings
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Loads custom .obj, .glb, and .gltf 3D models into OpenGL-ready vertex buffers
 * (12 floats/vertex matching EntityMeshBuilder.FLOATS_PER_VERTEX).
 * Also imports custom MCPE/Java shader packs (.zip/.mcpack/.glsl/.fsh).
 */
object CustomModelLoader {
    private val meshCache = ConcurrentHashMap<String, Pair<FloatBuffer, Int>>()

    fun importModelFromUri(context: Context, uri: Uri): Pair<String, String> {
        val rawName = queryDisplayName(context, uri) ?: "custom_model.glb"
        val ext = rawName.substringAfterLast('.', "obj").lowercase()
        val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val modelsDir = File(context.filesDir, "custom_models").apply { mkdirs() }
        val outFile = File(modelsDir, "${UUID.randomUUID().toString().take(8)}_$safeName")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { out ->
                input.copyTo(out, 32 * 1024)
            }
        } ?: error("Cannot open selected 3D model file.")

        // Validate/pre-warm cache
        val (buf, count) = loadMeshBuffer(outFile.absolutePath)
        if (count <= 0) {
            outFile.delete()
            error("Could not parse geometry from .$ext file. Supported: .obj, .glb, .gltf")
        }
        meshCache[outFile.absolutePath] = buf to count
        val label = rawName.substringBeforeLast('.').ifBlank { "Custom Model" }
        return label to outFile.absolutePath
    }

    fun importShaderPackFromUri(context: Context, uri: Uri): Pair<String, LightingSettings> {
        val rawName = queryDisplayName(context, uri) ?: "Custom Shader"
        val lower = rawName.lowercase()
        var shaderSourceText = ""
        context.contentResolver.openInputStream(uri)?.use { raw ->
            if (lower.endsWith(".zip") || lower.endsWith(".mcpack")) {
                val zipIn = ZipInputStream(raw.buffered())
                var entry = zipIn.nextEntry
                var scanned = 0
                while (entry != null && scanned < 25) {
                    val en = entry.name.lowercase()
                    if (!entry.isDirectory && (en.endsWith(".fsh") || en.endsWith(".glsl") || en.endsWith(".json") || en.endsWith(".fragment"))) {
                        val bytes = zipIn.readBytes().take(8192).toByteArray()
                        shaderSourceText += String(bytes, Charsets.UTF_8)
                        scanned++
                    }
                    zipIn.closeEntry()
                    entry = zipIn.nextEntry
                }
            } else {
                shaderSourceText = raw.readBytes().take(16384).toByteArray().toString(Charsets.UTF_8)
            }
        } ?: error("Cannot open shader pack file.")

        val combined = (rawName + "\n" + shaderSourceText).lowercase()
        val settings = when {
            combined.contains("night") || combined.contains("moon") || combined.contains("dark") ->
                LightingSettings.fromPreset(LightingPreset.NIGHT).copy(shadowEnabled = true, contrast = 1.22f)
            combined.contains("sunset") || combined.contains("warm") || combined.contains("bsl") || combined.contains("golden") ->
                LightingSettings.fromPreset(LightingPreset.SUNSET).copy(sunIntensity = 1.32f, shadowSoftness = 0.78f, contrast = 1.16f)
            combined.contains("rtx") || combined.contains("seus") || combined.contains("pbr") || combined.contains("ultra") ->
                LightingSettings.fromPreset(LightingPreset.CINEMATIC).copy(sunIntensity = 1.38f, shadowEnabled = true, shadowSoftness = 0.85f, contrast = 1.18f, brightness = 1.06f)
            else ->
                LightingSettings.fromPreset(LightingPreset.BRIGHT_DAY).copy(sunIntensity = 1.25f, shadowEnabled = true, shadowSoftness = 0.65f, contrast = 1.12f)
        }
        val cleanName = rawName.substringBeforeLast('.').ifBlank { "Custom Shader" }
        return cleanName to settings
    }

    fun loadMeshBuffer(path: String?): Pair<FloatBuffer, Int> {
        if (path.isNullOrBlank()) return emptyBuffer()
        meshCache[path]?.let { return it }
        val file = File(path)
        if (!file.isFile) return emptyBuffer()
        val parsed = runCatching {
            val lower = file.name.lowercase()
            when {
                lower.endsWith(".glb") -> parseGlb(file.readBytes())
                lower.endsWith(".gltf") -> parseGltfJson(file.readText(Charsets.UTF_8), file.parentFile)
                else -> parseObj(file.readText(Charsets.UTF_8))
            }
        }.getOrElse { emptyBuffer() }
        if (parsed.second > 0) {
            meshCache[path] = parsed
        }
        return parsed
    }

    private fun emptyBuffer(): Pair<FloatBuffer, Int> {
        val fb = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        return fb to 0
    }

    private fun parseObj(text: String): Pair<FloatBuffer, Int> {
        val positions = ArrayList<FloatArray>()
        val normals = ArrayList<FloatArray>()
        val triVerts = ArrayList<Float>()

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val parts = line.split(Regex("\\s+"))
            when (parts[0]) {
                "v" -> if (parts.size >= 4) {
                    positions.add(floatArrayOf(
                        parts[1].toFloatOrNull() ?: 0f,
                        parts[2].toFloatOrNull() ?: 0f,
                        parts[3].toFloatOrNull() ?: 0f
                    ))
                }
                "vn" -> if (parts.size >= 4) {
                    normals.add(floatArrayOf(
                        parts[1].toFloatOrNull() ?: 0f,
                        parts[2].toFloatOrNull() ?: 1f,
                        parts[3].toFloatOrNull() ?: 0f
                    ))
                }
                "f" -> if (parts.size >= 4) {
                    val idxList = ArrayList<Pair<Int, Int>>()
                    for (i in 1 until parts.size) {
                        val tokens = parts[i].split('/')
                        val vIdxRaw = tokens[0].toIntOrNull() ?: continue
                        val vIdx = if (vIdxRaw > 0) vIdxRaw - 1 else positions.size + vIdxRaw
                        val nIdxRaw = tokens.getOrNull(2)?.toIntOrNull()
                        val nIdx = if (nIdxRaw != null) (if (nIdxRaw > 0) nIdxRaw - 1 else normals.size + nIdxRaw) else -1
                        if (vIdx in positions.indices) idxList.add(vIdx to nIdx)
                    }
                    for (i in 1 until idxList.size - 1) {
                        val a = idxList[0]
                        val b = idxList[i]
                        val c = idxList[i + 1]
                        pushTri(triVerts, positions[a.first], positions[b.first], positions[c.first],
                            normals.getOrNull(a.second), normals.getOrNull(b.second), normals.getOrNull(c.second))
                    }
                }
            }
        }
        return normalizeAndPack(triVerts)
    }

    private fun parseGlb(bytes: ByteArray): Pair<FloatBuffer, Int> {
        if (bytes.size < 20) return emptyBuffer()
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = bb.int
        if (magic != 0x46546C67) return emptyBuffer() // "glTF"
        bb.int // version
        bb.int // totalLength

        var jsonText: String? = null
        var binChunk: ByteArray? = null

        while (bb.remaining() >= 8) {
            val chunkLen = bb.int
            val chunkType = bb.int
            if (chunkLen < 0 || chunkLen > bb.remaining()) break
            val chunkData = ByteArray(chunkLen)
            bb.get(chunkData)
            if (chunkType == 0x4E4F534A) { // JSON
                jsonText = String(chunkData, Charsets.UTF_8)
            } else if (chunkType == 0x004E4942) { // BIN
                binChunk = chunkData
            }
        }
        val j = jsonText ?: return emptyBuffer()
        return parseGltfJson(j, null, binChunk)
    }

    private fun parseGltfJson(jsonText: String, baseDir: File?, embeddedBin: ByteArray? = null): Pair<FloatBuffer, Int> {
        val root = JSONObject(jsonText)
        val buffersJson = root.optJSONArray("buffers") ?: return emptyBuffer()
        val bufferBytesList = ArrayList<ByteArray>(buffersJson.length())
        for (i in 0 until buffersJson.length()) {
            val bufObj = buffersJson.getJSONObject(i)
            val uri = bufObj.optString("uri", "")
            val data = when {
                uri.isEmpty() && i == 0 && embeddedBin != null -> embeddedBin
                uri.startsWith("data:") -> {
                    val b64 = uri.substringAfter("base64,", "")
                    if (b64.isNotEmpty()) Base64.decode(b64, Base64.DEFAULT) else ByteArray(0)
                }
                uri.isNotEmpty() && baseDir != null -> {
                    val f = File(baseDir, uri)
                    if (f.isFile) f.readBytes() else ByteArray(0)
                }
                else -> ByteArray(0)
            }
            bufferBytesList.add(data)
        }

        val bufferViews = root.optJSONArray("bufferViews") ?: return emptyBuffer()
        val accessors = root.optJSONArray("accessors") ?: return emptyBuffer()
        val meshes = root.optJSONArray("meshes") ?: return emptyBuffer()

        val triVerts = ArrayList<Float>()

        fun readVec3Accessor(accIdx: Int): List<FloatArray> {
            val acc = accessors.getJSONObject(accIdx)
            val bvIdx = acc.getInt("bufferView")
            val bv = bufferViews.getJSONObject(bvIdx)
            val buf = bufferBytesList.getOrNull(bv.optInt("buffer", 0)) ?: return emptyList()
            val offset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
            val stride = max(12, bv.optInt("byteStride", 12))
            val count = acc.getInt("count")
            val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
            val out = ArrayList<FloatArray>(count)
            for (i in 0 until count) {
                val p = offset + i * stride
                if (p + 12 > buf.size) break
                out.add(floatArrayOf(bb.getFloat(p), bb.getFloat(p + 4), bb.getFloat(p + 8)))
            }
            return out
        }

        fun readIndexAccessor(accIdx: Int): IntArray {
            val acc = accessors.getJSONObject(accIdx)
            val bv = bufferViews.getJSONObject(acc.getInt("bufferView"))
            val buf = bufferBytesList.getOrNull(bv.optInt("buffer", 0)) ?: return IntArray(0)
            val offset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
            val compType = acc.getInt("componentType")
            val count = acc.getInt("count")
            val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
            val out = IntArray(count)
            for (i in 0 until count) {
                out[i] = when (compType) {
                    5121 -> if (offset + i < buf.size) (buf[offset + i].toInt() and 0xFF) else 0 // UNSIGNED_BYTE
                    5123 -> if (offset + i * 2 + 2 <= buf.size) (bb.getShort(offset + i * 2).toInt() and 0xFFFF) else 0 // UNSIGNED_SHORT
                    5125 -> if (offset + i * 4 + 4 <= buf.size) bb.getInt(offset + i * 4) else 0 // UNSIGNED_INT
                    else -> 0
                }
            }
            return out
        }

        for (mi in 0 until meshes.length()) {
            val prims = meshes.getJSONObject(mi).optJSONArray("primitives") ?: continue
            for (pi in 0 until prims.length()) {
                val prim = prims.getJSONObject(pi)
                val attrs = prim.optJSONObject("attributes") ?: continue
                if (!attrs.has("POSITION")) continue
                val posList = readVec3Accessor(attrs.getInt("POSITION"))
                val normList = if (attrs.has("NORMAL")) readVec3Accessor(attrs.getInt("NORMAL")) else emptyList()
                if (posList.isEmpty()) continue

                if (prim.has("indices")) {
                    val indices = readIndexAccessor(prim.getInt("indices"))
                    var i = 0
                    while (i + 2 < indices.size) {
                        val i0 = indices[i]; val i1 = indices[i + 1]; val i2 = indices[i + 2]
                        if (i0 in posList.indices && i1 in posList.indices && i2 in posList.indices) {
                            pushTri(triVerts, posList[i0], posList[i1], posList[i2],
                                normList.getOrNull(i0), normList.getOrNull(i1), normList.getOrNull(i2))
                        }
                        i += 3
                    }
                } else {
                    var i = 0
                    while (i + 2 < posList.size) {
                        pushTri(triVerts, posList[i], posList[i + 1], posList[i + 2],
                            normList.getOrNull(i), normList.getOrNull(i + 1), normList.getOrNull(i + 2))
                        i += 3
                    }
                }
            }
        }
        return normalizeAndPack(triVerts)
    }

    private fun pushTri(
        out: ArrayList<Float>,
        p0: FloatArray, p1: FloatArray, p2: FloatArray,
        n0: FloatArray?, n1: FloatArray?, n2: FloatArray?
    ) {
        val ux = p1[0] - p0[0]; val uy = p1[1] - p0[1]; val uz = p1[2] - p0[2]
        val vx = p2[0] - p0[0]; val vy = p2[1] - p0[1]; val vz = p2[2] - p0[2]
        var fx = uy * vz - uz * vy
        var fy = uz * vx - ux * vz
        var fz = ux * vy - uy * vx
        val len = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-5f)
        fx /= len; fy /= len; fz /= len

        val pts = arrayOf(p0, p1, p2)
        val nms = arrayOf(n0, n1, n2)
        for (i in 0..2) {
            val p = pts[i]
            val n = nms[i]
            out.add(p[0]); out.add(p[1]); out.add(p[2])
            if (n != null) {
                out.add(n[0]); out.add(n[1]); out.add(n[2])
            } else {
                out.add(fx); out.add(fy); out.add(fz)
            }
            out.add(0.5f); out.add(0.5f)
            out.add(0.86f); out.add(0.90f); out.add(0.88f); out.add(1f)
        }
    }

    private fun normalizeAndPack(triVerts: ArrayList<Float>): Pair<FloatBuffer, Int> {
        val vCount = triVerts.size / EntityMeshBuilder.FLOATS_PER_VERTEX
        if (vCount <= 0) return emptyBuffer()

        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        for (i in 0 until vCount) {
            val b = i * EntityMeshBuilder.FLOATS_PER_VERTEX
            val x = triVerts[b]; val y = triVerts[b + 1]; val z = triVerts[b + 2]
            minX = min(minX, x); maxX = max(maxX, x)
            minY = min(minY, y); maxY = max(maxY, y)
            minZ = min(minZ, z); maxZ = max(maxZ, z)
        }
        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val span = max(maxX - minX, max(maxY - minY, maxZ - minZ)).coerceAtLeast(0.001f)
        val scale = 2.0f / span

        val bb = ByteBuffer.allocateDirect(triVerts.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        for (i in 0 until vCount) {
            val b = i * EntityMeshBuilder.FLOATS_PER_VERTEX
            fb.put((triVerts[b] - cx) * scale)
            fb.put((triVerts[b + 1] - minY) * scale)
            fb.put((triVerts[b + 2] - cz) * scale)
            for (k in 3 until EntityMeshBuilder.FLOATS_PER_VERTEX) {
                fb.put(triVerts[b + k])
            }
        }
        fb.position(0)
        return fb to vCount
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }
}
