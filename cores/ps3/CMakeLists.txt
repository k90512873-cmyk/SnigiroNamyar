cmake_minimum_required(VERSION 3.22.1)
project("ps3_rpcs3_core")

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(RPCS3_SRC_DIR "${CMAKE_CURRENT_SOURCE_DIR}/src")

if(EXISTS "${RPCS3_SRC_DIR}/rpcs3/CMakeLists.txt")
    set(WITHOUT_QT ON CACHE BOOL "" FORCE)
    set(USE_VULKAN ON CACHE BOOL "" FORCE)
    add_subdirectory("${RPCS3_SRC_DIR}/rpcs3" rpcs3_build)
else()
    add_library(rpcs3_core SHARED ps3_bridge.cpp)
    find_library(log-lib log)
    target_link_libraries(rpcs3_core ${log-lib})
endif()
