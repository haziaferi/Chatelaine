package com.hazia.chatelaine.core.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Two engine lessons: a replay of an old version changes nothing, and a purged row stays purged. */
class LessonsTest {

    /**
     * The first import is the older copy of a row both devices started from; the second import
     * replays it. Neither may touch the row or raise a question, though A has edited the
     * schedule since, so that a version no newer than the base would look like a clash.
     */
    @Test
    fun replayedVersionNoNewerThanBaseIsIgnored() {
        val a = Device("A")
        val b = Device("B")
        a.create("x", 0)
        sync(listOf(a, b), 1)
        val older = b.store.rows.getValue("x")
        a.edit("x", 10, SCHEDULE, "due" to "d1")
        val edited = a.store.rows.getValue("x")

        a.merger.import(a.store, listOf(older), emptyMap())
        assertEquals(edited, a.store.rows.getValue("x"))
        assertFalse(a.asked("x"))
        a.merger.import(a.store, listOf(older), emptyMap())
        assertEquals(edited, a.store.rows.getValue("x"))
        assertFalse(a.asked("x"))
    }

    @Test
    fun purgedRowNeverComesBack() {
        val a = Device("A")
        val b = Device("B")
        a.create("x", 0)
        sync(listOf(a, b), 1)
        val older = b.store.rows.getValue("x")

        a.purge("x", 5)
        a.merger.import(a.store, listOf(older), emptyMap())

        assertNull(a.store.row("x"))
        assertNotNull(a.store.purge("x"))
    }

    /**
     * Two purges of one row: B's at 3, before C's edit at 5, and A's at 6, after it. Whatever order X reads them in,
     * the later purge holds, so the edit at 5 does not bring the row back.
     */
    @Test
    fun aLaterPurgeHoldsWhenAnEarlierOneArrivesAfterIt() {
        val a = Device("A")
        val b = Device("B")
        val c = Device("C")
        a.create("x", 0)
        sync(listOf(a, b, c), 1)
        b.purge("x", 3)
        c.edit("x", 5, SCHEDULE, "due" to "d1")
        a.importFrom(c, 5)
        a.purge("x", 6)

        val x = Device("X")
        x.importFrom(a, 7)
        val later = x.store.purge("x")
        x.importFrom(b, 8)
        x.importFrom(c, 9)

        assertNull(x.store.row("x"))
        assertEquals(later, x.store.purge("x"))
    }
}
