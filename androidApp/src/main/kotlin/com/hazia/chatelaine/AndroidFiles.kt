package com.hazia.chatelaine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.asByteInput
import com.hazia.chatelaine.data.io.asInputStream
import com.hazia.chatelaine.photo.JpegShrink
import java.io.ByteArrayOutputStream
import com.hazia.chatelaine.data.sync.SafSyncFolder
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.ui.FolderClash
import com.hazia.chatelaine.ui.PickedFile
import com.hazia.chatelaine.ui.clashOf
import com.hazia.chatelaine.ui.PlatformFiles
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference

/**
 * The phone's pickers and folders (settings.md): the Storage Access Framework's folder picker (`OpenDocumentTree`, its
 * read and write grant kept across restarts) and file picker (`OpenDocument`, a `.zip`); a picked tree is the sync's
 * or the backups' [SafSyncFolder]. The pickers belong to the activity on screen: [attach] registers them with it. The
 * process keeps one of these, so a pick survives a rotation (the new activity's launcher gets the result).
 */
class AndroidFiles(context: Context) : PlatformFiles {
    private val context = context.applicationContext

    /** For tests only: answers every call in place of the system's pickers and folders. */
    @Volatile var replacement: PlatformFiles? = null

    @Volatile private var folderLauncher: ActivityResultLauncher<Uri?>? = null
    @Volatile private var zipLauncher: ActivityResultLauncher<Array<String>>? = null
    private val folderResult = AtomicReference<CompletableDeferred<Uri?>?>(null)
    private val zipResult = AtomicReference<CompletableDeferred<Uri?>?>(null)
    @Volatile private var photoLauncher: ActivityResultLauncher<PickVisualMediaRequest>? = null
    private val photoResult = AtomicReference<CompletableDeferred<Uri?>?>(null)

    /** Registers the pickers with [activity]; call it in the activity's `onCreate`, before it starts. */
    fun attach(activity: ComponentActivity) {
        val folders = activity.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            folderResult.getAndSet(null)?.complete(uri)
        }
        val zips = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            zipResult.getAndSet(null)?.complete(uri)
        }
        // Android's own photo picker (ACTION_PICK_IMAGES, or the document picker where it is missing); never the
        // Play services backport, which only a manifest entry would bring in (R16).
        val photos = activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            photoResult.getAndSet(null)?.complete(uri)
        }
        folderLauncher = folders
        zipLauncher = zips
        photoLauncher = photos
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                if (folderLauncher === folders) folderLauncher = null
                if (zipLauncher === zips) zipLauncher = null
                if (photoLauncher === photos) photoLauncher = null
                // Left for good, not rotated: a pick still open ends with nothing picked.
                if (activity.isFinishing) {
                    folderResult.getAndSet(null)?.complete(null)
                    zipResult.getAndSet(null)?.complete(null)
                    photoResult.getAndSet(null)?.complete(null)
                }
            }
        })
    }

    override suspend fun pickFolder(): String? {
        replacement?.let { return it.pickFolder() }
        val uri = launch(folderResult) { folderLauncher?.launch(null) != null } ?: return null
        // Kept across restarts: the sync and the daily backup open the folder long after this pick.
        context.contentResolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        return uri.toString()
    }

    override suspend fun pickBackupZip(): PickedFile? {
        replacement?.let { return it.pickBackupZip() }
        val uri = launch(zipResult) { zipLauncher?.launch(ZIP_TYPES) != null } ?: return null
        return withContext(Dispatchers.IO) {
            val source = ByteSource {
                (context.contentResolver.openInputStream(uri) ?: throw IOException("can't read $uri")).asByteInput()
            }
            // Opened once now, so a file that cannot be read is said to be so before the restore begins.
            source.open().close()
            PickedFile(nameOf(uri) ?: uri.lastPathSegment.orEmpty(), source)
        }
    }

    override suspend fun pickPhoto(): PickedFile? {
        replacement?.let { return it.pickPhoto() }
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        val uri = launch(photoResult) { photoLauncher?.launch(request) != null } ?: return null
        val source = ByteSource {
            (context.contentResolver.openInputStream(uri) ?: throw IOException("can't read $uri")).asByteInput()
        }
        return PickedFile(nameOf(uri) ?: uri.lastPathSegment.orEmpty(), source)
    }

    override suspend fun shrinkPhoto(source: ByteSource): ByteArray {
        replacement?.let { return it.shrinkPhoto(source) }
        return withContext(Dispatchers.Default) {
            ByteArrayOutputStream().also { out -> source.open().asInputStream().use { JpegShrink.shrink(it, out) } }
                .toByteArray()
        }
    }

    /** Starts a picker through [start] (false: no activity to show it) and waits for what it gives back. */
    private suspend fun launch(result: AtomicReference<CompletableDeferred<Uri?>?>, start: () -> Boolean): Uri? {
        val pending = CompletableDeferred<Uri?>()
        // A pick still open ends with nothing: the newer one is the person's.
        result.getAndSet(pending)?.complete(null)
        val started = withContext(Dispatchers.Main) { start() }
        if (!started) {
            result.compareAndSet(pending, null)
            return null
        }
        return pending.await()
    }

    override fun folder(ref: String): SyncFolder = replacement?.folder(ref) ?: SafSyncFolder(context, Uri.parse(ref))

    /**
     * Within one provider (authority), by the trees' document ids ([treeClash]). Another provider showing the same
     * storage (Downloads beside the device's storage) is not seen: a known limit (settings.md).
     */
    override fun clash(picked: String, other: String): FolderClash? {
        replacement?.let { return it.clash(picked, other) }
        if (picked == other) return FolderClash.Same
        val a = Uri.parse(picked)
        val b = Uri.parse(other)
        val ids = runCatching { DocumentsContract.getTreeDocumentId(a) to DocumentsContract.getTreeDocumentId(b) }.getOrNull()
            ?: return null
        return treeClash(a.authority, ids.first, b.authority, ids.second)
    }

    /** The grant kept for [ref] goes (the system keeps a limited number). One already gone is no matter. */
    override fun release(ref: String) {
        replacement?.let { return it.release(ref) }
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(ref), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    /** The tree's own name as the provider shows it; else the last part of its document id ("Documents/Chatelaine"). */
    override fun displayName(ref: String): String {
        replacement?.let { return it.displayName(ref) }
        val tree = Uri.parse(ref)
        val id = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return ref
        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, id)
        return nameOf(doc) ?: id.substringAfter(':').substringAfterLast('/').ifEmpty { id }
    }

    private fun nameOf(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private companion object {
        val ZIP_TYPES = arrayOf("application/zip", "application/x-zip-compressed")
    }
}

/**
 * How a picked tree meets another, by provider [pickedAuthority] / [otherAuthority] and tree document id: in one
 * provider, the same id, or one id under the other by whole parts ("primary:Sync/Backups" is inside "primary:Sync";
 * "primary:Sync2" is not); trees of two providers are apart. An id is read as its volume ("primary") and the parts
 * after the colon.
 */
internal fun treeClash(pickedAuthority: String?, pickedId: String, otherAuthority: String?, otherId: String): FolderClash? {
    if (pickedAuthority != otherAuthority) return null
    fun parts(id: String): List<String> {
        val volume = id.substringBefore(':', missingDelimiterValue = "")
        val path = if (':' in id) id.substringAfter(':') else id
        return listOf(volume) + path.split('/').filter { it.isNotEmpty() }
    }
    return clashOf(parts(pickedId), parts(otherId))
}
