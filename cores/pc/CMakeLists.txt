cmake_minimum_required(VERSION 3.22.1)
project("pc_box64_core")

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(BOX64_SRC_DIR "${CMAKE_CURRENT_SOURCE_DIR}/src")

if(EXISTS "${BOX64_SRC_DIR}/CMakeLists.txt")
    set(ARM_DYNAREC ON CACHE BOOL "" FORCE)
    set(ANDROID ON CACHE BOOL "" FORCE)
    add_subdirectory("${BOX64_SRC_DIR}" box64_build)
else()
    add_library(box64_wine SHARED box64_bridge.cpp)
    find_library(log-lib log)
    target_link_libraries(box64_wine ${log-lib})
endif()
