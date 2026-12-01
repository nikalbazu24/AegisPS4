// Compatibility shim mapping Winlator's winlator.h include in vortek-server
// to bachata-xserver's renamed bachata_xserver.h header and AegisPS4 paths.
#pragma once
#include "bachata_xserver.h"

#ifndef LIBVULKAN_PATH
#define LIBVULKAN_PATH "/system/lib64/libvulkan.so"
#endif

#ifndef APP_CACHE_DIR
#define APP_CACHE_DIR "/data/data/com.aegisps4.app/cache"
#endif
