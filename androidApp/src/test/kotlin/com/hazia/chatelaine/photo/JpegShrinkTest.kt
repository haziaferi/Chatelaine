package com.hazia.chatelaine.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

/** The phone's photo files (decision 4): upright, at most 2048 px on the longest side, quality 85, no EXIF. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JpegShrinkTest {

    @get:Rule val tmp = TemporaryFolder()

    /** A [w] × [h] JPEG, white with its top-left quarter red, carrying [exif] tags. */
    private fun jpeg(w: Int, h: Int, exif: Map<String, String> = emptyMap()): ByteArray {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.WHITE)
            drawRect(0f, 0f, w / 2f, h / 2f, Paint().apply { color = Color.RED })
        }
        val file = File(tmp.root, "in.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        if (exif.isNotEmpty()) {
            ExifInterface(file).apply { exif.forEach { (tag, value) -> setAttribute(tag, value) } }.saveAttributes()
        }
        return file.readBytes()
    }

    private fun shrink(bytes: ByteArray): ByteArray =
        ByteArrayOutputStream().also { JpegShrink.shrink(ByteArrayInputStream(bytes), it) }.toByteArray()

    @Test
    fun shrinkAppliesRotationAndDropsExif() {
        val input = jpeg(4000, 3000, mapOf(
            ExifInterface.TAG_ORIENTATION to ExifInterface.ORIENTATION_ROTATE_90.toString(),
            ExifInterface.TAG_GPS_LATITUDE to "45/1,30/1,0/1",
            ExifInterface.TAG_GPS_LATITUDE_REF to "N",
        ))
        assertEquals("45/1,30/1,0/1", ExifInterface(ByteArrayInputStream(input)).getAttribute(ExifInterface.TAG_GPS_LATITUDE))

        val out = shrink(input)

        val picture = BitmapFactory.decodeByteArray(out, 0, out.size)
        assertEquals(1536, picture.width)
        assertEquals(2048, picture.height)
        // Turned a quarter clockwise, the red top-left quarter is now the top-right one.
        val corner = picture.getPixel(picture.width - 100, 100)
        assertTrue("top right is red: ${Integer.toHexString(corner)}", Color.red(corner) > 200 && Color.green(corner) < 80)
        val exif = ExifInterface(ByteArrayInputStream(out))
        assertNull(exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        // ExifInterface reports 0 (undefined) for a file with no orientation at all; no EXIF segment is in the bytes.
        assertEquals(ExifInterface.ORIENTATION_UNDEFINED, exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, -1))
        assertTrue("no EXIF block", String(out, Charsets.ISO_8859_1).indexOf("Exif\u0000\u0000") < 0)
    }

    @Test
    fun smallPhotoIsNotEnlarged() {
        val out = shrink(jpeg(800, 600))
        val picture = BitmapFactory.decodeByteArray(out, 0, out.size)
        assertEquals(800, picture.width)
        assertEquals(600, picture.height)
    }

    /** Each of the eight EXIF orientations ends upright: where the stored top-left quarter shows, and the size. */
    @Test
    fun everyOrientationEndsUpright() {
        // orientation to the corner (left?, top?) where the red quarter must show once upright
        val expected = mapOf(
            ExifInterface.ORIENTATION_NORMAL to (true to true),
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL to (false to true),
            ExifInterface.ORIENTATION_ROTATE_180 to (false to false),
            ExifInterface.ORIENTATION_FLIP_VERTICAL to (true to false),
            ExifInterface.ORIENTATION_TRANSPOSE to (true to true),
            ExifInterface.ORIENTATION_ROTATE_90 to (false to true),
            ExifInterface.ORIENTATION_TRANSVERSE to (false to false),
            ExifInterface.ORIENTATION_ROTATE_270 to (true to false),
        )
        for ((orientation, corner) in expected) {
            val out = shrink(jpeg(400, 300, mapOf(ExifInterface.TAG_ORIENTATION to orientation.toString())))
            val picture = BitmapFactory.decodeByteArray(out, 0, out.size)
            val turned = orientation >= ExifInterface.ORIENTATION_TRANSPOSE
            assertEquals("width, orientation $orientation", if (turned) 300 else 400, picture.width)
            val x = if (corner.first) 20 else picture.width - 20
            val y = if (corner.second) 20 else picture.height - 20
            val pixel = picture.getPixel(x, y)
            assertTrue("orientation $orientation: red at ($x, $y), got ${Integer.toHexString(pixel)}",
                Color.red(pixel) > 200 && Color.green(pixel) < 80)
        }
    }
}
