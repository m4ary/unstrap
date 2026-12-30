package org.openstrap.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import org.openstrap.app.data.db.DayKeyMerge

/** Stored days as dates (item 17): which row a date keeps when old keys merge. */
class DayKeyTest {
    @Test fun `a date keeps the row its table's rule picks, whatever order they come in`() {
        val c = listOf(DayKeyMerge.Candidate(100, 5), DayKeyMerge.Candidate(200, 9), DayKeyMerge.Candidate(300, 9))
        assertEquals(300L, DayKeyMerge.winner(DayKeyMerge.Rule.NEWEST, c, 0))
        assertEquals(300L, DayKeyMerge.winner(DayKeyMerge.Rule.NEWEST, c.reversed(), 0))
        assertEquals(300L, DayKeyMerge.winner(DayKeyMerge.Rule.HIGHEST, c, 0))
        assertEquals(100L, DayKeyMerge.winner(DayKeyMerge.Rule.HIGHEST, listOf(DayKeyMerge.Candidate(100, 180), DayKeyMerge.Candidate(200, 170)), 0))
        assertEquals(200L, DayKeyMerge.winner(DayKeyMerge.Rule.NEAREST_MIDNIGHT, c, 190))
        // Equally near: the larger.
        assertEquals(300L, DayKeyMerge.winner(DayKeyMerge.Rule.NEAREST_MIDNIGHT, c, 250))
        assertEquals(300L, DayKeyMerge.unionKeep(listOf(300, 100)))
    }
}
