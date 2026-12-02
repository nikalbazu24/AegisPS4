// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project / Vortek Contributors
// SPDX-License-Identifier: GPL-2.0-or-later
//
// AegisPS4-patched Vortek ResourceMemory allocator:
// 1. Preserves VkMemoryAllocateFlagsInfo (VK_MEMORY_ALLOCATE_DEVICE_ADDRESS_BIT) across
//    OPAQUE_FD, DMA_BUF, and AHardwareBuffer external-memory chains (critical for shadPS4 BDA buffers).
// 2. Adds VK_BUFFER_USAGE_SHADER_DEVICE_ADDRESS_BIT to the OPAQUE_FD helper buffer when BDA is requested.
// 3. Falls back cleanly from OPAQUE_FD -> DMA_BUF -> AHardwareBuffer on Turnip/Adreno instead of
//    immediately returning VK_ERROR_OUT_OF_DEVICE_MEMORY, and logs exact VkResult diagnostics.

#include "resource_memory.h"
#include "sysvshared_memory.h"
#include "vulkan_helper.h"
#include "dma_utils.h"

extern int AHardwareBuffer_getFd(AHardwareBuffer* hardwareBuffer);
extern DeviceMemoryInfo deviceMemoryInfo;

static ResourceMemory* internalAllocate() {
    ResourceMemory* resourceMemory = calloc(1, sizeof(ResourceMemory));
    resourceMemory->buffer = VK_NULL_HANDLE;
    resourceMemory->memory = VK_NULL_HANDLE;
    resourceMemory->fd = -1;
    return resourceMemory;
}

static AHardwareBuffer* allocateHardwareBuffer(int size) {
    AHardwareBuffer_Desc buffDesc = {0};
    buffDesc.width = size;
    buffDesc.height = 1;
    buffDesc.layers = 1;
    buffDesc.usage = AHARDWAREBUFFER_USAGE_CPU_WRITE_OFTEN | AHARDWAREBUFFER_USAGE_CPU_READ_OFTEN;
    buffDesc.format = AHARDWAREBUFFER_FORMAT_BLOB;

    AHardwareBuffer* hardwareBuffer = NULL;
    AHardwareBuffer_allocate(&buffDesc, &hardwareBuffer);

    return hardwareBuffer;
}

static bool extractAllocateFlagsInfo(const void* pNext, VkMemoryAllocateFlagsInfo* outFlags) {
    const VkBaseInStructure* curr = (const VkBaseInStructure*)pNext;
    while (curr != NULL) {
        if (curr->sType == VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_FLAGS_INFO) {
            *outFlags = *(const VkMemoryAllocateFlagsInfo*)curr;
            outFlags->pNext = NULL;
            return true;
        }
        curr = curr->pNext;
    }
    return false;
}

ResourceMemory* ResourceMemory_allocate(VkContext* context, VkDevice device, VkMemoryAllocateInfo* memoryInfo) {
    uint64_t maxAllocationSize = (VkDeviceSize)context->maxDeviceMemory << 20;
    if (maxAllocationSize == 0) maxAllocationSize = deviceMemoryInfo.maxAllocationSize;
    if ((context->totalAllocationSize + memoryInfo->allocationSize) >= maxAllocationSize) {
        println("vortek: ResourceMemory_allocate cap reached: total=%llu + req=%llu >= max=%llu",
                (unsigned long long)context->totalAllocationSize,
                (unsigned long long)memoryInfo->allocationSize,
                (unsigned long long)maxAllocationSize);
        return NULL;
    }

    VkMemoryAllocateFlagsInfo allocFlagsInfo = {0};
    const bool hasAllocFlags = extractAllocateFlagsInfo(memoryInfo->pNext, &allocFlagsInfo);
    const bool wantsDeviceAddress =
        hasAllocFlags && ((allocFlagsInfo.flags & VK_MEMORY_ALLOCATE_DEVICE_ADDRESS_BIT) != 0);

    VkResult result = VK_ERROR_OUT_OF_DEVICE_MEMORY;
    ResourceMemory* resourceMemory = internalAllocate();
    if (isHostVisibleMemory(memoryInfo->memoryTypeIndex)) {
        bool hasExternalMemoryFd = context->hasExternalMemoryFd;
        bool hasExternalMemoryDMABuf = context->hasExternalMemoryDMABuf;

        switch (context->resourceMemoryType) {
            case RESOURCE_MEMORY_TYPE_OPAQUE_FD:
                hasExternalMemoryFd = true;
                hasExternalMemoryDMABuf = false;
                break;
            case RESOURCE_MEMORY_TYPE_DMA_BUF:
                hasExternalMemoryFd = false;
                hasExternalMemoryDMABuf = true;
                break;
            case RESOURCE_MEMORY_TYPE_AHARDWAREBUFFER:
                hasExternalMemoryFd = false;
                hasExternalMemoryDMABuf = false;
                break;
        }

        bool allocated = false;
        const VkDeviceSize origSize = memoryInfo->allocationSize;
        const uint32_t origMemType = memoryInfo->memoryTypeIndex;

        if (hasExternalMemoryFd) {
            VkExternalMemoryBufferCreateInfo externalMemoryBufferInfo = {0};
            externalMemoryBufferInfo.sType = VK_STRUCTURE_TYPE_EXTERNAL_MEMORY_BUFFER_CREATE_INFO;
            externalMemoryBufferInfo.handleTypes = VK_EXTERNAL_MEMORY_HANDLE_TYPE_OPAQUE_FD_BIT;

            VkBufferCreateInfo bufferInfo = {0};
            bufferInfo.sType = VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO;
            bufferInfo.pNext = &externalMemoryBufferInfo;
            bufferInfo.size = origSize;
            bufferInfo.usage = VK_BUFFER_USAGE_TRANSFER_SRC_BIT |
                               VK_BUFFER_USAGE_TRANSFER_DST_BIT |
                               VK_BUFFER_USAGE_UNIFORM_TEXEL_BUFFER_BIT |
                               VK_BUFFER_USAGE_STORAGE_TEXEL_BUFFER_BIT |
                               VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT |
                               VK_BUFFER_USAGE_STORAGE_BUFFER_BIT |
                               VK_BUFFER_USAGE_INDEX_BUFFER_BIT |
                               VK_BUFFER_USAGE_VERTEX_BUFFER_BIT |
                               VK_BUFFER_USAGE_INDIRECT_BUFFER_BIT;
            if (wantsDeviceAddress) {
                bufferInfo.usage |= VK_BUFFER_USAGE_SHADER_DEVICE_ADDRESS_BIT;
            }
            bufferInfo.sharingMode = VK_SHARING_MODE_EXCLUSIVE;

            result = vulkanWrapper.vkCreateBuffer(device, &bufferInfo, NULL, &resourceMemory->buffer);
            if (result == VK_SUCCESS) {
                VkMemoryRequirements memReqs = {0};
                vulkanWrapper.vkGetBufferMemoryRequirements(device, resourceMemory->buffer, &memReqs);

                if ((memReqs.memoryTypeBits & (1u << memoryInfo->memoryTypeIndex)) == 0) {
                    int fallbackType = getMemoryTypeIndex(
                        memReqs.memoryTypeBits,
                        VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
                    if (fallbackType >= 0) {
                        memoryInfo->memoryTypeIndex = (uint32_t)fallbackType;
                    }
                }

                VkExportMemoryAllocateInfo exportMemoryInfo = {0};
                exportMemoryInfo.sType = VK_STRUCTURE_TYPE_EXPORT_MEMORY_ALLOCATE_INFO;
                exportMemoryInfo.pNext = hasAllocFlags ? &allocFlagsInfo : NULL;
                exportMemoryInfo.handleTypes = VK_EXTERNAL_MEMORY_HANDLE_TYPE_OPAQUE_FD_BIT;

                VkMemoryDedicatedAllocateInfo memoryDedicatedInfo = {0};
                memoryDedicatedInfo.sType = VK_STRUCTURE_TYPE_MEMORY_DEDICATED_ALLOCATE_INFO;
                memoryDedicatedInfo.pNext = &exportMemoryInfo;
                memoryDedicatedInfo.image = VK_NULL_HANDLE;
                memoryDedicatedInfo.buffer = resourceMemory->buffer;

                memoryInfo->pNext = &memoryDedicatedInfo;
                memoryInfo->allocationSize = memReqs.size;
                result = vulkanWrapper.vkAllocateMemory(device, memoryInfo, NULL, &resourceMemory->memory);
                if (result == VK_SUCCESS) {
                    VkMemoryGetFdInfoKHR getFdInfo = {0};
                    getFdInfo.sType = VK_STRUCTURE_TYPE_MEMORY_GET_FD_INFO_KHR;
                    getFdInfo.memory = resourceMemory->memory;
                    getFdInfo.handleType = VK_EXTERNAL_MEMORY_HANDLE_TYPE_OPAQUE_FD_BIT;

                    int fd = -1;
                    result = vulkanWrapper.vkGetMemoryFd(device, &getFdInfo, &fd);
                    if (result == VK_SUCCESS && fd > 0) {
                        resourceMemory->fd = fd;
                        allocated = true;
                    } else {
                        println("vortek: OPAQUE_FD vkGetMemoryFd failed: res=%d fd=%d size=%llu (falling back)",
                                (int)result, fd, (unsigned long long)origSize);
                        vulkanWrapper.vkFreeMemory(device, resourceMemory->memory, NULL);
                        resourceMemory->memory = VK_NULL_HANDLE;
                    }
                } else {
                    println("vortek: OPAQUE_FD vkAllocateMemory failed: res=%d size=%llu memType=%u bda=%d (falling back)",
                            (int)result, (unsigned long long)memReqs.size, memoryInfo->memoryTypeIndex,
                            wantsDeviceAddress ? 1 : 0);
                }

                if (!allocated && resourceMemory->buffer != VK_NULL_HANDLE) {
                    vulkanWrapper.vkDestroyBuffer(device, resourceMemory->buffer, NULL);
                    resourceMemory->buffer = VK_NULL_HANDLE;
                }
            } else {
                println("vortek: OPAQUE_FD vkCreateBuffer failed: res=%d size=%llu (falling back)",
                        (int)result, (unsigned long long)origSize);
            }

            if (!allocated) {
                memoryInfo->allocationSize = origSize;
                memoryInfo->memoryTypeIndex = origMemType;
            }
        }

        if (!allocated) {
            if ((getMemoryPropertyFlags(memoryInfo->memoryTypeIndex) & VK_MEMORY_PROPERTY_HOST_CACHED_BIT)) {
                int coherentIdx = getMemoryTypeIndex(
                    0x7FFFFFFF,
                    VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
                if (coherentIdx >= 0) {
                    memoryInfo->memoryTypeIndex = (uint32_t)coherentIdx;
                }
            }

            bool useExternalMemoryAHB = !hasExternalMemoryDMABuf;
            if (hasExternalMemoryDMABuf) {
                int fd = dmabuf_alloc(memoryInfo->allocationSize);
                if (fd > 0) {
                    int dupFd = dup(fd);
                    VkImportMemoryFdInfoKHR memoryImportInfo = {0};
                    memoryImportInfo.sType = VK_STRUCTURE_TYPE_IMPORT_MEMORY_FD_INFO_KHR;
                    memoryImportInfo.pNext = hasAllocFlags ? &allocFlagsInfo : NULL;
                    memoryImportInfo.fd = dupFd;
                    memoryImportInfo.handleType = VK_EXTERNAL_MEMORY_HANDLE_TYPE_DMA_BUF_BIT_EXT;

                    memoryInfo->pNext = &memoryImportInfo;
                    result = vulkanWrapper.vkAllocateMemory(device, memoryInfo, NULL, &resourceMemory->memory);
                    if (result == VK_SUCCESS) {
                        resourceMemory->fd = fd;
                        allocated = true;
                    } else {
                        println("vortek: DMA_BUF vkAllocateMemory failed: res=%d size=%llu (falling back to AHB)",
                                (int)result, (unsigned long long)memoryInfo->allocationSize);
                        CLOSEFD(fd);
                        CLOSEFD(dupFd);
                        useExternalMemoryAHB = true;
                    }
                } else {
                    useExternalMemoryAHB = true;
                }
            }

            if (!allocated && useExternalMemoryAHB) {
                AHardwareBuffer* hardwareBuffer = allocateHardwareBuffer((int)memoryInfo->allocationSize);
                if (!hardwareBuffer) {
                    println("vortek: AHardwareBuffer_allocate failed for size=%llu",
                            (unsigned long long)memoryInfo->allocationSize);
                    goto error;
                }
                resourceMemory->hardwareBuffer = hardwareBuffer;

                int fd = AHardwareBuffer_getFd(hardwareBuffer);
                if (fd <= 0) {
                    println("vortek: AHardwareBuffer_getFd failed for size=%llu",
                            (unsigned long long)memoryInfo->allocationSize);
                    goto error;
                }

                VkImportAndroidHardwareBufferInfoANDROID memoryImportInfo = {0};
                memoryImportInfo.sType = VK_STRUCTURE_TYPE_IMPORT_ANDROID_HARDWARE_BUFFER_INFO_ANDROID;
                memoryImportInfo.pNext = hasAllocFlags ? &allocFlagsInfo : NULL;
                memoryImportInfo.buffer = hardwareBuffer;

                memoryInfo->pNext = &memoryImportInfo;
                result = vulkanWrapper.vkAllocateMemory(device, memoryInfo, NULL, &resourceMemory->memory);
                if (result != VK_SUCCESS) {
                    println("vortek: AHB vkAllocateMemory failed: res=%d size=%llu",
                            (int)result, (unsigned long long)memoryInfo->allocationSize);
                    goto error;
                }
                resourceMemory->fd = fd;
                allocated = true;
            }
        }

        if (!allocated) goto error;
    } else {
        result = vulkanWrapper.vkAllocateMemory(device, memoryInfo, NULL, &resourceMemory->memory);
        if (result != VK_SUCCESS) {
            println("vortek: device-local vkAllocateMemory failed: res=%d size=%llu memType=%u",
                    (int)result, (unsigned long long)memoryInfo->allocationSize, memoryInfo->memoryTypeIndex);
            goto error;
        }
    }

    if (result == VK_SUCCESS) context->totalAllocationSize += memoryInfo->allocationSize;
    resourceMemory->allocationSize = memoryInfo->allocationSize;
    return resourceMemory;

error:
    ResourceMemory_free(context, device, resourceMemory);
    return NULL;
}

void ResourceMemory_free(VkContext* context, VkDevice device, ResourceMemory* resourceMemory) {
    if (!resourceMemory) return;

    if (resourceMemory->buffer) {
        vulkanWrapper.vkDestroyBuffer(device, resourceMemory->buffer, NULL);
        resourceMemory->buffer = VK_NULL_HANDLE;
    }

    CLOSEFD(resourceMemory->fd);
    if (resourceMemory->memory) {
        vulkanWrapper.vkFreeMemory(device, resourceMemory->memory, NULL);
        resourceMemory->memory = VK_NULL_HANDLE;

        uint64_t totalAllocationSize = context->totalAllocationSize;
        totalAllocationSize = totalAllocationSize > resourceMemory->allocationSize ? (totalAllocationSize - resourceMemory->allocationSize) : 0;
        context->totalAllocationSize = totalAllocationSize;
    }

    if (resourceMemory->hardwareBuffer) {
        AHardwareBuffer_release(resourceMemory->hardwareBuffer);
        resourceMemory->hardwareBuffer = NULL;
    }

    resourceMemory->allocationSize = 0;
    MEMFREE(resourceMemory);
}
