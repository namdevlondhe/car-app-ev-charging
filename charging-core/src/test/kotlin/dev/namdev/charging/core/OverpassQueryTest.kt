package dev.namdev.charging.core

import org.junit.Assert.assertEquals
import org.junit.Test

class OverpassQueryTest {
    @Test
    fun `query text`() {
        assertEquals(
            "[out:json][timeout:25];nwr[\"amenity\"=\"charging_station\"](around:5000,59.91390,10.75220);out center tags;",
            OverpassQuery(Fixtures.osloCentre, 5_000).text,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `radius is bounded`() {
        OverpassQuery(Fixtures.osloCentre, 60_000)
    }
}
