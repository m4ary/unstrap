package org.openstrap.protocol.crypto

import org.openstrap.protocol.hex
import org.openstrap.protocol.hexToBytes
import org.openstrap.protocol.secureRandomBytes
import org.openstrap.protocol.toHex
import org.openstrap.protocol.zlibInflate
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The crypto and platform pieces, run on every target so the iPhone builds are checked as well as the JVM one. */
class CryptoTest {
    @Test
    fun crc32MatchesTheStandardCheckValue() {
        assertEquals(0xCBF43926L, crc32("123456789".encodeToByteArray()))
        assertEquals(0L, crc32(ByteArray(0)))
        assertEquals(0x81f67724L, crc32("010203040506".hexToBytes()))
        assertEquals(crc32("0203".hexToBytes()), crc32("01020304".hexToBytes(), 1, 2))
    }

    @Test
    fun aesMatchesFips197() {
        // FIPS-197 appendix C.1.
        val key = "000102030405060708090a0b0c0d0e0f".hexToBytes()
        val plain = "00112233445566778899aabbccddeeff".hexToBytes()
        val cipher = Aes.encrypt(key, plain + plain)
        assertEquals("69c4e0d86a7b0430d8cdb78070b4c55a".repeat(2), cipher.toHex())
        assertContentEquals(plain + plain, Aes.decrypt(key, cipher))
        assertFailsWith<IllegalArgumentException> { Aes.encrypt(key, ByteArray(15)) }
    }

    @Test
    fun zlibInflatesAWholeStreamAndRejectsATruncatedOne() {
        val stream = "789ccb48cdc9c95728cd2b2e294a2c50c818e541790026e96b95".hexToBytes()
        assertEquals("hello unstrap ".repeat(20), zlibInflate(stream).decodeToString())
        assertFailsWith<IllegalStateException> { zlibInflate(stream.copyOf(stream.size - 6)) }
    }

    @Test
    fun secureRandomGivesFreshBytes() {
        val a = secureRandomBytes(32)
        assertEquals(32, a.size)
        assertNotEquals(a.toHex(), secureRandomBytes(32).toHex())
        assertEquals(0, secureRandomBytes(0).size)
    }

    @Test
    fun hexPadsLikeStringFormat() {
        assertEquals("0a", 10.hex(2))
        assertEquals("0047", 0x47.hex(4))
        assertEquals("12345", 0x12345.hex(4))
        assertEquals("ffffffff", (-1).hex(2))
    }

    @Test
    fun bitsRoundTrip() {
        val v = Bits256.fromHex("3f0eba16286a2d57ea0991168d4994637e8343e36")
        assertEquals("3f0eba16286a2d57ea0991168d4994637e8343e36", v.toHex())
        assertEquals(162, v.bitLength)
        assertEquals(v, Bits256.fromLe(v.toLe(24)))
        assertEquals(Bits256.bit(130), Bits256.ONE shl 130)
        assertTrue(Bits256.ONE < Bits256.bit(64))
        assertFailsWith<IllegalStateException> { Bits256.bit(255) shl 1 }
        assertFailsWith<IllegalArgumentException> { v.toLe(20) }
    }

    @Test
    fun generatorIsOnTheCurveAndHasOrderN() {
        assertTrue(B163.isOnCurve(B163.G))
        assertTrue(B163.multiply(B163.N, B163.G).isInfinity)
        assertFalse(B163.multiply(B163.N, B163.G) == B163.G)
    }

    @Test
    fun fieldInverse() {
        val a = Bits256.fromHex("123456789abcdef0123456789abcdef01234567")
        assertEquals(Bits256.ONE, B163.mul(a, B163.inv(a)))
    }

    @Test
    fun ecdhIsSymmetricAndUsesLittleEndian() {
        val a = B163.generateKeyPair()
        val b = B163.generateKeyPair()
        assertEquals(48, a.publicKey.size)
        val s1 = B163.sharedSecret(a.privateKey, b.publicKey)
        val s2 = B163.sharedSecret(b.privateKey, a.publicKey)
        assertContentEquals(s1, s2)
        assertEquals(24, s1.size)

        // Generator encoded little-endian: Gx's lowest byte (0x36) comes first.
        val g = B163.encodePoint(B163.G)
        assertEquals(0x36.toByte(), g[0])
        assertEquals(0x00.toByte(), g[23])
    }

    @Test
    fun keyGenerationKeepsScalarsBelowN() {
        // All ones is above N, so it is drawn again: the second draw is 1.
        var calls = 0
        val k = B163.generateKeyPair { size -> calls++; if (calls == 1) ByteArray(size) { -1 } else ByteArray(size).also { it[0] = 1 } }
        assertEquals(2, calls)
        assertEquals(Bits256.ONE, k.privateKey)
        assertContentEquals(B163.encodePoint(B163.G), k.publicKey)
        // A source that gives too few bytes fails instead of leaving the top of the key zero.
        assertFailsWith<IllegalArgumentException> { B163.generateKeyPair { ByteArray(it - 1) { 1 } } }
    }

    @Test
    fun aPeerPointOutsideTheOrderNSubgroupIsRejected() {
        // (0, sqrt(b)) has order 2: on the curve, but an odd private key would turn it into a shared X of zero.
        val orderTwo = B163.Point(Bits256.ZERO, Bits256.fromHex("2c25b85badf8927593d21c366da89c03969f34da5"))
        assertTrue(B163.isOnCurve(orderTwo))
        assertFailsWith<IllegalArgumentException> { B163.decodePoint(B163.encodePoint(orderTwo)) }
        assertFailsWith<IllegalArgumentException> { B163.sharedSecret(Bits256.ONE, B163.encodePoint(orderTwo)) }
    }
}
