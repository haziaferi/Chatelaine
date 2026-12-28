package com.hazia.chatelaine

import android.app.Application
import android.content.res.Configuration
import android.util.Log
import android.view.accessibility.AccessibilityManager
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * The app's process: it opens the data once, off the main thread (opening blocks), and keeps the [session] for as
 * long as the process lives, so a rotation or a new activity keeps the query, the filters and the selection. The
 * database is reached through [LocalAppData.shared], the process's one opener, which the debug harness and the daily
 * backup ([BackupWorker]) share; the [settings] store is the process's one too. At start, a backup folder set means the
 * daily backup is queued (one already queued is kept).
 */
class ChatelaineApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var data: LocalAppData? = null

    /** The data opened and the session made, or the failure held ([Opening]). */
    private val opening = Opening(scope, onFailure = { Log.e(TAG, "the data would not open", it) }) { makeSession() }

    /** Null until the data is open; the activity shows the theme's surface meanwhile. */
    val session: StateFlow<AppSession?> = opening.value

    /**
     * True when the data would not open: the activity says so instead of a blank surface. A damaged file never gets
     * here (the open sets it aside, R50); a full storage, an I/O error or a failed set-aside does. [retryOpen] tries
     * again.
     */
    val openFailed: StateFlow<Boolean> = opening.failed

    /** This device's settings, one store per process (read when first used, blocking). */
    val settings: FileSettingsStore by lazy { FileSettingsStore(File(filesDir, "$LOCAL_DIR/settings.json")) }

    private val language by lazy { AndroidLanguage(this, settings) }

    /** The pickers and folders; the activity on screen registers the pickers ([AndroidFiles.attach]). */
    val files: AndroidFiles by lazy { AndroidFiles(this) }

    /** The process's one data, opened by the first call (blocking: call it off the main thread). */
    fun appData(): LocalAppData =
        LocalAppData.shared(getDatabasePath(DATABASE_NAME), filesDir) { openChatelaineDatabase(this) }.also { data = it }

    override fun onCreate() {
        super.onCreate()
        opening.start()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        languageMayHaveChanged()
    }

    /** The app's language, or the phone's, may have been changed in Android's settings. */
    fun languageMayHaveChanged() {
        scope.launch {
            agreeOnLanguage()
            session.value?.deviceLanguageIs(language.ofTheDevice())
        }
    }

    /** Never keeps the app from opening: a setting that cannot be read or written is tried again at the next change or start. */
    private suspend fun agreeOnLanguage() {
        try {
            language.agree()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "the language was not agreed with Android", e)
        }
    }

    /** When the data would not open, tries again (the app brought back, space freed meanwhile); else nothing. */
    fun retryOpen() = opening.retry()

    /** Opens the data and makes the session (blocking: run off the main thread). */
    private suspend fun makeSession(): AppSession {
        // Before the data opens: should it not, that is said in the chosen language too.
        agreeOnLanguage()
        val app = appData()
        val settings = settings
        // A scheduler not ready must not keep the app from opening: the next start schedules again.
        if (settings.settings.value.backupFolder != null) {
            runCatching { BackupWorker.schedule(this@ChatelaineApplication, replace = false) }
        }
        currentCoroutineContext().ensureActive()
        scope.launch { settings.settings.map { it.language }.distinctUntilChanged().collect { agreeOnLanguage() } }
        return AppSession(
            app, settings, scope, language.ofTheDevice(), files = files,
            onBackupFolderChanged = { backupFolderChanged(this@ChatelaineApplication, it) },
            onBackupsStarted = { BackupWorker.runNow(this@ChatelaineApplication) },
            undoMillis = ::undoMillis,
        )
    }

    /** How long a bar with Undo stays: [UNDO_MILLIS], or longer when Android's "Time to take action" asks for it (R96). */
    private fun undoMillis(): Long = getSystemService(AccessibilityManager::class.java).getRecommendedTimeoutMillis(
        UNDO_MILLIS.toInt(), AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS,
    ).toLong()

    private companion object {
        const val TAG = "Chatelaine"
    }

    /** Never called on a phone; Robolectric calls it after each test, and the next test opens its own data. */
    override fun onTerminate() {
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        data?.close()
        super.onTerminate()
    }
}
