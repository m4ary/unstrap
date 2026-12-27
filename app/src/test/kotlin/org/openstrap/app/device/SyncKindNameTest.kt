package org.openstrap.app.device

import org.junit.Assert.assertEquals
import org.junit.Test
import org.openstrap.core.strap.HistoryKind

class SyncKindNameTest {
    @Test fun `a sync step names its data in words, not the protocol's`() {
        assertEquals("heart rate", syncKindName(HistoryKind.HEART_RATE))
        assertEquals("blood oxygen", syncKindName(HistoryKind.BLOOD_OXYGEN))
        assertEquals("heart points", syncKindName(HistoryKind.HEART_POINTS))
        assertEquals("workouts", syncKindName(HistoryKind.WORKOUTS))
        assertEquals("other data", syncKindName(HistoryKind.OTHER))
    }

    @Test fun `every kind has a name of its own`() {
        assertEquals(HistoryKind.entries.size, HistoryKind.entries.map { syncKindName(it) }.toSet().size)
    }
}
