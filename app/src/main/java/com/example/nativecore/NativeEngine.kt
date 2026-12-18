package com.example.nativecore

/**
 * JNI bridge to the C++ MineFrame native engine (`libmineframe_native.so`).
 * Gracefully reports `isLoaded = false` when running in JVM-only unit tests.
 */
object NativeEngine {
    val isLoaded: Boolean = try {
        System.loadLibrary("mineframe_native")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    external fun nativeParseSeed(raw: String): Long
    external fun nativeBiomeAt(seed: Long, mode: Int, wx: Int, wz: Int): Int
    external fun nativeSurfaceHeightAt(seed: Long, mode: Int, wx: Int, wz: Int): Int
    external fun nativeFindSpawnPoint(seed: Long, mode: Int): IntArray
    external fun nativeRender2DPreview(seed: Long, mode: Int, cx: Int, cz: Int): IntArray
    external fun nativeGenerateChunk(seed: Long, mode: Int, cx: Int, cz: Int): ShortArray
    external fun nativeSnappyDecompress(compressed: ByteArray): ByteArray
    external fun nativeBuildVoxelMesh(blocks: ShortArray, sizeX: Int, sizeY: Int, sizeZ: Int): FloatArray
    external fun nativeFindStructures(seed: Long, mode: Int, minCx: Int, maxCx: Int, minCz: Int, maxCz: Int): IntArray
}
