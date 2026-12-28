package com.hazia.chatelaine

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.hazia.chatelaine.data.ChatelaineDatabase
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.DatabaseOpen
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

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
        Start.AlreadyOpen -> oneLine(chosenLanguage(dir, deviceTag)) { alreadyOpen }
        is Start.Unusable -> oneLine(chosenLanguage(dir, deviceTag)) { dataFolderUnusable(start.folder) }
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
    val opened = openAppData(dbFile, dir)
    val app = opened.getOrElse { failure ->
        // Damage is recovered from inside the open (the file set aside); anything else (a lock, a full disk, a
        // set-aside that failed) leaves the file as it was, and says so instead of ending without a word.
        System.err.println("Chatelaine: the database would not open: $failure")
        oneLine(chosenLanguage(dir, deviceTag), height = 240.dp) { databaseUnopenable(dir.path) }
        return
    }
    app.use {
        val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        var session: AppSession? = null
        try {
            var frame: java.awt.Window? = null
            val files = DesktopFiles(settings, { session?.language?.value ?: AppLanguage.EN }) { frame }
            val backups = DesktopBackupLoop(app, settings, files::folder, scope).also { it.start() }
            val shown = AppSession(
                app, settings, scope, deviceTag, files = files,
                onBackupFolderChanged = { if (it != null) backups.backupNow() },
                onBackupsStarted = backups::backupNow,
            ).also { session = it }
            application(exitProcessOnExit = false) {
                Window(onCloseRequest = ::exitApplication, title = "Chatelaine", state = rememberWindowState(size = WINDOW)) {
                    frame = window
                    DisposableEffect(window) {
                        val listener = savesWhenLeft(shown::saveDrafts)
                        window.addWindowListener(listener)
                        onDispose { window.removeWindowListener(listener) }
                    }
                    ChatelaineApp(shown)
                }
            }
        } finally {
            val stopped = runBlocking { closeSession(session?.let { s -> s::flush }, scope) }
            if (!stopped) {
                // Something still runs past the limits: a write that never returns, or a round stuck in I/O far
                // longer than a slow drive takes. Waiting on it would hold the database's close, and so the folder's
                // lock, for ever. The process ends under it instead: the system releases both, SQLite's journal keeps
                // the database whole, and a backup or sync file cut short is only a `.tmp-` file: the next backup or
                // export deletes it (Backup.write, FolderSync.export), and a photo's is written again and moved, or
                // deleted once its file stands (BlobSync.exchange).
                System.err.println("Chatelaine: a write or a round did not finish; ending without waiting for it")
                exitProcess(1)
            }
        }
    }
}

/**
 * Saves what is typed ([save]) as the window stops being the active one: another app, or the lock screen, from where
 * Windows may shut down and end the process without closing the window first. As the phone's app does on leaving.
 */
internal fun savesWhenLeft(save: () -> Unit): WindowAdapter = object : WindowAdapter() {
    override fun windowDeactivated(e: WindowEvent?) = save()
}

/** How long closing the window waits for the open pages' drafts to save. */
private const val FLUSH_MILLIS = 3_000L

/**
 * How long closing the window then waits for the sync rounds and backup checks to stop. Cancelling one does not
 * interrupt the blocking file I/O it may be in (a backup being written, a log being exported): the wait lets a healthy
 * round on a slow drive or a busy network folder end on its own. Past it, the process ends under the round.
 */
private const val STOP_MILLIS = 5_000L

/**
 * What closing the window does before the database closes. [flush] (the session's) saves what was typed, as a job of
 * its own in [scope] whose wait ends after [flushMillis] even when a write in it cannot be cancelled; a flush that
 * fails is logged. Then [scope] (the rounds, the checks, a flush still running) is cancelled, its end awaited for at
 * most [stopMillis]. True when everything stopped: the database may close. False when something did not, as a write
 * that never returns: the caller must not wait on the database for it.
 */
internal suspend fun closeSession(
    flush: (suspend () -> Unit)?,
    scope: CoroutineScope,
    flushMillis: Long = FLUSH_MILLIS,
    stopMillis: Long = STOP_MILLIS,
): Boolean {
    if (flush != null) {
        try {
            withTimeoutOrNull(flushMillis) { scope.async { flush() }.await() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            System.err.println("Chatelaine: saving the open pages failed: $e")
        }
    }
    // The rounds stop before the database closes, also when the window ends by an error or the flush failed.
    return withTimeoutOrNull(stopMillis) { scope.coroutineContext.job.cancelAndJoin() } != null
}

/**
 * The data in [dir], or the failure that kept the database from opening. A damaged file never fails here: the open
 * sets it aside and starts a fresh one (R50). What does fail (a locked file, a full disk) leaves the file untouched.
 */
internal fun openAppData(
    dbFile: File,
    dir: File,
    open: () -> DatabaseOpen<ChatelaineDatabase> = { openChatelaineDatabase(dbFile) },
): Result<LocalAppData> = runCatching { LocalAppData.shared(dbFile, dir, open = open) }

/** The language chosen in Settings, else the device's, for what is said without the data in [dir] open. */
internal fun chosenLanguage(dir: File, deviceTag: String): AppLanguage =
    AppLanguage.resolve(FileSettingsStore.storedLanguage(File(dir, "$LOCAL_DIR/settings.json")), deviceTag)

/** A one-line window: a second start, a data folder that cannot be used, or a database that would not open. */
private fun oneLine(language: AppLanguage, height: Dp = 160.dp, text: Strings.() -> String) = application(exitProcessOnExit = false) {
    Window(onCloseRequest = ::exitApplication, title = "Chatelaine", state = rememberWindowState(size = DpSize(480.dp, height))) {
        ChatelaineTheme(language, isSystemInDarkTheme()) {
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
