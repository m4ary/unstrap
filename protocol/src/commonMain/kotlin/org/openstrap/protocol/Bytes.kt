package org.openstrap.protocol

/** Little-endian helpers; the strap's wire format is little-endian throughout. */

fun ByteArray.u8(at: Int): Int = this[at].toInt() and 0xFF
fun ByteArray.u16(at: Int): Int = u8(at) or (u8(at + 1) shl 8)
fun ByteArray.u32(at: Int): Long = (u16(at).toLong()) or (u16(at + 2).toLong() shl 16)
fun ByteArray.s8(at: Int): Int = this[at].toInt()

fun ByteArray.toHex(): String = joinToString("") { (it.toInt() and 0xFF).hex(2) }

/** [this] as unsigned lower-case hex, zero-padded to at least [digits], like `"%0<digits>x".format(this)`. */
fun Int.hex(digits: Int): String = toUInt().toString(16).padStart(digits, '0')

/** Upper-case [hex]. */
fun Int.hexUpper(digits: Int): String = hex(digits).uppercase()

fun String.hexToBytes(): ByteArray {
    val clean = filter { !it.isWhitespace() && it != ':' }.removePrefix("0x")
    require(clean.length % 2 == 0) { "Odd hex length" }
    return ByteArray(clean.length / 2) { clean.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}

fun bytesOf(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

/** Small growable buffer for building little-endian payloads. */
class ByteWriter(capacity: Int = 32) {
    private var buf = ByteArray(maxOf(capacity, 1))
    private var count = 0

    /** Bytes written so far. */
    val size: Int get() = count

    private fun ensure(extra: Int) {
        if (count + extra > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, count + extra))
    }

    fun u8(v: Int) = apply { ensure(1); buf[count++] = v.toByte() }
    fun u16(v: Int) = apply { u8(v); u8(v ushr 8) }
    fun u32(v: Long) = apply { u16((v and 0xFFFF).toInt()); u16(((v ushr 16) and 0xFFFF).toInt()) }
    fun u64(v: Long) = apply { u32(v and 0xFFFFFFFFL); u32(v ushr 32) }
    fun bytes(b: ByteArray, offset: Int = 0, length: Int = b.size - offset) = apply {
        ensure(length)
        b.copyInto(buf, count, offset, offset + length)
        count += length
    }
    fun reset() { count = 0 }
    fun toByteArray(): ByteArray = buf.copyOf(count)
}

/** Sequential little-endian reader. */
class ByteReader(private val data: ByteArray, var pos: Int = 0) {
    val remaining get() = data.size - pos
    fun u8(): Int = data.u8(pos).also { pos += 1 }
    fun s8(): Int = data.s8(pos).also { pos += 1 }
    fun u16(): Int = data.u16(pos).also { pos += 2 }
    fun u32(): Long = data.u32(pos).also { pos += 4 }
    fun bool(): Boolean = u8() != 0
    fun bytes(n: Int): ByteArray = data.copyOfRange(pos, pos + n).also { pos += n }
    fun rest(): ByteArray = bytes(remaining)
}
