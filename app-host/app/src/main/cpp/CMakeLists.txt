cmake_minimum_required(VERSION 3.22.1)
project(syssvc CXX)

add_library(syssvc SHARED native_bridge.cpp)
target_include_directories(syssvc PRIVATE include)
target_compile_options(syssvc PRIVATE -Wall -Wextra -fno-exceptions -fno-rtti)

find_library(log-lib log)
target_link_libraries(syssvc ${log-lib})