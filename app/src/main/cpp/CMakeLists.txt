cmake_minimum_required(VERSION 3.22.1)
project(pocketmpc CXX)

set(CMAKE_CXX_STANDARD 17)
find_package(oboe REQUIRED CONFIG)

add_library(pocketmpc SHARED moteur.cpp kit.cpp jni.cpp)
target_compile_options(pocketmpc PRIVATE -O2 -Wall)
target_link_libraries(pocketmpc oboe::oboe log android)
