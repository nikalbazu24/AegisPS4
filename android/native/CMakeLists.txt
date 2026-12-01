cmake_minimum_required(VERSION 3.22.1)
project(aegis_native_stack LANGUAGES C CXX)

# 1. AegisPS4 POSIX AF_UNIX filesystem socket binder (Android 12/13+ API 31+)
add_library(aegis_bridge SHARED
    aegis_unix_socket.c
)
target_compile_options(aegis_bridge PRIVATE -O2 -Wall -Wextra)
target_link_libraries(aegis_bridge log)

# 2. Upstream Phase 1b host rendering & audio stack (staged via scripts/fetch-native-sources.sh)
set(AEGIS_NATIVE_DEPS "${CMAKE_CURRENT_SOURCE_DIR}/../native-deps")
set(BACHATA_XSERVER_DIR "${AEGIS_NATIVE_DEPS}/bachata-xserver/cpp/xserver")
set(LIBADRENOTOOLS_DIR "${AEGIS_NATIVE_DEPS}/libadrenotools")
set(VORTEK_SERVER_DIR "${AEGIS_NATIVE_DEPS}/vortek-server")

if(EXISTS "${BACHATA_XSERVER_DIR}/CMakeLists.txt"
   AND EXISTS "${LIBADRENOTOOLS_DIR}/CMakeLists.txt"
   AND EXISTS "${VORTEK_SERVER_DIR}/CMakeLists.txt")

    message(STATUS "[AegisPS4] Building full Phase 1b native host stack (bachata_xserver + adrenotools + vortekrenderer)")

    # Embedded X11 + ALSA + SysVSHM-over-ashmem native support
    add_subdirectory("${BACHATA_XSERVER_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/bachata-xserver")

    # Adrenotools custom Vulkan driver loader (Mesa Turnip for AYN Thor Adreno 740)
    set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)
    add_subdirectory("${LIBADRENOTOOLS_DIR}" "${CMAKE_CURRENT_BINARY_DIR}/libadrenotools")

    # Vortek Vulkan IPC server linked against bachata_xserver + adrenotools
    add_library(vortekrenderer SHARED
        "${VORTEK_SERVER_DIR}/src/main.c"
        "${VORTEK_SERVER_DIR}/src/vk_object.c"
        "${VORTEK_SERVER_DIR}/src/request_handler.c"
        "${VORTEK_SERVER_DIR}/src/vulkan_helper.c"
        "${VORTEK_SERVER_DIR}/src/vk_context.c"
        "${VORTEK_SERVER_DIR}/src/resource_memory.c"
        "${VORTEK_SERVER_DIR}/src/xwindow_swapchain.c"
        "${VORTEK_SERVER_DIR}/src/texture_decoder.c"
        "${VORTEK_SERVER_DIR}/src/shader_inspector.c"
        "${VORTEK_SERVER_DIR}/src/async_pipeline_creator.c"
        "${VORTEK_SERVER_DIR}/src/timeline_semaphore.c"
    )
    target_compile_options(vortekrenderer PRIVATE
        -O2
        -Wno-unused-function
        -Wimplicit-function-declaration
        -DVK_USE_PLATFORM_ANDROID_KHR
    )
    target_include_directories(vortekrenderer PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/compat"
        "${VORTEK_SERVER_DIR}/include"
        "${BACHATA_XSERVER_DIR}/include"
        "${LIBADRENOTOOLS_DIR}/include"
    )
    target_link_libraries(vortekrenderer
        adrenotools
        bachata_xserver
        log
        android
    )
else()
    message(STATUS "[AegisPS4] native-deps not staged; building aegis_bridge only (run scripts/fetch-native-sources.sh for full Phase 1b stack)")
endif()
