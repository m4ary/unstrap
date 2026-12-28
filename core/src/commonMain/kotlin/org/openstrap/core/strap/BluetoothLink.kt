package org.openstrap.core.strap

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.uuid.Uuid

/** One characteristic of a strap's Bluetooth service. */
data class BluetoothCharacteristic(val service: Uuid, val id: Uuid)

/** What a characteristic sent by itself, after [BluetoothLink.listen]. */
class BluetoothValue(val characteristic: Uuid, val value: ByteArray)

/**
 * An open Bluetooth connection to one strap, its services already found. unstrap writes this once for Android and once
 * for the iPhone; a strap only uses it, so a strap's code runs on both.
 *
 * Every call runs on its own, one after another, and throws a [LinkException] when it fails or gets no answer.
 */
interface BluetoothLink {
    /** False from the moment the connection ends. A link that ended is never used again: a reconnect makes a new one. */
    val connected: StateFlow<Boolean>

    /** Values from every characteristic listened to. Collect it before [listen], as nothing is kept for later. */
    val values: Flow<BluetoothValue>

    /** The most bytes one write without a reply can carry now. */
    val maxWriteSize: Int

    fun has(characteristic: BluetoothCharacteristic): Boolean

    suspend fun read(characteristic: BluetoothCharacteristic): ByteArray

    /** [withReply] waits for the strap to say it got it. */
    suspend fun write(characteristic: BluetoothCharacteristic, value: ByteArray, withReply: Boolean = false)

    suspend fun listen(characteristic: BluetoothCharacteristic)

    suspend fun stopListening(characteristic: BluetoothCharacteristic)
}

/** A Bluetooth step failed. Trying again on a new connection may work. */
open class LinkException(message: String) : Exception(message)

/** The connection ended in the middle of something. */
class LinkLostException(message: String = "The link dropped") : LinkException(message)
