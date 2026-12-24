package dev.namdev.charging.core

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StationTextTest {
    private val circleK = Fixtures.oslo.single { it.id == "way/1358297529" }
    private val at = LocalDateTime.of(2026, 12, 21, 9, 0) // a Monday

    @Test
    fun `connectors, most powerful first`() {
        assertEquals("CCS 400 kW · CHAdeMO 62 kW", StationText.sockets(circleK))
        assertEquals(listOf("CCS: 14 × 400 kW", "CHAdeMO: 4 × 62 kW"), StationText.socketLines(circleK))
        val three = circleK.copy(sockets = circleK.sockets + Socket(ConnectorType.TYPE2, 2, null))
        assertEquals("CCS 400 kW · CHAdeMO 62 kW · +1", StationText.sockets(three))
        assertEquals("Type 2: 2 × power not mapped", StationText.socketLines(three).last())
        assertEquals("Connectors not mapped", StationText.sockets(circleK.copy(sockets = emptyList())))
    }

    @Test
    fun `power and marker labels`() {
        assertEquals("3.6 kW", StationText.power(3.6))
        assertEquals("22 kW", StationText.power(22.0))
        assertEquals("400", StationText.markerLabel(circleK))
        val slow = Station("n/1", Fixtures.osloCentre, sockets = listOf(Socket(ConnectorType.TYPE2, 2, 3.6)))
        assertEquals("3.6", StationText.markerLabel(slow))
        assertEquals("?", StationText.markerLabel(Station("n/1", Fixtures.osloCentre)))
    }

    @Test
    fun `opening hours in words`() {
        fun hours(value: String?) = StationText.hours(Station("n/1", Fixtures.osloCentre, openingHours = value), at)
        assertEquals("Open 24/7", hours("24/7"))
        assertEquals("Open until 18:00", hours("Mo-Fr 08:00-18:00"))
        assertEquals("Open until Tue 02:00", hours("Mo 06:00-02:00"))
        assertEquals("Closed now", hours("Mo-Fr 10:00-18:00"))
        assertEquals("Hours: Mo-Fr 08:00-18:00; PH off", hours("Mo-Fr 08:00-18:00; PH off"))
        assertEquals("Opening hours not mapped", hours(null))
    }

    @Test
    fun `distances in both unit systems`() {
        assertEquals("420 m", StationText.distance(423.0, Units.METRIC))
        assertEquals("1.2 km", StationText.distance(1_234.0, Units.METRIC))
        assertEquals("15 km", StationText.distance(15_400.0, Units.METRIC))
        assertEquals("0.8 mi", StationText.distance(1_234.0, Units.IMPERIAL))
        assertEquals("12 mi", StationText.distance(19_500.0, Units.IMPERIAL))
    }

    @Test
    fun `filter summary`() {
        assertEquals("All chargers", StationText.filter(StationFilter()))
        assertEquals(
            "Rapid only · CCS, Type 2 · Open now",
            StationText.filter(StationFilter(setOf(ConnectorType.TYPE2, ConnectorType.CCS), rapidOnly = true, openNow = true)),
        )
    }

    @Test
    fun `terms and reach`() {
        assertEquals("Paid · Customers only", StationText.terms(circleK.copy(fee = true, access = Access.CUSTOMERS)))
        assertNull(StationText.terms(circleK.copy(fee = null)))
        assertEquals("Little range left on arrival", StationText.reach(Reach.TIGHT))
        assertNull(StationText.reach(Reach.UNKNOWN))
    }
}
