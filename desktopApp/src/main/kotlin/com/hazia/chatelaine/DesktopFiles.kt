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
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.i18n.EnStrings

/**
 * Windows' pickers and folders (settings.md W2): a folder picker (Swing's: Java has no way to the system's own) and
 * the system's file window for a `.zip` or a photo ([systemFileDialog]), over [parent], the app's window; a folder is a
 * [DirectorySyncFolder] on its path. A photo's window opens in the folder the last one came from, a backup's in the
 * backup folder, as [settings] keep them. [askFile] stands in for the window in tests.
 */
class DesktopFiles(
    private val settings: SettingsStore? = null,
    private val strings: () -> Strings = { EnStrings },
    private val askFile: ((FileAsk) -> File?)? = null,
    private val parent: () -> Component?,
) : PlatformFiles {

    override suspend fun pickFolder(): String? = withContext(Dispatchers.Swing) {
        val chooser = JFileChooser().apply { fileSelectionMode = JFileChooser.DIRECTORIES_ONLY }
        if (chooser.showOpenDialog(parent()) == JFileChooser.APPROVE_OPTION) chooser.selectedFile?.path else null
    }

    override suspend fun pickBackupZip(): PickedFile? {
        val file = pickFile(strings().restoreBackup, "*.zip", settings?.settings?.value?.backupFolder) ?: return null
        return withContext(Dispatchers.IO) {
            val source = ByteSource { file.inputStream().asByteInput() }
            // Opened once now, so a file that cannot be read is said to be so before the restore begins.
            source.open().close()
            PickedFile(file.name, source)
        }
    }

    override suspend fun pickPhoto(): PickedFile? {
        val last = settings?.settings?.value?.photoFolder
        val file = pickFile(strings().addPhotoTitle, "*.jpg;*.jpeg;*.png", last) ?: return null
        val folder = file.absoluteFile.parent
        if (settings != null && folder != last) {
            try {
                settings.update { it.copy(photoFolder = folder) }
            } catch (_: IOException) {
                // Only where the next window opens: no reason to lose the photo.
            }
        }
        return PickedFile(file.name, ByteSource { file.inputStream().asByteInput() })
    }

    /** The file window, opened in [folder] while it is there (a drive may be gone). */
    private suspend fun pickFile(title: String, patterns: String, folder: String?): File? {
        val there = withContext(Dispatchers.IO) { folder?.takeIf { File(it).isDirectory } }
        val ask = FileAsk(title.removeSuffix("…"), patterns, there)
        return withContext(Dispatchers.Swing) { if (askFile != null) askFile.invoke(ask) else systemFileDialog(parent(), ask) }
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
