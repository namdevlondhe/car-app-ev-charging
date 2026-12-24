package dev.namdev.charging.core

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyRankingTest {
    private val monday9 = LocalDateTime.of(2026, 12, 21, 9, 0)

    @Test
    fun `nearest first, with distance and bearing`() {
        val ranked = NearbyRanking.rank(Fixtures.oslo, Fixtures.osloCentre, StationFilter(), Energy(), monday9)
        assertEquals(149, ranked.size)
        assertTrue(ranked.zipWithNext().all { (a, b) -> a.distanceMetres <= b.distanceMetres })
        assertTrue(ranked.all { it.reach == Reach.UNKNOWN })
        assertTrue(ranked.last().distanceMetres < 4_200)
    }

    @Test
    fun `filters narrow the list`() {
        val rapidCcs = NearbyRanking.rank(
            Fixtures.oslo,
            Fixtures.osloCentre,
            StationFilter(connectors = setOf(ConnectorType.CCS), rapidOnly = true),
            Energy(),
            monday9,
        )
        assertEquals(43, rapidCcs.size)
        assertTrue(rapidCcs.all { ConnectorType.CCS in it.station.connectorTypes && it.station.maxKilowatts!! >= 50.0 })
    }

    @Test
    fun `reach compares the road estimate with the range and the reserve`() {
        assertEquals(Reach.EASY, NearbyRanking.reach(10_000.0, 30_000.0)) // 13 km by road, 17 km to spare
        assertEquals(Reach.TIGHT, NearbyRanking.reach(10_000.0, 20_000.0)) // 7 km to spare, under the 10 km reserve
        assertEquals(Reach.OUT_OF_RANGE, NearbyRanking.reach(10_000.0, 12_000.0))
        assertEquals(Reach.UNKNOWN, NearbyRanking.reach(10_000.0, null))
    }

    @Test
    fun `open now hides closed stations but keeps the ones whose hours are unknown`() {
        val stations = listOf(
            Station("node/1", Fixtures.osloCentre, openingHours = "Mo-Fr 10:00-18:00"),
            Station("node/2", Fixtures.osloCentre, openingHours = "24/7"),
            Station("node/3", Fixtures.osloCentre),
        )
        val open = NearbyRanking.rank(stations, Fixtures.osloCentre, StationFilter(openNow = true), Energy(), monday9)
        assertEquals(listOf("node/2", "node/3"), open.map { it.station.id })
        assertEquals(listOf(true, null), open.map { it.openNow })
    }
}
