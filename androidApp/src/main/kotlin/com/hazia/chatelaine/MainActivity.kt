package com.hazia.chatelaine

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.ChatelaineTheme
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.theme.Tokens
import android.os.Bundle

/**
 * The app's one screen host: edge to edge, the theme's surface until the session is ready, then the app. It holds the
 * system's pickers for Settings ([AndroidFiles.attach]).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as ChatelaineApplication
        app.files.attach(this)
        setContent {
            val session by app.session.collectAsState()
            val failed by app.openFailed.collectAsState()
            AppHost(session, failed)
        }
    }

    /**
     * Back on screen: after the data would not open (space freed meanwhile), it tries again; with it open, it syncs now
     * (R51), as the timer of the rounds stands still while the phone sleeps. The session's own first round is at its
     * start, so there is none to ask for before it.
     */
    override fun onStart() {
        super.onStart()
        val app = application as ChatelaineApplication
        app.languageMayHaveChanged()
        app.retryOpen()
        app.session.value?.sync?.syncNow()
    }

    /**
     * Off screen, Android may end the process without a word: what was typed is saved now. Not for a rotation: the
     * session outlives the activity, and a half-typed field would be saved at every turn of the phone.
     */
    override fun onStop() {
        if (!isChangingConfigurations) (application as ChatelaineApplication).session.value?.saveDrafts()
        super.onStop()
    }
}

/**
 * The app once [session] is ready; before that, the theme's surface. When the data would not open ([failed]), the line
 * that says so, instead of a surface that never changes.
 */
@Composable
internal fun AppHost(session: AppSession?, failed: Boolean) {
    if (session != null && !failed) {
        ChatelaineApp(session)
        return
    }
    val deviceTag = LocalConfiguration.current.locales[0].toLanguageTag()
    ChatelaineTheme(AppLanguage.resolve(null, deviceTag), isSystemInDarkTheme()) {
        val p = LocalPalette.current
        Box(Modifier.fillMaxSize().background(p.bg)) {
            if (failed) {
                val body = Tokens.type.getValue("body")
                BasicText(
                    LocalStrings.current.databaseUnopenablePhone,
                    Modifier.safeDrawingPadding().padding(Tokens.space.getValue("gutter")),
                    style = TextStyle(color = p.ink, fontSize = body.size, lineHeight = body.line, fontWeight = body.weight),
                )
            }
        }
    }
}
