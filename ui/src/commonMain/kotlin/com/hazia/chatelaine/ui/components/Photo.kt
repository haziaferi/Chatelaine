package com.hazia.chatelaine.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The picture in [bytes] (a stored photo's JPEG), or null when it does not decode: whole, or, with [shortSide], made
 * smaller as it is read, its shorter side still at least that many pixels. A stored photo is up to 2048 px long, about
 * 12 MB as pixels; a thumbnail asks for the size it draws.
 */
expect fun decodePhoto(bytes: ByteArray, shortSide: Int? = null): ImageBitmap?

/**
 * The picture of [hash], read off the main thread; null while its file is not here or it does not decode. [shortSide]
 * as [decodePhoto] takes it.
 */
@Composable
internal fun rememberPicture(hash: String, present: Boolean, photoBytes: (String) -> ByteArray?, shortSide: Int? = null): ImageBitmap? {
    val image by produceState<ImageBitmap?>(null, hash, present, shortSide) {
        value = if (!present) null else withContext(Dispatchers.Default) { photoBytes(hash)?.let { decodePhoto(it, shortSide) } }
    }
    return image
}
