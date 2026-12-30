/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.service;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;

import com.android.server.DisplayThread;
import com.android.server.LocalServices;
import com.android.server.display.color.DisplayTransformManager;

/** Applies the pale colors of the paper mode. */
public class PaperModeService extends UserSettingsService {

    // Keep in sync with PaperMode
    private static final String SETTING_ENABLED = "paper_mode_enabled";
    private static final String SETTING_PALE_COLORS = "paper_mode_pale_colors";

    // Transforms with a higher level come first: the grayscale of the reading mode goes into this
    // one, and Night Light tints the result.
    private static final int LEVEL_COLOR_MATRIX_PAPER = 160;

    // The pale palette of the stock paper mode for linear RGB, in column-major order. White and
    // grays stay as they are.
    private static final float[] MATRIX_PALE = {
            0.686f, 0.146f, 0.080f, 0,
            0.262f, 0.816f, 0.268f, 0,
            0.052f, 0.038f, 0.652f, 0,
            0, 0, 0, 1,
    };

    public PaperModeService(Context context) {
        super(context, DisplayThread.getHandler(), SETTING_ENABLED, SETTING_PALE_COLORS);
    }

    @Override
    void update(int userId) {
        final ContentResolver resolver = getContext().getContentResolver();
        final boolean pale =
                Settings.Secure.getIntForUser(resolver, SETTING_ENABLED, 0, userId) != 0
                && Settings.Secure.getIntForUser(resolver, SETTING_PALE_COLORS, 1, userId) != 0;
        LocalServices.getService(DisplayTransformManager.class).setColorMatrix(
                LEVEL_COLOR_MATRIX_PAPER, pale ? MATRIX_PALE : null);
    }
}
