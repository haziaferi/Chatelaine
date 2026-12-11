package com.hazia.chatelaine.data.blob

import com.hazia.chatelaine.data.io.ByteInput
import com.hazia.chatelaine.data.io.asByteInput
import com.hazia.chatelaine.data.io.asByteOutput
import com.hazia.chatelaine.data.io.copy
import com.hazia.chatelaine.data.sync.TEMP_PREFIX
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

/** A [BlobStore] in a directory of the app's own storage; a file is written whole or not at all. */
class DirectoryBlobStore(private val root: Path) : BlobStore {

    override fun read(name: String): ByteArray? = file(name).takeIf { it.isRegularFile() }?.let(Files::readAllBytes)

    override fun write(name: String, bytes: ByteArray) {
        val target = file(name)
        Files.createDirectories(root)
        val tmp = root.resolve(TEMP_PREFIX + name)
        Files.write(tmp, bytes)
        Files.move(tmp, target, ATOMIC_MOVE, REPLACE_EXISTING)
    }

    override fun size(name: String): Long? = file(name).takeIf { it.isRegularFile() }?.let(Files::size)

    override fun delete(name: String) {
        Files.deleteIfExists(file(name))
    }

    override fun open(name: String): ByteInput? =
        file(name).takeIf { it.isRegularFile() }?.let { Files.newInputStream(it).asByteInput() }

    /**
     * The file is named by the hash of the bytes as they arrive, never by [name], which only has to match it: a name
     * read from a zip or a folder is not trusted to make a path.
     */
    override fun writeFrom(name: String, input: ByteInput): Boolean {
        Files.createDirectories(root)
        val tmp = Files.createTempFile(root, TEMP_PREFIX, ".part")
        try {
            val hash = Sha256()
            Files.newOutputStream(tmp).asByteOutput().use { out -> copy(input, out) { b, n -> hash.update(b, n) } }
            val actual = hash.hex()
            if (actual != name) {
                Files.deleteIfExists(tmp)
                return false
            }
            Files.move(tmp, file(actual), ATOMIC_MOVE, REPLACE_EXISTING)
            return true
        } catch (e: Exception) {
            Files.deleteIfExists(tmp)
            throw e
        }
    }

    override fun list(): List<String> =
        root.takeIf { it.isDirectory() }?.listDirectoryEntries()?.map { it.name }?.filter { BlobName.isValid(it) }.orEmpty()

    /** Only a name this app writes reaches the disk, so no name walks out of [root]. */
    private fun file(name: String): Path = root.resolve(name.also { require(BlobName.isValid(it)) { "not a blob name: $it" } })
}
