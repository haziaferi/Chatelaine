package com.hazia.chatelaine.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The saves a screen asks for (the Item and Place pages, Fields, Quick add). They run in the session's [scope], so they
 * end after the screen has gone, and are counted, so a page being closed can wait for them.
 */
internal class Saves(private val scope: CoroutineScope) {
    private val running = MutableStateFlow(0)

    /** Whether a save asked for has not ended yet. */
    val any: Boolean get() = running.value > 0

    /** Runs [block]; counted before it starts, so a close asked for right after waits for it. */
    fun start(block: suspend () -> Unit) {
        running.update { it + 1 }
        scope.launch {
            try {
                block()
            } finally {
                running.update { it - 1 }
            }
        }
    }

    /** Waits until every save asked for has ended, saved or failed. */
    suspend fun ended() {
        running.first { it == 0 }
    }
}

/** One write, not cancelled with its screen: false when it failed. A write is one transaction, so nothing is half done. */
internal suspend fun wrote(block: suspend () -> Unit): Boolean = try {
    withContext(NonCancellable) { block() }
    true
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    false
}
