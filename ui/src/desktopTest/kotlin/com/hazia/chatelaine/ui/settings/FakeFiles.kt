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

    /** The next zip picked cannot be read (a locked file): the pick throws. */
    @Volatile var zipUnreadable = false

    /** The folders let go of, in order. */
    val released: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    override suspend fun pickFolder(): String? = nextFolder
    override suspend fun pickBackupZip(): PickedFile? =
        if (zipUnreadable) throw IOException("the file is locked") else nextZip

    override fun release(ref: String) {
        released += ref
    }

    /** Folders that open and list, but refuse every write (a sync into them fails). */
    val writeFails: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /**
     * While set, a sync round waits for it: every write, and every listing below the folder's top (the top is what a
     * pick lists to see that the folder opens).
     */
    @Volatile var roundGate: java.util.concurrent.CountDownLatch? = null

    private fun held() {
        roundGate?.await(10, java.util.concurrent.TimeUnit.SECONDS)
    }

    override fun folder(ref: String): SyncFolder {
        if (ref in unreadable) return Unreadable(ref)
        val dir = DirectorySyncFolder(File(ref).toPath())
        return object : SyncFolder by dir {
            override fun list(dir2: String): List<String> {
                if (dir2.isNotEmpty()) held()
                return dir.list(dir2)
            }

            override fun sizes(dir2: String): Map<String, Long?> = list(dir2).associateWith { null }

            override fun replace(path: String, bytes: ByteArray) {
                held()
                if (ref in writeFails) throw IOException("$ref refuses writes")
                dir.replace(path, bytes)
            }
        }
    }

    override fun displayName(ref: String): String = File(ref).name

    /** As Windows does: by canonical path, part by part. */
    override fun clash(picked: String, other: String): com.hazia.chatelaine.ui.FolderClash? {
        val p = File(picked).canonicalFile.toPath()
        val o = File(other).canonicalFile.toPath()
        return when {
            p == o -> com.hazia.chatelaine.ui.FolderClash.Same
            p.startsWith(o) -> com.hazia.chatelaine.ui.FolderClash.Inside
            o.startsWith(p) -> com.hazia.chatelaine.ui.FolderClash.Contains
            else -> null
        }
    }

    private class Unreadable(private val ref: String) : SyncFolder {
        private fun gone(): Nothing = throw IOException("$ref can't be read")
        override fun list(dir: String): List<String> = gone()
        override fun size(path: String): Long? = gone()
        override fun read(path: String): ByteArray? = gone()
        override fun replace(path: String, bytes: ByteArray) = gone()
        override fun delete(path: String) = gone()
    }
}
