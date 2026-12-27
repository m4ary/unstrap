package org.openstrap.protocol.crypto

import org.bouncycastle.asn1.sec.SECNamedCurves
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigInteger
import java.security.SecureRandom
import java.util.zip.CRC32

/** Cross-checks against Bouncy Castle and the JDK, which only exist on the JVM. The rest is in CryptoTest. */
class B163Test {
    private val bc = SECNamedCurves.getByName("sect163r2")

    private fun BigInteger.bits() = Bits256.fromHex(toString(16))
    private fun Bits256.big() = BigInteger(toHex(), 16)

    @Test
    fun curveParametersMatchBouncyCastle() {
        assertEquals(bc.curve.b.toBigInteger(), B163.B.big())
        assertEquals(bc.g.normalize().affineXCoord.toBigInteger(), B163.GX.big())
        assertEquals(bc.g.normalize().affineYCoord.toBigInteger(), B163.GY.big())
        assertEquals(bc.n, B163.N.big())
    }

    @Test
    fun scalarMultiplicationMatchesBouncyCastle() {
        val rnd = SecureRandom()
        repeat(5) {
            val k = BigInteger(160, rnd)
            val ours = B163.multiply(k.bits(), B163.G)
            val theirs = bc.g.multiply(k).normalize()
            assertEquals(theirs.affineXCoord.toBigInteger(), ours.x.big())
            assertEquals(theirs.affineYCoord.toBigInteger(), ours.y.big())
        }
    }

    @Test
    fun bitsMatchBigIntegerEncoding() {
        val rnd = SecureRandom()
        repeat(20) {
            val v = BigInteger(163, rnd)
            val le = v.toByteArray().reversedArray().copyOf(24)
            assertEquals(v, Bits256.fromLe(le).big())
            assertEquals(v.toString(16), v.bits().toHex())
            assertEquals(v.bitLength(), v.bits().bitLength)
        }
    }

    @Test
    fun crc32MatchesTheJdk() {
        val rnd = SecureRandom()
        repeat(20) {
            val data = ByteArray(rnd.nextInt(2000)).also(rnd::nextBytes)
            assertEquals(CRC32().apply { update(data) }.value, crc32(data))
        }
    }
}
