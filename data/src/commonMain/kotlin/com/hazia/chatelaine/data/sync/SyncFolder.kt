package com.hazia.chatelaine.data.sync

import com.hazia.chatelaine.data.io.ByteCollector
import com.hazia.chatelaine.data.io.ByteInput
import com.hazia.chatelaine.data.io.ByteOutput
import com.hazia.chatelaine.data.io.bytesInput

/**
 * The folder a file-sync tool keeps in step between devices, seen through `/`-separated relative paths.
 * Blocking: call it off the main thread.
 */
interface SyncFolder {
    /** The names of the files and directories directly under [dir], temporary files included; empty when [dir] does not exist. */
    fun list(dir: String): List<String>

    /**
     * What [list] gives for [dir], each name with its length in bytes when the listing itself tells it, else null (a
     * directory, or a length to be asked of [size]). For whoever compares many files: a folder whose every [size] is a
     * listing of its own (Android's) overrides this to answer them all with one.
     */
    fun sizes(dir: String): Map<String, Long?> = list(dir).associateWith { null }

    /** The file's length in bytes, or null when it does not exist. */
    fun size(path: String): Long?

    /** The whole file, or null when it does not exist. */
    fun read(path: String): ByteArray?

    /**
     * Replaces the file at [path] with [bytes] in one step: readers see the old file or the new one, never a mix.
     * The bytes go first to `TEMP_PREFIX + name` beside it, which a crash can leave behind; the exporter clears
     * those in its own directory, the backup those of its files, and the photo exchange those beside a whole file.
     */
    fun replace(path: String, bytes: ByteArray)

    fun delete(path: String)

    /** The file as a stream, or null when it does not exist. A folder on disk overrides this to read in pieces. */
    fun open(path: String): ByteInput? = read(path)?.let(::bytesInput)

    /**
     * As [replace], with the new file's bytes written by [write] into a stream, so a large file (a backup) never sits
     * in memory whole. When [write] throws, the old file stays and no part file is left. A folder on disk overrides
     * this to write in pieces.
     */
    fun replaceWith(path: String, write: (ByteOutput) -> Unit) {
        val bytes = ByteCollector().also(write).bytes()
        replace(path, bytes)
    }
}

internal const val TEMP_PREFIX = ".tmp-"

/** Where each device's files sit: `devices/<device-id>/log-<seq>.jsonl` and `snapshot-<seq>.jsonl`. */
internal object FolderLayout {
    const val DEVICES = "devices"
    private val SEGMENT = Regex("""log-(\d{6,})\.jsonl""")
    private val SNAPSHOT = Regex("""snapshot-(\d{6,})\.jsonl""")

    fun dir(device: String) = "$DEVICES/$device"
    fun segment(device: String, seq: Long) = "${dir(device)}/log-${pad(seq)}.jsonl"
    fun snapshot(device: String, seq: Long) = "${dir(device)}/snapshot-${pad(seq)}.jsonl"

    fun segmentSeq(name: String): Long? = SEGMENT.matchEntire(name)?.groupValues?.get(1)?.toLong()
    fun snapshotSeq(name: String): Long? = SNAPSHOT.matchEntire(name)?.groupValues?.get(1)?.toLong()

    private fun pad(seq: Long) = seq.toString().padStart(6, '0')
}
