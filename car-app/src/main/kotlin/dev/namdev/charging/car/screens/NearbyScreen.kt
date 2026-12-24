package dev.namdev.charging.car.screens

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarLocation
import androidx.car.app.model.ItemList
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Metadata
import androidx.car.app.model.Place
import androidx.car.app.model.PlaceListMapTemplate
import androidx.car.app.model.PlaceMarker
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.versioning.CarAppApiLevels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.namdev.charging.car.ChargingGraph
import dev.namdev.charging.car.Mode
import dev.namdev.charging.car.R
import dev.namdev.charging.car.platform.CarEnergy
import dev.namdev.charging.car.platform.energyUpdates
import dev.namdev.charging.car.platform.locationEnabled
import dev.namdev.charging.car.platform.locationUpdates
import dev.namdev.charging.core.Energy
import dev.namdev.charging.core.GeoPoint
import dev.namdev.charging.core.NearbyPresenter
import dev.namdev.charging.core.NearbyState
import dev.namdev.charging.core.NearbyStation
import dev.namdev.charging.core.Reach
import dev.namdev.charging.core.StationRepository
import dev.namdev.charging.core.StationText
import dev.namdev.charging.data.OverpassException
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * The chargers around the car on the host's map, nearest first, each marked with its top power and coloured by
 * whether the remaining range reaches it. The list follows the car: distances update as it moves, and a new area
 * is fetched once it has moved a quarter of the search radius.
 */
class NearbyScreen(
    carContext: CarContext,
    private val mode: Mode,
    locations: Flow<GeoPoint> = if (mode == Mode.LIVE) carContext.locationUpdates() else flowOf(ChargingGraph.DemoPosition),
    energy: Flow<CarEnergy> = carContext.energyUpdates(),
    private val locationOn: Flow<Boolean> = if (mode == Mode.LIVE) carContext.locationEnabled() else flowOf(true),
    private val now: () -> LocalDateTime = LocalDateTime::now,
    repository: StationRepository = ChargingGraph.get(carContext).repository(mode),
) : Screen(carContext) {
    private val graph = ChargingGraph.get(carContext)
    private val units = MutableStateFlow(localUnits())

    private val presenter = NearbyPresenter(
        scope = lifecycleScope,
        repository = repository,
        locations = locations,
        energy = energy.onEach { car -> car.units?.let { units.value = it } }.map { it.energy },
        filter = graph.filter,
        clock = now,
    )

    private var staleShown = false
    private var locationIsOn = true
    private val lastReady get() = presenter.state.value as? NearbyState.Ready
    private val lastOrigin get() = lastReady?.origin
    private val lastEnergy get() = lastReady?.energy ?: Energy()

    init {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    locationOn.collect {
                        locationIsOn = it
                        invalidate()
                    }
                }
                presenter.state.collect { state ->
                    if (state is NearbyState.Ready && state.stale && !staleShown) {
                        staleShown = true
                        CarToast.makeText(carContext, "Offline: showing the last chargers found", CarToast.LENGTH_LONG).show()
                    }
                    invalidate()
                }
            }
        }
    }

    override fun onGetTemplate(): Template = when (val state = presenter.state.value) {
        NearbyState.Locating -> if (locationIsOn) map(loading = true) else locationOff()
        NearbyState.Loading -> map(loading = true)
        is NearbyState.Ready -> map(loading = false, state = state)
        is NearbyState.Failed -> failed(state.error)
    }

    private fun map(loading: Boolean, state: NearbyState.Ready? = null): Template {
        val builder = PlaceListMapTemplate.Builder()
            .setTitle(if (mode == Mode.DEMO) "Chargers · demo area" else "Chargers nearby")
            .setHeaderAction(Action.APP_ICON)
            .setActionStrip(actions())
        if (loading || state == null) return builder.setLoading(true).build()

        val limit = carContext.contentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_PLACE_LIST)
        val items = ItemList.Builder()
        state.stations.take(limit).forEach { items.addItem(row(it, state.energy)) }
        items.setNoItemsMessage(
            if (state.inArea == 0) {
                "No chargers mapped within ${StationText.distance(state.radiusMetres.toDouble(), units.value)}"
            } else {
                "None of the ${state.inArea} chargers here match the filter"
            },
        )
        builder.setItemList(items.build())
        if (mode == Mode.DEMO) {
            // The demo has no GPS fix: anchor the map at the demo position instead of the current location.
            builder.setAnchor(Place.Builder(CarLocation.create(state.origin.latitude, state.origin.longitude)).build())
        } else {
            builder.setCurrentLocationEnabled(true)
        }
        if (carContext.carAppApiLevel >= CarAppApiLevels.LEVEL_5) builder.setOnContentRefreshListener { presenter.refresh() }
        return builder.build()
    }

    private fun row(nearby: NearbyStation, energy: Energy): Row {
        val station = nearby.station
        val details = listOfNotNull(
            StationText.reach(nearby.reach),
            when (nearby.openNow) {
                false -> "Closed now"
                else -> null
            },
            station.subtitle,
        ).joinToString(" · ").ifEmpty { StationText.hours(station, now()) }
        val marker = PlaceMarker.Builder().setLabel(StationText.markerLabel(station)).setColor(color(nearby.reach, energy)).build()
        return Row.Builder()
            .setTitle(station.title)
            .addText(distanceText(nearby.distanceMetres, units.value, StationText.sockets(station)))
            .addText(details)
            .setMetadata(
                Metadata.Builder()
                    .setPlace(
                        Place.Builder(CarLocation.create(station.position.latitude, station.position.longitude))
                            .setMarker(marker)
                            .build(),
                    )
                    .build(),
            )
            .setOnClickListener {
                screenManager.push(StationScreen(carContext, station, lastOrigin, energy, units.value, now))
            }
            .build()
    }

    private fun color(reach: Reach, energy: Energy): CarColor = when {
        reach == Reach.EASY -> CarColor.GREEN
        reach == Reach.TIGHT -> CarColor.YELLOW
        reach == Reach.OUT_OF_RANGE -> CarColor.RED
        energy.low -> CarColor.YELLOW
        else -> CarColor.BLUE
    }

    private fun actions(): ActionStrip {
        val filtered = !graph.filter.value.isDefault
        return ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle(if (filtered) "Filter on" else "Filter")
                    .setIcon(carContext.icon(R.drawable.ic_filter))
                    .setOnClickListener { screenManager.push(FiltersScreen(carContext)) }
                    .build(),
            )
            .addAction(
                Action.Builder()
                    .setIcon(carContext.icon(R.drawable.ic_star))
                    .setOnClickListener { screenManager.push(FavouritesScreen(carContext, lastOrigin, lastEnergy, units.value, now)) }
                    .build(),
            )
            .build()
    }

    /** Only while there is no fix yet: once the list is up, it stays with the last known position. */
    private fun locationOff(): Template = MessageTemplate.Builder(
        "Location is turned off. Turn it on in the car's settings to find chargers around you.",
    )
        .header(carContext, HeaderSpec("Chargers nearby", start = Action.APP_ICON))
        .addAction(demoAction())
        .build()

    private fun demoAction(): Action = Action.Builder()
        .setTitle("Demo area")
        .setOnClickListener { screenManager.push(NearbyScreen(carContext, Mode.DEMO)) }
        .build()

    private fun failed(error: Throwable): Template {
        val message = when (error) {
            is OverpassException.Busy -> "The OpenStreetMap server is busy. Try again in a minute."
            is OverpassException -> "OpenStreetMap sent an answer this app could not read."
            else -> "Could not reach OpenStreetMap. Check the connection."
        }
        return MessageTemplate.Builder(message)
            .header(carContext, HeaderSpec("Chargers nearby", start = Action.APP_ICON))
            .addAction(Action.Builder().setTitle("Try again").setOnClickListener { presenter.refresh() }.build())
            .addAction(demoAction())
            .build()
    }
}
