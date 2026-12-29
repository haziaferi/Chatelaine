package com.hazia.chatelaine

import android.view.accessibility.AccessibilityManager
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Undo stays 10 seconds, and longer when Android's "Time to take action" asks for it (R96). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36])
class UndoTimeTest {

    @Test
    fun undoStaysAsLongAsAndroidAsks() {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        val android = shadowOf(app.getSystemService(AccessibilityManager::class.java))
        // The first start of a simulated Android on a busy PC took over 10 s: this only stops a start that hangs.
        val session = runBlocking { withTimeout(60_000) { app.session.filterNotNull().first() } }
        assertEquals(10_000L, session.undoMillis())
        // Changed while the app runs: the next bar follows it.
        android.setInteractiveUiTimeout(120_000)
        assertEquals(120_000L, session.undoMillis())
        // A shorter time asked for does not shorten it.
        android.setInteractiveUiTimeout(5_000)
        assertEquals(10_000L, session.undoMillis())
        android.setInteractiveUiTimeout(0)
        assertEquals(10_000L, session.undoMillis())
    }
}
