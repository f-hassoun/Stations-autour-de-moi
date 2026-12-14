package com.fadi.stations_autour_de_moi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface MapUiState {
    data object Loading : MapUiState
    data object Empty : MapUiState
    data object Error : MapUiState
    data class Ready(
        val catalog: StationCatalog,
        val visibleStations: List<Station> = catalog.stations,
        val location: MapLocation = MapLocation.Searching,
    ) : MapUiState
}

internal class MapViewModel(
    private val loadCatalog: suspend () -> StationCatalog,
) : ViewModel() {
    private val state = MutableStateFlow<MapUiState>(MapUiState.Loading)
    val uiState = state.asStateFlow()

    private var loadJob: Job? = null

    init {
        reloadCatalog()
    }

    fun reloadCatalog() {
        if (loadJob?.isActive == true) return
        state.value = MapUiState.Loading
        loadJob = viewModelScope.launch {
            state.value = try {
                val catalog = loadCatalog()
                if (catalog.stations.isEmpty()) MapUiState.Empty else MapUiState.Ready(catalog)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                MapUiState.Error
            }
        }
    }

    fun onLocationChanged(location: MapLocation) {
        val current = state.value as? MapUiState.Ready ?: return
        if (current.location == location) return

        val visibleStations = when (location) {
            is MapLocation.Available ->
                current.catalog.stations.withinNearbyRadius(location.latitude, location.longitude)
            else -> current.catalog.stations
        }
        state.value = current.copy(location = location, visibleStations = visibleStations)
    }
}
