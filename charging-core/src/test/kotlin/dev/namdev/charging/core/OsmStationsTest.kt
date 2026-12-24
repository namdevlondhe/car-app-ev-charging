package dev.namdev.charging.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OsmStationsTest {
    private val edge = OsmStations.parse(Fixtures.text("overpass-edge-cases.json")).associateBy { it.id }

    @Test
    fun `real Oslo response parses, without the private station`() {
        assertEquals(149, Fixtures.oslo.size)
        assertTrue(Fixtures.oslo.none { it.access == Access.RESTRICTED && it.title.isEmpty() })
        val tesla = Fixtures.oslo.single { it.id == "node/1770692868" }
        assertEquals("Tesla Oslo Sentrum p-hus Supercharger", tesla.title)
        assertEquals(listOf(Socket(ConnectorType.CCS, 18, 250.0)), tesla.sockets)
        assertEquals(true, tesla.fee)
        assertEquals("24/7", tesla.openingHours)
    }

    @Test
    fun `ways carry their center, and every socket family is summed once`() {
        val circleK = Fixtures.oslo.single { it.id == "way/1358297529" }
        assertEquals(GeoPoint(59.9276528, 10.8098188), circleK.position)
        assertEquals(
            listOf(Socket(ConnectorType.CCS, 14, 400.0), Socket(ConnectorType.CHADEMO, 4, 62.0)),
            circleK.sockets,
        )
        assertEquals(400.0, circleK.maxKilowatts!!, 0.0)
    }

    @Test
    fun `stations for bikes only, for no cars, private ones and other amenities are left out`() {
        assertEquals(setOf("node/2", "relation/6", "node/7"), edge.keys)
    }

    @Test
    fun `a bike station with a car socket stays, at its highest output`() {
        assertEquals(listOf(Socket(ConnectorType.TYPE2, 2, 22.0)), edge.getValue("node/2").sockets)
    }

    @Test
    fun `family keys add up, unitless and watt outputs are read, and no means none`() {
        val relation = edge.getValue("relation/6")
        assertEquals(listOf(Socket(ConnectorType.CCS, 3, 150.0)), relation.sockets)
        assertEquals(Access.CUSTOMERS, relation.access)
        assertEquals("Damrak 1, Amsterdam", relation.address)
        assertEquals("Example Energy", relation.title)
        // "yes" instead of a count is one socket.
        assertEquals(listOf(Socket(ConnectorType.TYPE2, 2, null)), edge.getValue("node/7").sockets)
        assertEquals(false, edge.getValue("node/7").fee)
        assertNull(edge.getValue("node/7").maxKilowatts)
    }

    @Test
    fun `the ODbL notice is read from the response`() {
        assertTrue(OsmStations.copyright(Fixtures.text("overpass-oslo.json"))!!.contains("ODbL"))
    }
}
