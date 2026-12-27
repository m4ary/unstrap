package org.openstrap.protocol

import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

private val random by lazy { SecureRandom() }

internal actual fun secureRandomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

internal actual fun aesEcb(key: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray =
    Cipher.getInstance("AES/ECB/NoPadding").run {
        init(if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
        doFinal(data)
    }

internal actual fun zlibInflate(data: ByteArray): ByteArray {
    val inflater = Inflater()
    try {
        inflater.setInput(data)
        val out = ByteArrayOutputStream(data.size * 8)
        val buf = ByteArray(4096)
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) error("truncated zlib stream")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    } finally {
        inflater.end()
    }
}

private fun zoneOrNull(zoneId: String): ZoneId? = runCatching { ZoneId.of(zoneId) }.getOrNull()

internal actual fun isDaylightSaving(zoneId: String, epochSecond: Long): Boolean =
    zoneOrNull(zoneId)?.rules?.isDaylightSavings(Instant.ofEpochSecond(epochSecond)) ?: false

internal actual fun nextDaylightSavingTransition(zoneId: String, epochSecond: Long): OffsetTransition? {
    // Zepp sends nothing unless the zone uses DST (`TimeZone.useDaylightTime()`, `b930.java:630`).
    val zone = zoneOrNull(zoneId)?.takeIf { TimeZone.getTimeZone(it).useDaylightTime() } ?: return null
    return zone.rules.nextTransition(Instant.ofEpochSecond(epochSecond))
        ?.let { OffsetTransition(it.toEpochSecond(), it.offsetBefore.totalSeconds, it.offsetAfter.totalSeconds) }
}
