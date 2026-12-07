package com.hazia.chatelaine.core.sync

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Record ids, unique as SPEC:R52 asks: a random UUID made on the device. The default tag kinds' fixed ids and the
 * derived link ids are made elsewhere. `Merger` takes ids as plain strings.
 */
object Ids {
    @OptIn(ExperimentalUuidApi::class)
    fun new(): String = Uuid.random().toString()
}
