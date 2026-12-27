package org.openstrap.straps.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.openstrap.core.strap.BluetoothCharacteristic
import org.openstrap.core.strap.BluetoothLink
import org.openstrap.core.strap.BluetoothValue
import org.openstrap.core.strap.LinkException
import org.openstrap.core.strap.LinkLostException

/**
 * A Bluetooth link with no Bluetooth: a test plays the strap at the other end, by hand or from recorded traffic. It is
 * as strict as the real ones, so it fails on a characteristic the strap doesn't have, a write too long for one packet,
 * and anything after the link dropped.
 */
class PretendLink(
    /** What the strap offers, each with the value a read gives, or null for one that can't be read. */
    private val offers: Map<BluetoothCharacteristic, ByteArray?>,
    override var maxWriteSize: Int = 20,
) : BluetoothLink {
    override val connected = MutableStateFlow(true)

    private val sent = MutableSharedFlow<BluetoothValue>(extraBufferCapacity = 4096)
    override val values: Flow<BluetoothValue> = sent

    /** What the strap does when the app writes to it. */
    var onWrite: suspend (BluetoothCharacteristic, ByteArray) -> Unit = { _, _ -> }

    /** Every write, in order. */
    val writes = mutableListOf<Pair<BluetoothCharacteristic, ByteArray>>()

    /** The characteristics the app listens to now. */
    val listening = mutableSetOf<BluetoothCharacteristic>()

    /** The strap sends [value] by itself. It gets nowhere unless the app listens, as over the air. */
    suspend fun send(characteristic: BluetoothCharacteristic, value: ByteArray) {
        if (connected.value && characteristic in listening) sent.emit(BluetoothValue(characteristic.id, value))
    }

    fun drop() {
        connected.value = false
        listening.clear()
    }

    override fun has(characteristic: BluetoothCharacteristic) = characteristic in offers

    private fun check(characteristic: BluetoothCharacteristic) {
        if (!connected.value) throw LinkLostException()
        if (!has(characteristic)) throw LinkException("Characteristic ${characteristic.id} not found")
    }

    override suspend fun read(characteristic: BluetoothCharacteristic): ByteArray {
        check(characteristic)
        return offers[characteristic] ?: throw LinkException("Characteristic ${characteristic.id} can't be read")
    }

    override suspend fun write(characteristic: BluetoothCharacteristic, value: ByteArray, withReply: Boolean) {
        check(characteristic)
        if (value.size > maxWriteSize) throw LinkException("${value.size} bytes in one write, $maxWriteSize fit")
        writes += characteristic to value
        onWrite(characteristic, value)
    }

    override suspend fun listen(characteristic: BluetoothCharacteristic) {
        check(characteristic)
        listening += characteristic
    }

    override suspend fun stopListening(characteristic: BluetoothCharacteristic) {
        check(characteristic)
        listening -= characteristic
    }
}
