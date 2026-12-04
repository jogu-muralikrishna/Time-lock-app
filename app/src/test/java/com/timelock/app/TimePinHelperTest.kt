package com.timelock.app

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class TimePinHelperTest {

    @Test
    fun pinMatches12HourTime() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 1)
        }
        assertEquals("1201", TimePinHelper.getCurrentTimePin(use24Hour = false, calendar = cal))
    }

    @Test
    fun pinMatchesAfternoon12HourAnd24Hour() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21)
            set(Calendar.MINUTE, 5)
        }
        assertEquals("0905", TimePinHelper.getCurrentTimePin(use24Hour = false, calendar = cal))
        assertEquals("2105", TimePinHelper.getCurrentTimePin(use24Hour = true, calendar = cal))
    }

    @Test
    fun midnightIn12HourModeIs12xx() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 7)
        }
        assertEquals("1207", TimePinHelper.getCurrentTimePin(use24Hour = false, calendar = cal))
        assertEquals("0007", TimePinHelper.getCurrentTimePin(use24Hour = true, calendar = cal))
    }
}
