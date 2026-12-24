package dev.namdev.charging.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {
    @Test
    fun `distance and bearing between two cities`() {
        val oslo = GeoPoint(59.9139, 10.7522)
        val bergen = GeoPoint(60.3913, 5.3221)
        assertEquals(305_000.0, Geo.distanceMetres(oslo, bergen), 3_000.0)
        assertEquals("W", Geo.compassPoint(Geo.bearingDegrees(oslo, bergen)))
    }

    @Test
    fun `compass points round to the nearest of eight`() {
        assertEquals("N", Geo.compassPoint(0.0))
        assertEquals("N", Geo.compassPoint(350.0))
        assertEquals("NE", Geo.compassPoint(40.0))
        assertEquals("S", Geo.compassPoint(181.0))
        assertEquals(90.0, Geo.bearingDegrees(GeoPoint(0.0, 0.0), GeoPoint(0.0, 1.0)), 1e-9)
    }
}
