package com.hazia.chatelaine

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.ChatelaineTheme
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.theme.Tokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Path
import java.util.Locale

/** The Windows window's first size: the size the layout was designed at (docs/design/search.md). */
private val WINDOW = DpSize(1280.dp, 800.dp)

/**
 * The Windows app. The data folder is [desktopDataDir]'s; one app per folder ([lockSingleInstance], taken before the
 * database opens, since two opening at once would each renew the device id). A second start shows one line saying
 * Chatelaine is already open, and ends when that window closes.
 */
fun main() {
    val deviceTag = Locale.getDefault().toLanguageTag()
    val dir = desktopDataDir(System.getenv(), System.getProperty("user.home"))
    val lock = lockSingleInstance(dir)
    if (lock == null) {
        alreadyOpen(deviceTag)
        return
    }
    lock.use {
        val dbFile = File(dir, DATABASE_NAME)
        LocalAppData.shared(dbFile, dir, open = { openChatelaineDatabase(dbFile) }).use { app ->
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val session = AppSession(app, settings, scope, deviceTag) { folder -> DirectorySyncFolder(Path.of(folder)) }
            application {
                Window(onCloseRequest = ::exitApplication, title = "Chatelaine", state = rememberWindowState(size = WINDOW)) {
                    ChatelaineApp(session)
                }
            }
            // The rounds stop before the database closes.
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        }
    }
}

/** The one-line window of a second start. */
private fun alreadyOpen(deviceTag: String) = application {
    Window(onCloseRequest = ::exitApplication, title = "Chatelaine", state = rememberWindowState(size = DpSize(480.dp, 160.dp))) {
        ChatelaineTheme(AppLanguage.resolve(null, deviceTag), isSystemInDarkTheme()) {
            val p = LocalPalette.current
            val body = Tokens.type.getValue("body")
            BasicText(
                LocalStrings.current.alreadyOpen,
                Modifier.fillMaxSize().background(p.bg).padding(Tokens.space.getValue("gutter")),
                style = TextStyle(color = p.ink, fontSize = body.size, lineHeight = body.line, fontWeight = body.weight),
            )
        }
    }
}
