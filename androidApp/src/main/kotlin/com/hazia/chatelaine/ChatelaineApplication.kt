package com.hazia.chatelaine

import android.app.Application
import android.util.Log
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.ui.AppSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.Locale

/**
 * The app's process: it opens the data once, off the main thread (opening blocks), and keeps the [session] for as
 * long as the process lives, so a rotation or a new activity keeps the query, the filters and the selection. The
 * database is reached through [LocalAppData.shared], the process's one opener, which the debug harness and the daily
 * backup ([BackupWorker]) share; the [settings] store is the process's one too. At start, a backup folder set means the
 * daily backup is queued (one already queued is kept).
 */
class ChatelaineApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val opened = MutableStateFlow<AppSession?>(null)
    private var data: LocalAppData? = null

    private val failed = MutableStateFlow<String?>(null)

    /** Null until the data is open; the activity shows the theme's surface meanwhile. */
    val session: StateFlow<AppSession?> = opened.asStateFlow()

    /**
     * The folder of a database that would not open, else null: the activity says so instead of a blank surface. A
     * damaged file never gets here (the open sets it aside, R50); a full disk, a lock or a failed set-aside does.
     */
    val openFailure: StateFlow<String?> = failed.asStateFlow()

    /** This device's settings, one store per process (read when first used, blocking). */
    val settings: FileSettingsStore by lazy { FileSettingsStore(File(filesDir, "$LOCAL_DIR/settings.json")) }

    /** The pickers and folders; the activity on screen registers the pickers ([AndroidFiles.attach]). */
    val files: AndroidFiles by lazy { AndroidFiles(this) }

    /** The process's one data, opened by the first call (blocking: call it off the main thread). */
    fun appData(): LocalAppData =
        LocalAppData.shared(getDatabasePath(DATABASE_NAME), filesDir) { openChatelaineDatabase(this) }.also { data = it }

    override fun onCreate() {
        super.onCreate()
        scope.launch { start(::appData) }
    }

    /** Opens the data with [open] and makes the session; a failure to open is kept in [openFailure], not thrown. */
    internal suspend fun start(open: () -> LocalAppData) {
        val app = try {
            open()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "the database would not open", e)
            failed.value = getDatabasePath(DATABASE_NAME).parent.orEmpty()
            return
        }
        val settings = settings
        // A scheduler not ready must not keep the app from opening: the next start schedules again.
        if (settings.settings.value.backupFolder != null) {
            runCatching { BackupWorker.schedule(this@ChatelaineApplication, replace = false) }
        }
        currentCoroutineContext().ensureActive()
        opened.value = AppSession(
            app, settings, scope, Locale.getDefault().toLanguageTag(), files = files,
            onBackupFolderChanged = { backupFolderChanged(this@ChatelaineApplication, it) },
            onBackupsStarted = { BackupWorker.runNow(this@ChatelaineApplication) },
        )
    }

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
