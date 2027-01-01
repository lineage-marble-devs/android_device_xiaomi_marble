/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#pragma once

#include <cstddef>
#include <cstdint>
#include <optional>
#include <vector>

namespace dolby {

constexpr uint32_t kParamPregain = 0x10728;

struct Param {
    uint32_t id;
    std::vector<int32_t> values;
};

/**
 * Reads a list of settings, each with its id, its number of values and its values, and converts
 * them to parameters of the DSP. Any app can send settings, so only those that are listed in
 * DolbyParams.cpp are accepted, which leaves out the tuning that protects the speaker.
 *
 * @return the parameters, or nothing if a setting is unknown or not allowed for the output
 */
std::optional<std::vector<Param>> parseSettings(const int32_t* data, size_t size, bool headphones);

/** Converts a linear volume to the attenuation in front of the Dolby module. */
int32_t pregainForVolume(float volume);

}  // namespace dolby
