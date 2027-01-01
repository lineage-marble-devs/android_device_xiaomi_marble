/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.service;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.UserHandle;
import android.provider.Settings;

import com.android.server.SystemService;

/** A service that applies secure settings of the current user. */
abstract class UserSettingsService extends SystemService {

    private final Handler mHandler;
    private final String[] mSettings;
    private int mUserId = UserHandle.USER_NULL;

    UserSettingsService(Context context, Handler handler, String... settings) {
        super(context);
        mHandler = handler;
        mSettings = settings;
    }

    @Override
    public void onStart() {
        final ContentObserver observer = new ContentObserver(mHandler) {
            @Override
            public void onChange(boolean selfChange) {
                refresh();
            }
        };
        for (String setting : mSettings) {
            getContext().getContentResolver().registerContentObserver(
                    Settings.Secure.getUriFor(setting), false /* notifyForDescendants */,
                    observer, UserHandle.USER_ALL);
        }
    }

    @Override
    public void onUserStarting(TargetUser user) {
        mHandler.post(() -> {
            if (mUserId == UserHandle.USER_NULL) {
                mUserId = user.getUserIdentifier();
                update(mUserId);
            }
        });
    }

    @Override
    public void onUserSwitching(TargetUser from, TargetUser to) {
        mHandler.post(() -> {
            mUserId = to.getUserIdentifier();
            update(mUserId);
        });
    }

    /** Applies the settings of the current user again. Must be called on the handler. */
    final void refresh() {
        if (mUserId != UserHandle.USER_NULL) {
            update(mUserId);
        }
    }

    /** Reads the settings of the user and applies them. Runs on the handler. */
    abstract void update(int userId);
}
