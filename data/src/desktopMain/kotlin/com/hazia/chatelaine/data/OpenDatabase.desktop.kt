package com.hazia.chatelaine.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import java.io.File

fun openChatelaineDatabase(file: File, now: () -> Long = System::currentTimeMillis): DatabaseOpen<ChatelaineDatabase> {
    val driver = BundledSQLiteDriver()
    return openDatabase(
        file = file,
        builder = { Room.databaseBuilder<ChatelaineDatabase>(name = file.absolutePath) },
        driver = driver,
        openReadOnly = { driver.open(it, SQLITE_OPEN_READONLY) },
        now = now,
    )
}
