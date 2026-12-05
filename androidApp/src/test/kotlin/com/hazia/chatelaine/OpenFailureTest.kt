package com.hazia.chatelaine

import android.database.sqlite.SQLiteCantOpenDatabaseException
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.ui.i18n.EnStrings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A database that will not open for a reason other than damage: the app says so, naming its folder, and does not crash. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class OpenFailureTest {

    @get:Rule val compose = createComposeRule()

    private val context: ChatelaineApplication get() = ApplicationProvider.getApplicationContext()

    @Test
    fun aFailedOpenIsKeptNotThrown() {
        runBlocking { context.start { throw SQLiteCantOpenDatabaseException("unable to open database file") } }

        assertEquals(context.getDatabasePath(DATABASE_NAME).parent, context.openFailure.value)
    }

    @Test
    fun theFailureIsShownInsteadOfABlankSurface() {
        val folder = "/data/user/0/com.hazia.chatelaine/databases"
        compose.setContent { AppHost(session = null, failedFolder = folder) }

        compose.onNodeWithText(EnStrings.databaseUnopenable(folder)).assertExists()
    }
}
