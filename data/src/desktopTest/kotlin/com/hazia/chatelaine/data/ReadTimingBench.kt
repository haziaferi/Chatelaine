package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.HybridClock
import androidx.room.useReaderConnection
import com.hazia.chatelaine.data.sync.readChunked
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test

/**
 * Desktop timing of the reads behind the Tags screen and Search (Task 18), shaped as the phone harness: 80 tags, two
 * per item, 1,000 then 5,000 items; median of 10 runs after 3 warm-ups. Runs only with CHATELAINE_BENCH set; it prints.
 */
class ReadTimingBench {

    @Test
    fun timeReads() = runBlocking {
        if (System.getenv("CHATELAINE_BENCH") == null) return@runBlocking
        // deleteOnExit would leave it: it removes only an empty folder. The finally below removes it whole.
        val dir = Files.createTempDirectory("chatelaine-bench").toFile()
        val db = openChatelaineDatabase(File(dir, DATABASE_NAME)).database
        var now = 1_000L
        val inv = Inventory(db, LocalWrites(db, HybridClock("device-a", { now++ })))
        try {
            for (total in listOf(1_000, 5_000)) {
                seed(inv, total)
                println("BENCH " + measure(inv))
                println("BENCH-AB " + linkReads(db, inv.items().map { it.id }))
                println("BENCH-MODEL " + modelReads(inv))
                println("BENCH-SQL " + countQueries(db, inv.items().size))
            }
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }

    private suspend fun seed(inv: Inventory, total: Int) {
        val tagIds = inv.tags().map { it.id }.toMutableList()
        while (tagIds.size < TAGS) tagIds += inv.addTag("sample tag ${tagIds.size + 1}")
        val have = inv.items().size
        val byTag = HashMap<String, MutableList<String>>()
        for (n in have until total) {
            val id = inv.addItem("Sample ${n + 1}")
            byTag.getOrPut(tagIds[n % TAGS]) { mutableListOf() } += id
            byTag.getOrPut(tagIds[(n * 7 + 1) % TAGS]) { mutableListOf() } += id
        }
        byTag.forEach { (tag, items) -> items.chunked(500).forEach { inv.tag(it, tag) } }
    }

    /** As TagsModel.read: tags, kinds, each tag's own count and its sub-tree's, counted in the database. */
    private suspend fun tagsRead(inv: Inventory) {
        val tags = inv.tags()
        inv.kinds()
        inv.tagItemCounts()
        inv.subTreeItemCounts(tags.map { it.id })
    }

    /** As TagsModel.read before fix 3: every item's tags read, the counts made in Kotlin. */
    private suspend fun oldTagsRead(inv: Inventory) {
        inv.tags()
        inv.kinds()
        val carried = inv.tagsOfItems(inv.items().map { it.id }).values.map { ts -> ts.mapTo(HashSet()) { it.id } }
        val own = HashMap<String, Int>()
        carried.forEach { set -> set.forEach { own[it] = (own[it] ?: 0) + 1 } }
    }

    /** As SearchModel.read with [text] typed: results, their tags, the matching tags and their filter counts. */
    private suspend fun searchRead(inv: Inventory, text: String) {
        inv.tags().associateBy { it.id }
        val results = inv.search(SearchQuery(text))
        inv.tagsOfItems(results.map { it.id })
        val matches = inv.matchingTags(text)
        if (matches.isEmpty()) return
        inv.subTreeItemCounts(matches.map { it.id })
    }

    /** As SearchModel.read before fix 3: filter counts from every item's tags. */
    private suspend fun oldSearchRead(inv: Inventory, text: String) {
        val tree = inv.tags().associateBy { it.id }
        val results = inv.search(SearchQuery(text))
        inv.tagsOfItems(results.map { it.id })
        val matches = inv.matchingTags(text)
        if (matches.isEmpty()) return
        val children = tree.values.filter { it.parentId != null }.groupBy({ it.parentId!! }, { it.id })
        val carried = inv.tagsOfItems(inv.items().map { it.id }).values.map { ts -> ts.mapTo(HashSet()) { it.id } }
        matches.forEach { tag ->
            val sub = HashSet<String>().apply { add(tag.id); children[tag.id]?.let(::addAll) }
            carried.count { ids -> ids.any { it in sub } }
        }
    }

    /** Ways to write the own-count query, run raw and timed in turn; with each one's query plan. */
    private suspend fun countQueries(db: ChatelaineDatabase, items: Int): String {
        val queries = listOf(
            "joins+distinct" to "SELECT item_tag.tag_id, COUNT(DISTINCT item_tag.item_id) FROM item_tag " +
                "JOIN item ON item.id = item_tag.item_id JOIN tag ON tag.id = item_tag.tag_id " +
                "WHERE item_tag.suggested = 0 GROUP BY item_tag.tag_id",
            "joins+count" to "SELECT item_tag.tag_id, COUNT(*) FROM item_tag " +
                "JOIN item ON item.id = item_tag.item_id JOIN tag ON tag.id = item_tag.tag_id " +
                "WHERE item_tag.suggested = 0 GROUP BY item_tag.tag_id",
            "nojoin+distinct" to "SELECT tag_id, COUNT(DISTINCT item_id) FROM item_tag WHERE suggested = 0 GROUP BY tag_id",
            "nojoin+count" to "SELECT tag_id, COUNT(*) FROM item_tag WHERE suggested = 0 GROUP BY tag_id",
        )
        val plans = mutableListOf<String>()
        for ((name, sql) in queries) {
            plans += name + ": " + db.useReaderConnection { c ->
                c.usePrepared("EXPLAIN QUERY PLAN $sql") { st ->
                    buildList { while (st.step()) add(st.getText(3)) }.joinToString(", ")
                }
            }
        }
        return interleaved(items, queries.map { (name, sql) ->
            name to suspend { db.useReaderConnection { c -> c.usePrepared(sql) { st -> while (st.step()) st.getLong(1) } } }
        }) + "\n    PLANS " + plans.joinToString(" | ")
    }

    /** The model reads before and after fix 3, timed in turn. */
    private suspend fun modelReads(inv: Inventory): String = interleaved(
        inv.items().size,
        listOf(
            "Tags read old" to { oldTagsRead(inv) },
            "Tags read new" to { tagsRead(inv) },
            "Search tag old" to { oldSearchRead(inv, "sample tag 1") },
            "Search tag new" to { searchRead(inv, "sample tag 1") },
            "Search all old" to { oldSearchRead(inv, "") },
            "Search all new" to { searchRead(inv, "") },
        ),
    )

    /** The ways to read every item's accepted tags, timed in turn so the machine's load falls on each alike. */
    private suspend fun linkReads(db: ChatelaineDatabase, ids: List<String>): String {
        val links = db.itemTagDao()
        val tags = db.tagDao()
        val ways = listOf<Pair<String, suspend () -> Unit>>(
            "old tagsOfItems" to {
                val accepted = readChunked(ids) { links.linksOfItems(it) }.filter { !it.suggested }
                val byId = readChunked(accepted.map { it.tagId }.distinct()) { tags.tags(it) }.map { it.toTag() }.associateBy { it.id }
                val byItem = accepted.groupBy({ it.itemId }, { it.tagId })
                ids.associateWith { id -> byItem[id].orEmpty().mapNotNull { byId[it] }.sortedWith(byName { it.name to it.id }) }
            },
            "pairs tagsOfItems" to {
                val accepted = readChunked(ids) { links.acceptedPairsOfItems(it) }
                val byId = readChunked(accepted.map { it.tagId }.distinct()) { tags.tags(it) }.map { it.toTag() }.associateBy { it.id }
                val byItem = accepted.groupBy({ it.itemId }, { it.tagId })
                ids.associateWith { id -> byItem[id].orEmpty().mapNotNull { byId[it] }.sortedWith(byName { it.name to it.id }) }
            },
            "pairs+rank tagsOfItems" to {
                val accepted = readChunked(ids) { links.acceptedPairsOfItems(it) }
                val sorted = readChunked(accepted.map { it.tagId }.distinct()) { tags.tags(it) }.map { it.toTag() }
                    .sortedByName({ it.name }, { it.id })
                val rank = HashMap<String, Int>().apply { sorted.forEachIndexed { i, t -> put(t.id, i) } }
                val byItem = accepted.groupBy({ it.itemId }, { it.tagId })
                ids.associateWith { id ->
                    byItem[id].orEmpty().mapNotNull { rank[it] }.sorted().map { sorted[it] }
                }
            },
        )
        return interleaved(ids.size, ways)
    }

    /** Each of [ways] timed once per round, round after round, so the machine's load falls on each alike. */
    private suspend fun interleaved(items: Int, ways: List<Pair<String, suspend () -> Unit>>): String {
        val times = ways.associate { it.first to mutableListOf<Double>() }
        repeat(WARMUPS + RUNS) { run ->
            for ((name, way) in ways) {
                val start = System.nanoTime()
                way()
                if (run >= WARMUPS) times.getValue(name) += (System.nanoTime() - start) / 1_000_000.0
            }
        }
        return "items $items: " + times.entries.joinToString("; ") { (name, t) ->
            t.sort()
            "$name %.1f [%.1f-%.1f]".format((t[RUNS / 2 - 1] + t[RUNS / 2]) / 2, t.first(), t.last())
        }
    }

    private suspend fun median(block: suspend () -> Unit): String {
        repeat(WARMUPS) { block() }
        val times = List(RUNS) {
            val start = System.nanoTime()
            block()
            (System.nanoTime() - start) / 1_000_000.0
        }.sorted()
        return "%.1f [%.1f-%.1f]".format((times[RUNS / 2 - 1] + times[RUNS / 2]) / 2, times.first(), times.last())
    }

    private suspend fun measure(inv: Inventory): String {
        val items = inv.items()
        val ids = items.map { it.id }
        val parts = listOf(
            "Tags read" to median { tagsRead(inv) },
            "Search tag" to median { searchRead(inv, "sample tag 1") },
            "Search all" to median { searchRead(inv, "") },
            "tags()" to median { inv.tags() },
            "items()" to median { inv.items() },
            "tagsOfItems(all)" to median { inv.tagsOfItems(ids) },
            "search(\"\")" to median { inv.search(SearchQuery("")) },
            "matchingTags" to median { inv.matchingTags("sample tag 1") },
            "tagItemCounts" to median { inv.tagItemCounts() },
            "subTreeItemCounts(all)" to median { inv.subTreeItemCounts(inv.tags().map { it.id }) },
            "subTreeItemCounts(8)" to median { inv.subTreeItemCounts(inv.matchingTags("sample tag 1").map { it.id }) },
            "sort byName" to median { items.shuffled(java.util.Random(1)).sortedWith(byName { it.name to it.id }) },
            "sortedByName" to median { items.shuffled(java.util.Random(1)).sortedByName({ it.name }, { it.id }) },
        )
        return "items ${items.size}: " + parts.joinToString("; ") { (what, ms) -> "$what $ms" }
    }

    private companion object {
        const val TAGS = 80
        const val WARMUPS = 3
        const val RUNS = 10
    }
}
