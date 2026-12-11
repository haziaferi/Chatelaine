package com.hazia.chatelaine.data.blob

/** The SHA-256 of [bytes] in lower-case hex: a blob's name (R56). */
internal expect fun sha256Hex(bytes: ByteArray): String

/** The SHA-256 of bytes given in pieces, for files read as a stream. */
internal expect class Sha256() {
    fun update(bytes: ByteArray, count: Int)

    /** The hash of everything given, in lower-case hex. Once only. */
    fun hex(): String
}
