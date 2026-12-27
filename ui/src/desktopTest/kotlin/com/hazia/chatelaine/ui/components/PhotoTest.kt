package com.hazia.chatelaine.ui.components

import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A stored photo decoded on Windows, whole or at the size of a thumbnail. */
class PhotoTest {

    private fun jpeg(width: Int, height: Int): ByteArray = Surface.makeRasterN32Premul(width, height).use { s ->
        s.canvas.clear(0xFF336699.toInt())
        s.makeImageSnapshot().use { assertNotNull(it.encodeToData(EncodedImageFormat.JPEG)).bytes }
    }

    private fun size(bytes: ByteArray, shortSide: Int?) = decodePhoto(bytes, shortSide)?.let { it.width to it.height }

    @Test
    fun aThumbnailIsDecodedSmall() {
        val photo = jpeg(2048, 1536)
        assertEquals(2048 to 1536, size(photo, null))
        assertEquals(85 to 64, size(photo, 64), "the shorter side fills the square")
        assertEquals(64 to 85, size(jpeg(1536, 2048), 64))
        // Smaller already: as it is, never made larger.
        assertEquals(40 to 30, size(jpeg(40, 30), 64))
        assertNull(size("not a picture".encodeToByteArray(), 64))
    }
}
