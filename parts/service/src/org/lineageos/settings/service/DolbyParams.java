/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.service;

import org.lineageos.settings.sound.DolbySettings;
import org.lineageos.settings.sound.DolbySettings.Curve;
import org.lineageos.settings.sound.DolbySettings.Profile;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Converts Dolby settings to parameters of the DSP. The values are those that the stock ROM uses
 * for the profiles. Gains are in 1/16 dB.
 */
final class DolbyParams {

    // Keep in sync with audio/effect/DolbyParams.cpp
    private static final int DIALOGUE_ENHANCER = 0x10738;
    private static final int DIALOGUE_ENHANCER_AMOUNT = 0x10739;
    private static final int VOLUME_LEVELER = 0x1073C;
    private static final int VOLUME_LEVELER_AMOUNT = 0x1073D;
    private static final int VOLUME_LEVELER_INPUT_TARGET = 0x1073E;
    private static final int VOLUME_LEVELER_OUTPUT_TARGET = 0x1073F;
    private static final int INTELLIGENT_EQUALIZER = 0x10743;
    private static final int VIRTUAL_SPEAKER_DISTANCE = 0x10744;
    private static final int GRAPHIC_EQUALIZER = 0x10748;
    private static final int PEAK_LEVEL = 0x10750;
    private static final int VOLUME_MAXIMIZER_BOOST = 0x10757;
    private static final int FIRST_VIRTUALIZER_BAND = 0x1075C;
    private static final int INTELLIGENT_EQUALIZER_AMOUNT = 0x1076A;
    private static final int OUTPUT_MODE = 0x108DE;
    private static final int SURROUND_BOOST = 0x108E4;
    private static final int DIALOGUE_DETECTION = 0x108E7;
    private static final int INTELLIGENT_EQUALIZER_BANDS = 0x108EA;
    private static final int GRAPHIC_EQUALIZER_BANDS = 0x108EB;
    private static final int VIRTUAL_BASS_MODE = 0x108F8;
    private static final int MODULE_ENABLED = 0x10904;

    private static final int OUTPUT_MODE_STEREO = 1;
    private static final int OUTPUT_MODE_HEADPHONE_VIRTUALIZER = 8;
    private static final int OUTPUT_MODE_SPEAKER_VIRTUALIZER = 10;

    private static final int VIRTUAL_BASS_MODE_SPEAKER = 3;
    private static final int LEVELER_TARGET = -256;
    private static final int LEVELER_AMOUNT = 7; // what the DSP database starts with
    private static final int GAIN_SCALE = 16;

    /** Center frequencies in Hz of the bands of both equalizers. */
    private static final int[] BANDS = {
        47, 141, 234, 328, 469, 656, 844, 1031, 1313, 1688,
        2250, 3000, 3750, 4688, 5813, 7125, 9000, 11250, 13875, 19688
    };

    private static final Map<Curve, int[]> CURVES = Map.of(
            Curve.BALANCED, new int[] {
                157, 167, 218, 218, 203, 188, 192, 192, 205, 213,
                218, 209, 193, 159, 134, 97, 71, 22, -90, -283
            },
            Curve.DETAILED, new int[] {
                150, 142, 188, 216, 189, 195, 202, 199, 210, 225,
                230, 236, 235, 235, 214, 165, 112, 49, -24, -217
            },
            Curve.WARM, new int[] {
                114, 146, 183, 169, 170, 128, 103, 90, 98, 126,
                127, 140, 96, 85, 80, 66, 38, -32, -132, -275
            });

    /** The part of a profile that has no setting of its own. */
    private record Tuning(int boost, int peak, int dialogueAmount,
            int curveAmount, int surroundBoost, int firstVirtualizerBand, int speakerDistance,
            boolean virtualBass) {}

    private static final Map<Profile, Tuning> SPEAKER = Map.of(
            Profile.DYNAMIC, new Tuning(48, 256, 4, 6, 0, 2, 4, true),
            Profile.MOVIE, new Tuning(16, 256, 6, 6, 16, 2, 4, false),
            Profile.MUSIC, new Tuning(32, 256, 6, 7, 0, 0, 4, true),
            Profile.VOICE, new Tuning(32, 240, 6, 11, 0, 0, 4, true));

    private static final Map<Profile, Tuning> HEADPHONES = Map.of(
            Profile.DYNAMIC, new Tuning(48, 256, 4, 6, 48, 0, 24, false),
            Profile.MOVIE, new Tuning(32, 256, 2, 5, 40, 0, 24, false),
            Profile.MUSIC, new Tuning(32, 256, 6, 6, 0, 0, 4, false),
            Profile.VOICE, new Tuning(48, 256, 9, 8, 0, 0, 4, false));

    private DolbyParams() {}

    /**
     * Returns a list of parameters, each with its id, its number of values and its values.
     *
     * @param settings the settings, or {@code null} to turn off everything except for the tuning
     *         that the speaker always needs
     */
    static int[] build(DolbySettings settings, boolean headphones) {
        final IntStream.Builder out = IntStream.builder();
        if (settings == null) {
            for (int id : new int[] {VOLUME_LEVELER, DIALOGUE_ENHANCER, DIALOGUE_DETECTION,
                    INTELLIGENT_EQUALIZER, GRAPHIC_EQUALIZER, VOLUME_MAXIMIZER_BOOST,
                    VIRTUAL_BASS_MODE}) {
                add(out, id, 0);
            }
            add(out, PEAK_LEVEL, 256);
            add(out, OUTPUT_MODE, OUTPUT_MODE_STEREO);
            add(out, MODULE_ENABLED, headphones ? 0 : 1);
            return out.build().toArray();
        }

        final Tuning tuning = (headphones ? HEADPHONES : SPEAKER).get(settings.profile);
        add(out, MODULE_ENABLED, 1);
        add(out, VOLUME_MAXIMIZER_BOOST, tuning.boost);
        add(out, PEAK_LEVEL, tuning.peak);
        add(out, VIRTUAL_BASS_MODE, tuning.virtualBass ? VIRTUAL_BASS_MODE_SPEAKER : 0);

        add(out, VOLUME_LEVELER, 1);
        add(out, VOLUME_LEVELER_AMOUNT, settings.leveler ? LEVELER_AMOUNT : 0);
        add(out, VOLUME_LEVELER_INPUT_TARGET, LEVELER_TARGET);
        add(out, VOLUME_LEVELER_OUTPUT_TARGET, LEVELER_TARGET);

        add(out, DIALOGUE_ENHANCER, settings.dialogue ? 1 : 0);
        add(out, DIALOGUE_ENHANCER_AMOUNT, tuning.dialogueAmount);
        add(out, DIALOGUE_DETECTION, settings.dialogue ? 1 : 0);

        add(out, OUTPUT_MODE, !settings.surround ? OUTPUT_MODE_STEREO
                : headphones ? OUTPUT_MODE_HEADPHONE_VIRTUALIZER
                : OUTPUT_MODE_SPEAKER_VIRTUALIZER);
        add(out, SURROUND_BOOST, tuning.surroundBoost);
        add(out, FIRST_VIRTUALIZER_BAND, tuning.firstVirtualizerBand);
        add(out, VIRTUAL_SPEAKER_DISTANCE, tuning.speakerDistance);

        final int[] curve = CURVES.get(settings.curve);
        add(out, INTELLIGENT_EQUALIZER, curve != null ? 1 : 0);
        if (curve != null) {
            add(out, INTELLIGENT_EQUALIZER_AMOUNT, tuning.curveAmount);
            add(out, INTELLIGENT_EQUALIZER_BANDS, curve);
        }

        final boolean equalizer = Arrays.stream(settings.gains).anyMatch(gain -> gain != 0);
        add(out, GRAPHIC_EQUALIZER, equalizer ? 1 : 0);
        if (equalizer) {
            add(out, GRAPHIC_EQUALIZER_BANDS,
                    Arrays.stream(BANDS).map(hz -> gainAt(settings.gains, hz)).toArray());
        }
        return out.build().toArray();
    }

    private static void add(IntStream.Builder out, int id, int... values) {
        out.add(id).add(values.length);
        for (int value : values) {
            out.add(value);
        }
    }

    /** Interpolates between the bands of the equalizer, on a logarithmic scale. */
    private static int gainAt(int[] gains, int hz) {
        final int[] frequencies = DolbySettings.FREQUENCIES;
        int next = 1;
        while (next < frequencies.length - 1 && frequencies[next] < hz) {
            next++;
        }
        final double position = Math.log((double) hz / frequencies[next - 1])
                / Math.log((double) frequencies[next] / frequencies[next - 1]);
        final double part = Math.max(0, Math.min(1, position));
        return (int) Math.round(GAIN_SCALE * (gains[next - 1] * (1 - part) + gains[next] * part));
    }
}
