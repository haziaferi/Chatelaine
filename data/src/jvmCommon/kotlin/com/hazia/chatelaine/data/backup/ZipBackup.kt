package com.hazia.chatelaine.data.backup

import com.hazia.chatelaine.data.blob.BlobName
import com.hazia.chatelaine.data.io.BUFFER
import com.hazia.chatelaine.data.io.ByteInput
import com.hazia.chatelaine.data.io.ByteOutput
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.asByteInput
import com.hazia.chatelaine.data.io.asInputStream
import com.hazia.chatelaine.data.io.asOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * [BackupArchive] on `java.util.zip`, as streams. Entry times are fixed, so the same entries give the same bytes. The
 * records are deflated; `blobs/` entries are stored as they are, since photo files are already compressed.
 */
object ZipBackup : BackupArchive {
    private const val FIXED_TIME = 315_532_800_000L // 1980-01-01, the earliest a zip can hold
    private const val BLOBS = "blobs/"
    private const val RECORDS = "records.jsonl"
    private const val PURGES = "purges.jsonl"

    override fun pack(out: ByteOutput, entries: List<ArchiveEntry>) {
        val zip = ZipOutputStream(out.asOutputStream())
        val buffer = ByteArray(BUFFER)
        for (entry in entries) {
            val zipEntry = ZipEntry(entry.name).apply { time = FIXED_TIME }
            if (entry.name.startsWith(BLOBS)) {
                // A stored entry needs its size and checksum ahead of its bytes: one read for them, one to write.
                val crc = CRC32()
                var size = 0L
                (entry.open() ?: continue).use { input ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        crc.update(buffer, 0, n)
                        size += n
                    }
                }
                zipEntry.method = ZipEntry.STORED
                zipEntry.size = size
                zipEntry.compressedSize = size
                zipEntry.crc = crc.value
            }
            (entry.open() ?: continue).use { input ->
                zip.putNextEntry(zipEntry)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    zip.write(buffer, 0, n)
                }
                zip.closeEntry()
            }
        }
        zip.finish()
        zip.flush()
    }

    /**
     * The record files and photo names of [source]; null when it is damaged or cut short: any [IOException] while
     * reading the record files or the archive's structure, or no end-of-directory record at its end (a zip cut between
     * two entries still reads, entry by entry, but is not whole). Also null when any entry is not one a backup holds:
     * a name with `..`, a folder, a photo named other than by a hash, or any other file. No name from the archive is
     * used as a path: the two record files get their own constant names, and a photo is stored under the SHA-256 of
     * its bytes. A photo's bytes are skipped here, not checked: [eachBlob] checks them as it reads.
     */
    override fun index(source: ByteSource): ArchiveIndex? {
        var records: ByteArray? = null
        var purges: ByteArray? = null
        val blobs = mutableListOf<String>()
        val tail = TailKeeper(source.open().asInputStream())
        try {
            tail.use { raw ->
                val input = ZipInputStream(raw)
                while (true) {
                    val entry = input.nextEntry ?: break
                    val name = entry.name
                    when {
                        name.contains("..") -> return null
                        name == RECORDS -> records = input.readBytes()
                        name == PURGES -> purges = input.readBytes()
                        name.startsWith(BLOBS) -> {
                            // A photo not named by a hash is left out, as one whose bytes do not match its name is.
                            if (BlobName.isValid(name.removePrefix(BLOBS))) blobs += name.removePrefix(BLOBS)
                            drainEntry(input)
                        }
                        else -> return null
                    }
                }
                raw.drain()
            }
        } catch (_: IOException) {
            return null
        }
        if (!tail.hasEndRecord()) return null
        return ArchiveIndex(records, purges, blobs)
    }

    override fun eachBlob(source: ByteSource, each: (hash: String, ByteInput) -> Unit) {
        ZipInputStream(source.open().asInputStream()).use { input ->
            while (true) {
                val entry = try {
                    input.nextEntry
                } catch (_: ZipException) {
                    return
                } ?: break
                val hash = entry.name.removePrefix(BLOBS).takeIf { entry.name.startsWith(BLOBS) && BlobName.isValid(it) }
                try {
                    if (hash != null) each(hash, NotClosing(input).asByteInput())
                    // Read to its end here, so a damaged entry [each] did not want never stops the move to the next.
                    drainEntry(input)
                } catch (_: ZipException) {
                    // Damaged (a checksum error): left out; the store kept nothing of it.
                }
            }
        }
    }

    /** Reads the rest of the current entry, which checks its checksum; a damaged one is passed over. */
    private fun drainEntry(input: ZipInputStream) {
        try {
            val buffer = ByteArray(BUFFER)
            while (input.read(buffer) >= 0) Unit
        } catch (_: ZipException) {
            // A damaged photo: eachBlob skips it; the rest of the backup still restores.
        }
    }

    /** Hands [input] on without closing it when the entry's reader is done: the zip goes on to its next entry. */
    private class NotClosing(input: InputStream) : FilterInputStream(input) {
        override fun close() {}
    }

    /**
     * Passes a stream through, keeping its last 22 + 65,535 bytes: where a zip's "end of central directory" record
     * stands (22 bytes plus a comment of up to 64 KiB).
     */
    private class TailKeeper(input: InputStream) : FilterInputStream(input) {
        private val keep = ByteArray(22 + 65_535)
        private var size = 0 // bytes in keep, up to keep.size
        private var at = 0 // where the next byte goes

        override fun read(): Int = super.read().also { if (it >= 0) put(byteArrayOf(it.toByte()), 0, 1) }

        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) put(b, off, it) }

        override fun skip(n: Long): Long {
            // Read rather than skipped, so the tail sees every byte.
            val buffer = ByteArray(BUFFER)
            var left = n
            while (left > 0) {
                val r = read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
                if (r < 0) break
                left -= r
            }
            return n - left
        }

        /** Reads what the zip reader left: the central directory and the end record. */
        fun drain() {
            val buffer = ByteArray(BUFFER)
            while (read(buffer, 0, buffer.size) >= 0) Unit
        }

        private fun put(b: ByteArray, off: Int, len: Int) {
            // Only the last keep.size bytes of a long read can matter.
            var from = off + maxOf(0, len - keep.size)
            val end = off + len
            while (from < end) {
                val n = minOf(end - from, keep.size - at)
                b.copyInto(keep, at, from, from + n)
                at = (at + n) % keep.size
                size = minOf(keep.size, size + n)
                from += n
            }
        }

        /** The "end of central directory" signature (PK 05 06) at least 22 bytes before the end. */
        fun hasEndRecord(): Boolean {
            val last = ByteArray(size) { keep[(at - size + it + keep.size) % keep.size] }
            for (i in last.size - 22 downTo 0) {
                if (last[i] == 0x50.toByte() && last[i + 1] == 0x4b.toByte() && last[i + 2] == 0x05.toByte() && last[i + 3] == 0x06.toByte()) return true
            }
            return false
        }
    }
}
