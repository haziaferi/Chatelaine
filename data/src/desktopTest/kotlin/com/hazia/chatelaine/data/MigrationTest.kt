package com.hazia.chatelaine.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * A database written by an earlier version opens in this one with what it held (R48): migrated, never set aside as
 * unopenable (R50 would then start an empty one and the items would only come back from the folder).
 */
class MigrationTest {

    private val dir: File = Files.createTempDirectory("chatelaine-migration").toFile().also { it.deleteOnExit() }

    /** Version 1, from its committed schema, holding one item, opens as the latest version with the item, not in the trash. */
    @Test
    fun versionOneOpensWithItsItemsOutOfTheTrash() {
        val file = File(dir, DATABASE_NAME)
        writeVersionOne(file)

        val open = openChatelaineDatabase(file)
        try {
            assertFalse(open.recovered, "the old file was set aside instead of migrated")
            val writes = LocalWrites(open.database, com.hazia.chatelaine.core.sync.HybridClock("d", { 5_000L }))
            val inventory = Inventory(open.database, writes)
            val items = runBlocking { inventory.items() }
            assertEquals(listOf("pins"), items.map { it.name })
            assertEquals(emptyList(), runBlocking { inventory.trash() })
            val id = items.single().id
            runBlocking { inventory.rename(id, "hat pins") }
            val earlier = runBlocking { History(open.database, writes).earlier(ITEM, id, NAME) }
            assertEquals(listOf("pins"), earlier.map { it.values["name"] }, "version 3's own history works")
            runBlocking { inventory.trashItem(id) }
            assertEquals(listOf("hat pins"), runBlocking { inventory.trash() }.map { it.item.name }, "version 2's trash works")
            val devices = Devices(open.database, writes)
            runBlocking { devices.register("d", DeviceKind.PC) }
            assertEquals(mapOf("d" to DeviceKind.PC), runBlocking { devices.kinds() }, "version 5's devices work")
            val fields = Fields(open.database, writes)
            val bought = runBlocking { fields.define("bought", FieldType.DATE, monthYear = true) }
            assertEquals(true, runBlocking { fields.getDef(bought) }?.monthYear, "version 6's date form works")
        } finally {
            open.database.close()
        }
    }

    private fun writeVersionOne(file: File) {
        val schema = File("schemas/com.hazia.chatelaine.data.ChatelaineDatabase/1.json").readText()
        val database = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
        BundledSQLiteDriver().open(file.path).use { c ->
            for (entity in database.getValue("entities").jsonArray) {
                val e = entity.jsonObject
                val table = e.getValue("tableName").jsonPrimitive.content
                c.execSQL(e.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                e["indices"]?.jsonArray?.forEach {
                    c.execSQL(it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
            }
            database.getValue("setupQueries").jsonArray.forEach { c.execSQL(it.jsonPrimitive.content) }
            c.execSQL(
                "INSERT INTO item VALUES ('item-1', 'pins', 10, 'old', '', 10, 'old', NULL, 0, 10, 'old', " +
                    "NULL, 10, 'old', 0, 10, 'old', 0, 10, 'old')",
            )
            c.execSQL("PRAGMA user_version = 1")
        }
    }
}
