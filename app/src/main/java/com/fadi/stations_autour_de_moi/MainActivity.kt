package com.fadi.stations_autour_de_moi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadi.stations_autour_de_moi.ui.theme.StationsautourdemoiTheme
import io.github.dellisd.spatialk.geojson.Feature
import io.github.dellisd.spatialk.geojson.FeatureCollection
import io.github.dellisd.spatialk.geojson.Point
import io.github.dellisd.spatialk.geojson.Position
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import org.maplibre.compose.camera.CameraMoveReason
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.rememberCameraState
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.ClickResult

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StationsautourdemoiTheme {
                StationsApp()
            }
        }
    }
}

@Composable
private fun StationsApp() {
    val context = LocalContext.current.applicationContext
    var catalogAttempt by rememberSaveable { mutableStateOf(0) }
    val catalogResult by produceState<Result<StationCatalog>?>(null, context, catalogAttempt) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { loadStationCatalog(context) } }
    }
    val catalog = catalogResult?.getOrNull()
    var stationHistory by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var detailOrigin by rememberSaveable { mutableStateOf<DoubleArray?>(null) }
    val selectedStation = catalog?.byId?.get(stationHistory.lastOrNull())
    val screenState = rememberSaveableStateHolder()
    val openStation: (String) -> Unit = { stationId ->
        stationHistory = ArrayList(stationHistory + stationId)
    }
    val backFromStation: () -> Unit = {
        stationHistory = ArrayList(stationHistory.dropLast(1))
    }

    Scaffold { innerPadding ->
        if (catalog == null || catalog.stations.isEmpty()) {
            Box(Modifier.padding(innerPadding).fillMaxSize(), contentAlignment = Alignment.Center) {
                when {
                    catalogResult == null -> CircularProgressIndicator()
                    catalog == null -> Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.catalog_error))
                        TextButton(onClick = { catalogAttempt++ }) {
                            Text(stringResource(R.string.map_retry))
                        }
                    }
                    else -> Text(stringResource(R.string.catalog_empty))
                }
            }
        } else if (selectedStation == null) {
            screenState.SaveableStateProvider("map") {
                StationsMap(
                    stations = catalog.stations,
                    onStationSelected = { stationId, location ->
                        detailOrigin = location?.let { doubleArrayOf(it.latitude, it.longitude) }
                        openStation(stationId)
                    },
                    modifier = Modifier.padding(innerPadding),
                )
            }
        } else {
            BackHandler(onBack = backFromStation)
            key(selectedStation.id) {
                StationDetails(
                    station = selectedStation,
                    connections = catalog.connectionsFor(selectedStation),
                    distanceMeters = detailOrigin?.let { (latitude, longitude) ->
                        selectedStation.distanceFrom(latitude, longitude)
                    },
                    hasPreviousStation = stationHistory.size > 1,
                    onStationSelected = openStation,
                    onBack = backFromStation,
                    modifier = Modifier.padding(innerPadding),
                )
            }
        }
    }
}

@Composable
private fun StationsMap(
    stations: List<Station>,
    onStationSelected: (String, MapLocation.Available?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mapStatus by remember { mutableStateOf(MapStatus.Loading) }
    var loadAttempt by rememberSaveable { mutableStateOf(0) }
    val camera = rememberCameraState(
        CameraPosition(target = Position(longitude = 2.361, latitude = 48.8555), zoom = 13.0),
    )
    val locationControls = rememberMapLocation()
    val location = locationControls.location
    val availableLocation = location as? MapLocation.Available
    val userPosition = availableLocation?.let {
        Position(longitude = it.longitude, latitude = it.latitude)
    }
    val userPoint = remember(userPosition) {
        GeoJsonData.Features(
            FeatureCollection(listOfNotNull(userPosition?.let { Feature(geometry = Point(it)) })),
        )
    }
    val visibleStations = remember(stations, availableLocation) {
        if (availableLocation == null) {
            stations
        } else {
            stations.withinNearbyRadius(availableLocation.latitude, availableLocation.longitude)
        }
    }
    val stationPoints = remember(visibleStations) {
        GeoJsonData.Features(
            FeatureCollection(
                visibleStations.map { station ->
                    Feature(
                        geometry = Point(Position(longitude = station.longitude, latitude = station.latitude)),
                    ).apply { setStringProperty("stationId", station.id) }
                },
            ),
        )
    }
    var followsPosition by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(camera) {
        snapshotFlow { camera.isCameraMoving && camera.moveReason == CameraMoveReason.GESTURE }
            .collect { gestureInProgress ->
                if (gestureInProgress) followsPosition = false
            }
    }
    LaunchedEffect(userPosition, followsPosition) {
        if (followsPosition && userPosition != null) {
            camera.position = camera.position.copy(target = userPosition)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(
                when (location) {
                    MapLocation.PermissionRequired -> stringResource(R.string.location_permission_required)
                    MapLocation.Searching -> stringResource(R.string.location_searching)
                    MapLocation.Unavailable -> stringResource(R.string.location_disabled)
                    is MapLocation.Available -> if (visibleStations.isEmpty()) {
                        stringResource(R.string.nearby_stations_empty, NEARBY_RADIUS_KILOMETERS)
                    } else {
                        pluralStringResource(
                            R.plurals.nearby_stations,
                            visibleStations.size, visibleStations.size, NEARBY_RADIUS_KILOMETERS,
                        )
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(loadAttempt) {
                MaplibreMap(
                    modifier = Modifier.fillMaxSize(),
                    baseStyle = BaseStyle.Uri("https://tiles.openfreemap.org/styles/liberty"),
                    cameraState = camera,
                    onMapLoadFailed = { mapStatus = MapStatus.Failed },
                    onMapLoadFinished = { mapStatus = MapStatus.Ready },
                ) {
                    val source = rememberGeoJsonSource(stationPoints)
                    CircleLayer(
                        id = "stations",
                        source = source,
                        color = const(Color(0xFF00685E)),
                        radius = const(6.dp),
                        strokeColor = const(Color.White),
                        strokeWidth = const(2.dp),
                        onClick = { features ->
                            val stationId = features.firstOrNull()?.getStringProperty("stationId")
                            if (stationId == null) {
                                ClickResult.Pass
                            } else {
                                onStationSelected(stationId, availableLocation)
                                ClickResult.Consume
                            }
                        },
                    )
                    val locationSource = rememberGeoJsonSource(userPoint)
                    CircleLayer(
                        id = "phone-location",
                        source = locationSource,
                        color = const(Color(0xFF1565C0)),
                        radius = const(8.dp),
                        strokeColor = const(Color.White),
                        strokeWidth = const(3.dp),
                    )
                }
            }

            when (mapStatus) {
                MapStatus.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                MapStatus.Failed -> Surface(
                    modifier = Modifier.align(Alignment.Center).padding(20.dp),
                    shape = MaterialTheme.shapes.medium,
                    tonalElevation = 4.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.map_error))
                        TextButton(onClick = {
                            mapStatus = MapStatus.Loading
                            loadAttempt++
                        }) {
                            Text(stringResource(R.string.map_retry))
                        }
                    }
                }
                MapStatus.Ready -> Unit
            }

            val locationButtonModifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 40.dp)
            when (location) {
                MapLocation.PermissionRequired -> FilledTonalButton(
                    onClick = locationControls.requestPermission,
                    modifier = locationButtonModifier,
                ) {
                    Text(stringResource(R.string.location_enable))
                }
                MapLocation.Unavailable -> FilledTonalButton(
                    onClick = locationControls.openLocationSettings,
                    modifier = locationButtonModifier,
                ) {
                    Text(stringResource(R.string.location_settings))
                }
                is MapLocation.Available -> FilledTonalButton(
                    onClick = {
                        camera.position = camera.position.copy(
                            target = Position(longitude = location.longitude, latitude = location.latitude),
                        )
                        followsPosition = true
                    },
                    modifier = locationButtonModifier,
                ) {
                    Text(stringResource(R.string.location_recenter))
                }
                MapLocation.Searching -> Unit
            }
        }

        val uriHandler = LocalUriHandler.current
        TextButton(
            onClick = {
                uriHandler.openUri("https://data.iledefrance-mobilites.fr/explore/dataset/arrets-lignes/")
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(stringResource(R.string.station_data_credit))
        }
    }
}

@Composable
private fun StationDetails(
    station: Station,
    connections: List<Station>,
    distanceMeters: Double?,
    hasPreviousStation: Boolean,
    onStationSelected: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) {
            Text(stringResource(if (hasPreviousStation) R.string.back_to_station else R.string.back_to_map))
        }
        Text(station.name, style = MaterialTheme.typography.headlineMedium)
        Text(
            when {
                distanceMeters == null -> stringResource(R.string.station_distance_unavailable)
                distanceMeters.roundToInt() < 1_000 ->
                    stringResource(R.string.station_distance_meters, distanceMeters.roundToInt())
                else -> stringResource(R.string.station_distance_kilometers, distanceMeters / 1_000)
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(stringResource(R.string.served_lines), style = MaterialTheme.typography.titleMedium)
        station.lines.forEach { line ->
            val label = when (line.mode) {
                StationMode.METRO -> R.string.line_metro
                StationMode.RER -> R.string.line_rer
                StationMode.TRANSILIEN -> R.string.line_transilien
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(label, line.name), style = MaterialTheme.typography.bodyLarge)
                Text(line.operators, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (connections.isNotEmpty()) {
            Text(stringResource(R.string.same_interchange), style = MaterialTheme.typography.titleMedium)
            for (connection in connections) {
                TextButton(onClick = { onStationSelected(connection.id) }) {
                    Text(connection.name)
                }
            }
        }
    }
}

private enum class MapStatus { Loading, Ready, Failed }
