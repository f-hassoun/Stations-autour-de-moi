package com.fadi.stations_autour_de_moi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fadi.stations_autour_de_moi.ui.theme.StationsautourdemoiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    val mapViewModel = viewModel {
        MapViewModel { withContext(Dispatchers.IO) { loadStationCatalog(context) } }
    }
    val mapState by mapViewModel.uiState.collectAsStateWithLifecycle()

    Scaffold { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (val state = mapState) {
            is MapUiState.Ready -> StationNavigation(state, mapViewModel::onLocationChanged, modifier)
            else -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (state) {
                    MapUiState.Loading -> CircularProgressIndicator()
                    MapUiState.Error -> Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.catalog_error))
                        TextButton(onClick = mapViewModel::reloadCatalog) {
                            Text(stringResource(R.string.map_retry))
                        }
                    }
                    MapUiState.Empty -> Text(stringResource(R.string.catalog_empty))
                    is MapUiState.Ready -> Unit
                }
            }
        }
    }
}

@Composable
private fun StationNavigation(
    mapState: MapUiState.Ready,
    onLocationChanged: (MapLocation) -> Unit,
    modifier: Modifier,
) {
    val detailsViewModel = viewModel {
        StationDetailsViewModel(mapState.catalog, createSavedStateHandle())
    }
    val detailsState by detailsViewModel.uiState.collectAsStateWithLifecycle()
    val screenState = rememberSaveableStateHolder()
    val station = detailsState

    if (station == null) {
        screenState.SaveableStateProvider("map") {
            StationsMap(
                uiState = mapState,
                onLocationChanged = onLocationChanged,
                onStationSelected = detailsViewModel::openStation,
                modifier = modifier,
            )
        }
    } else {
        BackHandler(onBack = detailsViewModel::goBack)
        key(station.station.id) {
            StationDetails(
                uiState = station,
                onConnectionSelected = detailsViewModel::openConnection,
                onBack = detailsViewModel::goBack,
                modifier = modifier,
            )
        }
    }
}
