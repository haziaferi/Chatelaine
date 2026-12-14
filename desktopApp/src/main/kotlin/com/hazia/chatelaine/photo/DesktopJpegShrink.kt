package com.hazia.chatelaine.photo

import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Makes a picture file picked on Windows into the photo file the app keeps, as the phone's JpegShrink does (R41): the
 * rotation its EXIF records is applied to the pixels, the longest side is at most maxSide, and a new JPEG is written
 * at the given quality with no EXIF block, so no location and no camera details are kept.
 */
object DesktopJpegShrink {

    fun shrink(input: InputStream, out: OutputStream, maxSide: Int = 2048, quality: Int = 85) {
        val bytes = input.readBytes()
        val decoded = runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull()
        require(decoded != null && decoded.width > 0 && decoded.height > 0) { "not a picture" }
        val orientation = exifOrientation(bytes)
        val turned = orientation in 5..8
        val w = decoded.width
        val h = decoded.height
        val scale = min(1.0, maxSide.toDouble() / max(w, h))
        val outW = ((if (turned) h else w) * scale).roundToInt().coerceAtLeast(1)
        val outH = ((if (turned) w else h) * scale).roundToInt().coerceAtLeast(1)

        val result = BufferedImage(outW, outH, BufferedImage.TYPE_INT_RGB)
        val g = result.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            // A picture with see-through parts (a PNG) is laid on white, as a JPEG cannot keep them.
            g.color = java.awt.Color.WHITE
            g.fillRect(0, 0, outW, outH)
            g.drawImage(decoded, AffineTransform.getScaleInstance(scale, scale).apply { concatenate(upright(orientation, w, h)) }, null)
        } finally {
            g.dispose()
        }

        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        try {
            val params = writer.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = quality / 100f
            }
            ImageIO.createImageOutputStream(out).use { stream ->
                writer.output = stream
                // No metadata given: the writer adds only its JFIF header.
                writer.write(null, IIOImage(result, null, null), params)
            }
        } finally {
            writer.dispose()
        }
    }

    /** The turn and mirror that show a [w] × [h] picture stored with EXIF [orientation] the right way up. */
    private fun upright(orientation: Int, w: Int, h: Int): AffineTransform = when (orientation) {
        2 -> AffineTransform(-1.0, 0.0, 0.0, 1.0, w.toDouble(), 0.0)
        3 -> AffineTransform(-1.0, 0.0, 0.0, -1.0, w.toDouble(), h.toDouble())
        4 -> AffineTransform(1.0, 0.0, 0.0, -1.0, 0.0, h.toDouble())
        5 -> AffineTransform(0.0, 1.0, 1.0, 0.0, 0.0, 0.0)
        6 -> AffineTransform(0.0, 1.0, -1.0, 0.0, h.toDouble(), 0.0)
        7 -> AffineTransform(0.0, -1.0, -1.0, 0.0, h.toDouble(), w.toDouble())
        8 -> AffineTransform(0.0, -1.0, 1.0, 0.0, 0.0, w.toDouble())
        else -> AffineTransform()
    }

    /**
     * The orientation in a JPEG's EXIF block (1 to 8), or 1 when there is none: the segments before the image data are
     * walked to the APP1 "Exif" one, and its first IFD searched for tag 0x0112.
     */
    internal fun exifOrientation(b: ByteArray): Int {
        fun u8(i: Int) = b[i].toInt() and 0xFF
        if (b.size < 4 || u8(0) != 0xFF || u8(1) != 0xD8) return 1
        var at = 2
        while (at + 4 <= b.size && u8(at) == 0xFF) {
            val marker = u8(at + 1)
            if (marker == 0xDA || marker == 0xD9) return 1
            val length = (u8(at + 2) shl 8) or u8(at + 3)
            val start = at + 4
            if (marker == 0xE1 && start + 6 <= b.size && String(b, start, 6, Charsets.ISO_8859_1) == "Exif\u0000\u0000") {
                return runCatching { orientationIn(b, start + 6) }.getOrNull() ?: 1
            }
            at += 2 + length
        }
        return 1
    }

    private fun orientationIn(b: ByteArray, tiff: Int): Int? {
        fun u8(i: Int) = b[i].toInt() and 0xFF
        val big = when (String(b, tiff, 2, Charsets.ISO_8859_1)) {
            "MM" -> true
            "II" -> false
            else -> return null
        }
        fun u16(i: Int) = if (big) (u8(i) shl 8) or u8(i + 1) else u8(i) or (u8(i + 1) shl 8)
        fun u32(i: Int) = if (big) (u16(i) shl 16) or u16(i + 2) else u16(i) or (u16(i + 2) shl 16)
        val ifd = tiff + u32(tiff + 4)
        val count = u16(ifd)
        for (n in 0 until count) {
            val entry = ifd + 2 + n * 12
            if (u16(entry) == 0x0112) return u16(entry + 8).takeIf { it in 1..8 }
        }
        return null
    }
}
