package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.openChatelaineDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.file.Files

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

    /** When set, the next use of the inventory (and only that one) waits until it is counted down. */
    @Volatile var nextUseGate: java.util.concurrent.CountDownLatch? = null

    override val inventory: Inventory
        get() {
            synchronized(this) { nextUseGate.also { nextUseGate = null } }?.await()
            if (delayMillis > 0) Thread.sleep(delayMillis)
            return if (failing) throw IllegalStateException("a forced failure") else real.inventory
        }
}
