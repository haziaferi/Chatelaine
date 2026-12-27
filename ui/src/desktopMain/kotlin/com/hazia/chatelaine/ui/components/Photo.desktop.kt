package com.hazia.chatelaine.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

actual fun decodePhoto(bytes: ByteArray, shortSide: Int?): ImageBitmap? = runCatching {
    Image.makeFromEncoded(bytes).use { whole ->
        val scale = if (shortSide == null) 1f else shortSide.coerceAtLeast(1).toFloat() / minOf(whole.width, whole.height)
        if (scale >= 1f) return@use whole.toComposeImageBitmap()
        val width = (whole.width * scale).roundToInt()
        val height = (whole.height * scale).roundToInt()
        Surface.makeRasterN32Premul(width, height).use { surface ->
            // With mipmaps: without them a photo made ten times smaller shows speckles.
            surface.canvas.drawImageRect(
                whole, Rect.makeWH(whole.width.toFloat(), whole.height.toFloat()), Rect.makeWH(width.toFloat(), height.toFloat()),
                FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR), null, true,
            )
            surface.makeImageSnapshot().use { it.toComposeImageBitmap() }
        }
    }
}.getOrNull()
