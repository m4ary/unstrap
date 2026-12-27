package org.openstrap.protocol.services

import kotlin.test.Test
import kotlin.test.assertEquals

class SleepStateTest {
    private fun bytes(vararg b: Int) = b.map { it.toByte() }.toByteArray()

    @Test fun `one is asleep and nought awake and nothing else counts`() {
        assertEquals(true, SleepState.parse(bytes(0x06, 1)))
        assertEquals(false, SleepState.parse(bytes(0x06, 0)))
        assertEquals(null, SleepState.parse(bytes(0x06, 2)))
        assertEquals(null, SleepState.parse(bytes(0x06)))
        assertEquals(null, SleepState.parse(bytes(0x05, 1)))
        assertEquals(null, SleepState.parse(byteArrayOf()))
    }
}
