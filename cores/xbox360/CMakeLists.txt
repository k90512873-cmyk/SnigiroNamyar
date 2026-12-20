cmake_minimum_required(VERSION 3.22.1)
project("xbox360_xenia_core")

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(XENIA_SRC_DIR "${CMAKE_CURRENT_SOURCE_DIR}/src")

if(EXISTS "${XENIA_SRC_DIR}/CMakeLists.txt")
    add_subdirectory("${XENIA_SRC_DIR}" xenia_build)
else()
    add_library(xenia_core SHARED xenia_bridge.cpp)
    find_library(log-lib log)
    target_link_libraries(xenia_core ${log-lib})
endif()
