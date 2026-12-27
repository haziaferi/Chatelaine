package com.hazia.chatelaine.photo

import com.hazia.chatelaine.ui.components.decodePhoto
import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

/** A stored photo decoded on the phone, whole or at the size of a thumbnail. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThumbnailTest {

    private fun jpeg(width: Int, height: Int): ByteArray = ByteArrayOutputStream().also {
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 80, it)
    }.toByteArray()

    private fun size(bytes: ByteArray, shortSide: Int?) = decodePhoto(bytes, shortSide)?.let { it.width to it.height }

    @Test
    fun aThumbnailIsDecodedSmall() {
        val photo = jpeg(2048, 1536)
        assertEquals(2048 to 1536, size(photo, null))
        // The largest halving that still fills a 64 dp square on a 3x screen.
        assertEquals(256 to 192, size(photo, 192))
        assertEquals(512 to 384, size(photo, 200))
        assertEquals("smaller already: as it is", 40 to 30, size(jpeg(40, 30), 192))
        assertNull(size("not a picture".encodeToByteArray(), 192))
    }
}
