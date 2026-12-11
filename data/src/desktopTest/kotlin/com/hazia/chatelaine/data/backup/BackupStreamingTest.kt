package com.hazia.chatelaine.data.backup

import com.hazia.chatelaine.data.blob.BlobStore
import com.hazia.chatelaine.data.io.ByteInput
import com.hazia.chatelaine.data.io.ByteOutput
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.data.sync.World
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Backups and restores hold one photo's bytes at a time (stage 3, decision 3): with photos from the app's own camera a
 * backup grows to hundreds of megabytes, more than a phone app may hold in memory. The photos here are made up as they
 * are read, so the test itself holds none of them whole.
 */
class BackupStreamingTest {

    private val dir = Files.createTempDirectory("chatelaine-streaming").toFile().also { it.deleteOnExit() }
    private val world = World(dir, seed = 1)
    private val targetDir = Files.createTempDirectory(dir.toPath(), "target")

    @AfterTest
    fun close() = world.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    /** 300 photos of 2 MB: 600 MB, more than the test's heap, so a backup that held them all could not finish. */
    @Test
    fun packHoldsOnePhotoAtATime() {
        val device = world.Device("A")
        val store = MadeUpPhotos(size = 2 * MB)
        val hashes = (1..300).map { store.add(it) }
        run {
            val item = device.inventory.addItem("crate")
            hashes.forEach { device.inventory.addPhoto(item, null, it) }
        }
        val sink = CountingFolder()
        val backup = Backup(device.db, store, device.clock, ZipBackup, wallMillis = { 0 })

        val name = run { backup.write(sink, 0) }

        assertEquals(1, sink.written.size, "one backup file")
        assertTrue(sink.written.getValue(name!!) > 300L * 2 * MB, "every photo went into it")
        assertEquals(1, store.mostOpen, "photos open at once")
    }

    /** A restore reads the zip as a stream and stores each photo as it comes, never a whole one in memory. */
    @Test
    fun restoreReadsOnePhotoAtATime() {
        val device = world.Device("A")
        val store = MadeUpPhotos(size = 2 * MB)
        val hashes = (1..20).map { store.add(it) }
        run {
            val item = device.inventory.addItem("crate")
            hashes.forEach { device.inventory.addPhoto(item, null, it) }
        }
        val folder = DirectorySyncFolder(targetDir)
        val name = run { Backup(device.db, store, device.clock, ZipBackup, wallMillis = { 0 }).write(folder, 0) }!!
        val other = world.Device("B")
        val kept = HashingStore()
        val noWholeReads = object : SyncFolder by folder {
            override fun read(path: String): ByteArray? = fail("the backup was read whole")
        }

        run { Backup(other.db, kept, other.clock, ZipBackup, wallMillis = { 0 }).restore(ByteSource { noWholeReads.open(name)!! }) }

        assertEquals(hashes.toSet(), kept.stored.keys, "every photo stored")
        assertTrue(kept.stored.values.all { it == 2L * MB }, "each photo whole")
        assertEquals(1, kept.mostWriting, "photos written at once")
    }

    /** A photo that cannot be read partway through a backup leaves the last backup as it was, and no part file. */
    @Test
    fun backupOfAFolderThatFailsMidwayLeavesNoPartFile() {
        val device = world.Device("A")
        val store = MadeUpPhotos(size = 64 * 1024)
        val hashes = (1..5).map { store.add(it) }
        run {
            val item = device.inventory.addItem("crate")
            hashes.forEach { device.inventory.addPhoto(item, null, it) }
        }
        val folder = DirectorySyncFolder(targetDir)
        val backup = Backup(device.db, store, device.clock, ZipBackup, wallMillis = { 0 })
        val name = run { backup.write(folder, 0) }!!
        val before = folder.read(name)!!

        store.failAfter = store.opens + 8 // past the checks, into the zip
        assertFailsWith<IOException> { run { backup.write(folder, 0) } }

        assertEquals(listOf(name), targetDir.toFile().list()!!.toList(), "no part file beside it")
        assertTrue(before.contentEquals(folder.read(name)!!), "the last backup is as it was")
    }

    /** Photos made from a number as they are read; each one's name is the hash of what it reads as. */
    private class MadeUpPhotos(private val size: Int) : BlobStore {
        private val seeds = mutableMapOf<String, Int>()
        private var open = 0
        var mostOpen = 0
            private set
        var opens = 0
            private set
        var failAfter = Int.MAX_VALUE

        fun add(seed: Int): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            stream(seed).use { while (true) { val n = it.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) } }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            seeds[hash] = seed
            return hash
        }

        override fun open(name: String): ByteInput? {
            val seed = seeds[name] ?: return null
            if (++opens > failAfter) throw IOException("the photo could not be read")
            open++
            mostOpen = maxOf(mostOpen, open)
            val inner = stream(seed)
            return object : ByteInput {
                override fun read(buffer: ByteArray) = inner.read(buffer)
                override fun close() { open-- }
            }
        }

        /** [size] bytes: the seed in the first four, then a pattern. */
        private fun stream(seed: Int): ByteInput = object : ByteInput {
            private var at = 0
            override fun read(buffer: ByteArray): Int {
                if (at >= size) return -1
                val n = minOf(buffer.size, size - at)
                for (i in 0 until n) {
                    val p = at + i
                    buffer[i] = if (p < 4) (seed shr (8 * p)).toByte() else (p * 31 + p / 997).toByte()
                }
                at += n
                return n
            }
            override fun close() {}
        }

        override fun read(name: String): ByteArray? = fail("a photo was read whole")
        override fun write(name: String, bytes: ByteArray) = fail("a photo was written whole")
        override fun size(name: String): Long? = if (name in seeds) size.toLong() else null
        override fun delete(name: String) { seeds.remove(name) }
        override fun list(): List<String> = seeds.keys.toList()
    }

    /** Keeps only each stored photo's length, checked against its name as it streams in. */
    private class HashingStore : BlobStore {
        val stored = mutableMapOf<String, Long>()
        private var writing = 0
        var mostWriting = 0
            private set

        override fun writeFrom(name: String, input: ByteInput): Boolean {
            writing++
            mostWriting = maxOf(mostWriting, writing)
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(64 * 1024)
                var length = 0L
                while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n); length += n }
                if (digest.digest().joinToString("") { "%02x".format(it) } != name) return false
                stored[name] = length
                return true
            } finally {
                writing--
            }
        }

        override fun open(name: String): ByteInput? = null
        override fun read(name: String): ByteArray? = fail("a photo was read whole")
        override fun write(name: String, bytes: ByteArray) = fail("a photo was written whole")
        override fun size(name: String): Long? = stored[name]
        override fun delete(name: String) { stored.remove(name) }
        override fun list(): List<String> = stored.keys.toList()
    }

    /** A folder that counts what a backup streams into it and keeps none of it. */
    private class CountingFolder : SyncFolder {
        val written = mutableMapOf<String, Long>()
        override fun list(dir: String): List<String> = written.keys.toList()
        override fun size(path: String): Long? = written[path]
        override fun read(path: String): ByteArray? = fail("the backup was read whole")
        override fun replace(path: String, bytes: ByteArray) = fail("the backup was written whole")
        override fun delete(path: String) { written.remove(path) }
        override fun replaceWith(path: String, write: (ByteOutput) -> Unit) {
            var total = 0L
            write(object : ByteOutput {
                override fun write(buffer: ByteArray, count: Int) { total += count }
                override fun close() {}
            })
            written[path] = total
        }
    }

    private companion object {
        const val MB = 1024 * 1024
    }
}
