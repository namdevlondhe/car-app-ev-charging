package dev.namdev.charging.mobile

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.namdev.charging.core.Station
import dev.namdev.charging.core.StationFilter
import dev.namdev.charging.core.StationText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneScreen(
    state: PhoneState,
    onAllowLocation: () -> Unit,
    onRemove: (Station) -> Unit,
    onResetFilter: () -> Unit,
    onOpenCopyright: () -> Unit,
) {
    ChargingTheme {
        Scaffold(topBar = { TopAppBar(title = { Text("EV Chargers") }) }) { padding ->
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Intro() }
                item { LocationCard(state.locationAllowed, onAllowLocation) }
                item { FilterCard(state.filter, onResetFilter) }
                item { SectionTitle("Saved chargers") }
                if (state.saved.isEmpty()) {
                    item { Text("None yet. In the car, open a charger and choose Save.", style = MaterialTheme.typography.bodyMedium) }
                }
                items(state.saved, key = Station::id) { SavedRow(it, onRemove) }
                item {
                    TextButton(onClick = onOpenCopyright) { Text("Charger data © OpenStreetMap contributors (ODbL)") }
                }
            }
        }
    }
}

@Composable
private fun Intro() = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Find chargers on the car's screen", style = MaterialTheme.typography.titleMedium)
        Text(
            "Connect this phone to Android Auto: EV Chargers is in the car's app launcher. It lists the chargers " +
                "around the car on a map, nearest first, and tells which ones the battery still reaches.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun LocationCard(allowed: Boolean, onAllow: () -> Unit) = Card(Modifier.fillMaxWidth()) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Location", style = MaterialTheme.typography.titleMedium)
            Text(
                if (allowed) "Allowed while the app is in use" else "Needed to find chargers around the car",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (!allowed) FilledTonalButton(onClick = onAllow) { Text("Allow") }
    }
}

@Composable
private fun FilterCard(filter: StationFilter, onReset: () -> Unit) = Card(Modifier.fillMaxWidth()) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Filter", style = MaterialTheme.typography.titleMedium)
            Text(StationText.filter(filter), style = MaterialTheme.typography.bodyMedium)
        }
        if (!filter.isDefault) TextButton(onClick = onReset) { Text("Reset") }
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp).semantics { heading() })

@Composable
private fun SavedRow(station: Station, onRemove: (Station) -> Unit) = Card(Modifier.fillMaxWidth()) {
    Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(station.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                listOfNotNull(StationText.sockets(station), station.address).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        TextButton(onClick = { onRemove(station) }) { Text("Remove") }
    }
}

private val Green = Color(0xFF0F5132)
private val Mint = Color(0xFF7CE0A8)

@Composable
private fun ChargingTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Mint, secondaryContainer = Green)
    } else {
        lightColorScheme(primary = Green)
    },
    content = content,
)
