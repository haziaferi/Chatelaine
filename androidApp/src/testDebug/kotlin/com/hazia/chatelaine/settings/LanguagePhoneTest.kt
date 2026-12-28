package com.hazia.chatelaine.settings

import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.AndroidLanguage
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import com.hazia.chatelaine.R
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import java.io.File

/** The app's language in Android's own setting for the app (R18): the two are kept the same, in the app as it starts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class LanguagePhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val application: ChatelaineApplication get() = ApplicationProvider.getApplicationContext()
    private val android get() = application.getSystemService(LocaleManager::class.java)

    private val session: AppSession by lazy {
        runBlocking { withTimeout(10_000) { application.session.filterNotNull().first() } }
    }

    private fun waitTitle(text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        runCatching { compose.onNodeWithTag("top-title").assertTextEquals(text) }.isSuccess
    }

    /** What Android's page for the app does, as a tag ("" for the phone's language), and the way back to the app. */
    private fun changedInAndroid(tag: String) {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        android.applicationLocales = LocaleList.forLanguageTags(tag)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }

    @Test
    fun aChoiceInTheAppIsToldToAndroid() {
        session
        waitTitle("Search")
        runBlocking { session.settingsScreen.setLanguage("it") }
        waitTitle("Cerca")
        compose.waitUntil(timeoutMillis = 5_000) { android.applicationLocales.toLanguageTags() == "it" }
        runBlocking { session.settingsScreen.setLanguage(null) }
        waitTitle("Search")
        compose.waitUntil(timeoutMillis = 5_000) { android.applicationLocales.isEmpty }
    }

    @Test
    fun aChangeInAndroidIsTakenUp() {
        session
        waitTitle("Search")
        changedInAndroid("it")
        waitTitle("Cerca")
        compose.waitUntil(timeoutMillis = 5_000) { session.settings.settings.value.language == "it" }
        changedInAndroid("")
        waitTitle("Search")
        assertNull(session.settings.settings.value.language)
    }

    /** What Android offers is what the app is written in. */
    @Test
    fun androidOffersTheAppsLanguages() {
        val offered = mutableListOf<String>()
        application.resources.getXml(R.xml.locales_config).use { xml ->
            while (xml.next() != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType == XmlPullParser.START_TAG && xml.name == "locale") {
                    offered += xml.getAttributeValue("http://schemas.android.com/apk/res/android", "name")
                }
            }
        }
        assertEquals(AppLanguage.entries.map { it.tag }, offered)
    }

    /** A choice made before the app told Android is told at the first start; one made in Android before it, taken up. */
    @Test
    fun theFirstStartKeepsWhatWasChosen() = runBlocking {
        fun store(name: String) = FileSettingsStore(File(application.filesDir, "$name/settings.json"))
        session
        android.applicationLocales = LocaleList.getEmptyLocaleList()
        val before = store("before").also { s -> s.update { it.copy(language = "it") } }
        AndroidLanguage(application, before).agree()
        assertEquals("it", android.applicationLocales.toLanguageTags())
        assertEquals("it", before.settings.value.language)

        val fresh = store("fresh")
        AndroidLanguage(application, fresh).agree()
        assertEquals("it", fresh.settings.value.language)
    }
}
