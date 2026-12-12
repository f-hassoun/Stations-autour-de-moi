package com.fadi.stations_autour_de_moi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadi.stations_autour_de_moi.ui.theme.StationsautourdemoiTheme
import io.github.dellisd.spatialk.geojson.Feature
import io.github.dellisd.spatialk.geojson.FeatureCollection
import io.github.dellisd.spatialk.geojson.Point
import io.github.dellisd.spatialk.geojson.Position
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraMoveReason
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
    var selectedStationId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedStation = demoStations.find { it.id == selectedStationId }
    val screenState = rememberSaveableStateHolder()

    Scaffold { innerPadding ->
        if (selectedStation == null) {
            screenState.SaveableStateProvider("map") {
                StationsMap(
                    onStationSelected = { selectedStationId = it },
                    modifier = Modifier.padding(innerPadding),
                )
            }
        } else {
            BackHandler { selectedStationId = null }
            StationDetails(
                station = selectedStation,
                onBack = { selectedStationId = null },
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun StationsMap(
    onStationSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var mapStatus by remember { mutableStateOf(MapStatus.Loading) }
    var loadAttempt by rememberSaveable { mutableStateOf(0) }
    val camera = rememberCameraState(
        CameraPosition(target = Position(longitude = 2.361, latitude = 48.8555), zoom = 13.0),
    )
    val locationControls = rememberMapLocation()
    val location = locationControls.location
    val userPosition = (location as? MapLocation.Available)?.let {
        Position(longitude = it.longitude, latitude = it.latitude)
    }
    val userPoint = remember(userPosition) {
        GeoJsonData.Features(
            FeatureCollection(listOfNotNull(userPosition?.let { Feature(geometry = Point(it)) })),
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
                stringResource(
                    when (location) {
                        MapLocation.PermissionRequired -> R.string.location_permission_required
                        MapLocation.Searching -> R.string.location_searching
                        MapLocation.Unavailable -> R.string.location_disabled
                        is MapLocation.Available -> R.string.map_subtitle
                    },
                ),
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
                    val source = rememberGeoJsonSource(demoStationPoints)
                    CircleLayer(
                        id = "demo-stations",
                        source = source,
                        color = const(Color(0xFF00685E)),
                        radius = const(13.dp),
                        strokeColor = const(Color.White),
                        strokeWidth = const(3.dp),
                        onClick = { features ->
                            val stationId = features.firstOrNull()?.getStringProperty("stationId")
                            if (stationId == null) {
                                ClickResult.Pass
                            } else {
                                onStationSelected(stationId)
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (station in demoStations) {
                AssistChip(
                    onClick = { onStationSelected(station.id) },
                    label = { Text(station.name) },
                )
            }
        }
    }
}

@Composable
private fun StationDetails(
    station: DemoStation,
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
            Text(stringResource(R.string.back_to_map))
        }
        Text(station.name, style = MaterialTheme.typography.headlineMedium)
        Text(
            station.operators,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(stringResource(R.string.served_lines), style = MaterialTheme.typography.titleMedium)
        Text(station.lines, style = MaterialTheme.typography.bodyLarge)
    }
}

private enum class MapStatus { Loading, Ready, Failed }

private data class DemoStation(
    val id: String,
    val name: String,
    val position: Position,
    val operators: String,
    val lines: String,
)

private val demoStations = listOf(
    DemoStation(
        id = "chatelet-les-halles",
        name = "Châtelet – Les Halles",
        position = Position(longitude = 2.3469765, latitude = 48.8617450),
        operators = "RATP · SNCF",
        lines = "RER A, B et D",
    ),
    DemoStation(
        id = "republique",
        name = "République",
        position = Position(longitude = 2.3638, latitude = 48.8675),
        operators = "RATP",
        lines = "Métros 3, 5, 8, 9 et 11",
    ),
    DemoStation(
        id = "gare-de-lyon",
        name = "Gare de Lyon",
        position = Position(longitude = 2.3763657, latitude = 48.8434021),
        operators = "RATP · SNCF",
        lines = "RER A et D · Transilien R",
    ),
)

private val demoStationPoints = GeoJsonData.Features(
    FeatureCollection(
        demoStations.map { station ->
            Feature(geometry = Point(station.position)).apply {
                setStringProperty("stationId", station.id)
            }
        },
    ),
)
