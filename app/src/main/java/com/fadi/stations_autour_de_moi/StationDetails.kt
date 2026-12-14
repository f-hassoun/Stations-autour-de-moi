package com.fadi.stations_autour_de_moi

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun StationDetails(
    uiState: StationDetailsUiState,
    onConnectionSelected: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val station = uiState.station
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(end = 12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        stringResource(
                            if (uiState.hasPreviousStation) R.string.back_to_station else R.string.back_to_map,
                        ),
                    )
                }
            }
            Text(station.name, style = MaterialTheme.typography.headlineMedium)
            StationDistance(uiState.distanceMeters)
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.served_lines), style = MaterialTheme.typography.titleMedium)
            if (station.lines.isEmpty()) {
                Text(
                    stringResource(R.string.station_no_lines),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                ) {
                    Column {
                        station.lines.forEachIndexed { index, line ->
                            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                            StationLineRow(line)
                        }
                    }
                }
            }
        }

        if (uiState.connections.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.same_interchange), style = MaterialTheme.typography.titleMedium)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                ) {
                    Column {
                        uiState.connections.forEachIndexed { index, connection ->
                            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                            Surface(
                                onClick = { onConnectionSelected(connection.id) },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            ) {
                                Row(
                                    modifier = Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        connection.name,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_chevron_end),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StationDistance(distanceMeters: Double?) {
    if (distanceMeters == null) {
        Text(
            stringResource(R.string.station_distance_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val roundedMeters = distanceMeters.roundToInt()
    val distance = if (roundedMeters < 1_000) {
        stringResource(R.string.station_distance_meters, roundedMeters)
    } else {
        stringResource(R.string.station_distance_kilometers, distanceMeters / 1_000)
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_recenter),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(distance, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StationLineRow(line: StationLine) {
    val label = when (line.mode) {
        StationMode.METRO -> R.string.line_metro
        StationMode.RER -> R.string.line_rer
        StationMode.TRANSILIEN -> R.string.line_transilien
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LinePictogram(line)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(label, line.name),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                line.operators,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LinePictogram(line: StationLine) {
    val pictogram = officialLinePictograms[line.id]
    if (pictogram != null) {
        Image(
            painter = painterResource(pictogram),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
        )
    } else {
        val colors = MaterialTheme.colorScheme
        val background = line.backgroundRgb?.let { Color(it or 0xFF000000.toInt()) }
        val foreground = line.foregroundRgb?.let { Color(it or 0xFF000000.toInt()) }
        val textColor = when {
            background == null -> colors.onPrimaryContainer
            foreground != null -> foreground
            background.luminance() > 0.179f -> Color.Black
            else -> Color.White
        }
        Surface(
            modifier = Modifier.clearAndSetSemantics {},
            shape = if (line.mode == StationMode.METRO) CircleShape else RoundedCornerShape(8.dp),
            color = background ?: colors.primaryContainer,
            contentColor = textColor,
        ) {
            Box(Modifier.sizeIn(minWidth = 32.dp, minHeight = 32.dp), contentAlignment = Alignment.Center) {
                Text(
                    line.name,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
