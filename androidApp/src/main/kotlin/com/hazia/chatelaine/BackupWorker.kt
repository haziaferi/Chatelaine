package com.hazia.chatelaine

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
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
 * settings (Settings says so) and the next run tries again; one held after a recovery makes nothing.
 */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val process = applicationContext as ChatelaineApplication
        val settings = process.settings
        if (settings.settings.value.backupFolder == null) return Result.success()
        try {
            val app = withContext(Dispatchers.IO) { process.appData() }
            backupIfDue(app, settings, { folderOf(applicationContext, it) }, System.currentTimeMillis(), force = true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Recorded by backupIfDue for Settings; the next run tries again.
        }
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "chatelaine-daily-backup"

        /** How the worker opens the stored folder: the picked tree. A seam for tests (a directory instead). */
        internal val SAF: (Context, String) -> SyncFolder = { context, ref -> SafSyncFolder(context, Uri.parse(ref)) }

        @Volatile
        internal var folderOf: (Context, String) -> SyncFolder = SAF

        /**
         * Queues the daily work. [replace]: a folder just picked, so the work starts anew and its first run comes at
         * once; otherwise (the app's start) one already queued is kept.
         */
        fun schedule(context: Context, replace: Boolean) {
            val request = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS).build()
            val policy = if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_NAME, policy, request)
        }

        /** Stop backups: the daily work goes. */
        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
        }
    }
}

/** Settings' backup folder picked ([ref]) or stopped (null): the daily work is scheduled anew, its first run at once, or cancelled. */
fun backupFolderChanged(context: Context, ref: String?) {
    if (ref != null) BackupWorker.schedule(context, replace = true) else BackupWorker.cancel(context)
}
