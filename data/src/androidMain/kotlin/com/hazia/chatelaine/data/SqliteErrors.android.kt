package com.hazia.chatelaine.data

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteReadOnlyDatabaseException

actual fun isCorruptDatabase(failure: Throwable): Boolean =
    generateSequence(failure) { it.cause }.any { it is SQLiteDatabaseCorruptException || it is DatabaseCheckFailed }

actual fun isConstraintViolation(failure: Throwable): Boolean =
    generateSequence(failure) { it.cause }.any { it is SQLiteConstraintException }

actual fun isReadOnlyFailure(failure: Throwable): Boolean =
    generateSequence(failure) { it.cause }.any { it is SQLiteReadOnlyDatabaseException }
