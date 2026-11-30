package com.mylife.ai

import com.mylife.ai.data.database.Converters
import com.mylife.ai.domain.model.SessionStatus
import com.mylife.ai.utils.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class DateTimeUtilsTest {

    @Test
    fun formatMinutes_handlesZeroMinutesAndHours() {
        assertEquals("0m", DateTimeUtils.formatMinutes(0))
        assertEquals("0m", DateTimeUtils.formatMinutes(-15))
        assertEquals("45m", DateTimeUtils.formatMinutes(45))
        assertEquals("2h", DateTimeUtils.formatMinutes(120))
        assertEquals("3h 20m", DateTimeUtils.formatMinutes(200))
    }

    @Test
    fun convert12HourTo24Hour_handlesAmPmAndMidnightNoon() {
        assertEquals(0, DateTimeUtils.convert12HourTo24Hour(12, isPm = false))
        assertEquals(7, DateTimeUtils.convert12HourTo24Hour(7, isPm = false))
        assertEquals(12, DateTimeUtils.convert12HourTo24Hour(12, isPm = true))
        assertEquals(19, DateTimeUtils.convert12HourTo24Hour(7, isPm = true))
        assertEquals(23, DateTimeUtils.convert12HourTo24Hour(11, isPm = true))
    }

    @Test
    fun to12HourParts_convertsCorrectly() {
        assertEquals(12 to false, DateTimeUtils.to12HourParts(0))
        assertEquals(9 to false, DateTimeUtils.to12HourParts(9))
        assertEquals(12 to true, DateTimeUtils.to12HourParts(12))
        assertEquals(8 to true, DateTimeUtils.to12HourParts(20))
    }

    @Test
    fun greetingForHour_returnsExpectedPeriod() {
        assertEquals("Good morning", DateTimeUtils.greetingForHour(7))
        assertEquals("Good afternoon", DateTimeUtils.greetingForHour(14))
        assertEquals("Good evening", DateTimeUtils.greetingForHour(18))
        assertEquals("Late night focus", DateTimeUtils.greetingForHour(23))
    }

    @Test
    fun converters_handlesValidAndUnknownEnumValuesSafely() {
        val converters = Converters()
        val encoded = converters.fromSessionStatus(SessionStatus.PARTIALLY_COMPLETED)
        assertEquals(SessionStatus.PARTIALLY_COMPLETED, converters.toSessionStatus(encoded))
        assertEquals(SessionStatus.UPCOMING, converters.toSessionStatus("UNKNOWN_FUTURE_STATUS"))
    }
}
