cmake_minimum_required(VERSION 3.22.1)
project("snigiro_emu")

add_library(
    snigiro_emu
    SHARED
    native_emu.cpp
)

find_library(log-lib log)
find_library(android-lib android)
find_library(glesv3-lib GLESv3)

target_link_libraries(
    snigiro_emu
    ${log-lib}
    ${android-lib}
    ${glesv3-lib}
)

set(CORES_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../cores")

add_subdirectory("${CORES_ROOT}/psvita" out_psvita)
add_subdirectory("${CORES_ROOT}/wii" out_wii)
add_subdirectory("${CORES_ROOT}/3ds" out_3ds)
add_subdirectory("${CORES_ROOT}/ps3" out_ps3)
add_subdirectory("${CORES_ROOT}/xbox360" out_xbox360)
add_subdirectory("${CORES_ROOT}/pc" out_pc)
