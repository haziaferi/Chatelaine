package com.hazia.chatelaine

import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.FolderClash
import java.io.File
import java.nio.file.Files
import java.util.Locale
import javax.swing.JComponent
import javax.swing.UIManager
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

    /** R18: the folder picker is in the app's language, whatever Windows' is. */
    @Test
    fun theFolderPickerIsInTheAppsLanguage() {
        val windows = Locale.getDefault()
        val parts = JComponent.getDefaultLocale()
        val look = UIManager.getLookAndFeelDefaults().defaultLocale
        fun words(language: AppLanguage) =
            folderChooser(language).let { listOf(it.ui.getApproveButtonText(it), it.fileFilter.description) }
        try {
            for (system in listOf(Locale.ITALY, Locale.UK, Locale.GERMANY)) {
                Locale.setDefault(system)
                assertEquals(listOf("Apri", "Tutti i file"), words(AppLanguage.IT), "$system")
                assertEquals(listOf("Open", "All Files"), words(AppLanguage.EN), "$system")
            }
        } finally {
            Locale.setDefault(windows)
            JComponent.setDefaultLocale(parts)
            UIManager.getLookAndFeelDefaults().defaultLocale = look
        }
    }

    /** The windows' titles are too. */
    @Test
    fun aWindowsTitleIsInTheAppsLanguage() = runBlocking {
        val asked = mutableListOf<FileAsk>()
        val files = DesktopFiles(language = { AppLanguage.IT }, askFile = { asked += it; null }) { null }
        files.pickPhoto()
        assertEquals("Aggiungi una foto", asked.single().title)
    }

    /** What is said before the data opens is in the language chosen in Settings; with none stored, in the device's. */
    @Test
    fun theStartUpMessagesAreInTheChosenLanguage() = runBlocking {
        val root = Files.createTempDirectory("chatelaine-language").toFile()
        try {
            assertEquals(AppLanguage.EN, chosenLanguage(root, "en-GB"))
            assertEquals(AppLanguage.IT, chosenLanguage(root, "it-IT"))
            FileSettingsStore(File(root, "$LOCAL_DIR/settings.json")).update { it.copy(language = "it") }
            assertEquals(AppLanguage.IT, chosenLanguage(root, "en-GB"))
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
