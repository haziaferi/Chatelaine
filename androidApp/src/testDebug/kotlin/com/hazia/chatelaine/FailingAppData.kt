package com.hazia.chatelaine

import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.app.AppData

/** [real], except that every use of its inventory fails while [failing]: a write that goes wrong, on demand. */
class FailingAppData(private val real: AppData) : AppData by real {
    @Volatile var failing = false

    override val inventory: Inventory
        get() = if (failing) throw IllegalStateException("a forced failure") else real.inventory
}
