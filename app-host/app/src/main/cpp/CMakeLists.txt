cmake_minimum_required(VERSION 3.22.1)
project(syssvc C CXX)

# JNI shim, loaded into the host process
add_library(syssvc SHARED native_bridge.cpp)
target_include_directories(syssvc PRIVATE include)
target_compile_options(syssvc PRIVATE -Wall -Wextra -fno-exceptions -fno-rtti)
find_library(log-lib log)
target_link_libraries(syssvc ${log-lib})

# forcecheat — PIE executable that Gradle still packages, because the suffix is
# .so. Bootstrap runs it straight out of the app's lib/arm64-v8a directory on
# shell uid; it never loads into the host process.
add_executable(forcecheat forcecheat.c)
set_target_properties(forcecheat PROPERTIES
    SUFFIX ".so"
    PREFIX "lib"
    POSITION_INDEPENDENT_CODE ON
    LINK_FLAGS "-pie -fPIE")
target_compile_options(forcecheat PRIVATE -O2 -Wall -Wextra -fPIE -fno-exceptions)
target_link_libraries(forcecheat m log)
