package dev.namdev.charging.core

import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class StationRepositoryTest {
    private var clock = 0L
    private var calls = 0
    private var failing = false
    private val source = StationSource { center, _ ->
        calls++
        if (failing) throw IOException("offline")
        listOf(Station("node/$calls", center))
    }
    private val repository = StationRepository(source, now = { clock })
    private val oslo = Fixtures.osloCentre

    @Test
    fun `small moves and repeated asks use the cache`() = runTest {
        val first = repository.around(oslo, 5_000)
        val moved = repository.around(GeoPoint(oslo.latitude + 0.005, oslo.longitude), 5_000) // ~560 m
        assertSame(first, moved)
        assertEquals(1, calls)
    }

    @Test
    fun `moving away, a wider radius, old data and refresh ask again`() = runTest {
        repository.around(oslo, 5_000)
        repository.around(GeoPoint(oslo.latitude + 0.05, oslo.longitude), 5_000) // ~5.6 km
        assertEquals(2, calls)
        repository.around(GeoPoint(oslo.latitude + 0.05, oslo.longitude), 10_000)
        assertEquals(3, calls)
        clock += StationRepository.DEFAULT_MAX_AGE_MS
        repository.around(GeoPoint(oslo.latitude + 0.05, oslo.longitude), 10_000)
        assertEquals(4, calls)
        repository.around(GeoPoint(oslo.latitude + 0.05, oslo.longitude), 10_000, refresh = true)
        assertEquals(5, calls)
    }

    @Test
    fun `a failure returns the last result marked stale`() = runTest {
        val first = repository.around(oslo, 5_000)
        failing = true
        val stale = repository.around(oslo, 5_000, refresh = true)
        assertEquals(first.stations, stale.stations)
        assertTrue(stale.stale)
        assertTrue(stale.error is IOException)
        assertFalse(first.stale)
    }

    @Test
    fun `a failure with nothing cached is thrown`() = runTest {
        failing = true
        try {
            repository.around(oslo, 5_000)
            fail("expected the source's error")
        } catch (e: IOException) {
            assertEquals("offline", e.message)
        }
    }
}
