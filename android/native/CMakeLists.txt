cmake_minimum_required(VERSION 3.22.1)
project(aegis_bridge C)

add_library(aegis_bridge SHARED
    aegis_unix_socket.c
)

target_compile_options(aegis_bridge PRIVATE -O2 -Wall -Wextra)
target_link_libraries(aegis_bridge log)
