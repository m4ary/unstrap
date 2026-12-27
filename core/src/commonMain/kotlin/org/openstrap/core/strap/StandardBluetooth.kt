package org.openstrap.core.strap

import kotlin.uuid.Uuid

/** The parts of the Bluetooth standard that straps of any maker share. */
object StandardBluetooth {
    /** The full form of a standard 16 bit [id]. */
    fun uuid(id: Int): Uuid = Uuid.parse("0000${id.toString(HEX).padStart(DIGITS, '0')}-0000-1000-8000-00805f9b34fb")

    private const val HEX = 16
    private const val DIGITS = 4

    val HEART_RATE_SERVICE: Uuid = uuid(0x180D)
    val HEART_RATE = BluetoothCharacteristic(HEART_RATE_SERVICE, uuid(0x2A37))

    val BATTERY_LEVEL = BluetoothCharacteristic(uuid(0x180F), uuid(0x2A19))

    val DEVICE_INFORMATION: Uuid = uuid(0x180A)
    val FIRMWARE_REVISION = BluetoothCharacteristic(DEVICE_INFORMATION, uuid(0x2A26))
}

/** The standard heart rate measurement (2A37). */
object HeartRateMeasurement {
    private const val WIDE = 0x01
    private const val CONTACT_DETECTED = 0x02
    private const val CONTACT_SUPPORTED = 0x04
    private const val HAS_ENERGY = 0x08
    private const val HAS_BEATS = 0x10
    private const val BYTE = 0xFF

    /** A beat time counts 1024ths of a second. */
    private const val BEAT_UNIT_MS = 1000.0 / 1024
    private val VALID = 1..250

    /**
     * The reading in [value], or null when it holds none. It has no heart rate when the sensor can tell skin contact and
     * has none: the standard says the number isn't valid then.
     */
    fun parse(value: ByteArray): HeartRateReading? {
        val flags = if (value.isEmpty()) 0 else value.byte(0)
        val wide = flags and WIDE != 0 && value.size > 2
        return when {
            flags and CONTACT_SUPPORTED != 0 && flags and CONTACT_DETECTED == 0 -> HeartRateReading(null)
            value.size < 2 -> null
            else -> (if (wide) value.word(1) else value.byte(1)).takeIf { it in VALID }
                ?.let { HeartRateReading(it, beats(value, flags, from = if (wide) 3 else 2)) }
        }
    }

    private fun beats(value: ByteArray, flags: Int, from: Int): List<Double> {
        if (flags and HAS_BEATS == 0) return emptyList()
        val start = if (flags and HAS_ENERGY != 0) from + 2 else from
        return (start..value.size - 2 step 2).map { value.word(it) * BEAT_UNIT_MS }
    }

    private fun ByteArray.byte(at: Int): Int = this[at].toInt() and BYTE
    private fun ByteArray.word(at: Int): Int = byte(at) or (byte(at + 1) shl Byte.SIZE_BITS)
}
