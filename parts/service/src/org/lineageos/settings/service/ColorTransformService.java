/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.service;

import android.content.Context;
import android.opengl.Matrix;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Slog;

import com.android.server.DisplayThread;
import com.android.server.LocalServices;
import com.android.server.display.color.DisplayTransformManager;

/** Applies the color transform of the expert color settings. */
public class ColorTransformService extends UserSettingsService {

    private static final String TAG = "ColorTransformService";

    // Keep in sync with ExpertColorFragment
    private static final String SETTING = "expert_color_transform";

    // Below the levels of DisplayTransformManager, to be the last step after Night Light and others
    private static final int LEVEL_COLOR_MATRIX_EXPERT = 50;

    public ColorTransformService(Context context) {
        super(context, DisplayThread.getHandler(), SETTING);
    }

    @Override
    void update(int userId) {
        final String setting = Settings.Secure.getStringForUser(
                getContext().getContentResolver(), SETTING, userId);
        LocalServices.getService(DisplayTransformManager.class).setColorMatrix(
                LEVEL_COLOR_MATRIX_EXPERT, parse(setting));
    }

    /**
     * Converts nine comma separated values of a row-major 3x3 matrix to a column-major 4x4 matrix.
     *
     * @return the matrix, or {@code null} if there is none or if it is not valid
     */
    private static float[] parse(String setting) {
        if (TextUtils.isEmpty(setting)) {
            return null;
        }
        final String[] values = setting.split(",");
        if (values.length != 9) {
            Slog.w(TAG, "Invalid color transform: " + setting);
            return null;
        }
        final float[] matrix = new float[16];
        Matrix.setIdentityM(matrix, 0);
        for (int i = 0; i < values.length; i++) {
            float value;
            try {
                value = Float.parseFloat(values[i]);
            } catch (NumberFormatException e) {
                value = Float.NaN;
            }
            if (!Float.isFinite(value)) {
                Slog.w(TAG, "Invalid color transform: " + setting);
                return null;
            }
            matrix[(i % 3) * 4 + i / 3] = value;
        }
        return matrix;
    }
}
