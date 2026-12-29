package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.History
import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.ui.item.ItemGroup
import com.hazia.chatelaine.ui.item.ItemModel
import com.hazia.chatelaine.ui.place.PlaceModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What a composable asks a model for from its own scope still runs in the session's: closing the window waits for that
 * one before it closes the database (`closeSession`), and knows nothing of the window's.
 */
class ClosingWaitsTest {

    /** [real], whose next use of its inventory or history is held until [open]. */
    private class HeldApp(private val real: AppData) : AppData by real {
        @Volatile var armed = false
        val entered = CountDownLatch(1)
        val open = CountDownLatch(1)

        private fun hold() {
            if (!armed) return
            armed = false
            entered.countDown()
            open.await()
        }

        override val inventory: Inventory get() = real.inventory.also { hold() }
        override val history: History get() = real.history.also { hold() }
    }

    /**
     * Runs [call] from a window's scope, holds it at its first use of the data and ends the window. True when what closing
     * does next waited for the call: [leave], which saves the page, when given; else the end of the session's work.
     */
    private suspend fun <M> waitedFor(
        app: AppData,
        scope: CoroutineScope,
        model: suspend (AppData, CoroutineScope) -> M,
        leave: (suspend (M) -> Unit)? = null,
        call: suspend (M) -> Unit,
    ): Boolean {
        val held = HeldApp(app)
        val session = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext.job))
        val window = CoroutineScope(Dispatchers.Default + Job())
        val m = model(held, session)
        held.armed = true
        val running = window.launch { call(m) }
        val reached = held.entered.await(5, TimeUnit.SECONDS)
        window.cancel()
        val ended = withTimeoutOrNull(300) { leave?.invoke(m) ?: session.coroutineContext.job.cancelAndJoin() } != null
        // Asserted only once nothing is held, so a failure cannot leave the test waiting.
        held.open.countDown()
        leave?.invoke(m)
        session.coroutineContext.job.cancelAndJoin()
        running.join()
        check(reached) { "the call did not use the data" }
        return !ended
    }

    private suspend fun itemPage(app: AppData, scope: CoroutineScope, id: String) =
        ItemModel(app, id, scope).also { m -> m.state.await { !it.loading } }

    @Test
    fun theEarlierValuesAreReadToTheEnd() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        app.inventory.rename(id, "Glass head pins")
        val name = app.history.earlier(ITEM, id, ItemGroup.NAME.key).single()
        val link = name.copy(group = "value", values = mapOf("json" to """{"k":"link","v":["$id"]}"""))
        assertEquals(FieldInput.Link(listOf(id)), link.fieldInput)
        val calls = mapOf<String, suspend (ItemModel) -> Unit>(
            "earlier" to { it.earlier(ItemGroup.NAME) },
            "earlierField" to { it.earlierField("none") },
            "linkNames" to { it.linkNames(listOf(link)) },
        )
        assertEquals(calls.mapValues { true }, calls.mapValues { (_, call) -> waitedFor(app, scope, { a, s -> itemPage(a, s, id) }, call = call) })
    }

    /** A restore is a save: the page being left waits for it, so the value is back also when the window closes at once. */
    @Test
    fun aRestoreUnderWayIsWrittenBeforeThePageCloses() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        app.inventory.rename(id, "Glass head pins")
        val was = app.history.earlier(ITEM, id, ItemGroup.NAME.key).single()
        val waited = waitedFor(app, scope, { a, s -> itemPage(a, s, id) }, leave = { it.finish() }) { it.restore(was) }
        assertTrue(waited)
        assertEquals("Pins", app.inventory.getItem(id)?.name)
    }

    @Test
    fun aTapOnAPlacesPhotoIsLookedUpToTheEnd() = withApp { app, scope ->
        val place = app.inventory.addPlace("Cabinet")
        app.photos.add(null, place, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        val waited = waitedFor(app, scope, { a, s -> PlaceModel(a, place, s).also { m -> m.state.await { it.photo != null } } }) { it.itemAt(0.5, 0.5) }
        assertTrue(waited)
    }
}
