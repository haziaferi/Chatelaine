package com.hazia.chatelaine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/** The phone's start ([Opening]): a failure is held, not thrown, and is tried again when the app comes back. */
class OpeningTest {

    private fun withScope(block: suspend (CoroutineScope) -> Unit) = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            block(scope)
        } finally {
            scope.cancel()
        }
    }

    /** M2: an open that fails once, then works: the next start clears the failure and the data opens. */
    @Test
    fun aFailedOpenIsTriedAgainAndThenOpens() = withScope { scope ->
        val tries = AtomicInteger()
        val failures = mutableListOf<Throwable>()
        val opening = Opening(scope, onFailure = { failures += it }) {
            if (tries.incrementAndGet() == 1) throw IllegalStateException("database or disk is full") else "the data"
        }
        opening.start()
        withTimeout(5_000) { opening.failed.first { it } }
        assertNull(opening.value.value)
        assertEquals(1, failures.size)

        opening.retry()

        assertEquals("the data", withTimeout(5_000) { opening.value.first { it != null } })
        assertFalse(opening.failed.value)
        assertEquals(2, tries.get())
    }

    /** L5: an Error from the open (not only an Exception) is held as a failure too, and nothing is retried once open. */
    @Test
    fun anErrorIsHeldAndAnOpenAppIsNotOpenedAgain() = withScope { scope ->
        val tries = AtomicInteger()
        val opening = Opening(scope) {
            if (tries.incrementAndGet() == 1) throw StackOverflowError("an Error, not an Exception") else "the data"
        }
        opening.start()
        withTimeout(5_000) { opening.failed.first { it } }
        opening.retry()
        withTimeout(5_000) { opening.value.first { it != null } }

        opening.retry()
        assertEquals(2, tries.get())
        assertTrue(opening.value.value != null)
    }
}
