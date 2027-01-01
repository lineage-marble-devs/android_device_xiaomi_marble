/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#pragma once

#include <system/audio.h>

#include <vector>

#include "DolbyParams.h"

namespace dolby {

/** A place in the audio graphs of the DSP that has its own Dolby module. */
enum class Endpoint { SPEAKER, WIRED, USB, A2DP };

constexpr Endpoint kEndpoints[] = {Endpoint::SPEAKER, Endpoint::WIRED, Endpoint::USB,
                                   Endpoint::A2DP};

/** Whether one of the devices plays through the module. */
bool playsThrough(audio_devices_t devices, Endpoint endpoint);

/**
 * Changes the values that the module loads when a playback starts. They are lost when the audio
 * service restarts.
 */
int storeParams(Endpoint endpoint, const std::vector<Param>& params);

/** Changes the running module. Fails if nothing is playing through it. */
int sendParams(Endpoint endpoint, const std::vector<Param>& params);

}  // namespace dolby
