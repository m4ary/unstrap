package org.openstrap.bluetoothtest

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withTimeoutOrNull
import org.openstrap.core.strap.Advert
import org.openstrap.core.strap.LinkException
import org.openstrap.core.strap.StrapKinds
import platform.CoreBluetooth.CBAdvertisementDataLocalNameKey
import platform.CoreBluetooth.CBAdvertisementDataServiceUUIDsKey
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBManagerState
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnknown
import platform.CoreBluetooth.CBManagerStateUnsupported
import platform.CoreBluetooth.CBPeripheral
import platform.CoreBluetooth.CBUUID
import platform.Foundation.NSError
import platform.Foundation.NSNumber
import platform.Foundation.NSUUID
import platform.darwin.NSObject

/** Bluetooth on an iPhone or a Mac: finds straps and connects to one at a time. Everything here runs on the main thread. */
class AppleBluetooth(private val log: (String) -> Unit) {
    private val state = MutableStateFlow<CBManagerState>(CBManagerStateUnknown)
    private val seen = MutableSharedFlow<CBPeripheral>(extraBufferCapacity = 16)
    private var kinds = StrapKinds()
    private var link: AppleBluetoothLink? = null
    private var connecting: CompletableDeferred<Unit>? = null

    // Kept here, as CoreBluetooth doesn't hold on to its delegate.
    private val events = Events()
    private val central = CBCentralManager(events, null)

    /** Waits for Bluetooth, and for the person to allow it the first time. */
    suspend fun ready() {
        val problem = when (state.first { it in SETTLED }) {
            CBManagerStateUnauthorized -> "Bluetooth isn't allowed for this app"
            CBManagerStatePoweredOff -> "Bluetooth is off"
            CBManagerStateUnsupported -> "This device has no Bluetooth"
            else -> return
        }
        throw LinkException(problem)
    }

    /** The first strap of one of [kinds] that is heard. Waits until there is one. */
    suspend fun find(kinds: StrapKinds): CBPeripheral {
        this.kinds = kinds
        try {
            return seen.onStart { central.scanForPeripheralsWithServices(null, null) }.first()
        } finally {
            central.stopScan()
        }
    }

    /** A strap connected to before, by its [CBPeripheral.identifier], without a search. */
    fun known(id: String): CBPeripheral? =
        central.retrievePeripheralsWithIdentifiers(listOf(NSUUID(id))).firstOrNull() as? CBPeripheral

    /** Connects and finds the services. CoreBluetooth itself would wait forever, so it gives up after [timeoutMs]. */
    suspend fun connect(peripheral: CBPeripheral, timeoutMs: Long): AppleBluetoothLink {
        val answer = CompletableDeferred<Unit>().also { connecting = it }
        val made = AppleBluetoothLink(peripheral, log).also { link = it }
        var done = false
        try {
            central.connectPeripheral(peripheral, null)
            withTimeoutOrNull(timeoutMs) { answer.await() } ?: throw LinkException("No connection in ${timeoutMs / MS_PER_S} s")
            made.discover()
            done = true
            return made
        } finally {
            connecting = null
            // Also when the caller was cancelled: a half open connection would keep the strap from everyone else.
            if (!done) disconnect()
        }
    }

    fun disconnect() {
        val ended = link ?: return
        link = null
        ended.ended("Disconnected")
        central.cancelPeripheralConnection(ended.peripheral)
    }

    private fun linkEnded(peripheral: CBPeripheral, error: NSError?) {
        val current = link?.takeIf { it.peripheral.identifier == peripheral.identifier } ?: return
        val why = error?.localizedDescription ?: "no reason given"
        log("the link ended: $why")
        link = null
        connecting?.completeExceptionally(LinkException("Couldn't connect: $why"))
        current.ended(why)
    }

    private inner class Events : NSObject(), CBCentralManagerDelegateProtocol {
        override fun centralManagerDidUpdateState(central: CBCentralManager) {
            state.value = central.state
            if (central.state != CBManagerStatePoweredOn) {
                link?.ended("Bluetooth went off")
                link = null
            }
        }

        override fun centralManager(
            central: CBCentralManager, didDiscoverPeripheral: CBPeripheral, advertisementData: Map<Any?, *>, RSSI: NSNumber,
        ) {
            val name = advertisementData[CBAdvertisementDataLocalNameKey] as? String ?: didDiscoverPeripheral.name
            val services = (advertisementData[CBAdvertisementDataServiceUUIDsKey] as? List<*>).orEmpty()
            // Other people's devices are never written down.
            if (kinds.find(Advert(name, services.filterIsInstance<CBUUID>().mapTo(HashSet()) { it.uuid() })) != null) {
                seen.tryEmit(didDiscoverPeripheral)
            }
        }

        override fun centralManager(central: CBCentralManager, didConnectPeripheral: CBPeripheral) {
            if (link?.peripheral?.identifier != didConnectPeripheral.identifier) return
            link?.begun()
            connecting?.complete(Unit)
        }

        @kotlinx.cinterop.ObjCSignatureOverride
        override fun centralManager(central: CBCentralManager, didFailToConnectPeripheral: CBPeripheral, error: NSError?) =
            linkEnded(didFailToConnectPeripheral, error)

        @kotlinx.cinterop.ObjCSignatureOverride
        override fun centralManager(central: CBCentralManager, didDisconnectPeripheral: CBPeripheral, error: NSError?) =
            linkEnded(didDisconnectPeripheral, error)
    }

    private companion object {
        const val MS_PER_S = 1000
        val SETTLED = setOf(CBManagerStatePoweredOn, CBManagerStatePoweredOff, CBManagerStateUnauthorized, CBManagerStateUnsupported)
    }
}
