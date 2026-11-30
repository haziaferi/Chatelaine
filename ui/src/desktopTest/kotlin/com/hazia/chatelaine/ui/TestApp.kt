package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.DATABASE_NAME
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

/** A fresh app on its own database in a new temporary folder. */
fun testApp(): LocalAppData {
    val dir = Files.createTempDirectory("chatelaine-ui").toFile().also { it.deleteOnExit() }
    val file = File(dir, DATABASE_NAME)
    return LocalAppData.open(file, dir, open = { openChatelaineDatabase(file) })
}

/** The first value that meets [p], within five seconds. */
suspend fun <T> StateFlow<T>.await(p: (T) -> Boolean): T = withTimeout(5_000) { first(p) }

/** Runs [block] with a [testApp] and a real scope; the scope is stopped before the database closes. */
fun withApp(block: suspend CoroutineScope.(LocalAppData, CoroutineScope) -> Unit) = runBlocking {
    val app = testApp()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    try {
        block(app, scope)
    } finally {
        scope.coroutineContext.job.cancelAndJoin()
        app.close()
    }
}
