package com.hazia.chatelaine.photo

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Windows' photo files, the same contract as the phone's JpegShrinkTest: upright, at most 2048 px, no EXIF. */
class DesktopJpegShrinkTest {

    /** A [w] × [h] JPEG, white with its top-left quarter red, with an EXIF block holding [orientation] and a note. */
    private fun jpeg(w: Int, h: Int, orientation: Int? = null): ByteArray {
        val image = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        image.createGraphics().apply {
            color = Color.WHITE; fillRect(0, 0, w, h)
            color = Color.RED; fillRect(0, 0, w / 2, h / 2)
            dispose()
        }
        val plain = ByteArrayOutputStream().also { ImageIO.write(image, "jpeg", it) }.toByteArray()
        if (orientation == null) return plain
        // SOI, then an APP1 "Exif" segment, then the rest of the file as ImageIO wrote it.
        val exif = exifBlock(orientation, NOTE)
        val segment = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), ((exif.size + 2) shr 8).toByte(), (exif.size + 2).toByte()) + exif
        return plain.copyOfRange(0, 2) + segment + plain.copyOfRange(2, plain.size)
    }

    /** "Exif\0\0", a big-endian TIFF header and one IFD: the orientation and an ImageDescription holding [note]. */
    private fun exifBlock(orientation: Int, note: String): ByteArray {
        val out = ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v shr 8); out.write(v) }
        fun u32(v: Int) { u16(v ushr 16); u16(v and 0xFFFF) }
        out.write("Exif".toByteArray()); out.write(0); out.write(0)
        out.write("MM".toByteArray()); u16(42); u32(8)
        val text = note.toByteArray() + 0
        u16(2)
        u16(0x0112); u16(3); u32(1); u16(orientation); u16(0)
        u16(0x010E); u16(2); u32(text.size); u32(8 + 2 + 2 * 12 + 4)
        u32(0)
        out.write(text)
        return out.toByteArray()
    }

    private fun shrink(bytes: ByteArray): ByteArray =
        ByteArrayOutputStream().also { DesktopJpegShrink.shrink(ByteArrayInputStream(bytes), it) }.toByteArray()

    private fun red(image: BufferedImage, x: Int, y: Int): Boolean {
        val c = Color(image.getRGB(x, y))
        return c.red > 200 && c.green < 80
    }

    @Test
    fun shrinkAppliesRotationAndDropsExif() {
        val input = jpeg(4000, 3000, orientation = 6)
        assertTrue(String(input, Charsets.ISO_8859_1).contains(NOTE))

        val out = shrink(input)

        val picture = ImageIO.read(ByteArrayInputStream(out))
        assertEquals(1536, picture.width)
        assertEquals(2048, picture.height)
        // Turned a quarter clockwise, the red top-left quarter is now the top-right one.
        assertTrue(red(picture, picture.width - 100, 100), "top right is red")
        val text = String(out, Charsets.ISO_8859_1)
        assertTrue(text.indexOf("Exif\u0000\u0000") < 0, "no EXIF block")
        assertTrue(!text.contains(NOTE), "the note is gone")
    }

    @Test
    fun smallPhotoIsNotEnlarged() {
        val picture = ImageIO.read(ByteArrayInputStream(shrink(jpeg(800, 600))))
        assertEquals(800, picture.width)
        assertEquals(600, picture.height)
    }

    /** Each of the eight EXIF orientations ends upright: where the stored top-left quarter shows, and the size. */
    @Test
    fun everyOrientationEndsUpright() {
        // orientation to the corner (left?, top?) where the red quarter must show once upright
        val expected = mapOf(
            1 to (true to true), 2 to (false to true), 3 to (false to false), 4 to (true to false),
            5 to (true to true), 6 to (false to true), 7 to (false to false), 8 to (true to false),
        )
        for ((orientation, corner) in expected) {
            val picture = ImageIO.read(ByteArrayInputStream(shrink(jpeg(400, 300, orientation))))
            val turned = orientation >= 5
            assertEquals(if (turned) 300 else 400, picture.width, "width, orientation $orientation")
            val x = if (corner.first) 20 else picture.width - 20
            val y = if (corner.second) 20 else picture.height - 20
            assertTrue(red(picture, x, y), "orientation $orientation: red at ($x, $y)")
        }
    }

    @Test
    fun pngIsKeptAsJpeg() {
        val image = BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB)
        val png = ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
        val out = shrink(png)
        assertEquals(0xFF, out[0].toInt() and 0xFF)
        assertEquals(0xD8, out[1].toInt() and 0xFF)
    }

    @Test
    fun notAPictureIsRefused() {
        assertFailsWith<IllegalArgumentException> { shrink("not a picture".toByteArray()) }
    }

    private companion object {
        const val NOTE = "GPS 45N 9E"
    }
}
