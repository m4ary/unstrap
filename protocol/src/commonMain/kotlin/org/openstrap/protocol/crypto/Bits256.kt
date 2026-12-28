@file:Suppress("MagicNumber") // Word and bit arithmetic: 64-bit words, 8-bit bytes, 4-bit hex digits.

package org.openstrap.protocol.crypto

/**
 * A 256-bit unsigned bit set, enough for B-163 field elements (163 bits, 164 while reducing) and scalars below N.
 * Immutable. Words are little-endian: bit 0 is the lowest bit of word 0. Replaces `java.math.BigInteger`, which
 * exists only on the JVM.
 */
class Bits256 private constructor(private val w: LongArray) : Comparable<Bits256> {

    val isZero: Boolean get() = w.all { it == 0L }

    /** Index of the highest set bit plus one, 0 for zero (like `BigInteger.bitLength` for a positive value). */
    val bitLength: Int
        get() {
            for (i in WORDS - 1 downTo 0) if (w[i] != 0L) return i * 64 + 64 - w[i].countLeadingZeroBits()
            return 0
        }

    fun testBit(i: Int): Boolean = i in 0 until BITS && (w[i ushr 6] ushr (i and 63)) and 1L != 0L

    infix fun xor(o: Bits256) = Bits256(LongArray(WORDS) { w[it] xor o.w[it] })

    /** Shifts left by [n] bits. A set bit pushed past bit 255 is an error, never dropped quietly. */
    infix fun shl(n: Int): Bits256 {
        require(n >= 0)
        if (n == 0 || isZero) return this
        check(bitLength + n <= BITS) { "Bits256 overflow" }
        val words = n ushr 6
        val bits = n and 63
        val r = LongArray(WORDS)
        for (i in WORDS - 1 downTo words) {
            val lo = w[i - words]
            r[i] = if (bits == 0) lo else (lo shl bits) or (if (i - words - 1 >= 0) w[i - words - 1] ushr (64 - bits) else 0L)
        }
        return Bits256(r)
    }

    override fun compareTo(other: Bits256): Int {
        for (i in WORDS - 1 downTo 0) {
            val c = w[i].toULong().compareTo(other.w[i].toULong())
            if (c != 0) return c
        }
        return 0
    }

    /** [size] bytes, little-endian. Fails when the value needs more. */
    fun toLe(size: Int): ByteArray {
        require((bitLength + 7) / 8 <= size) { "Value too large for $size bytes" }
        return ByteArray(size) { i -> if (i < BITS / 8) (w[i ushr 3] ushr ((i and 7) * 8)).toByte() else 0 }
    }

    fun toHex(): String = if (isZero) "0" else w.reversed().joinToString("") { it.toULong().toString(16).padStart(16, '0') }.trimStart('0')

    override fun equals(other: Any?) = other is Bits256 && w.contentEquals(other.w)
    override fun hashCode() = w.contentHashCode()
    override fun toString() = toHex()

    companion object {
        const val BITS = 256
        private const val WORDS = BITS / 64

        val ZERO = Bits256(LongArray(WORDS))
        val ONE = Bits256(LongArray(WORDS).also { it[0] = 1 })

        fun bit(i: Int): Bits256 {
            require(i in 0 until BITS)
            return Bits256(LongArray(WORDS).also { it[i ushr 6] = 1L shl (i and 63) })
        }

        /** Unsigned little-endian bytes, at most 32. */
        fun fromLe(bytes: ByteArray): Bits256 {
            val r = LongArray(WORDS)
            for (i in bytes.indices) {
                val b = bytes[i].toLong() and 0xFF
                if (b == 0L) continue
                require(i < BITS / 8) { "More than ${BITS / 8} bytes" }
                r[i ushr 3] = r[i ushr 3] or (b shl ((i and 7) * 8))
            }
            return Bits256(r)
        }

        /** Unsigned hex, highest digit first. */
        fun fromHex(hex: String): Bits256 {
            val digits = hex.trimStart('0')
            require(digits.length <= BITS / 4) { "More than $BITS bits" }
            val r = LongArray(WORDS)
            digits.reversed().forEachIndexed { i, c ->
                val v = c.digitToInt(16).toLong()
                r[i / 16] = r[i / 16] or (v shl ((i % 16) * 4))
            }
            return Bits256(r)
        }
    }
}
