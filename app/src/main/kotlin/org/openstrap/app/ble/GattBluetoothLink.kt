package org.openstrap.app.ble

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import org.openstrap.core.strap.BluetoothCharacteristic
import org.openstrap.core.strap.BluetoothLink
import org.openstrap.core.strap.BluetoothValue
import kotlin.uuid.toJavaUuid
import kotlin.uuid.toKotlinUuid

/** Android's [BluetoothLink]: any strap's code over a connected [GattClient]. */
class GattBluetoothLink(private val gatt: GattClient) : BluetoothLink {
    override val connected: StateFlow<Boolean> get() = gatt.connected

    override val values: Flow<BluetoothValue> = gatt.notifications.map { BluetoothValue(it.characteristic.toKotlinUuid(), it.value) }

    override val maxWriteSize: Int get() = gatt.mtu - ATT_HEADER

    override fun has(characteristic: BluetoothCharacteristic): Boolean =
        gatt.hasCharacteristic(characteristic.service.toJavaUuid(), characteristic.id.toJavaUuid())

    override suspend fun read(characteristic: BluetoothCharacteristic): ByteArray =
        gatt.read(characteristic.service.toJavaUuid(), characteristic.id.toJavaUuid())

    override suspend fun write(characteristic: BluetoothCharacteristic, value: ByteArray, withReply: Boolean) =
        gatt.write(characteristic.service.toJavaUuid(), characteristic.id.toJavaUuid(), value, withResponse = withReply)

    override suspend fun listen(characteristic: BluetoothCharacteristic) =
        gatt.enableNotifications(characteristic.service.toJavaUuid(), characteristic.id.toJavaUuid())

    override suspend fun stopListening(characteristic: BluetoothCharacteristic) =
        gatt.disableNotifications(characteristic.service.toJavaUuid(), characteristic.id.toJavaUuid())

    private companion object {
        /** The bytes of a packet that aren't the value. */
        const val ATT_HEADER = 3
    }
}
