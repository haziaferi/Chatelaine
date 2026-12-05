package com.hazia.chatelaine

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A database that will not open for a reason other than damage: the failure comes back to say so, not as a crash. */
class OpenFailureTest {

    @Test
    fun aDatabaseThatCannotOpenIsAFailureNotACrash() {
        val root = Files.createTempDirectory("chatelaine-unopenable").toFile()
        try {
            // A data "folder" that is a file: SQLite cannot open the database in it (CANTOPEN), and nothing is damaged.
            val notAFolder = File(root, "data").apply { writeText("a file, not a folder") }
            val result = openAppData(File(notAFolder, DATABASE_NAME), notAFolder)

            assertTrue(result.isFailure, "expected the open to fail")
            assertEquals("a file, not a folder", notAFolder.readText())
            assertEquals(listOf("data"), root.list()!!.toList(), "nothing was set aside or made")
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun theLineNamesTheFolderInBothLanguages() {
        val folder = """D:\Chatelaine\data"""
        for (s in listOf(EnStrings, ItStrings)) assertTrue(folder in s.databaseUnopenable(folder), s.databaseUnopenable(folder))
    }
}
