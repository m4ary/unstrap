package org.openstrap.core.strap

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class StrapKindsTest {
    private class Named(override val id: String, private val starts: String) : StrapKind {
        override val name = id
        override val pairing = Pairing.None
        override val facts = StrapFacts(emptyMap())
        override fun recognises(advert: Advert) = advert.name?.startsWith(starts) == true
        override fun strap(link: BluetoothLink, key: ByteArray?, log: (String) -> Unit) = error("not opened here")
    }

    @Test
    fun theFirstKindThatKnowsAStrapGetsIt() {
        val narrow = Named("band-2", "Band 2")
        val wide = Named("band", "Band")
        val kinds = StrapKinds(narrow, wide)
        assertEquals(narrow, kinds.find(Advert("Band 2 Pro")))
        assertEquals(wide, kinds.find(Advert("Band 1")))
        assertNull(kinds.find(Advert("Watch")))
        assertNull(kinds.find(Advert(null)))
        assertEquals(wide, kinds.byId("band"))
    }

    @Test
    fun twoStrapsCantShareAnId() {
        assertFailsWith<IllegalArgumentException> { StrapKinds(Named("band", "A"), Named("band", "B")) }
    }

    @Test
    fun factsHaveToAgreeWithThemselves() {
        assertFailsWith<IllegalArgumentException> { StrapFacts(mapOf(Reading.HRV to ReadingFact())) }
        assertFailsWith<IllegalArgumentException> { StrapFacts(emptyMap(), hrv = setOf(HrvMeasure.SDNN)) }
        assertFailsWith<IllegalArgumentException> { StrapFacts(emptyMap(), ownSleepStages = true) }
    }
}
