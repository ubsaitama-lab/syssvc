# libsyssvc.so — the cheat engine, loaded inside the Free Fire process
cmake_minimum_required(VERSION 3.22)
project(syssvc CXX C)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(syssvc SHARED
    engine.cpp
    jni_bridge.cpp
    units_link.cpp
    units/aim.cpp
    units/esp.cpp
    units/fight.cpp
    units/move.cpp
    units/weapon.cpp
    units/ban.cpp
    units/loot.cpp
    units/misc.cpp
    units/net.cpp
    units/vehicle.cpp
    bypass/client.cpp
    bypass/server.cpp
    guard.c
    force_door.c
)

target_include_directories(syssvc PRIVATE ${CMAKE_CURRENT_SOURCE_DIR} ${CMAKE_CURRENT_SOURCE_DIR}/..)
target_compile_options(syssvc PRIVATE -O2 -fvisibility=hidden -fno-exceptions -fno-rtti -Wall -Wno-unused-parameter)
target_link_libraries(syssvc PRIVATE log android dl)
