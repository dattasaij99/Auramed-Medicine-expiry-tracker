package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RefillCalculatorTest {

    @Test
    fun parsesStandardDailyDosages() {
        assertEquals(1.0, RefillCalculator.parseDailyConsumptionRate("1 tablet daily")!!, 0.001)
        assertEquals(2.0, RefillCalculator.parseDailyConsumptionRate("1 tablet twice daily")!!, 0.001)
        assertEquals(4.0, RefillCalculator.parseDailyConsumptionRate("2 capsules twice a day")!!, 0.001)
        assertEquals(3.0, RefillCalculator.parseDailyConsumptionRate("1 pill three times daily")!!, 0.001)
        assertEquals(0.5, RefillCalculator.parseDailyConsumptionRate("1/2 tablet once daily")!!, 0.001)
        assertEquals(0.5, RefillCalculator.parseDailyConsumptionRate("1 tablet every other day")!!, 0.001)
    }

    @Test
    fun ignoresStrengthUnitsAndParsesShorthand() {
        assertEquals(1.0, RefillCalculator.parseDailyConsumptionRate("500mg once daily")!!, 0.001)
        assertEquals(2.0, RefillCalculator.parseDailyConsumptionRate("1-0-1")!!, 0.001)
        assertEquals(3.0, RefillCalculator.parseDailyConsumptionRate("1-1-1")!!, 0.001)
        assertEquals(2.0, RefillCalculator.parseDailyConsumptionRate("BID")!!, 0.001)
        assertEquals(3.0, RefillCalculator.parseDailyConsumptionRate("every 8 hours")!!, 0.001)
        assertNull(RefillCalculator.parseDailyConsumptionRate("Take as needed for headache"))
    }

    @Test
    fun detectsBelowFiveDaySupplyThreshold() {
        val low = RefillCalculator.calculateFromRaw("1 tablet twice daily", tabletsLeft = 9L)
        assertNotNull(low)
        assertEquals(4.5, low!!.daysOfSupply, 0.001)
        assertTrue(low.needsRefill)

        val exactFive = RefillCalculator.calculateFromRaw("1 tablet twice daily", tabletsLeft = 10L)
        assertNotNull(exactFive)
        assertEquals(5.0, exactFive!!.daysOfSupply, 0.001)
        assertFalse(exactFive.needsRefill)

        val empty = RefillCalculator.calculateFromRaw("1 tablet daily", tabletsLeft = 0L)
        assertNotNull(empty)
        assertTrue(empty!!.needsRefill)
        assertTrue(empty.isOutOfStock)
    }
}
