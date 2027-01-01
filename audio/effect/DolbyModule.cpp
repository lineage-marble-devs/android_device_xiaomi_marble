/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#include "DolbyModule.h"

#include <PalApi.h>
#include <agm/agm_api.h>

#include <cerrno>
#include <cstring>

namespace dolby {

namespace {

constexpr uint32_t kModuleTag = 0xC00000DB;

// Header of each parameter, known to PAL as legacyGefParamHeader
struct ParamHeader {
    uint32_t moduleId;  // not used
    uint32_t paramId;
    uint16_t size;
    uint16_t reserved;
};
static_assert(sizeof(ParamHeader) == 12);

struct EndpointInfo {
    std::vector<pal_device_id_t> palDevices;
    std::vector<audio_devices_t> devices;
};

const EndpointInfo& infoOf(Endpoint endpoint) {
    static const EndpointInfo speaker = {
            {PAL_DEVICE_OUT_SPEAKER},
            {AUDIO_DEVICE_OUT_SPEAKER, AUDIO_DEVICE_OUT_SPEAKER_SAFE},
    };
    static const EndpointInfo wired = {
            {PAL_DEVICE_OUT_WIRED_HEADSET, PAL_DEVICE_OUT_WIRED_HEADPHONE},
            {AUDIO_DEVICE_OUT_WIRED_HEADSET, AUDIO_DEVICE_OUT_WIRED_HEADPHONE},
    };
    static const EndpointInfo usb = {
            {PAL_DEVICE_OUT_USB_HEADSET, PAL_DEVICE_OUT_USB_DEVICE},
            {AUDIO_DEVICE_OUT_USB_HEADSET, AUDIO_DEVICE_OUT_USB_DEVICE},
    };
    static const EndpointInfo a2dp = {
            {PAL_DEVICE_OUT_BLUETOOTH_A2DP},
            {AUDIO_DEVICE_OUT_BLUETOOTH_A2DP, AUDIO_DEVICE_OUT_BLUETOOTH_A2DP_HEADPHONES,
             AUDIO_DEVICE_OUT_BLUETOOTH_A2DP_SPEAKER},
    };
    switch (endpoint) {
        case Endpoint::SPEAKER:
            return speaker;
        case Endpoint::WIRED:
            return wired;
        case Endpoint::USB:
            return usb;
        case Endpoint::A2DP:
            return a2dp;
    }
}

template <typename T>
void append(std::vector<uint8_t>& out, const T* data, size_t count) {
    const auto* bytes = reinterpret_cast<const uint8_t*>(data);
    out.insert(out.end(), bytes, bytes + count * sizeof(T));
}

/** Packs the parameters. The id 0 in front tells PAL that a list follows. */
std::vector<uint8_t> packParams(const std::vector<Param>& params) {
    std::vector<uint8_t> out;
    const uint32_t list = 0;
    append(out, &list, 1);
    for (const auto& param : params) {
        const ParamHeader header = {
                .moduleId = 0,
                .paramId = param.id,
                .size = static_cast<uint16_t>(param.values.size() * sizeof(int32_t)),
                .reserved = 0,
        };
        append(out, &header, 1);
        append(out, param.values.data(), param.values.size());
    }
    return out;
}

/** Puts the header for PAL in front of the packed parameters. */
template <typename Header>
std::vector<uint8_t> wrap(const Header& header, const std::vector<uint8_t>& packed) {
    const pal_param_payload payload = {
            .payload_size = static_cast<uint32_t>(sizeof(header) + packed.size()),
    };
    std::vector<uint8_t> out;
    append(out, &payload, 1);
    append(out, &header, 1);
    append(out, packed.data(), packed.size());
    return out;
}

}  // namespace

bool playsThrough(audio_devices_t devices, Endpoint endpoint) {
    for (audio_devices_t device : infoOf(endpoint).devices) {
        if ((devices & device) == device) return true;
    }
    return false;
}

int storeParams(Endpoint endpoint, const std::vector<Param>& params) {
    const auto packed = packParams(params);
    agm_acdb_param header;
    memset(&header, 0, sizeof(header));
    header.tag = kModuleTag;
    header.blob_size = packed.size();
    auto payload = wrap(header, packed);
    // The endpoint has the same module for all streams, except for low latency ones, which have
    // none and are what PAL would take for PAL_STREAM_GENERIC. The values do not depend on the
    // sample rate.
    return pal_gef_rw_param_acdb(PAL_PARAM_ID_UIEFFECT, payload.data(), payload.size(),
                                 infoOf(endpoint).palDevices.front(), PAL_STREAM_DEEP_BUFFER,
                                 0 /* sample_rate */, 1 /* instance_id */, GEF_PARAM_WRITE,
                                 true /* is_play */);
}

int sendParams(Endpoint endpoint, const std::vector<Param>& params) {
    const auto packed = packParams(params);
    const effect_pal_payload_t header = {
            .isTKV = PARAM_NONTKV,
            .tag = kModuleTag,
            .payloadSize = static_cast<uint32_t>(packed.size()),
    };
    auto payload = wrap(header, packed);
    int status = -ENODEV;
    for (pal_device_id_t device : infoOf(endpoint).palDevices) {
        if (pal_gef_rw_param(PAL_PARAM_ID_UIEFFECT, payload.data(), payload.size(), device,
                             PAL_STREAM_GENERIC, GEF_PARAM_WRITE) == 0) {
            status = 0;
        }
    }
    return status;
}

}  // namespace dolby
