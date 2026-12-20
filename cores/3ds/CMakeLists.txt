cmake_minimum_required(VERSION 3.22.1)
project("n3ds_citra_core")

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(CITRA_SRC_DIR "${CMAKE_CURRENT_SOURCE_DIR}/src")

if(EXISTS "${CITRA_SRC_DIR}/CMakeLists.txt")
    set(ENABLE_SDL2 OFF CACHE BOOL "" FORCE)
    set(ENABLE_QT OFF CACHE BOOL "" FORCE)
    set(ENABLE_LIBRETRO ON CACHE BOOL "" FORCE)
    add_subdirectory("${CITRA_SRC_DIR}" citra_build)
else()
    message(STATUS "3DS Citra/Azahar sources not found locally, using runtime Libretro loader")
endif()
