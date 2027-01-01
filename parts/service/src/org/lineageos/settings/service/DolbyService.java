/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.service;

import android.content.ContentResolver;
import android.content.Context;
import android.media.AudioManager;
import android.media.audiofx.AudioEffect;
import android.os.Handler;
import android.os.HandlerExecutor;
import android.provider.Settings;
import android.util.Slog;

import com.android.internal.os.BackgroundThread;

import org.lineageos.settings.sound.DolbySettings;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.UUID;

/** Sends the Dolby settings to the audio DSP. */
public class DolbyService extends UserSettingsService {

    private static final String TAG = "DolbyService";

    // Keep in sync with audio/effect/DolbyEffect.cpp
    private static final UUID CONTROL_EFFECT =
            UUID.fromString("0c3033a8-5f98-4251-8aa6-2465bd0ceab2");
    private static final int OUTPUT_SPEAKER = 0;
    private static final int OUTPUT_HEADPHONES = 1;

    private static final int GLOBAL_SESSION = 0;

    /** What each output has got. Only used on the handler. */
    private final int[][] mSent = new int[2][];

    public DolbyService(Context context) {
        super(context, BackgroundThread.getHandler(), DolbySettings.ENABLED,
                DolbySettings.SPEAKER, DolbySettings.HEADPHONES);
    }

    @Override
    public void onBootPhase(int phase) {
        // The earlier phases are over before the services of the device start.
        if (phase != PHASE_DEVICE_SPECIFIC_SERVICES_READY) {
            return;
        }
        final Handler handler = BackgroundThread.getHandler();
        getContext().getSystemService(AudioManager.class).setAudioServerStateCallback(
                new HandlerExecutor(handler),
                new AudioManager.AudioServerStateCallback() {
                    @Override
                    public void onAudioServerUp() {
                        // The settings are only in the memory of the audio service.
                        Arrays.fill(mSent, null);
                        refresh();
                    }
                });
    }

    @Override
    void update(int userId) {
        final ContentResolver resolver = getContext().getContentResolver();
        final boolean enabled =
                Settings.Secure.getIntForUser(resolver, DolbySettings.ENABLED, 1, userId) != 0;
        send(OUTPUT_SPEAKER, enabled, false /* headphones */,
                Settings.Secure.getStringForUser(resolver, DolbySettings.SPEAKER, userId));
        send(OUTPUT_HEADPHONES, enabled, true /* headphones */,
                Settings.Secure.getStringForUser(resolver, DolbySettings.HEADPHONES, userId));
    }

    private void send(int output, boolean enabled, boolean headphones, String setting) {
        final int[] params = DolbyParams.build(
                enabled ? DolbySettings.parse(setting, headphones) : null, headphones);
        if (Arrays.equals(params, mSent[output])) {
            return;
        }
        // After a failure, some of the outputs behind this one can have the new settings.
        mSent[output] = null;
        // The effect only passes on the settings, so it is not needed any longer than that.
        final AudioEffect effect;
        try {
            // An app that has created the same effect must not keep the control of it.
            effect = new AudioEffect(AudioEffect.EFFECT_TYPE_NULL, CONTROL_EFFECT,
                    Integer.MAX_VALUE /* priority */, GLOBAL_SESSION);
        } catch (RuntimeException e) {
            Slog.e(TAG, "Failed to create the effect", e);
            return;
        }
        final int status = effect.setParameter(toBytes(output), toBytes(params));
        effect.release();
        if (status == AudioEffect.SUCCESS) {
            mSent[output] = params;
        } else {
            Slog.e(TAG, "Failed to set output " + output + ": " + status);
        }
    }

    private static byte[] toBytes(int... values) {
        final ByteBuffer buffer =
                ByteBuffer.allocate(values.length * Integer.BYTES).order(ByteOrder.nativeOrder());
        buffer.asIntBuffer().put(values);
        return buffer.array();
    }
}
