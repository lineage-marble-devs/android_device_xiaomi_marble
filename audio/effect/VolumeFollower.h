/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

#pragma once

#include <system/audio.h>

#include <condition_variable>
#include <map>
#include <mutex>

namespace dolby {

/**
 * Tells the Dolby modules the volume of the streams that play through them. With several streams
 * it is the highest one, because that is how much the mix of them is turned down at least.
 */
class VolumeFollower {
  public:
    struct Stream {
        bool active = false;
        audio_devices_t devices = AUDIO_DEVICE_NONE;
        float volume = 0;  // also while it is not known yet
    };

    static VolumeFollower& getInstance();

    /** Adds the stream with this key or changes it. */
    void update(const void* key, const Stream& stream);
    void remove(const void* key);

  private:
    VolumeFollower();
    void run();

    std::mutex mLock;
    std::condition_variable mChanged;
    std::map<const void*, Stream> mStreams;
    bool mDirty = false;
};

}  // namespace dolby
