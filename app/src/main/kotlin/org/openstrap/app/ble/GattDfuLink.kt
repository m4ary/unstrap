package org.openstrap.app.ble

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import org.openstrap.core.strap.BluetoothCharacteristic
import org.openstrap.protocol.firmware.DfuLink
import org.openstrap.protocol.helio.HelioBluetooth
import java.util.UUID
import kotlin.uuid.toJavaUuid

/** The Helio's Bluetooth layout ([HelioBluetooth]) for the code that still talks to [GattClient] itself. */
object StrapUuids {
    private fun BluetoothCharacteristic.java(): UUID = id.toJavaUuid()

    val MAIN_SERVICE: UUID = HelioBluetooth.MAIN_SERVICE.toJavaUuid()
    val CHANNEL_CONTROL = HelioBluetooth.CHANNEL_CONTROL.java()
    val CHANNEL_DATA = HelioBluetooth.CHANNEL_DATA.java()
    val BATTERY = HelioBluetooth.BATTERY.java()
    val CURRENT_TIME = HelioBluetooth.CURRENT_TIME.java()

    val DEVICE_INFO_SERVICE: UUID = HelioBluetooth.SERIAL_NUMBER.service.toJavaUuid()
    val SERIAL_NUMBER = HelioBluetooth.SERIAL_NUMBER.java()
    val HARDWARE_REVISION = HelioBluetooth.HARDWARE_REVISION.java()

    val DFU_SERVICE: UUID = HelioBluetooth.huami(0x1530).toJavaUuid()
    val DFU_CONTROL: UUID = HelioBluetooth.huami(0x1531).toJavaUuid()
    val DFU_DATA: UUID = HelioBluetooth.huami(0x1532).toJavaUuid()
}

/** Adapts [GattClient] to the protocol module's [DfuLink]: commands on HUAMI(1531), data on HUAMI(1532). */
class GattDfuLink(private val gatt: GattClient) : DfuLink {
    override val payloadMtu: Int get() = gatt.mtu - 3

    override suspend fun writeCommand(data: ByteArray) =
        gatt.write(StrapUuids.DFU_SERVICE, StrapUuids.DFU_CONTROL, data, withResponse = true)

    override suspend fun writeData(data: ByteArray) =
        gatt.write(StrapUuids.DFU_SERVICE, StrapUuids.DFU_DATA, data, withResponse = false)

    override val replies: Flow<ByteArray> =
        gatt.notifications.filter { it.characteristic == StrapUuids.DFU_CONTROL }.map { it.value }

    val available: Boolean
        get() = gatt.hasCharacteristic(StrapUuids.DFU_SERVICE, StrapUuids.DFU_CONTROL) &&
            gatt.hasCharacteristic(StrapUuids.DFU_SERVICE, StrapUuids.DFU_DATA)

    suspend fun enable() = gatt.enableNotifications(StrapUuids.DFU_SERVICE, StrapUuids.DFU_CONTROL)
}
