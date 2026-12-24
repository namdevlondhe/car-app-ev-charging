package dev.namdev.charging.car.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.HostException
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.versioning.CarAppApiLevels
import dev.namdev.charging.car.ChargingGraph
import dev.namdev.charging.car.R
import dev.namdev.charging.core.Energy
import dev.namdev.charging.core.GeoPoint
import dev.namdev.charging.core.Geo
import dev.namdev.charging.core.NearbyRanking
import dev.namdev.charging.core.OpeningHours
import dev.namdev.charging.core.Station
import dev.namdev.charging.core.StationText
import dev.namdev.charging.core.Units
import java.time.LocalDateTime
import java.util.Locale

/** One station: its connectors, hours, distance and range, who runs it, and actions to navigate or save it. */
class StationScreen(
    carContext: CarContext,
    private val station: Station,
    private val origin: GeoPoint?,
    private val energy: Energy,
    private val units: Units,
    private val now: () -> LocalDateTime = LocalDateTime::now,
) : Screen(carContext) {
    private val favourites = ChargingGraph.get(carContext).favourites

    override fun onGetTemplate(): Template {
        val rows = listOfNotNull(connectors(), hours(), distance(), operator())
        val pane = Pane.Builder()
        rows.take(carContext.contentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_PANE)).forEach(pane::addRow)
        pane.addAction(navigate())
        pane.addAction(save())
        return PaneTemplate.Builder(pane.build()).header(carContext, HeaderSpec(station.title)).build()
    }

    private fun connectors(): Row {
        val lines = StationText.socketLines(station)
        val more = (lines.drop(1) + listOfNotNull(station.capacity?.let { "$it cars at once" })).joinToString(" · ")
        return Row.Builder()
            .setTitle(lines.firstOrNull() ?: "Connectors not mapped")
            .apply { if (more.isNotEmpty()) addText(more) }
            .setImage(carContext.icon(R.drawable.ic_bolt))
            .build()
    }

    private fun hours(): Row {
        val parsed = OpeningHours.parse(station.openingHours)
        return Row.Builder()
            .setTitle(StationText.hours(station, now()))
            .apply { if (parsed is OpeningHours.Weekly) addText(station.openingHours.orEmpty()) }
            .build()
    }

    private fun distance(): Row? {
        val from = origin ?: return null
        val metres = Geo.distanceMetres(from, station.position)
        val reach = NearbyRanking.reach(metres, energy.rangeMetres)
        return Row.Builder()
            .setTitle(distanceText(metres, units, "${Geo.compassPoint(Geo.bearingDegrees(from, station.position))} as the crow flies"))
            .apply { (StationText.reach(reach) ?: station.address)?.let(::addText) }
            .build()
    }

    private fun operator(): Row = Row.Builder()
        .setTitle(listOfNotNull(station.operator, station.network, station.brand).distinct().firstOrNull() ?: "Operator not mapped")
        .addText(listOfNotNull(StationText.terms(station), StationText.ATTRIBUTION).joinToString(" · "))
        .build()

    private fun navigate(): Action = Action.Builder()
        .setTitle("Navigate")
        .setIcon(carContext.icon(R.drawable.ic_navigate))
        .apply { if (carContext.carAppApiLevel >= CarAppApiLevels.LEVEL_4) setFlags(Action.FLAG_PRIMARY) }
        .setBackgroundColor(CarColor.PRIMARY)
        .setOnClickListener {
            val label = Uri.encode(station.title)
            val geo = String.format(Locale.ROOT, "geo:0,0?q=%.6f,%.6f(%s)", station.position.latitude, station.position.longitude, label)
            try {
                carContext.startCarApp(Intent(CarContext.ACTION_NAVIGATE, Uri.parse(geo)))
            } catch (e: HostException) {
                noNavigation(e)
            } catch (e: ActivityNotFoundException) {
                noNavigation(e)
            }
        }
        .build()

    private fun noNavigation(e: Exception) {
        Log.w("StationScreen", "No navigation app took the place", e)
        CarToast.makeText(carContext, "No navigation app is available", CarToast.LENGTH_LONG).show()
    }

    private fun save(): Action {
        val saved = favourites.contains(station.id)
        return Action.Builder()
            .setTitle(if (saved) "Saved" else "Save")
            .setIcon(carContext.icon(if (saved) R.drawable.ic_star else R.drawable.ic_star_outline))
            .setOnClickListener {
                favourites.toggle(station)
                invalidate()
            }
            .build()
    }
}
