cmake_minimum_required(VERSION 3.22.1)
project(hossamir CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

file(GLOB IR_SRC ${CMAKE_CURRENT_SOURCE_DIR}/IRremoteESP8266/*.cpp)

add_library(hossamir SHARED bridge.cpp ${IR_SRC})

# The shim directory comes first so our IRsend_test.h is used.
target_include_directories(hossamir PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/shim
    ${CMAKE_CURRENT_SOURCE_DIR}/IRremoteESP8266)

target_compile_definitions(hossamir PRIVATE UNIT_TEST=1)
target_compile_options(hossamir PRIVATE -O2 -w -fexceptions -frtti)
target_link_libraries(hossamir log)
