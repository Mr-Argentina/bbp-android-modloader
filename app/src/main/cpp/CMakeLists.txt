cmake_minimum_required(VERSION 3.22.1)
project("bbpaml")

set(CMAKE_CXX_STANDARD 17)

include(FetchContent)
string(CONCAT A64_URL "https://github.com/Rprop/And64InlineHook.git")

FetchContent_Declare(
    a64hook
    GIT_REPOSITORY ${A64_URL}
    GIT_TAG master
)
FetchContent_GetProperties(a64hook)
if(NOT a64hook_POPULATED)
    FetchContent_Populate(a64hook)
endif()

add_library(
    bbpaml
    SHARED
    bbpaml_core.cpp
    ${a64hook_SOURCE_DIR}/And64InlineHook.cpp
)

target_include_directories(bbpaml PRIVATE ${a64hook_SOURCE_DIR})

find_library(log-lib log)
target_link_libraries(bbpaml ${log-lib})
