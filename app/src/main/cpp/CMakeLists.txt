cmake_minimum_required(VERSION 3.22.1)
project("bbpaml")

set(CMAKE_CXX_STANDARD 17)

add_library(
    bbpaml
    SHARED
    bbpaml_core.cpp
)

find_library(log-lib log)
target_link_libraries(bbpaml ${log-lib})
