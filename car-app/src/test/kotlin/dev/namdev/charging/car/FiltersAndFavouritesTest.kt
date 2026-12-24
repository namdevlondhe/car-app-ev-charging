package dev.namdev.charging.car

import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.testing.ScreenController
import androidx.lifecycle.Lifecycle
import dev.namdev.charging.car.screens.FavouritesScreen
import dev.namdev.charging.car.screens.FiltersScreen
import dev.namdev.charging.car.screens.StationScreen
import dev.namdev.charging.core.ConnectorType
import dev.namdev.charging.core.Energy
import dev.namdev.charging.core.StationFilter
import dev.namdev.charging.core.Units
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FiltersAndFavouritesTest {
    private val context = carContext()

    private fun ListTemplate.rows() = singleList!!.items.map { it as Row }

    @Test
    fun `six toggles that change and keep the filter`() {
        val screen = FiltersScreen(context).also { ScreenController(it).moveToState(Lifecycle.State.STARTED) }
        val rows = (screen.onGetTemplate() as ListTemplate).rows()
        assertEquals(listOf("Rapid charging only", "Open now", "CCS", "CHAdeMO", "Type 2", "Tesla"), rows.map { it.title.text })

        rows[0].toggle(true)
        (screen.onGetTemplate() as ListTemplate).rows()[2].toggle(true)
        assertEquals(StationFilter(connectors = setOf(ConnectorType.CCS), rapidOnly = true), ChargingGraph.get(context).filter.value)

        ChargingGraph.resetForTests() // as after a restart: read back from the preferences
        val reloaded = ChargingGraph.get(context).filter.value
        assertEquals(setOf(ConnectorType.CCS), reloaded.connectors)
        assertTrue(reloaded.rapidOnly)
        val template = screen.onGetTemplate() as ListTemplate
        assertTrue(template.rows()[2].toggle!!.isChecked)
        template.header!!.endHeaderActions.single { it.title.text == "Reset" }.click()
        ChargingGraph.resetForTests()
        assertTrue(ChargingGraph.get(context).filter.value.isDefault)
    }

    @Test
    fun `saved stations, newest first, open from the list`() {
        val screen = FavouritesScreen(context, ChargingGraph.DemoPosition, Energy(), Units.METRIC)
        ScreenController(screen).moveToState(Lifecycle.State.STARTED)
        val empty = (screen.onGetTemplate() as ListTemplate).singleList!!
        assertTrue(empty.items.isEmpty())
        assertEquals("No saved chargers yet. Open one and choose Save.", empty.noItemsMessage.text)

        val favourites = ChargingGraph.get(context).favourites
        favourites.toggle(Oslo.site("Recharge Frogner"))
        favourites.toggle(Oslo.site("Recharge Maridalsveien"))
        val rows = (screen.onGetTemplate() as ListTemplate).rows()
        assertEquals(listOf("Recharge Maridalsveien", "Recharge Frogner"), rows.map { it.title.text })
        rows.first().click()
        assertTrue(context.screens.screensPushed.last() is StationScreen)
    }

    @Test
    fun `hosts before car API 7 still get the title and header actions`() {
        val old = carContext(apiLevel = 6)
        ChargingGraph.get(old).setFilter(StationFilter(rapidOnly = true))
        val template = FiltersScreen(old).onGetTemplate() as ListTemplate
        @Suppress("DEPRECATION")
        assertEquals("Filter", template.title.text)
        @Suppress("DEPRECATION")
        assertEquals("Reset", template.actionStrip!!.actions.single().title.text)
    }
}
