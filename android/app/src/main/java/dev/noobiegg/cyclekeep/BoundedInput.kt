package dev.noobiegg.cyclekeep

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Bounded reads on Android 10+, without the API-33 InputStream.readNBytes API. */
fun InputStream.readLimited(limit: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (output.size() < limit) {
        val count = read(buffer, 0, minOf(buffer.size, limit - output.size()))
        if (count < 0) break
        if (count == 0) {
            val one = read()
            if (one < 0) break
            output.write(one)
        } else output.write(buffer, 0, count)
    }
    return output.toByteArray()
}
