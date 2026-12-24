package dev.namdev.charging.car

import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.CarColor
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.PlaceListMapTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.testing.ScreenController
import androidx.lifecycle.Lifecycle
import dev.namdev.charging.car.platform.CarEnergy
import dev.namdev.charging.car.screens.NearbyScreen
import dev.namdev.charging.car.screens.StationScreen
import dev.namdev.charging.core.Energy
import dev.namdev.charging.core.Geo
import dev.namdev.charging.core.StationFilter
import dev.namdev.charging.core.StationRepository
import dev.namdev.charging.core.StationText
import dev.namdev.charging.core.Units
import dev.namdev.charging.data.OverpassException
import java.io.IOException
import java.time.LocalDateTime
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NearbyScreenTest {
    private val context = carContext()
    private val monday9 = LocalDateTime.of(2026, 12, 21, 9, 0)

    private fun demo(energy: Energy = Energy(rangeMetres = 200_000.0, batteryPercent = 80.0)): NearbyScreen {
        val screen = NearbyScreen(context, Mode.DEMO, energy = flowOf(CarEnergy(energy, Units.METRIC)), now = { monday9 })
        ScreenController(screen).moveToState(Lifecycle.State.STARTED)
        return screen
    }

    private fun NearbyScreen.list(): PlaceListMapTemplate {
        var template: Template? = null
        idleUntil { onGetTemplate().also { template = it }.let { it is PlaceListMapTemplate && !it.isLoading } }
        return template as PlaceListMapTemplate
    }

    private val PlaceListMapTemplate.rows get() = itemList!!.items.map { it as Row }

    @Test
    fun `the demo area lists the nearest sites first, as many as the host allows`() {
        val list = demo().list()
        val limit = context.getCarService(ConstraintManager::class.java).getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_PLACE_LIST)
        val nearest = Oslo.sites.sortedBy { Geo.distanceMetres(ChargingGraph.DemoPosition, it.position) }.take(limit)

        assertEquals("Chargers · demo area", list.title.text)
        assertEquals(nearest.map { it.title }, list.rows.map { it.title.text })
        val first = list.rows.first()
        assertTrue(first.lines[0].endsWith(StationText.sockets(nearest.first())))
        assertEquals(StationText.markerLabel(nearest.first()), first.metadata!!.place!!.marker!!.label.text)
        assertEquals(CarColor.GREEN, first.metadata!!.place!!.marker!!.color)
        assertTrue(first.lines[1].startsWith("Within range"))
    }

    @Test
    fun `markers turn yellow or red as the range runs out`() {
        val list = demo(Energy(rangeMetres = 1_500.0, batteryPercent = 3.0, low = true)).list()
        val colors = list.rows.map { it.metadata!!.place!!.marker!!.color }
        assertTrue(colors.all { it == CarColor.YELLOW || it == CarColor.RED })
        assertTrue(list.rows.first().lines[1].startsWith("Little range left on arrival"))
    }

    @Test
    fun `the saved filter applies, and the action strip says so`() {
        ChargingGraph.get(context).setFilter(StationFilter(rapidOnly = true))
        val list = demo().list()
        assertTrue(list.rows.isNotEmpty())
        assertTrue(list.rows.all { row -> Oslo.sites.first { it.title == row.title.text }.hasRapid() })
        assertEquals("Filter on", list.actionStrip!!.actions.first().title.text)
    }

    @Test
    fun `a row opens the station`() {
        demo().list().rows.first().click()
        assertTrue(context.screens.screensPushed.last() is StationScreen)
    }

    @Test
    fun `with location off, it says so and offers the demo area`() {
        val screen = NearbyScreen(context, Mode.LIVE, locations = emptyFlow(), energy = emptyFlow(), locationOn = flowOf(false))
        ScreenController(screen).moveToState(Lifecycle.State.STARTED)
        idleUntil { screen.onGetTemplate() is MessageTemplate }

        val message = screen.onGetTemplate() as MessageTemplate
        assertTrue(message.message.text.startsWith("Location is turned off"))
        message.actions.single().click()
        assertTrue((context.screens.screensPushed.last() as NearbyScreen) !== screen)
    }

    @Test
    fun `a failed fetch explains itself and can be retried`() {
        var answers = listOf<Result<List<dev.namdev.charging.core.Station>>>(
            Result.failure(OverpassException.Busy(retryAfterSeconds = 30)),
            Result.failure(IOException("no network")),
            Result.success(Oslo.sites),
        )
        val repository = StationRepository(
            source = { _, _ -> answers.first().also { answers = answers.drop(1) }.getOrThrow() },
            now = { 0L },
        )
        val screen = NearbyScreen(
            context, Mode.LIVE, locations = flowOf(ChargingGraph.DemoPosition), energy = emptyFlow(),
            locationOn = flowOf(true), now = { monday9 }, repository = repository,
        )
        ScreenController(screen).moveToState(Lifecycle.State.STARTED)

        idleUntil { screen.onGetTemplate() is MessageTemplate }
        val busy = screen.onGetTemplate() as MessageTemplate
        assertEquals("The OpenStreetMap server is busy. Try again in a minute.", busy.message.text)
        busy.actions.first { it.title.text == "Try again" }.click()

        idleUntil { (screen.onGetTemplate() as? MessageTemplate)?.message.text.startsWith("Could not reach") }
        (screen.onGetTemplate() as MessageTemplate).actions.first().click()

        assertEquals("Chargers nearby", screen.list().title.text)
    }
}
