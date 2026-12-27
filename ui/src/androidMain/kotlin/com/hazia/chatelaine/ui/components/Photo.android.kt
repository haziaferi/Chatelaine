package com.hazia.chatelaine.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapFactory

actual fun decodePhoto(bytes: ByteArray, shortSide: Int?): ImageBitmap? {
    val options = BitmapFactory.Options()
    if (shortSide != null) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        // The largest power-of-two reduction that leaves the shorter side at least shortSide.
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= shortSide.coerceAtLeast(1)) sample *= 2
        options.inSampleSize = sample
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}
