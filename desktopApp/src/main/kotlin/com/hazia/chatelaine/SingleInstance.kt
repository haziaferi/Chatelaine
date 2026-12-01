package com.hazia.chatelaine

import com.hazia.chatelaine.data.app.LOCAL_DIR
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE

/**
 * Takes the lock that makes one app per data folder [dir]: a `FileChannel.tryLock` on `local/app.lock`, held until
 * the returned handle is closed (or the process ends). Null while another process, or another handle in this one,
 * holds it: two apps opening one database at once would each renew the device id.
 */
fun lockSingleInstance(dir: File): AutoCloseable? {
    val file = File(dir, "$LOCAL_DIR/app.lock")
    file.parentFile.mkdirs()
    val channel = FileChannel.open(file.toPath(), CREATE, WRITE)
    val lock = try {
        channel.tryLock()
    } catch (_: OverlappingFileLockException) {
        null // held in this process
    } catch (e: IOException) {
        channel.close()
        throw e
    }
    if (lock == null) {
        channel.close()
        return null
    }
    return AutoCloseable {
        lock.release()
        channel.close()
    }
}
