package dev.namdev.charging.core

import java.io.IOException
import java.time.LocalDateTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyPresenterTest {
    private val oslo = Fixtures.osloCentre
    private var calls = 0
    private var failing = false
    private var gate: CompletableDeferred<Unit>? = null
    private val source = StationSource { _, _ ->
        calls++
        gate?.await()
        if (failing) throw IOException("offline")
        Fixtures.oslo
    }
    private val location = MutableStateFlow<GeoPoint?>(null)
    private val energy = MutableStateFlow(Energy())
    private val filter = MutableStateFlow(StationFilter())

    private fun TestScope.presenter() = NearbyPresenter(
        scope = backgroundScope,
        repository = StationRepository(source, now = { testScheduler.currentTime }),
        locations = location.filterNotNull(),
        energy = energy,
        filter = filter,
        clock = { LocalDateTime.of(2026, 12, 21, 9, 0) },
    )

    private fun NearbyPresenter.ready() = state.value as NearbyState.Ready

    @Test
    fun `locating, then loading, then the ranked list`() = runTest {
        gate = CompletableDeferred()
        val presenter = presenter()
        runCurrent()
        assertEquals(NearbyState.Locating, presenter.state.value)
        location.value = oslo
        runCurrent()
        assertEquals(NearbyState.Loading, presenter.state.value)
        gate!!.complete(Unit)
        runCurrent()
        assertEquals(SITES, presenter.ready().stations.size)
        assertEquals(oslo, presenter.ready().origin)
    }

    @Test
    fun `small moves re-measure from the cache without showing loading`() = runTest {
        val presenter = presenter()
        location.value = oslo
        runCurrent()
        val first = presenter.ready().stations.first()
        gate = CompletableDeferred() // the next fetch would hang: there must not be one
        location.value = GeoPoint(oslo.latitude + 0.004, oslo.longitude)
        runCurrent()
        assertEquals(1, calls)
        val moved = presenter.ready()
        assertEquals(GeoPoint(oslo.latitude + 0.004, oslo.longitude), moved.origin)
        assertTrue(moved.stations.first { it.station == first.station }.distanceMetres != first.distanceMetres)
    }

    @Test
    fun `filter and energy re-rank without fetching`() = runTest {
        val presenter = presenter()
        location.value = oslo
        runCurrent()
        filter.value = StationFilter(connectors = setOf(ConnectorType.CHADEMO))
        energy.value = Energy(rangeMetres = 12_000.0)
        runCurrent()
        val ready = presenter.ready()
        assertEquals(1, calls)
        assertTrue(ready.stations.all { ConnectorType.CHADEMO in it.station.connectorTypes })
        assertEquals(SITES, ready.inArea)
        assertTrue(ready.stations.any { it.reach == Reach.EASY } && ready.stations.any { it.reach == Reach.TIGHT })
    }

    @Test
    fun `refresh fetches again, and a failure keeps the old list marked stale`() = runTest {
        val presenter = presenter()
        location.value = oslo
        runCurrent()
        failing = true
        presenter.refresh()
        runCurrent()
        assertEquals(2, calls)
        assertTrue(presenter.ready().stale)
        assertEquals(SITES, presenter.ready().stations.size)
    }

    @Test
    fun `a failure with nothing to show is an error`() = runTest {
        failing = true
        val presenter = presenter()
        location.value = oslo
        runCurrent()
        val failed = presenter.state.value as NearbyState.Failed
        assertEquals("offline", failed.error.message)
    }

    private companion object {
        /** The 149 Oslo stations, after the pillars of one site are joined. */
        val SITES = Sites.merge(Fixtures.oslo).size
    }
}
