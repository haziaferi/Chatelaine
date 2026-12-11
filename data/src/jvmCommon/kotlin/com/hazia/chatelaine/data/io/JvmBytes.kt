package com.hazia.chatelaine.data.io

import java.io.InputStream
import java.io.OutputStream

/** This stream as a [ByteInput]; closing it closes the stream. */
fun InputStream.asByteInput(): ByteInput {
    val stream = this
    return object : ByteInput {
        override fun read(buffer: ByteArray): Int = stream.read(buffer)
        override fun close() = stream.close()
    }
}

/** This stream as a [ByteOutput]; closing it closes the stream. */
fun OutputStream.asByteOutput(): ByteOutput {
    val stream = this
    return object : ByteOutput {
        override fun write(buffer: ByteArray, count: Int) = stream.write(buffer, 0, count)
        override fun close() = stream.close()
    }
}

/** This input as an [InputStream], for `java.util.zip`; closing it closes the input. */
fun ByteInput.asInputStream(): InputStream {
    val input = this
    return object : InputStream() {
        private val one = ByteArray(1)
        override fun read(): Int = if (input.read(one) <= 0) -1 else one[0].toInt() and 0xFF
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (off == 0 && len == b.size) return input.read(b)
            val tmp = ByteArray(len)
            val n = input.read(tmp)
            if (n > 0) tmp.copyInto(b, off, 0, n)
            return n
        }
        override fun close() = input.close()
    }
}

/** This output as an [OutputStream]; closing it closes the output. */
fun ByteOutput.asOutputStream(): OutputStream {
    val output = this
    return object : OutputStream() {
        override fun write(b: Int) = output.write(byteArrayOf(b.toByte()), 1)
        override fun write(b: ByteArray, off: Int, len: Int) {
            if (off == 0) output.write(b, len) else output.write(b.copyOfRange(off, off + len), len)
        }
        override fun close() = output.close()
    }
}
