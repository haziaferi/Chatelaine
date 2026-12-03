package com.hazia.chatelaine

import android.content.Context
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.backupIfDue
import com.hazia.chatelaine.data.sync.SafSyncFolder
import com.hazia.chatelaine.data.sync.SyncFolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * The daily backup (R60), run by WorkManager every 24 hours while a backup folder is set: [backupIfDue] into the folder
 * the settings name, through the process's one data and settings store ([ChatelaineApplication]), so the backup and
 * the screens never hold two copies of either. With no folder it does nothing. A backup that fails is recorded in the
 * settings at once (Settings says so) and tried again after 15, 30 and 60 minutes ([RETRIES], WorkManager's exponential
 * backoff); after that it waits for the next daily run. One held after a recovery makes nothing.
 */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val process = applicationContext as ChatelaineApplication
        val settings = process.settings
        val folder = settings.settings.value.backupFolder ?: return Result.success()
        val now = System.currentTimeMillis()
        val app = try {
            withContext(Dispatchers.IO) { openData(process) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The data would not open: said in Settings as a failed backup, as backupIfDue says one.
            runCatching {
                settings.update { if (it.backupFolder == folder) it.copy(backupFailedMillis = it.backupFailedMillis ?: now) else it }
            }
            return failed()
        }
        return try {
            backupIfDue(app, settings, { folderOf(applicationContext, it) }, now, force = true)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Recorded by backupIfDue for Settings.
            failed()
        }
    }

    /** A try that failed: again after the backoff while tries are left, else the next daily run. */
    private fun failed(): Result = if (runAttemptCount < RETRIES) Result.retry() else Result.failure()

    companion object {
        const val UNIQUE_NAME = "chatelaine-daily-backup"

        /** How many times a failed backup is tried again: after 15, 30 and 60 minutes. */
        const val RETRIES = 3

        /** The first wait before a failed backup is tried again; each later one doubles. */
        const val RETRY_FIRST_MINUTES = 15L

        /** The one-off backup after Start backups (settings.md decision 4). */
        const val NOW_NAME = "chatelaine-backup-now"

        /** How the worker opens the process's data. A seam for tests (one that fails to open). */
        internal val PROCESS_DATA: (ChatelaineApplication) -> AppData = { it.appData() }

        @Volatile
        internal var openData: (ChatelaineApplication) -> AppData = PROCESS_DATA

        /** A backup now, once (backups started after a recovery); one already asked for is replaced. */
        fun runNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(NOW_NAME, ExistingWorkPolicy.REPLACE, nowRequest())
        }

        /** How the worker opens the stored folder: the picked tree. A seam for tests (a directory instead). */
        internal val SAF: (Context, String) -> SyncFolder = { context, ref -> SafSyncFolder(context, Uri.parse(ref)) }

        @Volatile
        internal var folderOf: (Context, String) -> SyncFolder = SAF

        /**
         * Queues the daily work. [replace]: a folder just picked, so the work starts anew and its first run comes at
         * once; otherwise (the app's start) one already queued is kept.
         */
        fun schedule(context: Context, replace: Boolean) {
            val request = dailyRequest()
            val policy = if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_NAME, policy, request)
        }

        /** The daily work: every 24 hours, a failed run tried again from [RETRY_FIRST_MINUTES], doubling. */
        internal fun dailyRequest(): PeriodicWorkRequest = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_FIRST_MINUTES, TimeUnit.MINUTES)
            .build()

        /** The one-off backup, with the same backoff. */
        internal fun nowRequest(): OneTimeWorkRequest = OneTimeWorkRequestBuilder<BackupWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_FIRST_MINUTES, TimeUnit.MINUTES)
            .build()

        /** Stop backups: the daily work goes, and a backup asked for now. */
        fun cancel(context: Context) {
            WorkManager.getInstance(context).run {
                cancelUniqueWork(UNIQUE_NAME)
                cancelUniqueWork(NOW_NAME)
            }
        }
    }
}

/** Settings' backup folder picked ([ref]) or stopped (null): the daily work is scheduled anew, its first run at once, or cancelled. */
fun backupFolderChanged(context: Context, ref: String?) {
    if (ref != null) BackupWorker.schedule(context, replace = true) else BackupWorker.cancel(context)
}
