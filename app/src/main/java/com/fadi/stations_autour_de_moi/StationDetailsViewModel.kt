package com.fadi.stations_autour_de_moi

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class StationDetailsUiState(
    val station: Station,
    val connections: List<Station>,
    val distanceMeters: Double?,
    val hasPreviousStation: Boolean,
)

internal class StationDetailsViewModel(
    private val catalog: StationCatalog,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private var stationHistory = savedState.get<ArrayList<String>>(HISTORY_KEY).orEmpty()
    private var origin = savedState.get<DoubleArray>(ORIGIN_KEY)

    private val state = MutableStateFlow(buildUiState())
    val uiState = state.asStateFlow()

    fun openStation(stationId: String, location: MapLocation.Available?) {
        if (stationId !in catalog.byId) return
        updateSelection(
            history = listOf(stationId),
            selectedOrigin = location?.let { doubleArrayOf(it.latitude, it.longitude) },
        )
    }

    fun openConnection(stationId: String) {
        val current = state.value ?: return
        if (current.connections.none { it.id == stationId }) return
        updateSelection(stationHistory + stationId, origin)
    }

    fun goBack() {
        val history = stationHistory.dropLast(1)
        updateSelection(history, origin.takeIf { history.isNotEmpty() })
    }

    private fun updateSelection(history: List<String>, selectedOrigin: DoubleArray?) {
        stationHistory = history
        origin = selectedOrigin
        savedState[HISTORY_KEY] = ArrayList(history)
        savedState[ORIGIN_KEY] = selectedOrigin
        state.value = buildUiState()
    }

    private fun buildUiState(): StationDetailsUiState? {
        val station = catalog.byId[stationHistory.lastOrNull()] ?: return null
        return StationDetailsUiState(
            station = station,
            connections = catalog.connectionsFor(station),
            distanceMeters = origin?.let { (latitude, longitude) ->
                station.distanceFrom(latitude, longitude)
            },
            hasPreviousStation = stationHistory.size > 1,
        )
    }

    private companion object {
        const val HISTORY_KEY = "stationHistory"
        const val ORIGIN_KEY = "detailOrigin"
    }
}
