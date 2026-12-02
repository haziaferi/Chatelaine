package com.hazia.chatelaine.item

import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.item.ItemModel
import com.hazia.chatelaine.ui.nav.Route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The session's Item pages on the phone (fix round 2), driven through [AppSession] over the app's database with writes
 * that fail on demand: a page that comes back goes on the back stack as the Item screen, and never more than once.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ItemPagesPhoneTest {

    /** [real], except that every use of its inventory fails while [failing]. */
    private class FailingAppData(private val real: AppData) : AppData by real {
        @Volatile var failing = false

        override val inventory: Inventory
            get() = if (failing) throw IllegalStateException("a forced failure") else real.inventory
    }

    private fun waitUntil(what: String, p: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!p()) {
            check(System.currentTimeMillis() < end) { "timed out: $what" }
            Thread.sleep(10)
        }
    }

    private fun loaded(page: ItemModel) = runBlocking { withTimeout(5_000) { page.state.first { !it.loading } } }

    /** N1 on the phone: two failing pages do not put A, B, A, B… on the back stack. */
    @Test
    fun twoFailingPagesDoNotPingPong() {
        val application = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        val base = runBlocking { withTimeout(10_000) { application.session.filterNotNull().first() } }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val app = FailingAppData(base.app)
            val session = AppSession(app, base.settings, scope, deviceTag = "en-GB")
            val (a, b) = runBlocking { base.app.inventory.addItem("Pins") to base.app.inventory.addItem("Thimble") }
            val pageA = session.itemPage(a).also(::loaded)
            pageA.editNotes("In the tin")
            app.failing = true
            val pageB = session.itemPage(b) // ends A, whose save fails while B is open: A is held
            waitUntil("A held") { session.unsavedItems.value.map { it.itemId } == listOf(a) }
            assertEquals(listOf<Route>(Route.Search), session.nav.stack.value)
            app.failing = false
            runBlocking { base.app.inventory.addTag("poke") }
            loaded(pageB)

            pageB.editNotes("On the shelf")
            app.failing = true
            session.closeItemPage(b) // fails with nothing open: B's screen comes back, once
            waitUntil("B back") { session.openItemPage === pageB }
            assertEquals(listOf(Route.Search, Route.Item(b)), session.nav.stack.value)
            // Both ends have settled: no further reopen can come.
            waitUntil("two ends settled") { session.itemPageSettles.value == 2 }
            assertEquals(listOf(Route.Search, Route.Item(b)), session.nav.stack.value)
            waitUntil("A on the bar") { session.unsavedItems.value.map { it.itemId } == listOf(a) }

            // "Open" takes A up again on its own screen, its draft kept.
            app.failing = false
            session.nav.back()
            session.openUnsaved(a)
            assertEquals(Route.Item(a), session.nav.stack.value.last())
            assertSame(pageA, session.itemPage(a))
            assertEquals("In the tin", pageA.state.value.draftNotes)
        } finally {
            scope.cancel()
        }
    }
}
