package com.hazia.chatelaine

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Where the Windows app keeps its data, and one app per data folder. */
class DesktopDirsTest {

    @Test
    fun dataDirOverrideWins() {
        val env = mapOf("CHATELAINE_DATA_DIR" to "D:/scratch/data", "LOCALAPPDATA" to "D:/AppData/Local")
        assertEquals(File("D:/scratch/data"), desktopDataDir(env, home = "D:/profile"))
    }

    @Test
    fun dataDirUnderLocalAppData() {
        val env = mapOf("LOCALAPPDATA" to "D:/AppData/Local")
        assertEquals(File("D:/AppData/Local", "Chatelaine"), desktopDataDir(env, home = "D:/profile"))
    }

    @Test
    fun dataDirFallsBackToHome() {
        assertEquals(File("/srv/profile", ".chatelaine"), desktopDataDir(emptyMap(), home = "/srv/profile"))
        // A blank variable counts as unset.
        assertEquals(File("/srv/profile", ".chatelaine"), desktopDataDir(mapOf("CHATELAINE_DATA_DIR" to " "), "/srv/profile"))
    }

    @Test
    fun secondInstanceIsRefused() {
        val dir = Files.createTempDirectory("chatelaine-lock").toFile()
        try {
            val first = assertNotNull(lockSingleInstance(dir))
            assertNull(lockSingleInstance(dir))
            first.close()
            // Once the first lets go, the next start may open the data.
            lockSingleInstance(dir).let { assertNotNull(it) }.close()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun anotherProcessHoldingTheLockRefusesThisOne() {
        val dir = Files.createTempDirectory("chatelaine-lock").toFile()
        val java = File(System.getProperty("java.home"), "bin/java").path
        val child = ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), LockHolder::class.java.name, dir.path)
            .redirectErrorStream(true)
            .start()
        try {
            // Lines the JVM may print first (such as "Picked up JAVA_TOOL_OPTIONS") are skipped; 30 s at most.
            assertTrue(saysHolding(child), "the child never said it holds the lock")
            assertTrue(startIn(dir) is Start.AlreadyOpen)
            child.outputStream.close() // the holder lets go and ends
            assertTrue(child.waitFor(30, TimeUnit.SECONDS))
            val start = startIn(dir)
            assertTrue(start is Start.Open)
            start.lock.close()
        } finally {
            child.destroyForcibly()
            dir.deleteRecursively()
        }
    }

    /** Reads [child]'s lines until [LockHolder.HOLDING], for 30 s at most; false when it ends or the time runs out. */
    private fun saysHolding(child: Process): Boolean {
        val lines = LinkedBlockingQueue<String>()
        thread(isDaemon = true) {
            child.inputStream.bufferedReader().forEachLine { lines.put(it) }
            lines.put(END_OF_OUTPUT)
        }
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
        while (true) {
            val left = until - System.nanoTime()
            if (left <= 0) return false
            when (lines.poll(left, TimeUnit.NANOSECONDS)) {
                null, END_OF_OUTPUT -> return false
                LockHolder.HOLDING -> return true
            }
        }
    }

    @Test
    fun anUnusableDataFolderIsSaidNotThrown() {
        val file = Files.createTempFile("chatelaine-not-a-folder", ".txt").toFile()
        try {
            // A folder that cannot be made: its parent is a file.
            val start = startIn(File(file, "data"))
            assertTrue(start is Start.Unusable)
            assertTrue(start.folder.endsWith("data"))
        } finally {
            file.delete()
        }
    }
}

/** Put after the child's last line; no line it prints looks like this. */
private const val END_OF_OUTPUT = "<end of output>"

/** A second process for [DesktopDirsTest]: takes the lock on args[0], says so, and holds it until stdin closes. */
object LockHolder {
    const val HOLDING = "holding"

    @JvmStatic
    fun main(args: Array<String>) {
        val lock = lockSingleInstance(File(args[0])) ?: error("not taken")
        println(HOLDING)
        System.out.flush()
        System.`in`.read()
        lock.close()
    }
}
