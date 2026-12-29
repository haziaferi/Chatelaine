package com.hazia.chatelaine

import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.app.AppData
import java.util.concurrent.CountDownLatch

/**
 * [real], except that every use of its inventory fails while [failing]: a write that goes wrong, on demand; with a
 * [gate], once that is open.
 */
class FailingAppData(private val real: AppData) : AppData by real {
    @Volatile var failing = false
    @Volatile var gate: CountDownLatch? = null

    override val inventory: Inventory
        get() {
            gate?.await()
            return if (failing) throw IllegalStateException("a forced failure") else real.inventory
        }
}
