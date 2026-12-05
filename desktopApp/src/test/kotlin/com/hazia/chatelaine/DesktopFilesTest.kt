package com.hazia.chatelaine

import com.hazia.chatelaine.ui.FolderClash
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Settings decision 12 on Windows: folders compared by canonical path, by whole parts. */
class DesktopFilesTest {

    @Test
    fun theSameFolderAndOneInsideTheOtherBothWays() {
        val root = Files.createTempDirectory("chatelaine-folders").toFile()
        try {
            val sync = File(root, "Sync").apply { mkdirs() }
            val inner = File(sync, "Backups").apply { mkdirs() }
            val sibling = File(root, "Sync2").apply { mkdirs() }
            val files = DesktopFiles { null }
            assertEquals(FolderClash.Same, files.clash(File(inner, "..").path, sync.path))
            assertEquals(FolderClash.Inside, files.clash(inner.path, sync.path))
            assertEquals(FolderClash.Contains, files.clash(sync.path, inner.path))
            assertNull(files.clash(sibling.path, sync.path))
        } finally {
            root.deleteRecursively()
        }
    }
}
