/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#include "DolbyParams.h"

#include <algorithm>
#include <array>
#include <cmath>

namespace dolby {

namespace {

// All gains are in 1/16 dB.
constexpr int kGainScale = 16;
constexpr int32_t kMinPregain = -130 * kGainScale;

constexpr uint32_t kParamIntelligentEqualizerBands = 0x108EA;
constexpr uint32_t kParamGraphicEqualizerBands = 0x108EB;
constexpr uint32_t kParamOutputMode = 0x108DE;
constexpr uint32_t kParamModuleEnabled = 0x10904;

constexpr int32_t kOutputModeStereo = 1;
constexpr int32_t kOutputModeHeadphoneVirtualizer = 8;
constexpr int32_t kOutputModeSpeakerVirtualizer = 10;

constexpr std::array<int32_t, 20> kBandFrequencies = {
        47,   141,  234,  328,  469,  656,  844,  1031,  1313,  1688,
        2250, 3000, 3750, 4688, 5813, 7125, 9000, 11250, 13875, 19688,
};

// Number of output channels and the matrix to mix eight channels to them, in 1/16384
constexpr std::array<int32_t, 17> kStereoMix = {
        2, 16384, 0, 0, 16384, 11583, 11583, 8192, 8192, 16384, 0, 0, 16384, 16384, 0, 0, 16384,
};

struct Setting {
    uint32_t id;
    size_t count;
    int32_t min;
    int32_t max;
};

constexpr Setting kSettings[] = {
        {0x10738, 1, 0, 1},     // dialogue enhancer
        {0x10739, 1, 0, 12},    // dialogue enhancer amount
        {0x1073C, 1, 0, 1},     // volume leveler
        {0x1073D, 1, 0, 10},    // volume leveler amount
        {0x1073E, 1, -640, 0},  // volume leveler input target
        {0x1073F, 1, -640, 0},  // volume leveler output target
        {0x10743, 1, 0, 1},     // intelligent equalizer
        {0x10744, 1, 0, 24},    // virtual speaker distance
        {0x10748, 1, 0, 1},     // graphic equalizer
        {0x10750, 1, 0, 256},   // peak level
        {0x10757, 1, 0, 48},    // volume maximizer boost
        {0x1075C, 1, 0, 19},    // first virtualizer band
        {0x1076A, 1, 0, 16},    // intelligent equalizer amount
        {kParamOutputMode, 1, kOutputModeStereo, kOutputModeSpeakerVirtualizer},
        {0x108E4, 1, 0, 96},  // surround boost
        {0x108E7, 1, 0, 1},   // dialogue detection
        {kParamIntelligentEqualizerBands, kBandFrequencies.size(), -480, 480},
        {kParamGraphicEqualizerBands, kBandFrequencies.size(), -192, 192},
        {0x108F8, 1, 0, 3},  // virtual bass mode
        {kParamModuleEnabled, 1, 0, 1},
};

bool isValid(const Setting& setting, int32_t value, bool headphones) {
    if (setting.id == kParamOutputMode) {
        return value == kOutputModeStereo || value == (headphones ? kOutputModeHeadphoneVirtualizer
                                                                  : kOutputModeSpeakerVirtualizer);
    }
    // Without the module, the speaker would lose its tuning, too.
    if (setting.id == kParamModuleEnabled && !headphones) return value == 1;
    return value >= setting.min && value <= setting.max;
}

Param toParam(const Setting& setting, const int32_t* values) {
    Param param = {setting.id, {}};
    if (setting.id == kParamIntelligentEqualizerBands ||
        setting.id == kParamGraphicEqualizerBands) {
        param.values.push_back(kBandFrequencies.size());
        param.values.insert(param.values.end(), kBandFrequencies.begin(), kBandFrequencies.end());
    }
    param.values.insert(param.values.end(), values, values + setting.count);
    if (setting.id == kParamOutputMode) {
        param.values.insert(param.values.end(), kStereoMix.begin(), kStereoMix.end());
    }
    return param;
}

}  // namespace

std::optional<std::vector<Param>> parseSettings(const int32_t* data, size_t size, bool headphones) {
    std::vector<Param> params;
    for (size_t at = 0; at < size;) {
        if (size - at < 2) return std::nullopt;
        const auto setting = std::find_if(
                std::begin(kSettings), std::end(kSettings),
                [&](const Setting& s) { return s.id == static_cast<uint32_t>(data[at]); });
        if (setting == std::end(kSettings) || data[at + 1] < 0 ||
            static_cast<size_t>(data[at + 1]) != setting->count) {
            return std::nullopt;
        }
        at += 2;
        if (size - at < setting->count) return std::nullopt;
        const int32_t* values = data + at;
        if (!std::all_of(values, values + setting->count,
                         [&](int32_t value) { return isValid(*setting, value, headphones); })) {
            return std::nullopt;
        }
        params.push_back(toParam(*setting, values));
        at += setting->count;
    }
    return params;
}

int32_t pregainForVolume(float volume) {
    if (!(volume > 0)) return kMinPregain;
    const float gain = 20 * std::log10(volume) * kGainScale;
    return static_cast<int32_t>(
            std::lround(std::clamp(gain, static_cast<float>(kMinPregain), 0.0f)));
}

}  // namespace dolby
