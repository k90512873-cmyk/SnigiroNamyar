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

# Подключаем C++ ядро PS Vita из корневой папки cores/psvita
add_subdirectory("${CMAKE_CURRENT_SOURCE_DIR}/../../../../cores/psvita" vita3k_out)
