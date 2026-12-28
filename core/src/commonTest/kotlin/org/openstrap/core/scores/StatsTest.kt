package org.openstrap.core.scores

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class StatsTest {
    @Test
    fun median() {
        assertNull(Stats.median(emptyList<Float>()))
        assertEquals(3f, Stats.median(listOf(5f, 1f, 3f))!!, 0f)
        assertEquals(2.5f, Stats.median(listOf(4f, 1f, 3f, 2f))!!, 0f)
        assertEquals(7f, Stats.median(listOf(7f))!!, 0f)
        assertEquals(2.5f, Stats.median(listOf(1, 2, 3, 4))!!, 0f)
        assertNull(Stats.median(emptyList<Int>()))
    }

    @Test
    fun medianMatchesTheCopiesItReplaces() {
        val r = Random(7)
        repeat(200) {
            val values = List(1 + r.nextInt(30)) { r.nextFloat() * 100 }
            val s = values.sorted()
            val n = s.size
            // UsualSteps and Goals.
            val usual = if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2f
            assertEquals(usual, Stats.median(values)!!, 1e-4f)
        }
    }

    @Test
    fun upperMiddle() {
        assertNull(Stats.upperMiddle(emptyList()))
        assertEquals(3, Stats.upperMiddle(listOf(4, 1, 3, 2)))
        assertEquals(2, Stats.upperMiddle(listOf(3, 1, 2)))
    }

    @Test
    fun quantile() {
        assertNull(Stats.quantile(emptyList(), 0.5f))
        assertEquals(1f, Stats.quantile(listOf(3f, 1f, 2f), 0f)!!, 0f)
        assertEquals(3f, Stats.quantile(listOf(3f, 1f, 2f), 1f)!!, 0f)
        assertEquals(1.5f, Stats.quantile(listOf(3f, 1f, 2f), 0.25f)!!, 1e-6f)
        assertEquals(3f, Stats.quantile(listOf(3f, 1f, 2f), 2f)!!, 0f)
        assertEquals(1f, Stats.quantile(listOf(3f, 1f, 2f), -1f)!!, 0f)
        assertEquals(10.0, Stats.quantileOfSorted(listOf(10.0), 0.9), 0.0)
        assertFailsWith<IllegalArgumentException> { Stats.quantileOfSorted(emptyList(), 0.5) }
    }
}
