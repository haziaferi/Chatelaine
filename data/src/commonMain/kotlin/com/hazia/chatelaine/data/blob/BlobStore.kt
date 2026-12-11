package com.hazia.chatelaine.data.blob

import com.hazia.chatelaine.data.io.BUFFER
import com.hazia.chatelaine.data.io.ByteCollector
import com.hazia.chatelaine.data.io.ByteInput
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.data.io.copy
import kotlin.jvm.JvmInline

/**
 * A photo file's bytes as this device keeps them, by blob name ([BlobName]); apart from the sync folder, which is only
 * how they travel. Blocking: call it off the main thread.
 */
interface BlobStore {
    fun read(name: String): ByteArray?
    fun write(name: String, bytes: ByteArray)
    /** The file's length in bytes, or null when it is not held. */
    fun size(name: String): Long?
    fun delete(name: String)
    fun list(): List<String>

    /** The file as a stream, or null when it is not held. A store on disk overrides this to read in pieces. */
    fun open(name: String): ByteInput? = read(name)?.let(::bytesInput)

    /**
     * Stores what [input] holds when its SHA-256 is [name], whole or not at all, and says whether it did. The file is
     * named by the hash computed here; [name] is only compared with it. [input] is read to its end but not closed. A
     * store on disk overrides this to write in pieces.
     */
    fun writeFrom(name: String, input: ByteInput): Boolean {
        val bytes = ByteCollector().also { copy(input, it) }.bytes()
        val actual = sha256Hex(bytes)
        if (actual != name) return false
        write(actual, bytes)
        return true
    }
}

/** Whether [name] is held and its bytes still hash to it, read in pieces. */
fun BlobStore.isIntact(name: String): Boolean {
    val input = open(name) ?: return false
    val hash = Sha256()
    input.use { val buffer = ByteArray(BUFFER); while (true) { val n = it.read(buffer); if (n < 0) break; hash.update(buffer, n) } }
    return hash.hex() == name
}

/**
 * A stored file's name, on each device and in the sync folder: the SHA-256 of its bytes in lower-case hex (R56), so two
 * devices storing the same picture store one, and bytes that hash to something else are known for damaged.
 */
@JvmInline
value class BlobName(val value: String) {
    init {
        require(isValid(value)) { "not a blob name: $value" }
    }

    companion object {
        private val NAME = Regex("^[0-9a-f]{64}$")

        /** Whether [name] is one this app writes; anything else is left alone. */
        fun isValid(name: String) = NAME.matches(name)
    }
}
