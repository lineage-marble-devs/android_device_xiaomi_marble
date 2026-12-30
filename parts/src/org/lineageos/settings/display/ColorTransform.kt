/*
 * Copyright (C) 2026 zclkkk
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display

import kotlin.math.cos
import kotlin.math.sin

/** Computes color transforms for linear RGB, as 3x3 matrices in row-major order. */
object ColorTransform {

    // Luminance of the BT.709 primaries
    private val LUMA = floatArrayOf(0.2126f, 0.7152f, 0.0722f)

    // A quarter turn of the hue, in the plane of the R - Y and B - Y color differences. It keeps
    // grays and the luminance as they are.
    private val HUE_SHIFT =
        floatArrayOf(
            -0.2126f, -0.7152f, 0.9278f,
            0.1427f, 0.1404f, -0.2831f,
            -0.7874f, 0.7152f, 0.0722f,
        )

    /**
     * @param red gain of the red channel, 1 for no change
     * @param green gain of the green channel, 1 for no change
     * @param blue gain of the blue channel, 1 for no change
     * @param hue rotation of the hue in degrees
     * @param saturation factor for the saturation, 0 for gray and 1 for no change
     */
    fun compute(
        red: Float,
        green: Float,
        blue: Float,
        hue: Float,
        saturation: Float,
    ): FloatArray {
        val gains = floatArrayOf(red, green, blue)
        val radians = Math.toRadians(hue.toDouble())
        val hueCos = cos(radians).toFloat() * saturation
        val hueSin = sin(radians).toFloat() * saturation

        // Both the rotation and the saturation leave the luminance alone and only change the
        // difference to it.
        return FloatArray(9) { i ->
            val row = i / 3
            val column = i % 3
            val identity = if (row == column) 1f else 0f
            val color = (identity - LUMA[column]) * hueCos + HUE_SHIFT[i] * hueSin
            gains[row] * (LUMA[column] + color)
        }
    }
}
