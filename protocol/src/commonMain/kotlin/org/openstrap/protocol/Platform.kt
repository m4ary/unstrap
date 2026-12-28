package org.openstrap.protocol

/*
 * The few things the protocol needs from the phone's own system libraries. The JVM side (Android) is in jvmMain,
 * the iPhone side in appleMain. Everything else in this module is plain Kotlin and runs the same on both.
 */

/** [size] bytes from the platform's secure random source. */
internal expect fun secureRandomBytes(size: Int): ByteArray

/** AES-128 in ECB mode without padding, the only block primitive the strap uses. [data] is a multiple of 16 bytes. */
internal expect fun aesEcb(key: ByteArray, data: ByteArray, encrypt: Boolean): ByteArray

/** Inflates a whole zlib stream. Fails on a truncated or broken one. */
internal expect fun zlibInflate(data: ByteArray): ByteArray

/** Whether the time zone [zoneId] is on daylight saving time at [epochSecond]. False for a zone the platform doesn't know. */
internal expect fun isDaylightSaving(zoneId: String, epochSecond: Long): Boolean

/** A change of UTC offset, in seconds east of UTC before and after. */
internal class OffsetTransition(val epochSecond: Long, val offsetBefore: Int, val offsetAfter: Int)

/** The next daylight saving change after [epochSecond], or null when [zoneId] doesn't use daylight saving. */
internal expect fun nextDaylightSavingTransition(zoneId: String, epochSecond: Long): OffsetTransition?
