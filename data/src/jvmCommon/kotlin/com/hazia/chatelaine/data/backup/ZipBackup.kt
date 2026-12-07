package com.hazia.chatelaine.data.backup

import com.hazia.chatelaine.data.blob.sha256Hex
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * [BackupArchive] on `java.util.zip`. Entry times are fixed, so the same entries give the same bytes. The records are
 * deflated; `blobs/` entries are stored as they are, since photo files are already compressed.
 */
object ZipBackup : BackupArchive {
    private const val FIXED_TIME = 315_532_800_000L // 1980-01-01, the earliest a zip can hold
    private const val BLOBS = "blobs/"

    override fun pack(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in entries) {
                val entry = ZipEntry(name).apply { time = FIXED_TIME }
                if (name.startsWith(BLOBS)) {
                    entry.method = ZipEntry.STORED
                    entry.size = bytes.size.toLong()
                    entry.compressedSize = bytes.size.toLong()
                    entry.crc = CRC32().apply { update(bytes) }.value
                }
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private const val RECORDS = "records.jsonl"
    private const val PURGES = "purges.jsonl"

    /**
     * The entries of [zip]; empty when it is damaged or cut short: any [IOException] while reading the record files
     * or the archive's structure, or no end-of-directory record at its end (a zip cut between two entries still reads,
     * entry by entry, but is not whole). Also empty when any entry is not one a backup holds. No name from the archive
     * is ever used as a key: the two record files get their own constant names, and a blob's key is the SHA-256 of
     * its bytes. So a name with `..`, a folder or any other file means "not a backup". A photo whose bytes are damaged
     * (a checksum error, or bytes that no longer match its name) is left out, and the rest of the backup still
     * restores.
     */
    override fun unpack(zip: ByteArray): Map<String, ByteArray> {
        if (!hasEndRecord(zip)) return emptyMap()
        val entries = LinkedHashMap<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(zip)).use { input ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    val name = entry.name
                    if (name.contains("..")) return emptyMap()
                    if (name == RECORDS || name == PURGES) {
                        entries[name] = input.readBytes()
                        continue
                    }
                    if (!name.startsWith(BLOBS)) return emptyMap()
                    val bytes = try {
                        input.readBytes()
                    } catch (_: ZipException) {
                        continue
                    }
                    if (BLOBS + sha256Hex(bytes) == name) entries[name] = bytes
                }
            }
        } catch (_: IOException) {
            return emptyMap()
        }
        return entries
    }

    /** The "end of central directory" signature (PK 05 06) in the last 22 bytes plus a comment of up to 64 KiB. */
    private fun hasEndRecord(zip: ByteArray): Boolean {
        val first = maxOf(0, zip.size - 22 - 65_535)
        for (i in zip.size - 22 downTo first) {
            if (zip[i] == 0x50.toByte() && zip[i + 1] == 0x4b.toByte() && zip[i + 2] == 0x05.toByte() && zip[i + 3] == 0x06.toByte()) return true
        }
        return false
    }
}
