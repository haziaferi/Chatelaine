package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.Fields
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.openChatelaineDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

/** A new temporary folder for one test's app. */
fun testDir(): File = Files.createTempDirectory("chatelaine-ui").toFile().also { it.deleteOnExit() }

/** A fresh app on its own database in [dir], a new temporary folder unless given. */
fun testApp(dir: File = testDir()): LocalAppData {
    val file = File(dir, DATABASE_NAME)
    return LocalAppData.open(file, dir, open = { openChatelaineDatabase(file) })
}

/** The first value that meets [p], within five seconds. */
suspend fun <T> StateFlow<T>.await(p: (T) -> Boolean): T = withTimeout(5_000) { first(p) }

/**
 * Runs [block] with a [testApp] and a real scope. The scope is stopped before the database closes, and the app's
 * folder is deleted after it.
 */
fun withApp(block: suspend CoroutineScope.(LocalAppData, CoroutineScope) -> Unit) = runBlocking {
    val dir = testDir()
    val app = testApp(dir)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    try {
        block(app, scope)
    } finally {
        scope.coroutineContext.job.cancelAndJoin()
        app.close()
        dir.deleteRecursively()
    }
}

/**
 * [real], except that every use of its inventory fails while [failing]: a read that goes wrong, on demand. Each use
 * first waits [delayMillis] (a slow disk), so a test can act while a write is still pending.
 */
class FailingApp(private val real: AppData) : AppData by real {
    @Volatile var failing = false
    @Volatile var delayMillis = 0L

    /** While true, no change is passed on, so what is on screen is not read again: a read that comes late. */
    @Volatile var changesHeld = false

    override fun changes(vararg tables: String): Flow<Unit> = real.changes(*tables).filter { !changesHeld }

    /** When set, the next use of the inventory (and only that one) waits until it is counted down. */
    @Volatile var nextUseGate: java.util.concurrent.CountDownLatch? = null

    /** How many uses have failed so far: a test waits for one before it asserts what a failure leaves. */
    val failures = java.util.concurrent.atomic.AtomicInteger()

    override val inventory: Inventory
        get() {
            synchronized(this) { nextUseGate.also { nextUseGate = null } }?.await()
            if (delayMillis > 0) Thread.sleep(delayMillis)
            if (failing) {
                failures.incrementAndGet()
                throw IllegalStateException("a forced failure")
            }
            return real.inventory
        }

    /** Waits, up to five seconds, until more than [before] uses have failed. */
    fun awaitFailure(before: Int = 0) {
        val end = System.currentTimeMillis() + 5_000
        while (failures.get() <= before) {
            check(System.currentTimeMillis() < end) { "no use of the inventory failed" }
            Thread.sleep(5)
        }
    }
}

/**
 * [real], with each use of its inventory held at the current [gate] while one is set: the use counts [Gate.entered]
 * down, waits for [Gate.open], then fails when the gate says so ([Gate.fail]), else when [failing]. A test can so hold a
 * write where it is, and decide its outcome, without sleeps.
 */
class GatedApp(private val real: AppData) : AppData by real {
    class Gate(val fail: Boolean) {
        val entered = java.util.concurrent.CountDownLatch(1)
        val open = java.util.concurrent.CountDownLatch(1)

        /** How many uses have reached this gate. */
        val entries = java.util.concurrent.atomic.AtomicInteger()

        /** Waits until a use has reached this gate. */
        fun awaitEntered() = check(entered.await(5, java.util.concurrent.TimeUnit.SECONDS)) { "no use reached the gate" }
    }

    @Volatile var gate: Gate? = null
    @Volatile var failing = false

    override val inventory: Inventory
        get() {
            val g = gate
            if (g != null) {
                g.entries.incrementAndGet()
                g.entered.countDown()
                g.open.await()
            }
            if (g?.fail ?: failing) throw IllegalStateException("a forced failure")
            return real.inventory
        }
}

/** [real], its fields failing while [failing], or at their next use alone ([failNext]). */
class FailingFields(private val real: AppData) : AppData by real {
    private val next = java.util.concurrent.atomic.AtomicBoolean()

    @Volatile var failing = false
    override val fields: Fields
        get() = if (next.getAndSet(false) || failing) throw IllegalStateException("a forced failure") else real.fields

    fun failNext() = next.set(true)
}

/** [real], its fields' uses waiting at [gate] while it is set: a slow write. */
class SlowFields(private val real: AppData) : AppData by real {
    private val entered = java.util.concurrent.Semaphore(0)

    @Volatile var gate: java.util.concurrent.CountDownLatch? = null
    override val fields: Fields
        get() {
            gate?.let { entered.release(); it.await() }
            return real.fields
        }

    /** Waits until a use has reached a [gate]. */
    fun awaitEntered() = check(entered.tryAcquire(5, java.util.concurrent.TimeUnit.SECONDS)) { "no use reached the gate" }
}

/**
 * [real], counting the uses of its inventory ([uses]; [onUse] runs at each, with its number) and the collectors of
 * its changes now ([following]).
 */
class HookedApp(private val real: AppData) : AppData by real {
    val uses = AtomicInteger()
    val following = MutableStateFlow(0)
    @Volatile var onUse: ((Int) -> Unit)? = null

    override val inventory: Inventory
        get() {
            val n = uses.incrementAndGet()
            onUse?.invoke(n)
            return real.inventory
        }

    override fun changes(vararg tables: String): Flow<Unit> =
        real.changes(*tables).onStart { following.update { it + 1 } }.onCompletion { following.update { it - 1 } }
}
