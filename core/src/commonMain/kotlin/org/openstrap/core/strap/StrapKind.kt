package org.openstrap.core.strap

import kotlin.uuid.Uuid

/** What a strap says about itself in a Bluetooth search. */
data class Advert(val name: String?, val services: Set<Uuid> = emptySet())

/** What the person has to give before a strap lets the app in. */
sealed interface Pairing {
    /** Nothing: it connects and that's it. */
    data object None : Pairing

    /** A secret key of [bytes] bytes, from the maker's account. */
    data class Key(val bytes: Int) : Pairing
}

/** A model of strap the app can work with. Each strap module has one, and the app lists them. */
interface StrapKind {
    /** Stored with everything the strap records, so it never changes: small letters, digits and dashes. */
    val id: String

    /** The name people know it by. */
    val name: String

    val pairing: Pairing

    val facts: StrapFacts

    /** Whether [advert] is this kind of strap. Keep it narrow: the first kind that says yes gets it. */
    fun recognises(advert: Advert): Boolean

    /** The strap at the other end of [link]. Sends nothing yet. [key] is what [pairing] asks for, null when it asks for nothing. */
    fun strap(link: BluetoothLink, key: ByteArray?, log: (String) -> Unit = {}): Strap
}

/** The kinds of strap an app was built with, the narrowest first. */
class StrapKinds(val all: List<StrapKind>) {
    constructor(vararg kinds: StrapKind) : this(kinds.toList())

    init {
        require(all.map { it.id }.toSet().size == all.size) { "Two straps share an id: ${all.map { it.id }}" }
    }

    fun find(advert: Advert): StrapKind? = all.firstOrNull { it.recognises(advert) }

    fun byId(id: String): StrapKind? = all.firstOrNull { it.id == id }
}
