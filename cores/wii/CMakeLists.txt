cmake_minimum_required(VERSION 3.22.1)
project("wii_dolphin_core")

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(DOLPHIN_SRC_DIR "${CMAKE_CURRENT_SOURCE_DIR}/src")

if(EXISTS "${DOLPHIN_SRC_DIR}/CMakeLists.txt")
    set(USE_SYSTEM_LIBS OFF CACHE BOOL "" FORCE)
    set(ENABLE_SDL OFF CACHE BOOL "" FORCE)
    set(ENABLE_QT OFF CACHE BOOL "" FORCE)
    set(LIBRETRO ON CACHE BOOL "" FORCE)
    add_subdirectory("${DOLPHIN_SRC_DIR}" dolphin_build)
else()
    message(STATUS "Wii Dolphin sources not found locally, using runtime Libretro loader")
endif()
