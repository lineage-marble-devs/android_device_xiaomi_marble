/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#include "VolumeFollower.h"

#include <algorithm>
#include <chrono>
#include <thread>
#include <utility>
#include <vector>

#include "DolbyModule.h"

namespace dolby {

using namespace std::chrono_literals;

// The effect hears about a new stream or device before the module is running, so the volume is
// sent again after a while.
static constexpr std::chrono::milliseconds kRetryDelays[] = {100ms, 400ms, 1500ms};

VolumeFollower& VolumeFollower::getInstance() {
    // Never destroyed, because its thread does not end
    static VolumeFollower& instance = *new VolumeFollower();
    return instance;
}

VolumeFollower::VolumeFollower() {
    std::thread(&VolumeFollower::run, this).detach();
}

void VolumeFollower::update(const void* key, const Stream& stream) {
    std::lock_guard lock(mLock);
    mStreams[key] = stream;
    mDirty = true;
    mChanged.notify_one();
}

void VolumeFollower::remove(const void* key) {
    std::lock_guard lock(mLock);
    mStreams.erase(key);
    mDirty = true;
    mChanged.notify_one();
}

void VolumeFollower::run() {
    std::unique_lock lock(mLock);
    const auto isDirty = [this] { return mDirty; };

    // Sending can wait for the DSP, which must not hold up the threads that play audio.
    const auto sendVolumes = [&] {
        std::vector<std::pair<Endpoint, float>> volumes;
        for (Endpoint endpoint : kEndpoints) {
            float volume = 0;
            for (const auto& [_, stream] : mStreams) {
                if (stream.active && playsThrough(stream.devices, endpoint)) {
                    volume = std::max(volume, stream.volume);
                }
            }
            // Without any sound, the module keeps the last volume for when it goes on.
            if (volume > 0) volumes.emplace_back(endpoint, volume);
        }
        lock.unlock();
        for (const auto& [endpoint, volume] : volumes) {
            sendParams(endpoint, {{kParamPregain, {pregainForVolume(volume)}}});
        }
        lock.lock();
    };

    while (true) {
        mChanged.wait(lock, isDirty);
        mDirty = false;
        sendVolumes();
        for (auto delay : kRetryDelays) {
            if (mChanged.wait_for(lock, delay, isDirty)) break;
            sendVolumes();
        }
    }
}

}  // namespace dolby
