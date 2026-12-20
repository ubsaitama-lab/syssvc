# CMake · so/CMakeLists.txt · one arm64-v8a shared object for the stage1 module
cmake_minimum_required(VERSION 3.22)
project(syssvc C)
set(CMAKE_C_STANDARD 11)
add_library(syssvc SHARED door.c resolver.c)
target_link_libraries(syssvc log dl)
