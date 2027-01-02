package com.hazia.chatelaine.settings

import android.app.LocaleManager
import android.content.pm.ActivityInfo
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
import com.hazia.chatelaine.ui.nav.Route
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.Locale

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

    /** "Same as the device" is the phone's own language, not the one the app was last given, and follows it. */
    @Test
    fun thePhonesOwnLanguageIsFollowed() {
        val process = Locale.getDefault()
        try {
            session
            runBlocking { session.settingsScreen.setLanguage("en") }
            waitTitle("Search")
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            RuntimeEnvironment.setQualifiers("+it")
            // As on a phone, where the process has the language chosen for the app.
            Locale.setDefault(Locale.ENGLISH)
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            compose.waitUntil(timeoutMillis = 5_000) { session.settingsScreen.state.value.deviceLanguage == AppLanguage.IT }
            waitTitle("Search")
            runBlocking { session.settingsScreen.setLanguage(null) }
            waitTitle("Cerca")
        } finally {
            Locale.setDefault(process)
        }
    }

    /** A question left open while the language is changed in Android asks for its word in the new one (R152). */
    @Test
    fun anOpenDeleteQuestionTakesTheNewLanguage() {
        val (shed, sewing) = runBlocking { session.app.inventory.addPlace("Shed") to session.app.inventory.addTag("sewing") }
        // Neither is empty: an empty one asks for no word.
        runBlocking { session.app.inventory.tag(listOf(session.app.inventory.addItem("Rake", shed)), sewing) }
        val place = session.placePage(shed)
        compose.waitUntil(timeoutMillis = 5_000) { !place.state.value.loading }
        runBlocking { place.requestDelete() }
        compose.runOnUiThread { session.nav.open(Route.Tags) } // it reads only while it shows
        compose.waitUntil(timeoutMillis = 5_000) { session.tags.state.value.groups.isNotEmpty() }
        session.tags.open(sewing)
        compose.waitUntil(timeoutMillis = 5_000) { session.tags.state.value.open != null }
        runBlocking { session.tags.requestDelete() }
        assertEquals(listOf("DELETE", "DELETE"), listOf(place.state.value.word, session.tags.state.value.word))
        changedInAndroid("it")
        compose.waitUntil(timeoutMillis = 5_000) { place.state.value.word == "ELIMINA" && session.tags.state.value.word == "ELIMINA" }
        place.setTyped("elimina")
        assertTrue(place.state.value.deleteReady)
    }

    /** A change of language, in Android or of the phone itself, does not start the open screen anew. */
    @Test
    fun aChangeKeepsTheActivity() {
        val info = compose.activity.packageManager.getActivityInfo(compose.activity.componentName, 0)
        val language = ActivityInfo.CONFIG_LOCALE or ActivityInfo.CONFIG_LAYOUT_DIRECTION
        assertEquals(language, info.configChanges and language)
    }

    /** What Android offers is what the app is written in (`BackupRulesTest` reads the manifest's line that names the list). */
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

        // Both changed: Android's stands.
        val both = store("both").also { s -> s.update { it.copy(language = "en") } }
        AndroidLanguage(application, both).agree()
        assertEquals("it", both.settings.value.language)
        assertEquals("it", android.applicationLocales.toLanguageTags())
    }
}
