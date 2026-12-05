package com.hazia.chatelaine

import android.os.Bundle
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
import androidx.compose.ui.text.TextStyle
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.ChatelaineTheme
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.theme.Tokens
import java.util.Locale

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
            val failure by app.openFailure.collectAsState()
            AppHost(session, failure)
        }
    }
}

/**
 * The app once [session] is ready; before that, the theme's surface. When the database would not open, the line that
 * says so, naming the [failedFolder] it is in, instead of a surface that never changes.
 */
@Composable
internal fun AppHost(session: AppSession?, failedFolder: String?) {
    if (session != null && failedFolder == null) {
        ChatelaineApp(session)
        return
    }
    ChatelaineTheme(AppLanguage.resolve(null, Locale.getDefault().toLanguageTag()), isSystemInDarkTheme()) {
        val p = LocalPalette.current
        Box(Modifier.fillMaxSize().background(p.bg)) {
            if (failedFolder != null) {
                val body = Tokens.type.getValue("body")
                BasicText(
                    LocalStrings.current.databaseUnopenable(failedFolder),
                    Modifier.safeDrawingPadding().padding(Tokens.space.getValue("gutter")),
                    style = TextStyle(color = p.ink, fontSize = body.size, lineHeight = body.line, fontWeight = body.weight),
                )
            }
        }
    }
}
