package dev.namdev.charging.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavouritesTest {
    private val station = Fixtures.oslo.first()

    @Test
    fun `toggle saves and removes, and every change is persisted`() {
        var stored: String? = null
        val favourites = Favourites(persist = { stored = it })
        assertTrue(favourites.toggle(station))
        assertTrue(favourites.contains(station.id))
        assertEquals(listOf(station), Favourites(stored).stations.value) // survives a restart, sockets and all

        assertFalse(favourites.toggle(station))
        assertEquals(emptyList<Station>(), Favourites(stored).stations.value)
    }

    @Test
    fun `newest first`() {
        val favourites = Favourites()
        favourites.toggle(Fixtures.oslo[0])
        favourites.toggle(Fixtures.oslo[1])
        assertEquals(listOf(Fixtures.oslo[1], Fixtures.oslo[0]), favourites.stations.value)
    }

    @Test
    fun `unreadable stored data starts empty instead of crashing`() {
        assertEquals(emptyList<Station>(), Favourites("{not json").stations.value)
    }
}
