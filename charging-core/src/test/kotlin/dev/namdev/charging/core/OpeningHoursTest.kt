package dev.namdev.charging.core

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningHoursTest {
    // 21 Dec 2026 is a Monday.
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, 20 + day, hour, minute)

    @Test
    fun `around the clock, however it is written`() {
        assertEquals(OpeningHours.Always, OpeningHours.parse("24/7"))
        assertEquals(OpeningHours.Always, OpeningHours.parse("Mo-Su 00:00-24:00"))
        assertEquals(OpeningHours.Always, OpeningHours.parse("00:00-24:00"))
    }

    @Test
    fun `weekday and weekend rules`() {
        val hours = OpeningHours.parse("Mo-Fr 07:00-22:00; Sa,Su 09:00-18:00")!!
        assertTrue(hours.isOpen(at(1, 7)))
        assertFalse(hours.isOpen(at(1, 22)))
        assertFalse(hours.isOpen(at(6, 8, 59)))
        assertTrue(hours.isOpen(at(7, 17, 59)))
        assertEquals(at(1, 22), hours.closesAt(at(1, 12)))
        assertNull(hours.closesAt(at(1, 23)))
    }

    @Test
    fun `lunch breaks, days off and later rules overriding earlier ones`() {
        val hours = OpeningHours.parse("Mo-Sa 08:00-12:00,13:00-17:00; Sa off")!!
        assertTrue(hours.isOpen(at(2, 9)))
        assertFalse(hours.isOpen(at(2, 12, 30)))
        assertFalse(hours.isOpen(at(6, 9)))
        assertFalse(hours.isOpen(at(7, 9)))
    }

    @Test
    fun `hours past midnight continue into the next day`() {
        val hours = OpeningHours.parse("Fr 18:00-02:00")!!
        assertTrue(hours.isOpen(at(5, 23)))
        assertTrue(hours.isOpen(at(6, 1, 59)))
        assertFalse(hours.isOpen(at(6, 2)))
        assertEquals(at(6, 2), hours.closesAt(at(5, 20)))
    }

    @Test
    fun `whole days chain into the closing time`() {
        val hours = OpeningHours.parse("Mo-Fr 00:00-24:00")!!
        assertEquals(LocalDateTime.of(2026, 12, 26, 0, 0), hours.closesAt(at(3, 10)))
    }

    @Test
    fun `forms this parser does not know give no answer rather than a wrong one`() {
        assertNull(OpeningHours.parse(null))
        assertNull(OpeningHours.parse(""))
        assertNull(OpeningHours.parse("Mo-Fr 08:00-18:00; PH off"))
        assertNull(OpeningHours.parse("sunrise-sunset"))
        assertNull(OpeningHours.parse("Dec 24 off"))
    }
}
