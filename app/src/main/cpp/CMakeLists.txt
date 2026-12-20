cmake_minimum_required(VERSION 3.22.1)
project(mineframe_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_C_STANDARD 11)

add_library(
    mineframe_native
    SHARED
    seed_generator.cpp
    snappy_decoder.cpp
    voxel_mesh.cpp
    jni_bridge.cpp
    cubiomes/biomenoise.c
    cubiomes/biomes.c
    cubiomes/finders.c
    cubiomes/generator.c
    cubiomes/layers.c
    cubiomes/noise.c
    cubiomes/quadbase.c
    cubiomes/util.c
)

target_include_directories(mineframe_native PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/cubiomes)

find_library(log-lib log)

target_link_libraries(
    mineframe_native
    ${log-lib}
)
