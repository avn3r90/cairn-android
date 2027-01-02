package com.cairn.meshcore

import com.cairn.meshcore.data.session.RadioSessionManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryEstimatorTest {

    @Test
    fun lionCurveReflectsRealDischarge() {
        assertEquals(0, RadioSessionManager.estimateBatteryPercent(1800, "LION"))
        assertEquals(0, RadioSessionManager.estimateBatteryPercent(3300, "LION"))
        assertEquals(25, RadioSessionManager.estimateBatteryPercent(3700, "LION"))
        assertEquals(50, RadioSessionManager.estimateBatteryPercent(3800, "LION"))
        assertEquals(90, RadioSessionManager.estimateBatteryPercent(4100, "LION"))
        assertEquals(100, RadioSessionManager.estimateBatteryPercent(4200, "LION"))
    }

    @Test
    fun lifepo4AndLihvCurvesAreMonotonic() {
        assertEquals(50, RadioSessionManager.estimateBatteryPercent(3280, "LIFEPO4"))
        assertEquals(100, RadioSessionManager.estimateBatteryPercent(3650, "LIFEPO4"))
        val p1 = RadioSessionManager.estimateBatteryPercent(3850, "LION_HV")
        val p2 = RadioSessionManager.estimateBatteryPercent(4200, "LION_HV")
        assertTrue(p1 in 40..50)
        assertTrue(p2 in 80..90)
    }
}
