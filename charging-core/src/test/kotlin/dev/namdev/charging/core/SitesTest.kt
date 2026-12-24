package dev.namdev.charging.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SitesTest {
    private val merged = Sites.merge(Fixtures.oslo)

    @Test
    fun `pillars of one site become one station`() {
        val maridalsveien = merged.filter { it.name == "Recharge Maridalsveien" }
        assertEquals(1, maridalsveien.size)
        val raw = Fixtures.oslo.filter { it.name == "Recharge Maridalsveien" }
        assertEquals(6, raw.size)
        val site = maridalsveien.single()
        assertEquals(raw.minOf { it.id }, site.id)
        assertEquals(raw.sumOf { s -> s.sockets.sumOf { it.count } }, site.sockets.sumOf { it.count })
        assertEquals(raw.mapNotNull { it.maxKilowatts }.max(), site.maxKilowatts!!, 0.0)
        assertEquals(1, merged.count { it.name == "Recharge Frogner" })
        assertEquals(Fixtures.oslo.size - 5 - 4, merged.size)
    }

    @Test
    fun `same name further apart, or no name at all, stays separate`() {
        // Two street spots 269 m apart.
        assertEquals(2, merged.count { it.name == "Steenstrups gate" })
        val unnamed = Station("node/1", Fixtures.osloCentre, sockets = listOf(Socket(ConnectorType.TYPE2, 2, 22.0)))
        val next = unnamed.copy(id = "node/2", position = GeoPoint(59.91391, 10.75221))
        assertEquals(2, Sites.merge(listOf(unnamed, next)).size)
    }

    @Test
    fun `joined details come from whichever member has them`() {
        val a = Station(
            "node/1", Fixtures.osloCentre, name = "Hub", operator = "Op",
            sockets = listOf(Socket(ConnectorType.CCS, 2, 150.0)), capacity = 2,
        )
        val b = a.copy(
            id = "node/2", position = GeoPoint(59.9140, 10.7522), capacity = null, openingHours = "24/7", fee = true,
            sockets = listOf(Socket(ConnectorType.CCS, 1, 300.0), Socket(ConnectorType.TYPE2, 2, null)),
        )
        val site = Sites.merge(listOf(b, a)).single()
        assertEquals("node/1", site.id)
        assertEquals(listOf(Socket(ConnectorType.CCS, 3, 300.0), Socket(ConnectorType.TYPE2, 2, null)), site.sockets)
        assertEquals(2 + 3, site.capacity)
        assertEquals("24/7", site.openingHours)
        assertEquals(true, site.fee)
        assertTrue(site.position.latitude > a.position.latitude)
        assertNull(Sites.merge(listOf(a.copy(capacity = null), b)).single().capacity)
    }
}
