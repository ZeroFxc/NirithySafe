cmake_minimum_required(VERSION 3.22.1)

project("nirithySafe")

add_library(
    nirithySafe
    SHARED
    proc_scanner.cpp
)

find_library(log-lib log)

target_link_libraries(
    nirithySafe
    ${log-lib}
)