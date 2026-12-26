package com.hazia.chatelaine.ui.photo

import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.data.io.readAll
import com.hazia.chatelaine.ui.PickedFile
import com.hazia.chatelaine.ui.PlatformFiles
import com.hazia.chatelaine.ui.settings.FakeFiles

/**
 * The photo picker and shrink as a test answers them: [next] is what the next pick returns (null: nothing picked);
 * [picks] counts the picks; [onShrink] runs as each shrink starts. The shrink refuses bytes starting "text" (not a picture) and marks what it kept "small:".
 */
class PhotoFakeFiles : PlatformFiles by FakeFiles() {
    @Volatile var next: ByteArray? = null
    @Volatile var picks = 0
    @Volatile var onShrink: () -> Unit = {}
    val shrunk: MutableList<ByteArray> = java.util.Collections.synchronizedList(mutableListOf())

    override suspend fun pickPhoto(): PickedFile? {
        picks++
        return next?.let { b -> PickedFile("in.jpg", ByteSource { bytesInput(b) }) }
    }

    override suspend fun shrinkPhoto(source: ByteSource): ByteArray {
        onShrink()
        val raw = source.open().readAll()
        require(!String(raw).startsWith("text")) { "not a picture" }
        shrunk += raw
        return "small:".toByteArray() + raw
    }
}
