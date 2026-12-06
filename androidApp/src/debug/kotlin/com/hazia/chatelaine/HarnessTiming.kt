package com.hazia.chatelaine

import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.SearchQuery

/**
 * Debug-only timing for the stage 2 gate (Task 18): sample data shaped as the desktop measure (80 tags, 2 tags per item)
 * and the database reads behind the Tags screen and Search, timed on the phone. Never run with a sync or backup folder
 * picked: the sample items would travel.
 */
internal object HarnessTiming {
    const val TAGS = 80
    const val WARMUPS = 3
    const val RUNS = 10

    /** Adds items up to [total] (named "Sample N"), each tagged with two of [TAGS] sample tags. Returns how many it added. */
    suspend fun seed(inv: Inventory, total: Int): Int {
        val tagIds = inv.tags().filter { it.name.startsWith("sample tag ") }.map { it.id }.toMutableList()
        while (tagIds.size < TAGS) tagIds += inv.addTag("sample tag ${tagIds.size + 1}")
        val have = inv.items().count { it.name.startsWith("Sample ") }
        val byTag = HashMap<String, MutableList<String>>()
        for (n in have until total) {
            val id = inv.addItem("Sample ${n + 1}")
            byTag.getOrPut(tagIds[n % TAGS]) { mutableListOf() } += id
            byTag.getOrPut(tagIds[(n * 7 + 1) % TAGS]) { mutableListOf() } += id
        }
        byTag.forEach { (tag, items) -> items.chunked(500).forEach { inv.tag(it, tag) } }
        return (total - have).coerceAtLeast(0)
    }

    /** The Tags screen's read: tags, kinds, and the per-tag counts (each tag's own, and with its sub-tags). */
    suspend fun tagsRead(inv: Inventory) {
        val tags = inv.tags()
        inv.kinds()
        inv.tagItemCounts()
        inv.subTreeItemCounts(tags.map { it.id })
    }

    /** Search's read with [text] typed: the results, their tags, the matching tags and their filter counts. */
    suspend fun searchRead(inv: Inventory, text: String) {
        inv.tags().associateBy { it.id }
        val results = inv.search(SearchQuery(text, emptySet(), false))
        inv.tagsOfItems(results.map { it.id })
        val matches = inv.matchingTags(text)
        if (matches.isEmpty()) return
        inv.subTreeItemCounts(matches.map { it.id })
    }

    /** Median milliseconds of [RUNS] runs of [block] after [WARMUPS] warm-ups. */
    suspend fun median(block: suspend () -> Unit): Double {
        repeat(WARMUPS) { block() }
        val times = List(RUNS) {
            val start = System.nanoTime()
            block()
            (System.nanoTime() - start) / 1_000_000.0
        }.sorted()
        return (times[RUNS / 2 - 1] + times[RUNS / 2]) / 2
    }

    /** One line for the evidence: the item count and the three medians. */
    suspend fun measure(inv: Inventory): String {
        val n = inv.items().size
        val tags = median { tagsRead(inv) }
        val search = median { searchRead(inv, "sample tag 1") }
        val empty = median { searchRead(inv, "") }
        val ids = inv.items().map { it.id }
        val parts = listOf(
            "tags()" to median { inv.tags() },
            "items()" to median { inv.items() },
            "tagsOfItems(all)" to median { inv.tagsOfItems(ids) },
            "search(\"\")" to median { inv.search(SearchQuery("", emptySet(), false)) },
            "matchingTags" to median { inv.matchingTags("sample tag 1") },
        ).joinToString(", ") { (what, ms) -> "$what %.1f".format(ms) }
        return ("items $n: Tags read %.1f ms, Search typing a tag name %.1f ms, Search all (after an import) %.1f ms" +
            " | parts: $parts").format(tags, search, empty)
    }
}
