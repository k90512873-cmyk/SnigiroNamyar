cmake_minimum_required(VERSION 3.22.1)
project("xbox360_xenia_core")

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(XENIA_SRC_DIR "${CMAKE_CURRENT_SOURCE_DIR}/src")

if(EXISTS "${XENIA_SRC_DIR}/CMakeLists.txt")
    add_subdirectory("${XENIA_SRC_DIR}" xenia_build)
else()
    message(STATUS "Xbox 360 Xenia sources not found locally, using runtime bridge")
endif()
