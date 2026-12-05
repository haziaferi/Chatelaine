package com.hazia.chatelaine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The phone's start of the data, in [scope]: [open] runs off the main thread, and what it makes is the [value]. A
 * failure, of any kind (an Error too), is not thrown: it is told to [onFailure] and held in [failed], so the screen can
 * say so; [retry] tries again (the app brought back), only while a failure is held and nothing is open.
 */
internal class Opening<T : Any>(
    private val scope: CoroutineScope,
    private val onFailure: (Throwable) -> Unit = {},
    private val open: suspend () -> T,
) {
    private val made = MutableStateFlow<T?>(null)
    private val failedNow = MutableStateFlow(false)

    /** Null until [open] has made it. */
    val value: StateFlow<T?> = made.asStateFlow()

    /** True while the last try failed and no other has started. */
    val failed: StateFlow<Boolean> = failedNow.asStateFlow()

    fun start(): Job = scope.launch { run() }

    /** Tries again when the last try failed: the failure goes, and a new try starts. */
    fun retry() {
        if (made.value == null && failedNow.compareAndSet(true, false)) start()
    }

    private suspend fun run() {
        try {
            made.value = open()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            onFailure(t)
            failedNow.value = true
        }
    }
}
