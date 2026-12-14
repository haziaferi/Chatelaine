package com.hazia.chatelaine

import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.asByteInput
import com.hazia.chatelaine.data.io.asInputStream
import com.hazia.chatelaine.photo.DesktopJpegShrink
import java.io.ByteArrayOutputStream
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.ui.FolderClash
import com.hazia.chatelaine.ui.PickedFile
import com.hazia.chatelaine.ui.PlatformFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.withContext
import java.awt.Component
import java.io.File
import java.io.IOException
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/**
 * Windows' pickers and folders (settings.md W2): the system's folder picker (directories only) and its file picker
 * for a `.zip`, over [parent], the app's window; a folder is a [DirectorySyncFolder] on its path.
 */
class DesktopFiles(private val parent: () -> Component?) : PlatformFiles {

    override suspend fun pickFolder(): String? = withContext(Dispatchers.Swing) {
        val chooser = JFileChooser().apply { fileSelectionMode = JFileChooser.DIRECTORIES_ONLY }
        if (chooser.showOpenDialog(parent()) == JFileChooser.APPROVE_OPTION) chooser.selectedFile?.path else null
    }

    override suspend fun pickBackupZip(): PickedFile? {
        val file = withContext(Dispatchers.Swing) {
            val chooser = JFileChooser().apply {
                fileSelectionMode = JFileChooser.FILES_ONLY
                fileFilter = FileNameExtensionFilter("ZIP", "zip")
            }
            if (chooser.showOpenDialog(parent()) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
        } ?: return null
        return withContext(Dispatchers.IO) {
            val source = ByteSource { file.inputStream().asByteInput() }
            // Opened once now, so a file that cannot be read is said to be so before the restore begins.
            source.open().close()
            PickedFile(file.name, source)
        }
    }

    override suspend fun pickPhoto(): PickedFile? {
        val file = withContext(Dispatchers.Swing) {
            val chooser = JFileChooser().apply {
                fileSelectionMode = JFileChooser.FILES_ONLY
                fileFilter = FileNameExtensionFilter("JPEG, PNG", "jpg", "jpeg", "png")
            }
            if (chooser.showOpenDialog(parent()) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
        } ?: return null
        return PickedFile(file.name, ByteSource { file.inputStream().asByteInput() })
    }

    override suspend fun shrinkPhoto(source: ByteSource): ByteArray = withContext(Dispatchers.IO) {
        ByteArrayOutputStream().also { out ->
            source.open().asInputStream().use { DesktopJpegShrink.shrink(it, out) }
        }.toByteArray()
    }

    /** The folder on [ref]'s path; one that is not there (a drive gone, a folder moved) throws. */
    override fun folder(ref: String): SyncFolder {
        val dir = File(ref)
        if (!dir.isDirectory) throw IOException("$ref is not a folder here")
        return DirectorySyncFolder(dir.toPath())
    }

    override fun displayName(ref: String): String = File(ref).name.ifEmpty { ref }

    /**
     * By canonical path, part by part (Windows compares parts without case): the same path, or one under the other
     * (a prefix of whole parts, so `Backups2` is not inside `Backups`).
     */
    override fun clash(picked: String, other: String): FolderClash? {
        val p = File(picked).canonicalFile.toPath()
        val o = File(other).canonicalFile.toPath()
        return when {
            p == o -> FolderClash.Same
            p.startsWith(o) -> FolderClash.Inside
            o.startsWith(p) -> FolderClash.Contains
            else -> null
        }
    }
}
