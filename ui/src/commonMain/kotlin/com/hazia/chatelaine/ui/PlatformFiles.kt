package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.sync.SyncFolder

/** A file the person picked: its [name] as the system shows it, and its [bytes]. */
class PickedFile(val name: String, val bytes: ByteArray)

/**
 * The platform's pickers and folders (settings.md W2): a folder is kept as a reference the platform understands (a
 * path on Windows, a tree URI on the phone), and opened through [folder] for the sync and the backups.
 */
interface PlatformFiles {
    /** The system's folder picker; the picked folder's reference, or null when nothing was picked. */
    suspend fun pickFolder(): String?

    /** The system's file picker for a backup (`.zip`); null when nothing was picked. */
    suspend fun pickBackupZip(): PickedFile?

    /** The folder [ref] names. Throws when it cannot be opened (gone, or its permission withdrawn). */
    fun folder(ref: String): SyncFolder

    /** The folder [ref] names as the person knows it: its own name. */
    fun displayName(ref: String): String

    /** [ref] is no longer the sync or the backup folder: the access kept for it can go (the phone's grant). */
    fun release(ref: String) {}

    /** [a] and [b] name the same folder: the same tree URI on the phone, the same canonical path on Windows. */
    fun sameFolder(a: String, b: String): Boolean = a == b
}

/** No pickers and no folders: for a session that never picks one (most tests). */
object NoPlatformFiles : PlatformFiles {
    override suspend fun pickFolder(): String? = null
    override suspend fun pickBackupZip(): PickedFile? = null
    override fun folder(ref: String): SyncFolder = throw IllegalStateException("no folders here: $ref")
    override fun displayName(ref: String): String = ref
}
