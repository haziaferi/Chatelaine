package com.hazia.chatelaine.data.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ZipBackupTest {
    private val photo = byteArrayOf(1, 2, 3)
    private val hash = java.security.MessageDigest.getInstance("SHA-256").digest(photo).joinToString("") { "%02x".format(it) }
    private val good = mapOf(
        "records.jsonl" to "r".encodeToByteArray(),
        "purges.jsonl" to "p".encodeToByteArray(),
        "blobs/$hash" to photo,
    )

    @Test
    fun theThreeKindsOfEntryRoundTrip() {
        val back = ZipBackup.unpack(ZipBackup.pack(good))
        assertEquals(good.keys, back.keys)
        good.forEach { (name, bytes) -> assertTrue(bytes.contentEquals(back.getValue(name)), name) }
    }

    @Test
    fun anEntryNameABackupNeverHoldsMeansNotABackup() {
        for (bad in listOf("../evil", "blobs/../../evil", "/etc/passwd", "notes.txt", "records.jsonl/")) {
            assertEquals(emptyMap(), ZipBackup.unpack(ZipBackup.pack(good + (bad to byteArrayOf(9)))), bad)
        }
    }

    /** A photo whose bytes do not match its name is left out; the rest of the backup still reads. */
    @Test
    fun aPhotoThatDoesNotMatchItsNameIsLeftOut() {
        val wrongHash = "b".repeat(64)
        for (bad in listOf("blobs/", "blobs/${hash}x", "blobs/$wrongHash")) {
            assertEquals(good.keys, ZipBackup.unpack(ZipBackup.pack(good + (bad to byteArrayOf(9)))).keys, bad)
        }
    }

    /** A photo damaged inside the zip (its checksum fails) is left out; the records still restore. */
    @Test
    fun aDamagedPhotoIsLeftOut() {
        val damaged = ByteArray(64) { 0x7A }
        val damagedHash = java.security.MessageDigest.getInstance("SHA-256").digest(damaged).joinToString("") { "%02x".format(it) }
        val zip = ZipBackup.pack(good + ("blobs/$damagedHash" to damaged))
        val at = (0..zip.size - 64).first { i -> (0 until 64).all { zip[i + it] == 0x7A.toByte() } }
        zip[at + 10] = 0x7B

        val back = ZipBackup.unpack(zip)

        assertEquals(good.keys, back.keys)
    }
}
