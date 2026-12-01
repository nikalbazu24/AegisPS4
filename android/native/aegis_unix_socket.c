// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Minimal POSIX AF_UNIX filesystem socket binder for Android 12/13+ (API 31+).
// Returns a bound & listening socket fd wrapped in Kotlin via ParcelFileDescriptor.adoptFd()
// and LocalServerSocket(fd), avoiding Android 13's lack of Java 16 UnixDomainSocketAddress.

#include <errno.h>
#include <jni.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/un.h>
#include <unistd.h>

JNIEXPORT jint JNICALL
Java_com_aegisps4_core_runtime_AegisUnixServerSocket_nativeBindAndListen(
    JNIEnv* env,
    jclass clazz,
    jstring jSocketPath) {
    (void)clazz;
    if (jSocketPath == NULL) {
        return -EINVAL;
    }

    const char* path = (*env)->GetStringUTFChars(env, jSocketPath, NULL);
    if (path == NULL) {
        return -ENOMEM;
    }

    struct sockaddr_un addr;
    memset(&addr, 0, sizeof(addr));
    addr.sun_family = AF_UNIX;

    const size_t pathLen = strlen(path);
    if (pathLen == 0 || pathLen >= sizeof(addr.sun_path)) {
        (*env)->ReleaseStringUTFChars(env, jSocketPath, path);
        return -ENAMETOOLONG;
    }
    memcpy(addr.sun_path, path, pathLen + 1);

    unlink(path);

    int fd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (fd < 0) {
        int err = errno;
        (*env)->ReleaseStringUTFChars(env, jSocketPath, path);
        return -err;
    }

    if (bind(fd, (struct sockaddr*)&addr, sizeof(addr)) != 0) {
        int err = errno;
        close(fd);
        (*env)->ReleaseStringUTFChars(env, jSocketPath, path);
        return -err;
    }

    chmod(path, 0600);

    if (listen(fd, 4) != 0) {
        int err = errno;
        close(fd);
        unlink(path);
        (*env)->ReleaseStringUTFChars(env, jSocketPath, path);
        return -err;
    }

    (*env)->ReleaseStringUTFChars(env, jSocketPath, path);
    return fd;
}
