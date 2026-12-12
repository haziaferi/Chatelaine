package com.hazia.chatelaine.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Makes the camera's picture into the photo file the app keeps (decision 4): the rotation the camera recorded is
 * applied to the pixels, the longest side is at most [shrink]'s maxSide, and the JPEG is written anew at the given
 * quality with no EXIF block, so no location and no camera details leave the phone.
 */
object JpegShrink {

    fun shrink(input: InputStream, out: OutputStream, maxSide: Int = 2048, quality: Int = 85) {
        val bytes = input.readBytes()
        val orientation = ExifInterface(ByteArrayInputStream(bytes))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "not a picture" }
        // Decode at the largest power-of-two reduction that still leaves the longest side at least maxSide.
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val decoded = requireNotNull(
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }),
        ) { "not a picture" }

        val matrix = upright(orientation)
        val scale = min(1f, maxSide.toFloat() / max(decoded.width, decoded.height))
        matrix.postScale(scale, scale)
        val result = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        try {
            // A JPEG that could not be written would leave an empty file to be stored as the photo.
            check(result.compress(Bitmap.CompressFormat.JPEG, quality, out)) { "the photo could not be written" }
        } finally {
            if (result !== decoded) result.recycle()
            decoded.recycle()
        }
    }

    /** The turn and mirror that show a picture stored with EXIF [orientation] the right way up. */
    private fun upright(orientation: Int) = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> { setRotate(180f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
        }
    }
}
