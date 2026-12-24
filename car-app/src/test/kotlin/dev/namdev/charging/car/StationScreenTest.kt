package dev.namdev.charging.car

import androidx.car.app.CarContext
import androidx.car.app.model.PaneTemplate
import androidx.car.app.testing.ScreenController
import androidx.lifecycle.Lifecycle
import dev.namdev.charging.car.screens.StationScreen
import dev.namdev.charging.core.Energy
import dev.namdev.charging.core.StationText
import dev.namdev.charging.core.Units
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StationScreenTest {
    private val context = carContext()
    private val site = Oslo.site("Recharge Maridalsveien")

    private fun open(): StationScreen = StationScreen(
        context, site, origin = ChargingGraph.DemoPosition, energy = Energy(rangeMetres = 50_000.0), units = Units.METRIC,
        now = { LocalDateTime.of(2026, 12, 21, 9, 0) },
    ).also { ScreenController(it).moveToState(Lifecycle.State.STARTED) }

    private val StationScreen.pane get() = (onGetTemplate() as PaneTemplate).pane

    @Test
    fun `connectors, hours, distance and operator, with the OpenStreetMap credit`() {
        val template = open().onGetTemplate() as PaneTemplate
        val rows = template.pane.rows
        assertEquals("Recharge Maridalsveien", template.header!!.title.text)
        assertEquals(StationText.socketLines(site).first(), rows[0].title.text)
        assertEquals(StationText.hours(site, LocalDateTime.of(2026, 12, 21, 9, 0)), rows[1].title.text)
        assertTrue(rows[2].title.text.endsWith("as the crow flies"))
        assertEquals("Within range", rows[2].lines.single())
        assertTrue(rows.last().lines.single().endsWith(StationText.ATTRIBUTION))
    }

    @Test
    fun `navigate hands the place to the car's navigation app`() {
        open().pane.actions.first { it.title.text == "Navigate" }.click()
        val intent = context.startCarAppIntents.single()
        assertEquals(CarContext.ACTION_NAVIGATE, intent.action)
        val uri = intent.data.toString()
        assertTrue(uri, uri.startsWith("geo:0,0?q=%.6f,".format(java.util.Locale.ROOT, site.position.latitude)))
        assertTrue(uri, uri.endsWith("(Recharge%20Maridalsveien)"))
    }

    @Test
    fun `save toggles the station in the saved list`() {
        val screen = open()
        val favourites = ChargingGraph.get(context).favourites
        screen.pane.actions.first { it.title.text == "Save" }.click()
        assertTrue(favourites.contains(site.id))
        assertEquals("Saved", screen.pane.actions.last().title.text)
        screen.pane.actions.last().click()
        assertFalse(favourites.contains(site.id))
    }
}
