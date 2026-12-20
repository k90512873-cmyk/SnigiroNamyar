cmake_minimum_required(VERSION 3.22.1)
project("vita3k_core")

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(VITA3K_SRC_DIR "${CMAKE_CURRENT_SOURCE_DIR}/src")

if(EXISTS "${VITA3K_SRC_DIR}/vita3k/CMakeLists.txt")
    add_subdirectory("${VITA3K_SRC_DIR}/vita3k" vita3k_build)
else()
    message(STATUS "Vita3K sources not found yet, building bridge stub")
    add_library(vita3k_core SHARED vita_bridge.cpp)
    find_library(log-lib log)
    target_link_libraries(vita3k_core ${log-lib})
endif()
