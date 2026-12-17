cmake_minimum_required(VERSION 3.22.1)
project(pocketmpc CXX)

set(CMAKE_CXX_STANDARD 17)
find_package(oboe REQUIRED CONFIG)

# Plaits et stmlib (Mutable Instruments, licence MIT) dans tiers/
file(GLOB_RECURSE TIERS_SRC ${CMAKE_CURRENT_SOURCE_DIR}/tiers/*.cc ${CMAKE_CURRENT_SOURCE_DIR}/tiers/open303/*.cpp)
# Plaits, Rings, stmlib (Mutable Instruments) et Open303 (Robin Schmidt) : licence MIT
add_library(pocketmpc SHARED moteur.cpp kit.cpp jni.cpp synth.cpp ${TIERS_SRC})
target_include_directories(pocketmpc PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/tiers ${CMAKE_CURRENT_SOURCE_DIR}/tiers/open303)
target_compile_definitions(pocketmpc PRIVATE TEST)
target_compile_options(pocketmpc PRIVATE -O2 -Wall -Wno-unused-variable -Wno-unused-private-field -Wno-unused-function)
target_link_libraries(pocketmpc oboe::oboe log android)
