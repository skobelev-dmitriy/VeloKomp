package com.velokomp.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter

/**
 * Dark map for dark themes, made from the standard OSM tiles.
 * A plain invert turns the sea brown and parks purple; invert + 180° hue turn keeps
 * water blue and grass green, while land goes dark and roads go light.
 */
object MapStyle {
    private fun matrix(): ColorMatrix {
        val invert = ColorMatrix(floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        ))
        // Hue rotation by 180° (luminance-preserving).
        val hue = ColorMatrix(floatArrayOf(
            -0.574f, 1.430f, 0.144f, 0f, 0f,
            0.426f, 0.430f, 0.144f, 0f, 0f,
            0.426f, 1.430f, -0.856f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ))
        // Softer: lower contrast and brightness, a touch less saturation, so the track stays the brightest thing.
        val soften = ColorMatrix(floatArrayOf(
            0.80f, 0f, 0f, 0f, 6f,
            0f, 0.80f, 0f, 0f, 6f,
            0f, 0f, 0.80f, 0f, 8f,
            0f, 0f, 0f, 1f, 0f,
        ))
        val sat = ColorMatrix().apply { setSaturation(0.75f) }
        return invert.apply { postConcat(hue); postConcat(sat); postConcat(soften) }
    }

    val dark: ColorMatrixColorFilter by lazy { ColorMatrixColorFilter(matrix()) }
}
