package org.openstrap.bluetoothtest

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.openstrap.core.strap.HistoryResult
import org.openstrap.core.strap.LinkException
import org.openstrap.core.strap.LoginRefusedException
import org.openstrap.core.strap.StrapKinds
import org.openstrap.protocol.helio.HelioKind
import org.openstrap.protocol.helio.HelioStrap
import platform.CoreBluetooth.CBPeripheral
import platform.Foundation.NSUserDefaults
import kotlin.time.TimeSource

/** Where the test says how it goes. The window implements it. */
interface StrapTestScreen {
    /** The headline. */
    fun show(status: String)

    /** One line of the log. */
    fun say(line: String)

    fun ended()
}

/**
 * Finds the strap, logs in, streams heart rate for half a minute and syncs the history, all with the shared strap code.
 * It stores nothing, and changes nothing on the strap: no clock, no settings, and a sync leaves the strap's history there.
 */
// One function per step of the test.
@Suppress("TooManyFunctions")
class StrapTest(private val screen: StrapTestScreen) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val bluetooth = AppleBluetooth(screen::say)
    private var run: Job? = null

    /** Whether [key] looks like a strap's key: 32 hex digits, with or without `0x` in front. */
    fun isKey(key: String): Boolean = keyBytes(key) != null

    /** [key] stays in memory for this run only. It is never written down, to the log either. */
    // Whatever goes wrong is shown: this is a test, and an uncaught failure would end the app. A cancellation goes on.
    @Suppress("TooGenericExceptionCaught")
    fun start(key: String) {
        val bytes = keyBytes(key) ?: return
        if (run?.isActive == true) return
        run = scope.launch {
            try {
                test(bytes)
                screen.show("Done")
            } catch (e: LoginRefusedException) {
                screen.show("The strap turned the login down: ${e.message}")
            } catch (e: LinkException) {
                screen.show("Bluetooth failed: ${e.message}")
            } catch (e: CancellationException) {
                screen.show("Stopped")
                throw e
            } catch (e: Exception) {
                screen.show("Failed: ${e.message ?: e}")
            } finally {
                bluetooth.disconnect()
                screen.ended()
            }
        }
    }

    fun stop() {
        run?.cancel()
    }

    private fun show(status: String) {
        screen.show(status)
        screen.say("== $status")
    }

    private suspend fun test(key: ByteArray) = coroutineScope {
        bluetooth.ready()
        val link = connect()
        screen.say("longest write ${link.maxWriteSize} bytes")
        val strap = HelioKind.strap(link, key, screen::say)
        try {
            show("Logging in")
            val started = TimeSource.Monotonic.markNow()
            strap.open(this)
            strap.logIn()
            show("Logged in after ${started.elapsedNow().inWholeMilliseconds} ms")
            basics(strap)
            heartRate(strap)
            history(strap)
        } finally {
            // Ends the strap's listeners, which this scope would otherwise wait for.
            strap.close()
        }
    }

    /** By the saved ID first, as an iPhone app would after a restart, then by a search. */
    private suspend fun connect(): AppleBluetoothLink {
        val saved = NSUserDefaults.standardUserDefaults.stringForKey(SAVED_ID)?.let(bluetooth::known)
        if (saved != null) {
            show("Connecting by the saved ID")
            try {
                return connect(saved)
            } catch (e: LinkException) {
                screen.say("${e.message}. Searching instead")
            }
        }
        show("Looking for the strap")
        return connect(bluetooth.find(StrapKinds(HelioKind)))
    }

    private suspend fun connect(peripheral: CBPeripheral): AppleBluetoothLink {
        val started = TimeSource.Monotonic.markNow()
        val link = bluetooth.connect(peripheral, CONNECT_MS)
        NSUserDefaults.standardUserDefaults.setObject(peripheral.identifier.UUIDString, SAVED_ID)
        show("Connected after ${started.elapsedNow().inWholeMilliseconds} ms")
        return link
    }

    private suspend fun basics(strap: HelioStrap) {
        val battery = strap.battery()
        show("Battery ${battery?.percent}%, charging ${battery?.charging}, firmware ${strap.firmware()}")
        strap.queryFeatures()
        strap.queryMtu()
    }

    private suspend fun heartRate(strap: HelioStrap) {
        show("Live heart rate for ${LIVE_MS / MS_PER_S} s")
        val started = TimeSource.Monotonic.markNow()
        var readings = 0
        withTimeoutOrNull(LIVE_MS) {
            strap.liveHeartRate.stream { reading ->
                if (reading.bpm != null) readings++
                screen.say("heart rate ${reading.bpm ?: "none"} at ${started.elapsedNow().inWholeMilliseconds} ms")
            }
        }
        strap.liveHeartRate.stop()
        delay(AFTER_STOP_MS)
        show("$readings heart rate readings")
    }

    private suspend fun history(strap: HelioStrap) {
        val keeper = CountingKeeper()
        for (round in 1..2) {
            val started = TimeSource.Monotonic.markNow()
            val before = keeper.total
            val result = strap.history.sync(keeper) { show("History $round of 2: ${it.kind}, step ${it.number} of ${it.of}") }
            val seconds = started.elapsedNow().inWholeSeconds
            show("History $round of 2: ${keeper.total - before} records in $seconds s, ${words(result)}")
            if (round == 1) keeper.table().forEach(screen::say)
        }
    }

    private fun words(result: HistoryResult) = when (result) {
        HistoryResult.Complete -> "complete"
        is HistoryResult.Partial -> "without ${result.failed.joinToString()}"
        HistoryResult.FastCharging -> "the strap is charging fast and sends nothing"
    }

    private fun keyBytes(key: String): ByteArray? {
        val digits = key.trim().removePrefix("0x")
        return if (KEY.matches(digits)) digits.hexToByteArray() else null
    }

    private companion object {
        const val SAVED_ID = "strapID"
        const val CONNECT_MS = 20_000L
        const val LIVE_MS = 30_000L
        const val AFTER_STOP_MS = 1_000L
        const val MS_PER_S = 1000
        val KEY = Regex("[0-9a-fA-F]{32}")
    }
}
