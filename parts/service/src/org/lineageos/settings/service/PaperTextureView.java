/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.service;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

import java.nio.IntBuffer;
import java.util.Random;

/**
 * Fine grain like the one of the stock paper mode: each pixel has a random gray that does not
 * change, blended over the screen.
 */
final class PaperTextureView extends View {

    static final int MAX_LEVEL = 35;

    // The grain repeats after this many pixels, too far apart to notice.
    private static final int SIZE = 512;

    private final byte[] mNoise = new byte[SIZE * SIZE];
    private final Paint mPaint = new Paint(0 /* no filtering */);
    private int mLevel;

    PaperTextureView(Context context) {
        super(context);
        // The same grain every time
        new Random(0).nextBytes(mNoise);
    }

    /**
     * @param level the opacity in steps of 1/255, and the number of different grays. White gets
     *              darker by 1 to {@code level} steps, black brighter by up to {@code level - 1}.
     */
    void setLevel(int level) {
        if (level == mLevel) {
            return;
        }
        mLevel = level;
        // RGBA in memory, with the alpha already multiplied into the colors
        final int[] pixels = new int[mNoise.length];
        for (int i = 0; i < pixels.length; i++) {
            final int gray = (mNoise[i] & 0xff) * level >> 8;
            final int blue = Math.min(gray * 11 / 10, level);
            pixels[i] = level << 24 | blue << 16 | gray << 8 | gray;
        }
        final Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        bitmap.copyPixelsFromBuffer(IntBuffer.wrap(pixels));
        mPaint.setShader(
                new BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawPaint(mPaint);
    }
}
