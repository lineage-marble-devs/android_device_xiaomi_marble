/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

/*
 * Controls the Dolby modules of the DSP. The library has two effects, which do not touch the audio
 * themselves:
 *
 * - The control effect takes the settings of an output as a parameter. DolbyService creates it to
 *   send them, and releases it afterwards.
 * - The volume effect belongs to audio_effects.xml, so that each session that plays media has
 *   one. It tells the module the volume of the session.
 */

#define LOG_TAG "DolbyEffect"

#include <hardware/audio_effect.h>
#include <log/log.h>

#include <algorithm>
#include <cerrno>
#include <cstring>
#include <memory>
#include <vector>

#include "DolbyModule.h"
#include "VolumeFollower.h"

using namespace dolby;

namespace {

// Keep in sync with DolbyService
constexpr int32_t kOutputSpeaker = 0;
constexpr int32_t kOutputHeadphones = 1;

constexpr effect_descriptor_t kControlDescriptor = {
        .type = EFFECT_UUID_INITIALIZER,
        .uuid = {0x0c3033a8, 0x5f98, 0x4251, 0x8aa6, {0x24, 0x65, 0xbd, 0x0c, 0xea, 0xb2}},
        .apiVersion = EFFECT_CONTROL_API_VERSION,
        .flags = EFFECT_FLAG_TYPE_INSERT | EFFECT_FLAG_OFFLOAD_SUPPORTED | EFFECT_FLAG_NO_PROCESS,
        .cpuLoad = 0,
        .memoryUsage = 1,
        .name = "Dolby control",
        .implementor = "zclkkk",
};

constexpr effect_descriptor_t kVolumeDescriptor = {
        .type = EFFECT_UUID_INITIALIZER,
        .uuid = {0x52465819, 0x95df, 0x4ca3, 0x83e7, {0x86, 0xec, 0x28, 0x2e, 0xe7, 0xe5}},
        .apiVersion = EFFECT_CONTROL_API_VERSION,
        .flags = EFFECT_FLAG_TYPE_INSERT | EFFECT_FLAG_VOLUME_IND | EFFECT_FLAG_DEVICE_IND |
                 EFFECT_FLAG_OFFLOAD_SUPPORTED | EFFECT_FLAG_NO_PROCESS,
        .cpuLoad = 0,
        .memoryUsage = 1,
        .name = "Dolby volume",
        .implementor = "zclkkk",
};

constexpr const effect_descriptor_t* kDescriptors[] = {&kControlDescriptor, &kVolumeDescriptor};

struct Context {
    const effect_interface_s* interface;  // must be first, see effect_handle_t
    const effect_descriptor_t* descriptor;
    effect_config_t config = {};
    VolumeFollower::Stream stream = {};

    bool isVolume() const { return descriptor == &kVolumeDescriptor; }
};

const effect_descriptor_t* findDescriptor(const effect_uuid_t* uuid) {
    for (const auto* descriptor : kDescriptors) {
        if (memcmp(uuid, &descriptor->uuid, sizeof(*uuid)) == 0) return descriptor;
    }
    return nullptr;
}

int applySettings(int32_t output, const std::vector<int32_t>& settings) {
    const auto params =
            parseSettings(settings.data(), settings.size(), output == kOutputHeadphones);
    if (!params || (output != kOutputSpeaker && output != kOutputHeadphones)) {
        ALOGE("Invalid settings for output %d", output);
        return -EINVAL;
    }
    int status = 0;
    for (Endpoint endpoint : kEndpoints) {
        if ((endpoint == Endpoint::SPEAKER) != (output == kOutputSpeaker)) continue;
        const int stored = storeParams(endpoint, *params);
        const int sent = sendParams(endpoint, *params);
        ALOGI("Endpoint %d: %zu parameters, stored: %d, sent: %d", static_cast<int>(endpoint),
              params->size(), stored, sent);
        if (stored != 0) status = stored;
    }
    return status;
}

/** Handles effect_param_t with the output as the parameter and the settings as the value. */
int setParam(const void* data, uint32_t size) {
    effect_param_t header;
    if (data == nullptr || size < sizeof(header)) return -EINVAL;
    memcpy(&header, data, sizeof(header));
    size -= sizeof(header);
    int32_t output;
    if (header.psize != sizeof(output) || size < header.psize ||
        header.vsize > size - header.psize || header.vsize % sizeof(int32_t) != 0) {
        return -EINVAL;
    }
    const auto* bytes = static_cast<const uint8_t*>(data) + sizeof(header);
    memcpy(&output, bytes, sizeof(output));
    std::vector<int32_t> settings(header.vsize / sizeof(int32_t));
    if (!settings.empty()) memcpy(settings.data(), bytes + sizeof(output), header.vsize);
    return applySettings(output, settings);
}

int32_t process(effect_handle_t, audio_buffer_t*, audio_buffer_t*) {
    // EFFECT_FLAG_NO_PROCESS
    return -ENODATA;
}

int32_t command(effect_handle_t self, uint32_t code, uint32_t size, void* data, uint32_t* replySize,
                void* reply) {
    auto* context = reinterpret_cast<Context*>(self);
    if (context == nullptr) return -EINVAL;

    const auto setReply = [&](int32_t value) {
        if (reply == nullptr || replySize == nullptr || *replySize != sizeof(value)) {
            return -EINVAL;
        }
        memcpy(reply, &value, sizeof(value));
        return 0;
    };
    const auto setActive = [&](bool active) {
        context->stream.active = active;
        if (context->isVolume()) VolumeFollower::getInstance().update(context, context->stream);
        return setReply(0);
    };

    switch (code) {
        case EFFECT_CMD_INIT:
        case EFFECT_CMD_OFFLOAD:
            return setReply(0);
        case EFFECT_CMD_SET_CONFIG:
            if (data == nullptr || size != sizeof(context->config)) return -EINVAL;
            memcpy(&context->config, data, sizeof(context->config));
            return setReply(0);
        case EFFECT_CMD_GET_CONFIG:
            if (reply == nullptr || replySize == nullptr || *replySize != sizeof(context->config)) {
                return -EINVAL;
            }
            memcpy(reply, &context->config, sizeof(context->config));
            return 0;
        case EFFECT_CMD_RESET:
        case EFFECT_CMD_SET_AUDIO_MODE:
            return 0;
        case EFFECT_CMD_ENABLE:
            return setActive(true);
        case EFFECT_CMD_DISABLE:
            return setActive(false);
        case EFFECT_CMD_SET_PARAM:
            return setReply(context->isVolume() ? -EINVAL : setParam(data, size));
        case EFFECT_CMD_SET_DEVICE: {
            uint32_t devices;
            if (data == nullptr || size < sizeof(devices)) return -EINVAL;
            memcpy(&devices, data, sizeof(devices));
            context->stream.devices = static_cast<audio_devices_t>(devices);
            if (context->isVolume()) {
                VolumeFollower::getInstance().update(context, context->stream);
            }
            return 0;
        }
        case EFFECT_CMD_SET_VOLUME: {
            uint32_t volumes[2];  // left and right, in 1/2^24
            if (data == nullptr || size != sizeof(volumes)) return -EINVAL;
            memcpy(volumes, data, sizeof(volumes));
            context->stream.volume =
                    static_cast<float>(std::max(volumes[0], volumes[1])) / (1 << 24);
            if (context->isVolume()) {
                VolumeFollower::getInstance().update(context, context->stream);
            }
            return 0;
        }
        default:
            return -EINVAL;
    }
}

int32_t getDescriptor(effect_handle_t self, effect_descriptor_t* descriptor) {
    if (self == nullptr || descriptor == nullptr) return -EINVAL;
    *descriptor = *reinterpret_cast<Context*>(self)->descriptor;
    return 0;
}

constexpr effect_interface_s kInterface = {process, command, getDescriptor, nullptr};

int32_t createEffect(const effect_uuid_t* uuid, int32_t /* sessionId */, int32_t /* ioId */,
                     effect_handle_t* handle) {
    if (uuid == nullptr || handle == nullptr) return -EINVAL;
    const auto* descriptor = findDescriptor(uuid);
    if (descriptor == nullptr) return -EINVAL;
    *handle = reinterpret_cast<effect_handle_t>(
            new Context{.interface = &kInterface, .descriptor = descriptor});
    return 0;
}

int32_t releaseEffect(effect_handle_t handle) {
    std::unique_ptr<Context> context(reinterpret_cast<Context*>(handle));
    if (context == nullptr) return -EINVAL;
    if (context->isVolume()) VolumeFollower::getInstance().remove(context.get());
    return 0;
}

int32_t getLibraryDescriptor(const effect_uuid_t* uuid, effect_descriptor_t* descriptor) {
    if (uuid == nullptr || descriptor == nullptr) return -EINVAL;
    const auto* found = findDescriptor(uuid);
    if (found == nullptr) return -EINVAL;
    *descriptor = *found;
    return 0;
}

}  // namespace

extern "C" __attribute__((
        visibility("default"))) audio_effect_library_t AUDIO_EFFECT_LIBRARY_INFO_SYM = {
        .tag = AUDIO_EFFECT_LIBRARY_TAG,
        .version = EFFECT_LIBRARY_API_VERSION,
        .name = "Dolby control library",
        .implementor = "zclkkk",
        .create_effect = createEffect,
        .release_effect = releaseEffect,
        .get_descriptor = getLibraryDescriptor,
        .create_effect_3_1 = nullptr,
};
