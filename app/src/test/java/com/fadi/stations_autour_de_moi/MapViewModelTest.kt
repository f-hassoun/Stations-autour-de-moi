package com.fadi.stations_autour_de_moi

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setMainDispatcher() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun filtersAroundEachNewLocationAndRestoresBrowsingWithoutLocation() = runTest(dispatcher) {
        val paris = Station("1", "Paris", 48.8566, 2.3522, null, emptyList())
        val versailles = Station("2", "Versailles", 48.8000, 2.1300, null, emptyList())
        val viewModel = MapViewModel { StationCatalog(listOf(paris, versailles)) }
        assertEquals(MapUiState.Loading, viewModel.uiState.value)
        advanceUntilIdle()

        viewModel.onLocationChanged(MapLocation.Available(paris.latitude, paris.longitude))
        assertEquals(listOf(paris), (viewModel.uiState.value as MapUiState.Ready).visibleStations)

        viewModel.onLocationChanged(MapLocation.Available(versailles.latitude, versailles.longitude))
        assertEquals(listOf(versailles), (viewModel.uiState.value as MapUiState.Ready).visibleStations)

        viewModel.onLocationChanged(MapLocation.Available(48.34, 1.8))
        assertEquals(emptyList<Station>(), (viewModel.uiState.value as MapUiState.Ready).visibleStations)

        viewModel.onLocationChanged(MapLocation.PermissionRequired)
        val ready = viewModel.uiState.value as MapUiState.Ready
        assertEquals(MapLocation.PermissionRequired, ready.location)
        assertEquals(listOf(paris, versailles), ready.visibleStations)
    }

    @Test
    fun retriesAfterCatalogReadFailureAndReportsAnEmptyCatalog() = runTest(dispatcher) {
        var attempts = 0
        val viewModel = MapViewModel {
            attempts++
            if (attempts == 1) throw IOException("Catalog unavailable")
            StationCatalog(emptyList())
        }
        advanceUntilIdle()
        assertEquals(MapUiState.Error, viewModel.uiState.value)

        viewModel.reloadCatalog()
        viewModel.reloadCatalog()
        assertEquals(MapUiState.Loading, viewModel.uiState.value)
        advanceUntilIdle()
        assertEquals(MapUiState.Empty, viewModel.uiState.value)
        assertEquals(2, attempts)
    }
}
