# car-app-ev-charging: an EV charger finder for Android Auto and Android Automotive

![CI](https://github.com/namdevlondhe/car-app-ev-charging/actions/workflows/ci.yml/badge.svg)
![Car App Library](https://img.shields.io/badge/Car%20App%20Library-1.7-3DDC84?logo=android&logoColor=white)
![Android Auto](https://img.shields.io/badge/Android%20Auto-projected-4285F4?logo=androidauto&logoColor=white)
![AAOS](https://img.shields.io/badge/Android%20Automotive-templates%20host-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![License](https://img.shields.io/badge/license-MIT-blue)

A **charging app for the car's screen**, built with the [Car App Library](https://developer.android.com/training/cars/apps)
in the *charging* category. One set of car screens runs on both platforms: projected from the phone with
**Android Auto**, and natively on **Android Automotive OS** through the car's templates host. It lists the chargers
around the car on the host's map, nearest first, with their connectors and power, and tells from the car's own
battery range which ones it can still reach. Charger data is live from **OpenStreetMap** (Overpass API), so it
works anywhere, with no API key.

![Demo: the app on the Android Automotive emulator (Play Store image), live OpenStreetMap data around central Oslo](docs/demo.gif)

*Recorded on the Android Automotive emulator (Play Store system image, which has the templates host) with its
location in central Oslo. Shown: the chargers nearby with their power on the markers, the filter (rapid charging
only), a charging site, saving it, and the saved list. Markers are green because the car's range (read from the
vehicle HAL) reaches them all. `scripts/record_demo.sh` records it.*

- **Templates, not a custom UI.** `PlaceListMapTemplate` with distance spans and markers labelled with each site's
  top output, a `PaneTemplate` for a site, `ListTemplate` toggles for the filter. The host draws them, applies the
  driving restrictions (the list length comes from `ConstraintManager`), and keeps them consistent with the car.
- **The car's own data.** Battery level, range and the driver's distance unit come from the Car App Library's
  `CarHardwareManager` (`EnergyLevel`): the vehicle HAL on Android Automotive, the car's data through Android Auto.
  Markers turn yellow when the car would arrive with little range left and red when a site is beyond it. Changing
  the unit in the car's settings switches the list between km and miles at once.
- **Every host level.** Car API 1 to 8: `setHeader` on hosts at API 7 and up, the older title setters below it;
  pull to refresh from API 5; the primary action flag from API 4; energy from API 3.
- **OpenStreetMap done carefully.** Pillars that OSM maps one by one are joined into a site ("Recharge
  Maridalsveien" is six nodes within 16 m). Socket keys and their `:output` values (kW, W, MW, lists) become
  connector families. `opening_hours` is parsed for the common forms, so "Open until 18:00" or "Closed now" is
  shown, and stations that are private, bike-only or without access are left out. Queries are few: results are
  cached for 10 minutes and fetched again only once the car has moved a quarter of the search radius.
- **Pure Kotlin core, tested on the JVM.** Parsing, ranking, range, opening hours, the cache and the presenter
  are in `:charging-core`, with no Android dependency, tested against a real Overpass response.

## Screens

| Chargers nearby | A site |
| --- | --- |
| ![The list with the map: rapid chargers in central Oslo](docs/nearby.png) | Connectors and power, opening hours, distance and range, operator, fee and access, the OpenStreetMap credit, and the actions Navigate (hands the place to the car's navigation app) and Save. |

Without location (or with location switched off in the car), the app offers a **demo area**: a recorded
OpenStreetMap snapshot of central Oslo (December 2026), which also works without a network.

## How it fits together

```mermaid
flowchart LR
    subgraph car["Car's screen"]
        host["Android Auto<br/>or the AAOS templates host"]
    end
    subgraph carapp[":car-app (Car App Library)"]
        service["ChargingCarAppService<br/>HostValidator"] --> session["ChargingSession"]
        session --> screens["NearbyScreen · StationScreen<br/>FiltersScreen · FavouritesScreen<br/>PermissionScreen"]
        platform["Locations (LocationManager)<br/>CarEnergy (CarHardwareManager)"]
        graph["ChargingGraph<br/>filter + saved (SharedPreferences)"]
    end
    subgraph core[":charging-core (pure Kotlin)"]
        presenter["NearbyPresenter"] --> repo["StationRepository<br/>cache · Sites.merge"]
        presenter --> ranking["NearbyRanking<br/>distance · reach · filter"]
        repo --> osm["OsmStations<br/>Power · OpeningHours"]
    end
    data[":charging-data<br/>OverpassSource (OkHttp)"] --> overpass[("Overpass API<br/>OpenStreetMap")]
    host <-->|templates| service
    screens --> presenter
    platform --> presenter
    graph --> presenter
    repo --> data
    repo -.->|demo area| snapshot[("data/overpass-oslo.json")]
    mobile[":app-mobile<br/>phone + Android Auto"] --> carapp
    automotive[":app-automotive<br/>CarAppActivity"] --> carapp
```

| Module | What it holds |
| --- | --- |
| `charging-core` | Pure Kotlin, `explicitApi`. `Station` and connector families, `OsmStations` (Overpass JSON → stations), `Power`, `OpeningHours`, `Sites` (joins the pillars of one site), `Geo`, `StationFilter`, `NearbyRanking` (distance, bearing, reach), `StationRepository` (cache, stale fallback), `Favourites`, `NearbyPresenter`, `StationText` (every word shown). |
| `charging-data` | `OverpassSource`: OkHttp POST to the Overpass API, cancellable, with busy (429/504, timed-out query), HTTP and malformed answers told apart. |
| `car-app` | The car screens, `ChargingCarAppService` and session, location and energy adapters, the `HeaderSpec` compat helper, the host allowlist, the Oslo snapshot as an asset. |
| `app-mobile` | The phone app (Android Auto): `automotive_app_desc`, `CAR_FUEL`, and a Compose screen for location, saved chargers and the filter. |
| `app-automotive` | The Android Automotive app: `CarAppActivity`, `templates_host` and `automotive` features required, `CAR_ENERGY`, `CAR_INFO`, `READ_CAR_DISPLAY_UNITS`. |

Both apps share the application ID `dev.namdev.charging`, as Play expects for one app on two form factors.

### Permissions

| | Android Automotive | Android Auto |
| --- | --- | --- |
| Location | `ACCESS_FINE_LOCATION` (the car's position) | `ACCESS_FINE_LOCATION` (the phone's position) |
| Battery and range | `android.car.permission.CAR_ENERGY` (runtime), plus `CAR_INFO` and `READ_CAR_DISPLAY_UNITS` (install time: without `CAR_INFO` the energy listener throws) | `com.google.android.gms.permission.CAR_FUEL` |
| Map templates | `androidx.car.app.MAP_TEMPLATES` (the host refuses `PlaceListMapTemplate` without it) | same |

The car asks with `CarContext.requestPermissions`. With Android Auto the dialog opens on the phone, so the button
works only while parked (`ParkedOnlyOnClickListener`).

## Run it

```bash
./gradlew detekt unitTests                       # static analysis and all 66 tests
./gradlew :app-automotive:assembleDebug :app-mobile:assembleDebug
```

**Android Automotive.** The stock AAOS emulator images have no templates host, so Car App Library apps do not
show there. Use a Play Store image:

```bash
sdkmanager "system-images;android-35-ext15;android-automotive-playstore;x86_64"
avdmanager create avd -n AAOS_Play -k "system-images;android-35-ext15;android-automotive-playstore;x86_64" -d automotive_1024p_landscape
emulator -avd AAOS_Play &
adb install app-automotive/build/outputs/apk/debug/app-automotive-debug.apk
adb emu geo fix 10.7522 59.9139      # put the car in central Oslo
```

Location is off on a fresh image (the app says so): switch it on in Settings, or with
`adb shell cmd location set-location-enabled true --user 10`. Then open **EV Chargers** from the launcher.

**Android Auto.** Install `app-mobile` on a phone with Android Auto, turn on Android Auto's developer mode (tap the
version ten times), allow unknown sources, and start the head unit server from its menu. Then run the
[Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu):
`adb forward tcp:5277 tcp:5277 && $ANDROID_HOME/extras/google/auto/desktop-head-unit`.

Debug builds accept any host. Release builds only accept Android Auto and the templates host, checked against
the signing certificates Google publishes (`car-app/src/main/res/values/hosts_allowlist.xml`).

## Tests

66 tests: 43 JVM tests in `charging-core`, 4 in `charging-data`, 16 Robolectric tests of the car screens and
3 of the phone screen.

| Test | Covers |
| --- | --- |
| `OsmStationsTest`, `PowerTest` | The real Oslo response (149 stations), socket families and counts, `:output` units and lists, ways by their centre, private, bike-only and non-charging elements left out |
| `OpeningHoursTest` | 24/7, day ranges and lists, several spans, past midnight, `off`, later rules replacing earlier ones, unsupported forms |
| `SitesTest` | Pillars of one site joined (counts summed, top power kept), same name 269 m apart kept apart, nameless stations never joined |
| `NearbyRankingTest`, `GeoTest` | Nearest first, reach from the car's range (road factor and reserve), filters, haversine and compass points |
| `StationRepositoryTest`, `NearbyPresenterTest` | Cache by age and distance moved, stale data on failure, refresh, locating → loading → ready, re-ranking without a new fetch |
| `FavouritesTest`, `StationTextTest`, `OverpassQueryTest` | Saved stations survive a restart (and corrupt data), every phrase shown, the query |
| `OverpassSourceTest` | MockWebServer: form POST and User-Agent, 429 with Retry-After, a timed-out query, malformed JSON |
| `NearbyScreenTest` | The demo area through the real asset: rows nearest first within the host's limit, marker labels and colours by range, the filter, opening a site, location off, a failed fetch retried |
| `StationScreenTest`, `FiltersAndFavouritesTest` | Pane rows and the OpenStreetMap credit, Navigate's `geo:` intent, Save, the six toggles kept across a restart, the saved list, a car API 6 host |
| `PermissionAndPlatformTest` | The permission request and grant, the demo area, `EnergyLevel` mapping, distances for the host |
| `PhoneScreenTest` | The phone screen: location, saved chargers, filter reset, the credit |

The screen tests run against the Car App Library's `app-testing` (`TestCarContext`, `ScreenController`).

## Notes

- **Verified** on the Android Automotive emulator (Play Store image, API 35) in debug and R8 release builds:
  permissions in the car, the live list in Oslo, energy from the vehicle HAL (with `CAR_ENERGY` granted), the
  filter, a site, Save and the saved list, Navigate handing the place to Google Maps, and the km/miles switch from
  the car's settings. The release build was accepted by the real templates host.
- **Not verified with Android Auto.** The phone app builds and its screen is tested in Robolectric, but it was not
  run on a phone with the Desktop Head Unit or in a car.
- The emulator found what the unit tests could not: the host requires `MAP_TEMPLATES` for the place list map,
  `EnergyLevel` needs `CAR_INFO` on Android Automotive, and with location switched off the app used to wait
  forever (it now says so and offers the demo area).
- Car App Library 1.7.0, not 1.8.0: 1.8 needs Kotlin 2.1 and a newer Robolectric than the rest of this portfolio.
- Distances are as the crow flies; the range check multiplies them by 1.3 for roads and keeps a 10 km reserve.
- The public Overpass servers ask clients to keep queries few and to say who they are: the app sends the
  User-Agent `car-app-ev-charging/0.1 (Android)` and caches as above. For heavy use, run your own Overpass
  instance and pass its URL to `OverpassSource`.

## License

Code: MIT, see [LICENSE](LICENSE).

Charger data, including the snapshot in `data/overpass-oslo.json`: © [OpenStreetMap](https://www.openstreetmap.org/copyright)
contributors, available under the [Open Database License](https://opendatacommons.org/licenses/odbl/). The app
credits OpenStreetMap on each charging site and on the phone screen.
