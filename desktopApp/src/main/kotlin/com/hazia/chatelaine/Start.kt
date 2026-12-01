package com.hazia.chatelaine

import java.io.File
import java.io.IOException

/** How a start of the Windows app goes, before the database opens. */
sealed interface Start {
    /** This app holds the data folder's lock until [lock] is closed. */
    class Open(val lock: AutoCloseable) : Start

    /** Another app has the folder open. */
    data object AlreadyOpen : Start

    /** The [folder] cannot be made or written (a drive gone, no permission): said in a window, not a crash. */
    class Unusable(val folder: String) : Start
}

/** Takes the single-instance lock in [dir] ([lockSingleInstance]) and says how the start goes. */
fun startIn(dir: File): Start = try {
    lockSingleInstance(dir)?.let { Start.Open(it) } ?: Start.AlreadyOpen
} catch (_: IOException) {
    Start.Unusable(dir.path)
}
