package com.hazia.chatelaine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.theme.ChatelaineTheme
import com.hazia.chatelaine.ui.theme.LocalPalette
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
            val ready = session
            if (ready != null) {
                ChatelaineApp(ready)
            } else {
                ChatelaineTheme(AppLanguage.resolve(null, Locale.getDefault().toLanguageTag()), isSystemInDarkTheme()) {
                    Box(Modifier.fillMaxSize().background(LocalPalette.current.bg))
                }
            }
        }
    }
}
