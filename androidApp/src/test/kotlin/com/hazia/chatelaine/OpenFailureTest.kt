package com.hazia.chatelaine

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Data that will not open for a reason other than damage: the phone says so, and does not crash or stay blank. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class OpenFailureTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun theFailureIsShownInsteadOfABlankSurface() {
        compose.setContent { AppHost(session = null, failed = true) }

        compose.onNodeWithText(EnStrings.databaseUnopenablePhone).assertExists()
    }

    /** R18: the line is in the app's language, which Android gives the activity. */
    @Test
    @Config(sdk = [36], qualifiers = "it")
    fun theFailureIsInTheAppsLanguage() {
        compose.setContent { AppHost(session = null, failed = true) }

        compose.onNodeWithText(ItStrings.databaseUnopenablePhone).assertExists()
    }

    /** L3: no other program holds the app's own files on a phone, and its private folder means nothing to the person. */
    @Test
    fun thePhoneLineNamesNoFolderAndNoOtherProgram() {
        for (line in listOf(EnStrings.databaseUnopenablePhone, ItStrings.databaseUnopenablePhone)) {
            assertFalse(line, "/" in line)
            assertFalse(line, "program" in line.lowercase())
        }
    }
}
