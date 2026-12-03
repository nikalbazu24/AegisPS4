// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project / Vortek Contributors
// SPDX-License-Identifier: GPL-2.0-or-later
//
// AegisPS4-instrumented Vortek VkContext:
// 1. Records the last 24 Vortek Vulkan IPC request codes in a lock-free ring buffer.
// 2. Installs a native SIGSEGV/SIGABRT/SIGBUS/SIGILL blackbox recorder that writes the
//    crashing PC/LR symbol, fault address, and last 24 Vulkan calls to
//    `aegis_storage/logs/last_native_crash.txt` before Android restarts the process.

#define _GNU_SOURCE
#include <dlfcn.h>
#include <fcntl.h>
#include <signal.h>
#include <stdio.h>
#include <string.h>
#include <ucontext.h>
#include <unistd.h>

#include "vk_context.h"
#include "vulkan_helper.h"
#include "request_handler.h"
#include "sysvshared_memory.h"
#include "string_utils.h"
#include "jni_utils.h"

#define AEGIS_CRASH_LOG_PATH "/data/user/0/com.aegisps4.app/files/aegis_storage/logs/last_native_crash.txt"
#define AEGIS_RING_LEN 24

static volatile int g_recentRequests[AEGIS_RING_LEN];
static volatile int g_recentSizes[AEGIS_RING_LEN];
static volatile uint32_t g_recentCursor = 0;
static volatile int g_crashHandlerInstalled = 0;

static struct sigaction g_prevSigsegv;
static struct sigaction g_prevSigabrt;
static struct sigaction g_prevSigbus;
static struct sigaction g_prevSigill;

static void writeStr(int fd, const char* s) {
    if (!s) return;
    size_t len = strlen(s);
    if (len > 0) {
        (void)write(fd, s, len);
    }
}

static void aegisNativeCrashHandler(int sig, siginfo_t* info, void* uctx) {
    int fd = open(AEGIS_CRASH_LOG_PATH, O_CREAT | O_WRONLY | O_TRUNC, 0644);
    if (fd >= 0) {
        char buf[512];
        int n = snprintf(
            buf, sizeof(buf),
            "=== AEGISPS4 NATIVE CRASH BLACKBOX ===\n"
            "Signal: %d | si_code: %d | fault_addr: %p\n",
            sig, info ? info->si_code : 0, info ? info->si_addr : NULL);
        if (n > 0) (void)write(fd, buf, (size_t)n);

#if defined(__aarch64__)
        if (uctx) {
            ucontext_t* uc = (ucontext_t*)uctx;
            void* pc = (void*)(uintptr_t)uc->uc_mcontext.pc;
            void* lr = (void*)(uintptr_t)uc->uc_mcontext.regs[30];
            Dl_info pcInfo = {0};
            Dl_info lrInfo = {0};
            (void)dladdr(pc, &pcInfo);
            (void)dladdr(lr, &lrInfo);
            n = snprintf(
                buf, sizeof(buf),
                "PC: %p (%s + 0x%lx | sym=%s)\n"
                "LR: %p (%s + 0x%lx | sym=%s)\n",
                pc,
                pcInfo.dli_fname ? pcInfo.dli_fname : "?",
                pcInfo.dli_fbase ? (unsigned long)((uintptr_t)pc - (uintptr_t)pcInfo.dli_fbase) : 0UL,
                pcInfo.dli_sname ? pcInfo.dli_sname : "?",
                lr,
                lrInfo.dli_fname ? lrInfo.dli_fname : "?",
                lrInfo.dli_fbase ? (unsigned long)((uintptr_t)lr - (uintptr_t)lrInfo.dli_fbase) : 0UL,
                lrInfo.dli_sname ? lrInfo.dli_sname : "?");
            if (n > 0) (void)write(fd, buf, (size_t)n);
        }
#endif

        writeStr(fd, "--- Last 24 Vortek Vulkan Requests (oldest -> newest) ---\n");
        uint32_t cur = g_recentCursor;
        uint32_t start = cur > AEGIS_RING_LEN ? (cur - AEGIS_RING_LEN) : 0;
        for (uint32_t i = start; i < cur; i++) {
            uint32_t slot = i % AEGIS_RING_LEN;
            int code = g_recentRequests[slot];
            int sz = g_recentSizes[slot];
            HandleRequestFunc fn = getHandleRequestFunc((short)code);
            Dl_info fnInfo = {0};
            if (fn) (void)dladdr((void*)fn, &fnInfo);
            n = snprintf(buf, sizeof(buf), "  #%u code=%d (%s) size=%d\n",
                         i, code, fnInfo.dli_sname ? fnInfo.dli_sname : "?", sz);
            if (n > 0) (void)write(fd, buf, (size_t)n);
        }
        close(fd);
    }

    struct sigaction* prev = NULL;
    if (sig == SIGSEGV) prev = &g_prevSigsegv;
    else if (sig == SIGABRT) prev = &g_prevSigabrt;
    else if (sig == SIGBUS) prev = &g_prevSigbus;
    else if (sig == SIGILL) prev = &g_prevSigill;

    if (prev && (prev->sa_flags & SA_SIGINFO) && prev->sa_sigaction) {
        prev->sa_sigaction(sig, info, uctx);
    } else if (prev && prev->sa_handler != SIG_DFL && prev->sa_handler != SIG_IGN && prev->sa_handler != NULL) {
        prev->sa_handler(sig);
    } else {
        signal(sig, SIG_DFL);
        raise(sig);
    }
}

static void installCrashHandlerOnce(void) {
    if (__sync_lock_test_and_set(&g_crashHandlerInstalled, 1)) return;
    struct sigaction sa;
    memset(&sa, 0, sizeof(sa));
    sa.sa_sigaction = aegisNativeCrashHandler;
    sa.sa_flags = SA_SIGINFO | SA_RESETHAND;
    sigaction(SIGSEGV, &sa, &g_prevSigsegv);
    sigaction(SIGABRT, &sa, &g_prevSigabrt);
    sigaction(SIGBUS, &sa, &g_prevSigbus);
    sigaction(SIGILL, &sa, &g_prevSigill);
}

static void loadJMethods(JMethods* jmethods) {
    JNIEnv* env;
    (*jmethods->jvm)->AttachCurrentThread(jmethods->jvm, &env, NULL);
    jmethods->env = env;

    jclass cls = (*env)->GetObjectClass(env, jmethods->obj);
    jmethods->getWindowWidth = (*env)->GetMethodID(env, cls, "getWindowWidth", "(I)I");
    jmethods->getWindowHeight = (*env)->GetMethodID(env, cls, "getWindowHeight", "(I)I");
    jmethods->getWindowHardwareBuffer = (*env)->GetMethodID(env, cls, "getWindowHardwareBuffer", "(IZ)J");
    jmethods->updateWindowContent = (*env)->GetMethodID(env, cls, "updateWindowContent", "(I)V");
}

static ExtraDataRequest* waitForExtraDataRequest(VkContext* context, uint16_t requestId) {
    ExtraDataRequest* result = NULL;
    uint32_t busyWaitIter = 0;

    while (context->status >= 0) {
        result = NULL;
        pthread_mutex_lock(&context->extraDataRequestsMutex);
        for (int i = 0; i < context->extraDataRequests.size; i++) {
            ExtraDataRequest* extraDataRequest = context->extraDataRequests.elements[i];
            if (extraDataRequest->requestId == requestId) {
                result = extraDataRequest;
                ArrayList_removeAt(&context->extraDataRequests, i);
                break;
            }
        }
        pthread_mutex_unlock(&context->extraDataRequestsMutex);

        if (result) break;
        busyWait(&busyWaitIter);
    }

    return context->status >= 0 ? result : NULL;
}

static void* requestHandlerThread(void* param) {
    VkContext* context = param;
    loadJMethods(&context->jmethods);
    ExtraDataRequest* extraDataRequest = NULL;

    while (context->status >= 0) {
        int requestCode = vt_recv(context->serverRing, &context->inputBuffer, &context->inputBufferSize, &context->memoryPool);
        if (requestCode < 0) break;

        if (requestCode > INT16_MAX) {
            uint16_t requestId = requestCode & 0xffff;
            requestCode = requestCode >> 16;
            extraDataRequest = waitForExtraDataRequest(context, requestId);
            if (!extraDataRequest) break;
            context->inputBufferSize = extraDataRequest->size;
            context->inputBuffer = extraDataRequest->data;
        }

        uint32_t idx = __sync_fetch_and_add(&g_recentCursor, 1);
        g_recentRequests[idx % AEGIS_RING_LEN] = requestCode;
        g_recentSizes[idx % AEGIS_RING_LEN] = context->inputBufferSize;

#if DEBUG_MODE
        println("handleRequest name=%s size=%d", requestCodeToString(requestCode), context->inputBufferSize);
#endif

        HandleRequestFunc handleRequestFunc = getHandleRequestFunc(requestCode);
        extern void vt_handle_vkFlushMappedMemoryRanges(VkContext* context);
        extern void vt_handle_vkInvalidateMappedMemoryRanges(VkContext* context);
        if (handleRequestFunc == vt_handle_vkFlushMappedMemoryRanges ||
            handleRequestFunc == vt_handle_vkInvalidateMappedMemoryRanges) {
            // Vortek maps ResourceMemory FDs on the client side, never via server-side vkMapMemory().
            // Calling driver vkFlush/InvalidateMappedMemoryRanges on unmapped server VkDeviceMemory
            // dereferences bo->map == NULL (SIGSEGV 0x0) on Mesa Turnip.
            vt_send(context->clientRing, VK_SUCCESS, NULL, 0);
        } else if (handleRequestFunc) {
            handleRequestFunc(context);
        }

        vt_free(&context->memoryPool);

        if (extraDataRequest) {
            MEMFREE(extraDataRequest->data);
            MEMFREE(extraDataRequest);
        }

        context->inputBuffer = NULL;
        context->inputBufferSize = 0;
    }

    (*context->jmethods.jvm)->DetachCurrentThread(context->jmethods.jvm);
    vt_free(&context->memoryPool);
    return NULL;
}

static bool setupRingBuffers(VkContext* context) {
    int shmFds[2];
    shmFds[0] = ashmemCreateRegion("vt-server-ring", RingBuffer_getSHMemSize(SERVER_RING_BUFFER_SIZE));
    shmFds[1] = ashmemCreateRegion("vt-client-ring", RingBuffer_getSHMemSize(CLIENT_RING_BUFFER_SIZE));

    context->serverRing = RingBuffer_create(shmFds[0], SERVER_RING_BUFFER_SIZE);
    if (!context->serverRing) return false;

    context->clientRing = RingBuffer_create(shmFds[1], CLIENT_RING_BUFFER_SIZE);
    if (!context->clientRing) return false;

    int result = send_fds(context->clientFd, shmFds, 2, NULL, 0);
    close(shmFds[0]);
    close(shmFds[1]);

    if (result < 0) return false;

    pthread_create(&context->requestHandlerThread, NULL, requestHandlerThread, context);
    return true;
}

VkContext* createVkContext(JNIEnv* env, jobject obj, int clientFd, jobject options) {
    installCrashHandlerOnce();
    jobjectArray exposedDeviceExtensions = getJFieldByName(env, options, "exposedDeviceExtensions", JSIGNATURE_ARRAY_STRING).l;

    VkContext* context = calloc(1, sizeof(VkContext));
    context->clientFd = clientFd;
    context->vkMaxVersion = getJFieldByName(env, options, "vkMaxVersion", "I").i;
    context->maxDeviceMemory = getJFieldByName(env, options, "maxDeviceMemory", "S").s;
    context->imageCacheSize = getJFieldByName(env, options, "imageCacheSize", "S").s;
    context->resourceMemoryType = getJFieldByName(env, options, "resourceMemoryType", "B").b;
    context->exposedDeviceExtensions = jstringArrayToCharArray(env, exposedDeviceExtensions);

    pthread_mutex_init(&context->extraDataRequestsMutex, NULL);

    context->memoryPool.data = calloc(MEMORY_POOL_MAX_SIZE, 1);
    context->threadPool = ThreadPool_init(THREAD_POOL_NUM_THREADS);

    (*env)->GetJavaVM(env, &context->jmethods.jvm);
    context->jmethods.obj = (*env)->NewGlobalRef(env, obj);

    if (!setupRingBuffers(context)) {
        destroyVkContext(env, context);
        return NULL;
    }

    return context;
}

void destroyVkContext(JNIEnv* env, VkContext* context) {
    context->status = VK_ERROR_DEVICE_LOST;

    if (context->requestHandlerThread) {
        RingBuffer_setStatus(context->serverRing, RING_STATUS_EXIT);
        RingBuffer_setStatus(context->clientRing, RING_STATUS_EXIT);
        pthread_join(context->requestHandlerThread, NULL);

        ThreadPool_destroy(context->threadPool);
        context->threadPool = NULL;

        context->requestHandlerThread = 0;
        RingBuffer_free(context->serverRing);
        RingBuffer_free(context->clientRing);
    }

    if (context->jmethods.obj) {
        (*env)->DeleteGlobalRef(env, context->jmethods.obj);
        context->jmethods.obj = NULL;
    }

    context->graphicsQueueIndex = 0;

    if (context->textureDecoder) {
        TextureDecoder_destroy(context->textureDecoder);
        context->textureDecoder = NULL;
    }

    ArrayList_free(context->exposedDeviceExtensions, true);
    context->exposedDeviceExtensions = NULL;

    ArrayList_free(context->disabledDeviceExtensions, true);
    context->disabledDeviceExtensions = NULL;

    ArrayList_free(&context->extraDataRequests, true);
    pthread_mutex_destroy(&context->extraDataRequestsMutex);

    MEMFREE(context->memoryPool.data);
    MEMFREE(context->engineName);
    free(context);
}

bool handleExtraDataRequest(VkContext* context, uint16_t requestId, int requestLength) {
    void* data = NULL;
    if (requestLength > 0) {
        data = calloc(requestLength, 1);
        int bytesRead = sock_read(context->clientFd, data, requestLength);
        if (bytesRead != requestLength) return false;
    }

    ExtraDataRequest* extraDataRequest = calloc(1, sizeof(ExtraDataRequest));
    extraDataRequest->requestId = requestId;
    extraDataRequest->size = requestLength;
    extraDataRequest->data = data;

    pthread_mutex_lock(&context->extraDataRequestsMutex);
    ArrayList_add(&context->extraDataRequests, extraDataRequest);
    pthread_mutex_unlock(&context->extraDataRequestsMutex);
    return true;
}
