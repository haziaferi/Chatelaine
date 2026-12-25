package com.hazia.chatelaine.data

import com.hazia.chatelaine.data.backup.Phone
import com.hazia.chatelaine.data.backup.assertExportImportRoundTrip
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.data.sync.World
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The three round trips of the stage 1 gate (R100), end to end, over the helpers the earlier tasks built: [World]
 * (devices sharing a folder through the Syncthing double), the backup round trip, and the database recovery. Stage 3's
 * gate adds R44's: a field of every type survives export and import.
 */
class StageGateTest {

    private val dir = Files.createTempDirectory("chatelaine-gate").toFile().also { it.deleteOnExit() }
    private val world = World(dir, seed = 100)

    @AfterTest
    fun close() = world.close()

    /** A populated inventory exported and imported into an empty database: every table, the purges and every photo equal. */
    @Test
    fun exportImport() = assertExportImportRoundTrip(world, DirectorySyncFolder(Files.createTempDirectory(dir.toPath(), "target")))

    /** R44 at stage 3's gate: a field of every type, on an item and on a place, comes back the same from a backup. */
    @Test
    fun everyFieldTypeSurvivesExportAndImport() = runBlocking {
        val a = Phone(world, "A")
        val fields = a.device.fields
        val item = a.device.inventory.addItem("jar")
        val place = a.device.inventory.addPlace("shelf")
        val lid = a.device.inventory.addItem("lid")
        val written = mutableMapOf<Pair<String, String>, FieldInput>()
        for ((owner, of) in listOf(item to "", place to " (place)")) {
            val colour = fields.define("colour$of", FieldType.CHOICE, multi = true, options = listOf("red", "blue"))
            val picks = fields.options(colour)
            val inputs = mapOf(
                fields.define("note$of", FieldType.TEXT) to FieldInput.Text("blue lid"),
                fields.define("weight$of", FieldType.NUMBER, unit = "kg") to FieldInput.Number(2.5, "kg"),
                fields.define("bought$of", FieldType.DATE) to FieldInput.Date(2027, 4, 9),
                fields.define("best before$of", FieldType.DATE) to FieldInput.Date(2027, 4, null),
                colour to FieldInput.Choice(picks.map { it.id }),
                fields.define("fragile$of", FieldType.CHECKBOX) to FieldInput.Check(true),
                fields.define("pairs with$of", FieldType.LINK, multi = true) to FieldInput.Link(listOf(lid, place)),
                fields.define("manual$of", FieldType.WEB_LINK) to FieldInput.Web("https://example.org/manual"),
            )
            for ((def, input) in inputs) {
                if (owner == item) fields.attachToItem(def, owner) else fields.attachToPlace(def, owner)
                fields.set(owner, def, input)
                written[owner to def] = input
            }
            fields.renameOption(colour, picks.first().id, "crimson")
        }
        assertEquals(FieldType.entries.toSet(), written.keys.map { fields.getDef(it.second)!!.type }.toSet())
        val target = DirectorySyncFolder(Files.createTempDirectory(dir.toPath(), "fields"))
        world.syncthing.now += 5_000
        val backup = a.backup.write(target, world.syncthing.now)!!

        val b = Phone(world, "B")
        assertEquals(0, b.backup.restore(bytesSource(target.read(backup)!!)).skipped)

        for ((key, input) in written) {
            val (owner, def) = key
            assertEquals(fields.getDef(def), b.device.fields.getDef(def))
            assertEquals(input, b.device.fields.get(owner, def), "${fields.getDef(def)?.name}")
            assertEquals(fields.options(def), b.device.fields.options(def), "a renamed choice keeps its id")
        }
    }

    /** Ten names edited on both devices while offline: both converge and the device that lost keeps every overwritten name. */
    @Test
    fun twoDeviceSyncWithConflicts() {
        val a = world.Device("A")
        val b = world.Device("B")
        val items = (1..10).map { a.create("item $it") }
        world.settle(listOf(a, b))
        assertEquals(10, b.rows().size)

        // Offline: each device renames the same ten items; B always edits last, so A is the one that loses.
        val loserNames = mutableMapOf<String, String>()
        val winnerNames = mutableMapOf<String, String>()
        for ((i, item) in items.withIndex()) {
            world.syncthing.now += 1_000
            a.edit(item, NAME, "A$i")
            world.syncthing.now += 1_000
            b.edit(item, NAME, "B$i")
            loserNames[item] = "A$i"
            winnerNames[item] = "B$i"
        }
        world.settle(listOf(a, b))

        world.assertJoined(listOf(a, b))
        assertEquals(a.rows(), b.rows(), "both hold the same rows")
        for (item in items) {
            for (d in listOf(a, b)) assertEquals(winnerNames[item], d.rows().getValue(item).groups.getValue(NAME).values["name"], "${d.name} $item")
            val kept = runBlocking { a.history.overwritten(ITEM, item, NAME) }.map { it.values["name"] }
            assertTrue(loserNames.getValue(item) in kept, "A's overwritten name ${loserNames[item]} is in A's history: $kept")
        }
    }

    /** Garbage as the database file: a fresh database opens, and the garbage stays byte for byte under the set-aside name. */
    @Test
    fun corruptedDatabaseIsKept() {
        val file = File(dir, DATABASE_NAME)
        val garbage = Random(42).nextBytes(8192)
        file.writeBytes(garbage)

        val open = openChatelaineDatabase(file)
        try {
            assertTrue(open.recovered)
            assertContentEquals(garbage, File(dir, "$DATABASE_NAME$UNOPENABLE_SUFFIX").readBytes())
            assertContentEquals(garbage, open.keptAs!!.readBytes())
            assertTrue(runBlocking { Inventory(open.database, LocalWrites(open.database, com.hazia.chatelaine.core.sync.HybridClock("x", System::currentTimeMillis))).items() }.isEmpty())
        } finally {
            open.database.close()
        }
        assertFalse(openChatelaineDatabase(file).also { it.database.close() }.recovered)
    }
}
