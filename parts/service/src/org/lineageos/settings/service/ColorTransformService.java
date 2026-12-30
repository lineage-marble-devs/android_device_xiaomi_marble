/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.service;

import android.content.Context;
import android.database.ContentObserver;
import android.opengl.Matrix;
import android.os.Handler;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Slog;

import com.android.server.DisplayThread;
import com.android.server.LocalServices;
import com.android.server.SystemService;
import com.android.server.display.color.DisplayTransformManager;

/** Applies the color transform of the expert color settings. */
public class ColorTransformService extends SystemService {

    private static final String TAG = "ColorTransformService";

    // Keep in sync with ExpertColorFragment
    private static final String SETTING = "expert_color_transform";

    // Below the levels of DisplayTransformManager, to be the last step after Night Light and others
    private static final int LEVEL_COLOR_MATRIX_EXPERT = 50;

    private final Handler mHandler = DisplayThread.getHandler();
    private int mUserId = UserHandle.USER_NULL;

    public ColorTransformService(Context context) {
        super(context);
    }

    @Override
    public void onStart() {
        getContext().getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor(SETTING), false /* notifyForDescendants */,
                new ContentObserver(mHandler) {
                    @Override
                    public void onChange(boolean selfChange) {
                        update();
                    }
                }, UserHandle.USER_ALL);
    }

    @Override
    public void onUserStarting(TargetUser user) {
        mHandler.post(() -> {
            if (mUserId == UserHandle.USER_NULL) {
                mUserId = user.getUserIdentifier();
                update();
            }
        });
    }

    @Override
    public void onUserSwitching(TargetUser from, TargetUser to) {
        mHandler.post(() -> {
            mUserId = to.getUserIdentifier();
            update();
        });
    }

    private void update() {
        if (mUserId == UserHandle.USER_NULL) {
            return;
        }
        final String setting = Settings.Secure.getStringForUser(
                getContext().getContentResolver(), SETTING, mUserId);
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
