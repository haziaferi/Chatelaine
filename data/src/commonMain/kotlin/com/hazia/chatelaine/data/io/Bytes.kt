package com.hazia.chatelaine.data.io

/** Bytes read in pieces, so a photo or a backup never has to sit in memory whole. Blocking. */
interface ByteInput : AutoCloseable {
    /** Reads up to [buffer]'s size into it; the count read, or -1 at the end. */
    fun read(buffer: ByteArray): Int
}

/** Bytes written in pieces. Blocking. */
interface ByteOutput : AutoCloseable {
    fun write(buffer: ByteArray, count: Int)
}

/** Something that can be read from the start as often as needed: a picked file, a stored photo. */
fun interface ByteSource {
    fun open(): ByteInput
}

/** [bytes] as an input: for files already in memory, such as the record lines, and for tests. */
fun bytesInput(bytes: ByteArray): ByteInput = object : ByteInput {
    private var at = 0
    override fun read(buffer: ByteArray): Int {
        if (at >= bytes.size) return -1
        val n = minOf(buffer.size, bytes.size - at)
        bytes.copyInto(buffer, 0, at, at + n)
        at += n
        return n
    }
    override fun close() {}
}

/** [bytes] as a source. */
fun bytesSource(bytes: ByteArray): ByteSource = ByteSource { bytesInput(bytes) }

/** An output that keeps what is written, for [bytes]. */
class ByteCollector : ByteOutput {
    private var buf = ByteArray(8192)
    private var size = 0

    override fun write(buffer: ByteArray, count: Int) {
        if (size + count > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + count))
        buffer.copyInto(buf, size, 0, count)
        size += count
    }

    fun bytes(): ByteArray = buf.copyOf(size)

    override fun close() {}
}

/** Everything left in this input. Only for small files (record lines), never for photos. */
fun ByteInput.readAll(): ByteArray = use { input -> ByteCollector().also { copy(input, it) }.bytes() }

/** Copies [from] to [to] in pieces of [BUFFER] bytes, passing each piece to [seen] too; neither is closed. */
fun copy(from: ByteInput, to: ByteOutput, seen: (ByteArray, Int) -> Unit = { _, _ -> }) {
    val buffer = ByteArray(BUFFER)
    while (true) {
        val n = from.read(buffer)
        if (n < 0) return
        if (n == 0) continue
        to.write(buffer, n)
        seen(buffer, n)
    }
}

/** The size of each piece read or written: 64 KiB. */
const val BUFFER = 64 * 1024
