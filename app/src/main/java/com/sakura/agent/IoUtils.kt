package com.sakura.agent

import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Reads up to [limit] bytes from this stream.
 *
 * Android only provides [InputStream.readNBytes] from API 33, so this helper keeps the
 * app working on Android 10+ while preserving the same "read at most N bytes" semantics.
 */
internal fun InputStream.readUpTo(limit: Int): ByteArray {
    require(limit >= 0) { "El límite de lectura no puede ser negativo." }
    val output = ByteArrayOutputStream(minOf(limit, 8192))
    val buffer = ByteArray(8192)
    var remaining = limit
    while (remaining > 0) {
        val read = read(buffer, 0, minOf(buffer.size, remaining))
        if (read < 0) break
        output.write(buffer, 0, read)
        remaining -= read
    }
    return output.toByteArray()
}
