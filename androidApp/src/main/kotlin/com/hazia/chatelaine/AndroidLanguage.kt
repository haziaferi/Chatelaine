package com.hazia.chatelaine

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.ui.i18n.AppLanguage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The app's language in Android's own setting for the app (R18), kept the same as the choice in [settings]: Android's
 * words in the app (TalkBack's states, Copy and Paste) then come in it, and it can be changed there too.
 */
internal class AndroidLanguage(context: Context, private val settings: SettingsStore) {
    private val android = context.getSystemService(LocaleManager::class.java)
    private val one = Mutex()

    /** The phone's own language: `Locale.getDefault()` is the app's, once one is chosen. */
    fun ofTheDevice(): String = android.systemLocales.takeUnless { it.isEmpty }?.get(0)?.toLanguageTag().orEmpty()

    /**
     * Whichever side changed since the two last agreed is taken up by the other; both changed, Android's stands. To be
     * called when either may have changed.
     */
    suspend fun agree() = one.withLock {
        val there = android.applicationLocales.takeUnless { it.isEmpty }?.let { AppLanguage.resolve(null, it[0].toLanguageTag()).tag }
        val stored = settings.settings.value
        val here = AppLanguage.known(stored.language)?.tag
        if (there != stored.androidLanguage) {
            settings.update { it.copy(language = there, androidLanguage = there) }
        } else if (here != there) {
            android.applicationLocales = here?.let(LocaleList::forLanguageTags) ?: LocaleList.getEmptyLocaleList()
            settings.update { it.copy(androidLanguage = here) }
        }
    }
}
