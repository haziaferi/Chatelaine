package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.HybridClock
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
        val dir = Files.createTempDirectory("chatelaine-bench").toFile().also { it.deleteOnExit() }
        val db = openChatelaineDatabase(File(dir, DATABASE_NAME)).database
        var now = 1_000L
        val inv = Inventory(db, LocalWrites(db, HybridClock("device-a", { now++ })))
        try {
            for (total in listOf(1_000, 5_000)) {
                seed(inv, total)
                println("BENCH " + measure(inv))
            }
        } finally {
            db.close()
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

    /** As TagsModel.read: tags, kinds, every item's tags and the per-tag counts. */
    private suspend fun tagsRead(inv: Inventory) {
        inv.tags()
        inv.kinds()
        val carried = inv.tagsOfItems(inv.items().map { it.id }).values.map { ts -> ts.mapTo(HashSet()) { it.id } }
        val own = HashMap<String, Int>()
        carried.forEach { set -> set.forEach { own[it] = (own[it] ?: 0) + 1 } }
    }

    /** As SearchModel.read with [text] typed: results, their tags, the matching tags and their filter counts. */
    private suspend fun searchRead(inv: Inventory, text: String) {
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
