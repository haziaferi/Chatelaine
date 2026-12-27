package com.hazia.chatelaine

import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.ui.FolderClash
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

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

    /** The photo window lists pictures and opens where the last photo came from, while that folder is there. */
    @Test
    fun aPhotoIsLookedForWhereTheLastOneWas() = runBlocking {
        val root = Files.createTempDirectory("chatelaine-photos").toFile()
        try {
            val settings = FileSettingsStore(File(root, "settings.json"))
            val album = File(root, "Album").apply { mkdirs() }
            val photo = File(album, "shelf.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val asked = mutableListOf<FileAsk>()
            val files = DesktopFiles(settings, askFile = { asked += it; photo }) { null }
            assertEquals("shelf.jpg", assertNotNull(files.pickPhoto()).name)
            assertEquals(FileAsk("Add a photo", "*.jpg;*.jpeg;*.png", null), asked.last())
            files.pickPhoto()
            assertEquals(album.path, asked.last().folder)
            album.deleteRecursively()
            files.pickPhoto()
            assertNull(asked.last().folder)
            assertNull(DesktopFiles(settings, askFile = { null }) { null }.pickPhoto())
        } finally {
            root.deleteRecursively()
        }
    }

    /** A backup to restore is looked for in the backup folder. */
    @Test
    fun aBackupIsLookedForInTheBackupFolder() = runBlocking {
        val root = Files.createTempDirectory("chatelaine-backups").toFile()
        try {
            val settings = FileSettingsStore(File(root, "settings.json"))
            settings.update { it.copy(backupFolder = root.path) }
            val zip = File(root, "chatelaine-backup.zip").apply { writeBytes(byteArrayOf(1)) }
            val asked = mutableListOf<FileAsk>()
            val files = DesktopFiles(settings, askFile = { asked += it; zip }) { null }
            assertEquals(zip.name, assertNotNull(files.pickBackupZip()).name)
            assertEquals(listOf(FileAsk("Restore a backup", "*.zip", root.path)), asked)
        } finally {
            root.deleteRecursively()
        }
    }
}
