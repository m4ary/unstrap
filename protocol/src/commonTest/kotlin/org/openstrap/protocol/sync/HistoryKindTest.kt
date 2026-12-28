package org.openstrap.protocol.sync

import org.openstrap.core.strap.HistoryKind
import org.openstrap.protocol.history.HistoryDataType
import org.openstrap.protocol.history.HistoryTypeSpecs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class HistoryKindTest {
    @Test
    fun aStrapTypeHasTheKindTheAppNamesItBy() {
        assertEquals(HistoryKind.HEART_RATE, kindOf(HistoryDataType.SEC_HR_V2))
        assertEquals(HistoryKind.BLOOD_OXYGEN, kindOf(HistoryDataType.SPO2_OSA))
        assertEquals(HistoryKind.HEART_POINTS, kindOf(HistoryDataType.PAI))
        assertEquals(HistoryKind.WORKOUTS, kindOf(HistoryDataType.SPORT_SUMMARY))
        assertEquals(HistoryKind.OTHER, kindOf(HistoryDataType.ECG))
    }

    @Test
    fun everyTypeASyncFetchesHasAKindOfItsOwn() {
        HistoryTypeSpecs.all.filter { it.parser != null }.forEach { spec ->
            assertNotEquals(HistoryKind.OTHER, kindOf(spec.type), spec.type.name)
        }
    }
}
