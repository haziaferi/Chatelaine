package com.hazia.chatelaine

import java.awt.Component
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/** What the system's file window is asked for: its [title], the names it lists ([patterns]) and the [folder] it opens in. */
data class FileAsk(val title: String, val patterns: String, val folder: String?)

/**
 * Windows' own file window (R21, item.md P11), over [parent]: thumbnails, recent folders and the search box, none of
 * which Swing's has. It takes the patterns through the file name, the one way Java gives; a file of another kind can
 * still be named there, so what comes back is checked where it is read. Blocks until it closes; null when nothing was
 * picked. With no folder it opens where Windows last left it.
 */
internal fun systemFileDialog(parent: Component?, ask: FileAsk): File? {
    val dialog = FileDialog(parent as? Frame, ask.title, FileDialog.LOAD).apply {
        file = ask.patterns
        directory = ask.folder
    }
    try {
        dialog.isVisible = true
        return dialog.files.firstOrNull()
    } finally {
        dialog.dispose()
    }
}
