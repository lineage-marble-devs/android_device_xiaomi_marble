/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.sound;

import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** The Dolby settings of an output, saved as comma separated numbers in a secure setting. */
public final class DolbySettings {

    // The secure settings. Without a value, Dolby is on with the settings of the first profile.
    public static final String ENABLED = "dolby_enabled";
    public static final String SPEAKER = "dolby_speaker";
    public static final String HEADPHONES = "dolby_headphones";

    /** The profiles, in the order of their saved numbers. */
    public enum Profile { DYNAMIC, MOVIE, MUSIC, VOICE }

    /** The curves of the intelligent equalizer, in the order of their saved numbers. */
    public enum Curve { OFF, BALANCED, DETAILED, WARM }

    /** Center frequencies of the equalizer in Hz. */
    public static final int[] FREQUENCIES = {
        32, 64, 125, 250, 500, 1000, 2000, 4000, 8000, 16000
    };

    /** Largest gain of the equalizer in dB, in both directions. */
    public static final int MAX_GAIN = 12;

    private static final int FIRST_GAIN = 5;

    public Profile profile;
    public boolean surround;
    public boolean dialogue;
    public boolean leveler;
    public Curve curve;
    public final int[] gains = new int[FREQUENCIES.length];

    public DolbySettings(Profile profile, boolean headphones) {
        setProfile(profile, headphones);
    }

    /** Selects a profile with its own settings. Only the equalizer stays as it is. */
    public void setProfile(Profile profile, boolean headphones) {
        this.profile = profile;
        surround = profile == Profile.MOVIE;
        dialogue = profile == Profile.MOVIE || profile == Profile.VOICE;
        leveler = false;
        curve = switch (profile) {
            case DYNAMIC -> Curve.OFF;
            case MOVIE -> headphones ? Curve.BALANCED : Curve.OFF;
            case MUSIC -> Curve.BALANCED;
            case VOICE -> Curve.DETAILED;
        };
    }

    /** Reads saved settings. Without valid ones, the result is the first profile. */
    public static DolbySettings parse(String text, boolean headphones) {
        final DolbySettings settings = new DolbySettings(Profile.DYNAMIC, headphones);
        if (text == null) {
            return settings;
        }
        final int[] values;
        try {
            values = Arrays.stream(text.split(",")).mapToInt(Integer::parseInt).toArray();
        } catch (NumberFormatException e) {
            return settings;
        }
        if (values.length != FIRST_GAIN + FREQUENCIES.length
                || values[0] < 0 || values[0] >= Profile.values().length
                || values[4] < 0 || values[4] >= Curve.values().length) {
            return settings;
        }
        settings.profile = Profile.values()[values[0]];
        settings.surround = values[1] != 0;
        settings.dialogue = values[2] != 0;
        settings.leveler = values[3] != 0;
        settings.curve = Curve.values()[values[4]];
        for (int i = 0; i < FREQUENCIES.length; i++) {
            settings.gains[i] =
                    Math.max(-MAX_GAIN, Math.min(MAX_GAIN, values[FIRST_GAIN + i]));
        }
        return settings;
    }

    /** Returns the settings in the form that {@link #parse} reads. */
    @Override
    public String toString() {
        return IntStream.concat(
                IntStream.of(profile.ordinal(), surround ? 1 : 0, dialogue ? 1 : 0,
                        leveler ? 1 : 0, curve.ordinal()),
                IntStream.of(gains))
                .mapToObj(Integer::toString)
                .collect(Collectors.joining(","));
    }
}
