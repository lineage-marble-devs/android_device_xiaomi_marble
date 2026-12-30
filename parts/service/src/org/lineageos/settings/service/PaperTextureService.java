/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.service;

import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.provider.Settings;
import android.util.MathUtils;
import android.view.Display;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;

import com.android.server.UiThread;

/**
 * Covers the screen with the grain of paper while the paper mode is on.
 *
 * There is no window while the grain is off, with the dark theme, as the grain makes black gray,
 * and on the ambient display.
 */
public class PaperTextureService extends UserSettingsService
        implements DisplayManager.DisplayListener {

    // Keep in sync with PaperMode
    private static final String SETTING_ENABLED = "paper_mode_enabled";
    private static final String SETTING_TEXTURE = "paper_mode_texture";

    private final Handler mHandler = UiThread.getHandler();

    // Everything below is only used on the handler.
    private boolean mBootCompleted;
    private int mLevel;
    private PaperTextureView mView;

    public PaperTextureService(Context context) {
        super(context, UiThread.getHandler(), SETTING_ENABLED, SETTING_TEXTURE);
    }

    @Override
    public void onBootPhase(int phase) {
        if (phase != PHASE_BOOT_COMPLETED) {
            return;
        }
        getContext().registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                updateWindow();
            }
        }, new IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED), null /* permission */, mHandler);
        getContext().getSystemService(DisplayManager.class).registerDisplayListener(
                this, mHandler, DisplayManager.EVENT_TYPE_DISPLAY_STATE);
        mHandler.post(() -> {
            mBootCompleted = true;
            updateWindow();
        });
    }

    @Override
    void update(int userId) {
        final ContentResolver resolver = getContext().getContentResolver();
        final boolean enabled =
                Settings.Secure.getIntForUser(resolver, SETTING_ENABLED, 0, userId) != 0;
        final int level = Settings.Secure.getIntForUser(resolver, SETTING_TEXTURE, 0, userId);
        mLevel = enabled ? MathUtils.constrain(level, 0, PaperTextureView.MAX_LEVEL) : 0;
        updateWindow();
    }

    @Override
    public void onDisplayAdded(int displayId) {}

    @Override
    public void onDisplayRemoved(int displayId) {}

    @Override
    public void onDisplayChanged(int displayId) {
        if (displayId == Display.DEFAULT_DISPLAY) {
            updateWindow();
        }
    }

    private void updateWindow() {
        final Context context = getUiContext();
        final WindowManager windowManager = context.getSystemService(WindowManager.class);
        if (!shouldShow()) {
            if (mView != null) {
                windowManager.removeViewImmediate(mView);
                mView = null;
            }
            return;
        }
        if (mView != null) {
            mView.setLevel(mLevel);
            return;
        }
        mView = new PaperTextureView(context);
        mView.setLevel(mLevel);
        windowManager.addView(mView, createLayoutParams());
    }

    private boolean shouldShow() {
        if (!mBootCompleted || mLevel == 0
                || getContext().getResources().getConfiguration().isNightModeActive()) {
            return false;
        }
        final Display display = getContext().getSystemService(DisplayManager.class)
                .getDisplay(Display.DEFAULT_DISPLAY);
        return display != null && !Display.isDozeState(display.getState());
    }

    private static LayoutParams createLayoutParams() {
        // A window of this type gets no touches, does not block touches of the apps below and is
        // not part of screenshots.
        final LayoutParams params = new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT,
                LayoutParams.TYPE_SECURE_SYSTEM_OVERLAY,
                LayoutParams.FLAG_NOT_TOUCHABLE
                        | LayoutParams.FLAG_NOT_FOCUSABLE
                        | LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        params.privateFlags |= LayoutParams.SYSTEM_FLAG_SHOW_FOR_ALL_USERS
                | LayoutParams.PRIVATE_FLAG_COLOR_SPACE_AGNOSTIC;
        params.renderingHints |= LayoutParams.RENDERING_HINT_FORCE_HARDWARE_ACCELERATED;
        params.inputFeatures |= LayoutParams.INPUT_FEATURE_NO_INPUT_CHANNEL;
        params.layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        params.setFitInsetsTypes(0);
        params.setTitle("PaperTexture");
        return params;
    }
}
