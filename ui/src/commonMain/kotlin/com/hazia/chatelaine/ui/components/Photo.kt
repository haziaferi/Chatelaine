package com.hazia.chatelaine.ui.components

import androidx.compose.ui.graphics.ImageBitmap

/** The picture in [bytes] (a stored photo's JPEG), or null when it does not decode. */
expect fun decodePhoto(bytes: ByteArray): ImageBitmap?
