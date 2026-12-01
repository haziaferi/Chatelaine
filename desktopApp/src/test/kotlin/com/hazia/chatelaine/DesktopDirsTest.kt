package com.hazia.chatelaine

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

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
}
