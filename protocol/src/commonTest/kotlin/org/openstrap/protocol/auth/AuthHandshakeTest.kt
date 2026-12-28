package org.openstrap.protocol.auth

import org.openstrap.protocol.crypto.Aes
import org.openstrap.protocol.crypto.B163
import org.openstrap.protocol.crypto.ChannelCipher
import org.openstrap.protocol.hexToBytes
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuthHandshakeTest {
    private val authKey = "00112233445566778899aabbccddeeff".hexToBytes()

    /** A minimal simulated strap implementing the device side of §3.4. */
    private class FakeStrap(private val authKey: ByteArray) {
        val keys = B163.generateKeyPair()
        val challenge = ByteArray(16) { (it * 7).toByte() }
        lateinit var cipher: ChannelCipher

        fun onStep1(req: ByteArray): ByteArray {
            assertEquals(52, req.size)
            assertContentEquals(byteArrayOf(4, 2, 0, 2), req.copyOfRange(0, 4))
            val phonePub = req.copyOfRange(4, 52)
            cipher = ChannelCipher(B163.sharedSecret(keys.privateKey, phonePub), authKey)
            return byteArrayOf(1) + challenge + keys.publicKey
        }

        fun onStep2(req: ByteArray): ByteArray {
            val ok = req[0].toInt() == 5 &&
                req.copyOfRange(1, 17).contentEquals(Aes.encrypt(authKey, challenge)) &&
                req.copyOfRange(17, 33).contentEquals(Aes.encrypt(cipher.sessionKey, challenge))
            return byteArrayOf(if (ok) 1 else 0x26)
        }
    }

    @Test
    fun handshakeAgreesOnSessionKey() {
        val strap = FakeStrap(authKey)
        val hs = AuthHandshake(authKey)
        val step2 = hs.handleStep1Reply(strap.onStep1(hs.step1Request))
        assertEquals(33, step2.size)
        val cipher = hs.handleStep2Reply(strap.onStep2(step2))
        assertContentEquals(strap.cipher.sessionKey, cipher.sessionKey)
    }

    @Test
    fun wrongKeyIsReported() {
        val strap = FakeStrap(authKey)
        val hs = AuthHandshake("ffeeddccbbaa99887766554433221100".hexToBytes())
        val step2 = hs.handleStep1Reply(strap.onStep1(hs.step1Request))
        val e = runCatching { hs.handleStep2Reply(strap.onStep2(step2)) }.exceptionOrNull() as AuthException
        assertEquals(0x26, e.status)
        assertTrue(e.message!!.contains("wrong auth key"))
    }

    @Test
    fun stripsBothReplyPrefixes() {
        assertContentEquals(byteArrayOf(1, 9), Auth.stripReply(4, byteArrayOf(0x10, 4, 1, 9)))
        // The `<cmd+1>` form isn't an auth reply (02 §7); it must not satisfy a wait for one.
        kotlin.test.assertNull(Auth.stripReply(4, byteArrayOf(5, 1, 9)))
    }

    /**
     * A whole login against answers worked out apart from this code (a Python B-163 and OpenSSL's AES), so it is checked
     * on an iPhone's build too, where Bouncy Castle doesn't run.
     */
    @Test
    fun aLoginMatchesAnswersFromElsewhere() {
        val key = "3c4a6f0e9b1d22e7a8c5f01b6d9e4a77".hexToBytes()
        val hs = AuthHandshake(key) { size -> ByteArray(size) { (it * 37 + 5).toByte() } }
        val phonePublic = "d48b04be84b81c9c53e4ea9195dc8f94f35293ee02000000" + "b45f2c8aa067a51024dde3105867b8429788b54a01000000"
        assertContentEquals("04020002$phonePublic".hexToBytes(), hs.step1Request)
        val strapPublic = "4c41a2312fe809da1f8f8f5020410da8c340df2f06000000" + "e3e702ba4776a248a4cbefaabaea00adcb4a064205000000"
        val proof = hs.handleStep1Reply("010714212e3b4855626f7c8996a3b0bdca$strapPublic".hexToBytes())
        assertContentEquals("056123040f9303e02b943cd80a82f607be0df6a2307c6f1dd6bee920d788e90027".hexToBytes(), proof)
        assertContentEquals("94a92f3d7f5aa0c4784fd339689e4a77".hexToBytes(), hs.handleStep2Reply(byteArrayOf(1)).sessionKey)
    }
}
