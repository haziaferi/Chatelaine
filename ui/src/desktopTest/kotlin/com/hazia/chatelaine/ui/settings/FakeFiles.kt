package com.hazia.chatelaine.ui.settings

import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.ui.PickedFile
import com.hazia.chatelaine.ui.PlatformFiles
import java.io.File
import java.io.IOException

/**
 * The pickers as a test answers them: [nextFolder] and [nextZip] are what the next pick returns (null: nothing picked).
 * A folder is a directory by its path; one in [unreadable] throws on every read, as a folder gone or no longer
 * permitted does.
 */
class FakeFiles : PlatformFiles {
    @Volatile var nextFolder: String? = null
    @Volatile var nextZip: PickedFile? = null
    val unreadable: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    override suspend fun pickFolder(): String? = nextFolder
    override suspend fun pickBackupZip(): PickedFile? = nextZip

    override fun folder(ref: String): SyncFolder =
        if (ref in unreadable) Unreadable(ref) else DirectorySyncFolder(File(ref).toPath())

    override fun displayName(ref: String): String = File(ref).name

    private class Unreadable(private val ref: String) : SyncFolder {
        private fun gone(): Nothing = throw IOException("$ref can't be read")
        override fun list(dir: String): List<String> = gone()
        override fun size(path: String): Long? = gone()
        override fun read(path: String): ByteArray? = gone()
        override fun replace(path: String, bytes: ByteArray) = gone()
        override fun delete(path: String) = gone()
    }
}
