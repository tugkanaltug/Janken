cmake_minimum_required(VERSION 3.22.1)

project("janken-lib")

add_library(
        janken-lib
        SHARED
        janken-lib.cpp)

find_library(
        log-lib
        log)

target_link_libraries(
        janken-lib
        ${log-lib})