package com.hazia.chatelaine.data.backup

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.blob.sha256Hex
import com.hazia.chatelaine.data.io.ByteCollector
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.data.io.copy

/** The zip of [entries], in memory: small archives in tests. */
fun BackupArchive.pack(entries: Map<String, ByteArray>): ByteArray =
    ByteCollector().also { out -> pack(out, entries.map { (name, bytes) -> ArchiveEntry(name) { bytesInput(bytes) } }) }.bytes()

/**
 * What a restore would take from [zip]: the record files, and each photo whose bytes match its name; empty when [zip]
 * is not a backup.
 */
fun BackupArchive.unpack(zip: ByteArray): Map<String, ByteArray> {
    val index = index(bytesSource(zip)) ?: return emptyMap()
    val entries = LinkedHashMap<String, ByteArray>()
    index.records?.let { entries["records.jsonl"] = it }
    index.purges?.let { entries["purges.jsonl"] = it }
    eachBlob(bytesSource(zip)) { hash, input ->
        val bytes = ByteCollector().also { out -> copy(input, out) }.bytes()
        if (sha256Hex(bytes) == hash) entries["blobs/$hash"] = bytes
    }
    return entries
}

suspend fun Backup.restore(zip: ByteArray) = restore(bytesSource(zip))

suspend fun Backup.rollBack(zip: ByteArray) = rollBack(bytesSource(zip))

suspend fun AppData.restore(zip: ByteArray) = restore(bytesSource(zip))
