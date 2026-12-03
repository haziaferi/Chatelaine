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
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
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
import java.util.Locale

/** The Windows window's first size: the size the layout was designed at (docs/design/search.md). */
private val WINDOW = DpSize(1280.dp, 800.dp)

/**
 * The Windows app. The data folder is [desktopDataDir]'s; one app per folder ([startIn], the lock taken before the
 * database opens, since two opening at once would each renew the device id). A second start, or a folder that cannot
 * be used, shows one line saying so, and ends when that window closes.
 */
fun main() {
    val deviceTag = Locale.getDefault().toLanguageTag()
    val dir = desktopDataDir(System.getenv(), System.getProperty("user.home"))
    when (val start = startIn(dir)) {
        Start.AlreadyOpen -> oneLine(deviceTag) { alreadyOpen }
        is Start.Unusable -> oneLine(deviceTag) { dataFolderUnusable(start.folder) }
        is Start.Open -> start.lock.use { run(dir, deviceTag) }
    }
}

/**
 * Opens the data and shows the app until its window closes. `exitProcessOnExit = false`: closing the window returns
 * here, so the sync rounds and the backup checks stop, then the database closes, then the caller lets go of the lock.
 * The daily backup runs while the app does ([DesktopBackupLoop]); a backup folder picked in Settings makes one at once.
 */
private fun run(dir: File, deviceTag: String) {
    val dbFile = File(dir, DATABASE_NAME)
    LocalAppData.shared(dbFile, dir, open = { openChatelaineDatabase(dbFile) }).use { app ->
        val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            var frame: java.awt.Window? = null
            val files = DesktopFiles { frame }
            val backups = DesktopBackupLoop(app, settings, files::folder, scope).also { it.start() }
            val session = AppSession(
                app, settings, scope, deviceTag, files = files,
                onBackupFolderChanged = { if (it != null) backups.backupNow() },
                onBackupsStarted = backups::backupNow,
            )
            application(exitProcessOnExit = false) {
                Window(onCloseRequest = ::exitApplication, title = "Chatelaine", state = rememberWindowState(size = WINDOW)) {
                    frame = window
                    ChatelaineApp(session)
                }
            }
        } finally {
            // The rounds stop before the database closes, also when the window ends by an error.
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        }
    }
}

/** A one-line window: a second start, or a data folder that cannot be used. */
private fun oneLine(deviceTag: String, text: Strings.() -> String) = application(exitProcessOnExit = false) {
    Window(onCloseRequest = ::exitApplication, title = "Chatelaine", state = rememberWindowState(size = DpSize(480.dp, 160.dp))) {
        ChatelaineTheme(AppLanguage.resolve(null, deviceTag), isSystemInDarkTheme()) {
            val p = LocalPalette.current
            val body = Tokens.type.getValue("body")
            BasicText(
                LocalStrings.current.text(),
                Modifier.fillMaxSize().background(p.bg).padding(Tokens.space.getValue("gutter")),
                style = TextStyle(color = p.ink, fontSize = body.size, lineHeight = body.line, fontWeight = body.weight),
            )
        }
    }
}
