package dev.namdev.charging.mobile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.namdev.charging.core.ConnectorType
import dev.namdev.charging.core.GeoPoint
import dev.namdev.charging.core.Socket
import dev.namdev.charging.core.Station
import dev.namdev.charging.core.StationFilter
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h1600dp")
class PhoneScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val hub = Station(
        "node/1", GeoPoint(59.9139, 10.7522), name = "Harbour hub",
        sockets = listOf(Socket(ConnectorType.CCS, 4, 150.0)), address = "Kaigata 1",
    )

    @Test
    fun `asks for location until it is allowed`() {
        var allowed by mutableStateOf(false)
        var asked = 0
        compose.setContent {
            PhoneScreen(
                PhoneState(allowed, emptyList(), StationFilter()),
                onAllowLocation = { asked++ }, onRemove = {}, onResetFilter = {}, onOpenCopyright = {},
            )
        }
        compose.onNodeWithText("Allow").performClick()
        assertEquals(1, asked)
        allowed = true
        compose.onNodeWithText("Allowed while the app is in use").assertIsDisplayed()
        compose.onNodeWithText("Allow").assertDoesNotExist()
        compose.onNodeWithText("None yet. In the car, open a charger and choose Save.").assertIsDisplayed()
    }

    @Test
    fun `saved chargers can be removed, and the filter reset`() {
        var saved by mutableStateOf(listOf(hub))
        var filter by mutableStateOf(StationFilter(setOf(ConnectorType.CCS), rapidOnly = true))
        compose.setContent {
            PhoneScreen(
                PhoneState(true, saved, filter), onAllowLocation = {}, onRemove = { s -> saved = saved - s },
                onResetFilter = { filter = StationFilter() }, onOpenCopyright = {},
            )
        }
        compose.onNodeWithText("Rapid only · CCS").assertIsDisplayed()
        compose.onNodeWithText("Reset").performClick()
        compose.onNodeWithText("All chargers").assertIsDisplayed()

        compose.onNodeWithText("CCS 150 kW · Kaigata 1").assertIsDisplayed()
        compose.onNodeWithText("Remove").performClick()
        compose.onNodeWithText("Harbour hub").assertDoesNotExist()
    }

    @Test
    fun `credits OpenStreetMap`() {
        var opened = false
        compose.setContent {
            PhoneScreen(
                PhoneState(true, emptyList(), StationFilter()),
                onAllowLocation = {}, onRemove = {}, onResetFilter = {}, onOpenCopyright = { opened = true },
            )
        }
        compose.onNodeWithText("Charger data © OpenStreetMap contributors (ODbL)").performClick()
        assertEquals(true, opened)
    }
}
