package dev.namdev.charging.car.screens

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.model.Toggle
import dev.namdev.charging.car.ChargingGraph
import dev.namdev.charging.core.ConnectorType
import dev.namdev.charging.core.StationFilter

/**
 * Six toggles, the most a list shows while driving: rapid only, open now, and the four connector families that
 * public chargers in Europe and North America use. Changes apply at once and persist.
 */
class FiltersScreen(carContext: CarContext) : Screen(carContext) {
    private val graph = ChargingGraph.get(carContext)

    override fun onGetTemplate(): Template {
        val filter = graph.filter.value
        val items = ItemList.Builder()
            .addItem(
                toggle("Rapid charging only", "${StationFilterText.RAPID} and up", filter.rapidOnly) { update { copy(rapidOnly = it) } },
            )
            .addItem(
                toggle("Open now", "Stations without mapped hours stay listed", filter.openNow) { update { copy(openNow = it) } },
            )
        SHOWN.forEach { type ->
            items.addItem(
                toggle(type.label, StationFilterText.describe(type), type in filter.connectors) { on ->
                    update { copy(connectors = if (on) connectors + type else connectors - type) }
                },
            )
        }
        val reset = Action.Builder().setTitle("Reset").setOnClickListener { update { StationFilter() } }.build()
        return ListTemplate.Builder()
            .setSingleList(items.build())
            .header(carContext, HeaderSpec("Filter", actions = if (filter.isDefault) emptyList() else listOf(reset)))
            .build()
    }

    private fun toggle(title: String, text: String, checked: Boolean, onChange: (Boolean) -> Unit): Row = Row.Builder()
        .setTitle(title)
        .addText(text)
        .setToggle(Toggle.Builder(onChange).setChecked(checked).build())
        .build()

    private fun update(change: StationFilter.() -> StationFilter) {
        graph.setFilter(graph.filter.value.change())
        invalidate()
    }

    private companion object {
        val SHOWN = listOf(ConnectorType.CCS, ConnectorType.CHADEMO, ConnectorType.TYPE2, ConnectorType.TESLA)
    }
}

internal object StationFilterText {
    const val RAPID = "50 kW"

    /** With no plug picked, every station is shown; picking plugs shows stations that have any of them. */
    fun describe(type: ConnectorType): String = when (type) {
        ConnectorType.CCS -> "DC rapid, used by most new cars"
        ConnectorType.CHADEMO -> "DC rapid, on some older cars"
        ConnectorType.TYPE2 -> "AC, the European standard plug"
        ConnectorType.TESLA -> "Tesla's own plug (NACS)"
        ConnectorType.TYPE1 -> "AC, older North American plug"
        ConnectorType.DOMESTIC -> "Household socket"
    }
}
