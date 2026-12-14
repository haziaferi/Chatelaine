package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.sync.SyncFolder

/**
 * A file the person picked: its [name] as the system shows it, and its [source], opened afresh for each read, so a
 * large backup is never held whole. Opening it throws when the file can no longer be read.
 */
class PickedFile(val name: String, val source: ByteSource)

/** How a picked folder meets another: the [Same] folder, [Inside] it, or [Contains] it. */
enum class FolderClash { Same, Inside, Contains }

/**
 * How [picked] meets [other], given each as a list of path parts from a common root (null: they are apart). Parts are
 * compared as they are; the platform puts them in one form first (a canonical path, a tree's document id).
 */
fun clashOf(picked: List<String>, other: List<String>): FolderClash? = when {
    picked == other -> FolderClash.Same
    picked.size > other.size && picked.subList(0, other.size) == other -> FolderClash.Inside
    other.size > picked.size && other.subList(0, picked.size) == picked -> FolderClash.Contains
    else -> null
}

/**
 * The platform's pickers and folders (settings.md W2): a folder is kept as a reference the platform understands (a
 * path on Windows, a tree URI on the phone), and opened through [folder] for the sync and the backups.
 */
interface PlatformFiles {
    /** The system's folder picker; the picked folder's reference, or null when nothing was picked. */
    suspend fun pickFolder(): String?

    /** The system's file picker for a backup (`.zip`); null when nothing was picked. */
    suspend fun pickBackupZip(): PickedFile?

    /** The system's picker for a photo (R41): the phone's gallery, a picture file on Windows; null when none was picked. */
    suspend fun pickPhoto(): PickedFile? = null

    /**
     * [source] made into the photo file the app keeps (R41): upright, at most 2048 px on its longest side, a JPEG with
     * no EXIF. Throws IllegalArgumentException when it is not a picture.
     */
    suspend fun shrinkPhoto(source: ByteSource): ByteArray = throw UnsupportedOperationException("no photo shrink here")

    /** The folder [ref] names. Throws when it cannot be opened (gone, or its permission withdrawn). */
    fun folder(ref: String): SyncFolder

    /** The folder [ref] names as the person knows it: its own name. */
    fun displayName(ref: String): String

    /** [ref] is no longer the sync or the backup folder: the access kept for it can go (the phone's grant). */
    fun release(ref: String) {}

    /**
     * Whether [picked] is the [other] folder, inside it, or holds it: by tree document id within one provider on the
     * phone, by canonical path on Windows; null when they are apart. The base rule knows only identical references.
     */
    fun clash(picked: String, other: String): FolderClash? = if (picked == other) FolderClash.Same else null
}

/** No pickers and no folders: for a session that never picks one (most tests). */
object NoPlatformFiles : PlatformFiles {
    override suspend fun pickFolder(): String? = null
    override suspend fun pickBackupZip(): PickedFile? = null
    override fun folder(ref: String): SyncFolder = throw IllegalStateException("no folders here: $ref")
    override fun displayName(ref: String): String = ref
}
