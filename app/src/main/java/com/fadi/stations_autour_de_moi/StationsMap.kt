package com.fadi.stations_autour_de_moi

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadi.stations_autour_de_moi.ui.theme.PositionMarkerDark
import com.fadi.stations_autour_de_moi.ui.theme.PositionMarkerLight
import com.fadi.stations_autour_de_moi.ui.theme.StationMarkerDark
import com.fadi.stations_autour_de_moi.ui.theme.StationMarkerLight
import io.github.dellisd.spatialk.geojson.Feature
import io.github.dellisd.spatialk.geojson.FeatureCollection
import io.github.dellisd.spatialk.geojson.Point
import io.github.dellisd.spatialk.geojson.Position
import kotlinx.coroutines.delay
import org.maplibre.compose.camera.CameraMoveReason
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.rememberCameraState
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.BackgroundLayer
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.ClickResult

@Composable
internal fun StationsMap(
    uiState: MapUiState.Ready,
    onLocationChanged: (MapLocation) -> Unit,
    onStationSelected: (String, MapLocation.Available?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var useLocalPlan by rememberSaveable { mutableStateOf(false) }
    var loadAttempt by rememberSaveable { mutableStateOf(0) }
    val darkMap = isSystemInDarkTheme()
    var basemapLoading by remember(loadAttempt, darkMap) { mutableStateOf(true) }
    val planColor = MaterialTheme.colorScheme.surfaceContainerLow
    val markerStroke = if (darkMap) Color(0xFF142522) else Color.White
    val camera = rememberCameraState(
        CameraPosition(target = Position(longitude = 2.361, latitude = 48.8555), zoom = 13.0),
    )
    val locationControls = rememberMapLocation()
    LaunchedEffect(locationControls.location) {
        onLocationChanged(locationControls.location)
    }
    DisposableEffect(Unit) {
        onDispose { onLocationChanged(MapLocation.Searching) }
    }
    val location = uiState.location
    val availableLocation = location as? MapLocation.Available
    val userPosition = availableLocation?.let {
        Position(longitude = it.longitude, latitude = it.latitude)
    }
    val userPoint = remember(userPosition) {
        GeoJsonData.Features(
            FeatureCollection(listOfNotNull(userPosition?.let { Feature(geometry = Point(it)) })),
        )
    }
    val visibleStations = uiState.visibleStations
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
    LaunchedEffect(useLocalPlan, basemapLoading, loadAttempt) {
        if (!useLocalPlan && basemapLoading) {
            delay(8_000)
            useLocalPlan = true
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        MapHeader(location, visibleStations.size)
        if (useLocalPlan) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.map_local_plan),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = {
                    loadAttempt++
                    useLocalPlan = false
                }) {
                    Text(stringResource(R.string.map_retry))
                }
            }
        }
        HorizontalDivider()

        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(loadAttempt, useLocalPlan, darkMap) {
                val localStyle = useLocalPlan
                val currentAttempt = loadAttempt
                MaplibreMap(
                    modifier = Modifier.fillMaxSize(),
                    baseStyle = if (localStyle) {
                        BaseStyle.Empty
                    } else {
                        BaseStyle.Uri(
                            if (darkMap) "https://tiles.openfreemap.org/styles/dark"
                            else "https://tiles.openfreemap.org/styles/positron",
                        )
                    },
                    cameraState = camera,
                    onMapLoadFailed = {
                        if (!localStyle && currentAttempt == loadAttempt) useLocalPlan = true
                    },
                    onMapLoadFinished = {
                        if (!localStyle && currentAttempt == loadAttempt) basemapLoading = false
                    },
                ) {
                    if (localStyle) {
                        BackgroundLayer(id = "local-plan-background", color = const(planColor))
                    }
                    val source = rememberGeoJsonSource(stationPoints)
                    CircleLayer(
                        id = "stations",
                        source = source,
                        color = const(if (darkMap) StationMarkerDark else StationMarkerLight),
                        radius = const(6.dp),
                        strokeColor = const(markerStroke),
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
                        color = const(if (darkMap) PositionMarkerDark else PositionMarkerLight),
                        radius = const(8.dp),
                        strokeColor = const(markerStroke),
                        strokeWidth = const(3.dp),
                    )
                }
            }

            if (!useLocalPlan && basemapLoading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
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
                is MapLocation.Available -> Button(
                    onClick = {
                        camera.position = camera.position.copy(
                            target = Position(longitude = location.longitude, latitude = location.latitude),
                        )
                        followsPosition = true
                    },
                    modifier = locationButtonModifier,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_recenter),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.location_recenter))
                }
                MapLocation.Searching -> Unit
            }
        }

        HorizontalDivider()
        val uriHandler = LocalUriHandler.current
        TextButton(
            onClick = {
                uriHandler.openUri("https://data.iledefrance-mobilites.fr/explore/dataset/arrets-lignes/")
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(
                stringResource(R.string.station_data_credit),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MapHeader(location: MapLocation, stationCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(13.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_transit), contentDescription = null)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
            Text(
                when (location) {
                    MapLocation.PermissionRequired -> stringResource(R.string.location_permission_required)
                    MapLocation.Searching -> stringResource(R.string.location_searching)
                    MapLocation.Unavailable -> stringResource(R.string.location_disabled)
                    is MapLocation.Available -> if (stationCount == 0) {
                        stringResource(R.string.nearby_stations_empty, NEARBY_RADIUS_KILOMETERS)
                    } else {
                        pluralStringResource(
                            R.plurals.nearby_stations,
                            stationCount, stationCount, NEARBY_RADIUS_KILOMETERS,
                        )
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

