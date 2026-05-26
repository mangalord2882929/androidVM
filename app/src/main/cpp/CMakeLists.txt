cmake_minimum_required(VERSION 3.22.1)

project("virtualization_container")

# Configure C++17 compilers
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Configure link flags to support 16KB page alignment out of the box
# Handles Android 15, Android 16, and Android 17 segment layout alignments safely
set(CMAKE_SHARED_LINKER_FLAGS "${CMAKE_SHARED_LINKER_FLAGS} -Wl,-z,max-page-size=16384")

add_library(
    virtual_io
    SHARED
    virtual_io.cpp
)

# Link standard system helper binaries
find_library(
    log-lib
    log
)

target_link_libraries(
    virtual_io
    ${log-lib}
)
