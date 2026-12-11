package com.hazia.chatelaine.data.blob

import java.security.MessageDigest

internal actual fun sha256Hex(bytes: ByteArray): String = Sha256().apply { update(bytes, bytes.size) }.hex()

internal actual class Sha256 actual constructor() {
    private val digest = MessageDigest.getInstance("SHA-256")

    actual fun update(bytes: ByteArray, count: Int) = digest.update(bytes, 0, count)

    actual fun hex(): String = digest.digest().joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
