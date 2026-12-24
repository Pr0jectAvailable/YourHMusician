package com.yourhmusician.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PracticeLatencyTest {
    @Test
    fun adjustmentIsSignedSymmetricAndClamped() {
        assertEquals(0, PracticeLatency.DefaultMs)
        assertEquals(10, PracticeLatency.adjust(0, 10))
        assertEquals(-10, PracticeLatency.adjust(0, -10))
        assertEquals(300, PracticeLatency.adjust(290, 10))
        assertEquals(300, PracticeLatency.adjust(300, 10))
        assertEquals(-300, PracticeLatency.adjust(-290, -10))
        assertEquals(-300, PracticeLatency.adjust(-300, -10))
        assertEquals(-300, PracticeLatency.adjust(0, -999))
        assertEquals(300, PracticeLatency.adjust(0, 999))
        assertEquals(5, PracticeLatency.adjust(15, -10))
    }

    @Test
    fun storedValueIsSanitisedToRange() {
        assertEquals(-300, PracticeLatency.clamp(Int.MIN_VALUE))
        assertEquals(300, PracticeLatency.clamp(Int.MAX_VALUE))
        assertEquals(40, PracticeLatency.clamp(40))
    }

    @Test
    fun signedLabelHelpsDistinguishLateFromEarlyAlignment() {
        assertEquals("0 мс", PracticeLatency.format(0))
        assertEquals("+10 мс", PracticeLatency.format(10))
        assertEquals("+300 мс", PracticeLatency.format(300))
        assertEquals("−10 мс", PracticeLatency.format(-10))
        assertEquals("−300 мс", PracticeLatency.format(-300))
        assertEquals("+300 мс", PracticeLatency.format(999))
    }
}
