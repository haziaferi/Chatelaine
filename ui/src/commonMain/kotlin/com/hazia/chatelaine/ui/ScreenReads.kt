package com.hazia.chatelaine.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The reads of a screen whose model lives as long as the app: [read] runs as the screen comes on screen ([shown]) and
 * again after each of [changes], until it leaves ([hidden]). Off screen nothing is read, so a change made on another
 * screen costs nothing here, and the model keeps its last state until the next read lands. A read that fails leaves
 * that state too; the next change reads again.
 */
internal class ScreenReads(scope: CoroutineScope, changes: () -> Flow<Unit>, read: suspend () -> Unit) {

    /** How many of the screen are on screen (a rotation may briefly hold two); the reads follow changes while above 0. */
    private val showing = MutableStateFlow(0)

    init {
        scope.launch {
            showing.map { it > 0 }.distinctUntilChanged().collectLatest { on ->
                if (!on) return@collectLatest
                changes().collectLatest {
                    try {
                        read()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // The last good state stays; the next change reads again.
                    }
                }
            }
        }
    }

    fun shown() = showing.update { it + 1 }

    fun hidden() = showing.update { (it - 1).coerceAtLeast(0) }
}

/** The screen that shows this is on screen: [reads] run until it leaves. */
@Composable
internal fun ReadWhileShown(reads: ScreenReads) {
    DisposableEffect(reads) {
        reads.shown()
        onDispose { reads.hidden() }
    }
}
