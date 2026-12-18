#include <jni.h>
#include <vector>
#include <string>

#include "seed_generator.h"
#include "snappy_decoder.h"
#include "voxel_mesh.h"

using namespace mineframe;

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_example_nativecore_NativeEngine_nativeParseSeed(JNIEnv* env, jobject, jstring raw) {
    if (!raw) return 123456789LL;
    const char* chars = env->GetStringUTFChars(raw, nullptr);
    std::string str(chars ? chars : "");
    if (chars) env->ReleaseStringUTFChars(raw, chars);
    return static_cast<jlong>(parseSeed(str));
}

JNIEXPORT jint JNICALL
Java_com_example_nativecore_NativeEngine_nativeBiomeAt(JNIEnv*, jobject, jlong seed, jint mode, jint wx, jint wz) {
    SeedMode m = (mode == 1) ? SeedMode::JAVA : SeedMode::MCPE;
    return static_cast<jint>(biomeAt(static_cast<int64_t>(seed), m, wx, wz));
}

JNIEXPORT jint JNICALL
Java_com_example_nativecore_NativeEngine_nativeSurfaceHeightAt(JNIEnv*, jobject, jlong seed, jint mode, jint wx, jint wz) {
    SeedMode m = (mode == 1) ? SeedMode::JAVA : SeedMode::MCPE;
    return static_cast<jint>(surfaceHeightAt(static_cast<int64_t>(seed), m, wx, wz, nullptr));
}

JNIEXPORT jintArray JNICALL
Java_com_example_nativecore_NativeEngine_nativeFindSpawnPoint(JNIEnv* env, jobject, jlong seed, jint mode) {
    SeedMode m = (mode == 1) ? SeedMode::JAVA : SeedMode::MCPE;
    SpawnPoint sp = findSpawnPoint(static_cast<int64_t>(seed), m);
    jint coords[3] = {sp.x, sp.y, sp.z};
    jintArray out = env->NewIntArray(3);
    if (out) env->SetIntArrayRegion(out, 0, 3, coords);
    return out;
}

JNIEXPORT jintArray JNICALL
Java_com_example_nativecore_NativeEngine_nativeRender2DPreview(JNIEnv* env, jobject, jlong seed, jint mode, jint cx, jint cz) {
    SeedMode m = (mode == 1) ? SeedMode::JAVA : SeedMode::MCPE;
    uint32_t pixels[256];
    render2DPreviewPixels(static_cast<int64_t>(seed), m, cx, cz, pixels);
    jintArray out = env->NewIntArray(256);
    if (out) env->SetIntArrayRegion(out, 0, 256, reinterpret_cast<const jint*>(pixels));
    return out;
}

JNIEXPORT jshortArray JNICALL
Java_com_example_nativecore_NativeEngine_nativeGenerateChunk(JNIEnv* env, jobject, jlong seed, jint mode, jint cx, jint cz) {
    SeedMode m = (mode == 1) ? SeedMode::JAVA : SeedMode::MCPE;
    std::vector<int16_t> blocks;
    generateChunkBlocks(static_cast<int64_t>(seed), m, cx, cz, blocks);
    jshortArray out = env->NewShortArray(static_cast<jsize>(blocks.size()));
    if (out && !blocks.empty()) {
        env->SetShortArrayRegion(out, 0, static_cast<jsize>(blocks.size()), blocks.data());
    }
    return out;
}

JNIEXPORT jbyteArray JNICALL
Java_com_example_nativecore_NativeEngine_nativeSnappyDecompress(JNIEnv* env, jobject, jbyteArray compressed) {
    if (!compressed) return nullptr;
    jsize len = env->GetArrayLength(compressed);
    if (len <= 0) return env->NewByteArray(0);
    std::vector<uint8_t> src(static_cast<size_t>(len));
    env->GetByteArrayRegion(compressed, 0, len, reinterpret_cast<jbyte*>(src.data()));

    std::vector<uint8_t> decompressed = snappyDecompress(src.data(), src.size());
    jbyteArray out = env->NewByteArray(static_cast<jsize>(decompressed.size()));
    if (out && !decompressed.empty()) {
        env->SetByteArrayRegion(out, 0, static_cast<jsize>(decompressed.size()), reinterpret_cast<const jbyte*>(decompressed.data()));
    }
    return out;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_nativecore_NativeEngine_nativeBuildVoxelMesh(JNIEnv* env, jobject, jshortArray blocks, jint sizeX, jint sizeY, jint sizeZ) {
    if (!blocks) return env->NewFloatArray(0);
    jsize len = env->GetArrayLength(blocks);
    std::vector<int16_t> buf(static_cast<size_t>(len));
    env->GetShortArrayRegion(blocks, 0, len, buf.data());

    std::vector<float> mesh = buildVoxelMesh(buf.data(), sizeX, sizeY, sizeZ);
    jfloatArray out = env->NewFloatArray(static_cast<jsize>(mesh.size()));
    if (out && !mesh.empty()) {
        env->SetFloatArrayRegion(out, 0, static_cast<jsize>(mesh.size()), mesh.data());
    }
    return out;
}

JNIEXPORT jintArray JNICALL
Java_com_example_nativecore_NativeEngine_nativeFindStructures(
    JNIEnv* env, jobject, jlong seed, jint mode, jint minCx, jint maxCx, jint minCz, jint maxCz
) {
    SeedMode m = (mode == 1) ? SeedMode::JAVA : SeedMode::MCPE;
    std::vector<int32_t> res = findStructuresInRange(static_cast<int64_t>(seed), m, minCx, maxCx, minCz, maxCz);
    jintArray out = env->NewIntArray(static_cast<jsize>(res.size()));
    if (out && !res.empty()) {
        env->SetIntArrayRegion(out, 0, static_cast<jsize>(res.size()), res.data());
    }
    return out;
}

} // extern "C"
