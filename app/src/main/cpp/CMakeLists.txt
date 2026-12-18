cmake_minimum_required(VERSION 3.22.1)
project(mineframe_native LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(
    mineframe_native
    SHARED
    seed_generator.cpp
    snappy_decoder.cpp
    voxel_mesh.cpp
    jni_bridge.cpp
)

find_library(log-lib log)

target_link_libraries(
    mineframe_native
    ${log-lib}
)
