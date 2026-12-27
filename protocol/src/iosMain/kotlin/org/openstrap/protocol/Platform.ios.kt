@file:OptIn(ExperimentalForeignApi::class)

package org.openstrap.protocol

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreCrypto.CCCrypt
import platform.CoreCrypto.kCCAlgorithmAES
import platform.CoreCrypto.kCCDecrypt
import platform.CoreCrypto.kCCEncrypt
import platform.CoreCrypto.kCCOptionECBMode
import platform.CoreCrypto.kCCSuccess
import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.timeZoneWithName
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault
import platform.posix.size_tVar
import platform.zlib.Z_BUF_ERROR
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit_
import platform.zlib.z_stream
import platform.zlib.zlibVersion

internal actual fun secureRandomBytes(size: Int): ByteArray {
    val out = ByteArray(size)
    if (size == 0) return out
    val status = out.usePinned { SecRandomCopyBytes(kSecRandomDefault, size.convert(), it.addressOf(0)) }
    check(status == errSecSuccess) { "SecRandomCopyBytes failed: $status" }
    return out
}

internal actual fun aesEcb(key: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray {
    require(key.size == AES_BLOCK && data.size % AES_BLOCK == 0)
    val out = ByteArray(data.size)
    if (data.isEmpty()) return out
    memScoped {
        val moved = alloc<size_tVar>()
        val status = key.usePinned { k ->
            data.usePinned { d ->
                out.usePinned { o ->
                    CCCrypt(
                        (if (encrypt) kCCEncrypt else kCCDecrypt).convert(),
                        kCCAlgorithmAES.convert(),
                        kCCOptionECBMode.convert(),
                        k.addressOf(0), key.size.convert(),
                        null,
                        d.addressOf(0), data.size.convert(),
                        o.addressOf(0), out.size.convert(),
                        moved.ptr,
                    )
                }
            }
        }
        check(status == kCCSuccess) { "CCCrypt failed: $status" }
        check(moved.value.toInt() == out.size) { "CCCrypt wrote ${moved.value} of ${out.size} bytes" }
    }
    return out
}

private const val AES_BLOCK = 16

internal actual fun zlibInflate(data: ByteArray): ByteArray {
    if (data.isEmpty()) error("truncated zlib stream")
    val out = ByteWriter(data.size * 8)
    val chunk = ByteArray(4096)
    memScoped {
        val stream = alloc<z_stream>()
        stream.zalloc = null
        stream.zfree = null
        stream.opaque = null
        stream.next_in = null
        stream.avail_in = 0u
        check(inflateInit_(stream.ptr, zlibVersion(), sizeOf<z_stream>().toInt()) == Z_OK) { "zlib init failed" }
        try {
            data.usePinned { input ->
                chunk.usePinned { buffer ->
                    stream.next_in = input.addressOf(0).reinterpret()
                    stream.avail_in = data.size.convert()
                    while (true) {
                        stream.next_out = buffer.addressOf(0).reinterpret()
                        stream.avail_out = chunk.size.convert()
                        val result = inflate(stream.ptr, Z_NO_FLUSH)
                        val n = chunk.size - stream.avail_out.toInt()
                        out.bytes(chunk, 0, n)
                        when (result) {
                            Z_STREAM_END -> break
                            Z_OK -> if (n == 0 && stream.avail_in == 0u) error("truncated zlib stream")
                            Z_BUF_ERROR -> error("truncated zlib stream")
                            else -> error("zlib error $result")
                        }
                    }
                }
            }
        } finally {
            inflateEnd(stream.ptr)
        }
    }
    return out.toByteArray()
}

private fun date(epochSecond: Long): NSDate = NSDate.dateWithTimeIntervalSince1970(epochSecond.toDouble())

internal actual fun isDaylightSaving(zoneId: String, epochSecond: Long): Boolean =
    NSTimeZone.timeZoneWithName(zoneId)?.isDaylightSavingTimeForDate(date(epochSecond)) ?: false

internal actual fun nextDaylightSavingTransition(zoneId: String, epochSecond: Long): OffsetTransition? {
    // Like `TimeZone.useDaylightTime()` on Android: a zone with no DST change ahead of today doesn't use DST, so an
    // old change (Moscow's in 2011) isn't sent.
    val zone = NSTimeZone.timeZoneWithName(zoneId)
        ?.takeIf { it.nextDaylightSavingTimeTransitionAfterDate(NSDate()) != null } ?: return null
    return zone.nextDaylightSavingTimeTransitionAfterDate(date(epochSecond))?.let { next ->
        val at = next.timeIntervalSince1970.toLong()
        OffsetTransition(at, zone.secondsFromGMTForDate(date(at - 1)).toInt(), zone.secondsFromGMTForDate(next).toInt())
    }
}
