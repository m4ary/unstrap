package org.openstrap.app.device

import org.openstrap.core.strap.StrapKind
import org.openstrap.core.strap.StrapKinds
import org.openstrap.protocol.helio.HelioKind

/**
 * The straps this app works with. A new one gets a line here and one in the iPhone app (docs/adding-a-strap.md).
 *
 * Only the Helio for now: what the app stores doesn't say which strap it came from yet, so a second strap's records
 * would mix with the first's. `straps/heartrate` waits for that.
 */
object Straps {
    val kinds = StrapKinds(HelioKind)

    /** The kind of the paired strap. Which kind that is isn't stored yet, and there is only one. */
    val paired: StrapKind = HelioKind
}
