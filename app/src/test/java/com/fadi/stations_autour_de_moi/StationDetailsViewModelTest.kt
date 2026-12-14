package com.fadi.stations_autour_de_moi

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StationDetailsViewModelTest {
    private val metro = Station("1", "Châtelet", 48.85855, 2.34743, "hub", emptyList())
    private val rer = Station("2", "Châtelet - Les Halles", 48.86175, 2.34698, "hub", emptyList())
    private val other = Station("3", "République", 48.8675, 2.3638, null, emptyList())
    private val catalog = StationCatalog(listOf(metro, rer, other))

    @Test
    fun opensConnectionsAndRestoresTheDistanceAndBackStack() {
        val handle = SavedStateHandle()
        val viewModel = StationDetailsViewModel(catalog, handle)

        viewModel.openStation(rer.id, MapLocation.Available(rer.latitude, rer.longitude))
        val first = requireNotNull(viewModel.uiState.value)
        assertEquals(rer, first.station)
        assertEquals(listOf(metro), first.connections)
        assertEquals(0.0, requireNotNull(first.distanceMeters), 0.0)
        assertFalse(first.hasPreviousStation)

        viewModel.openConnection(other.id)
        assertEquals(first, viewModel.uiState.value)
        viewModel.openConnection(metro.id)
        val second = requireNotNull(viewModel.uiState.value)
        assertEquals(metro, second.station)
        assertTrue(second.hasPreviousStation)
        assertTrue(requireNotNull(second.distanceMeters) > 0)

        val restored = StationDetailsViewModel(catalog, handle)
        assertEquals(second, restored.uiState.value)
        restored.goBack()
        assertEquals(first, restored.uiState.value)
        restored.goBack()
        assertNull(restored.uiState.value)
    }

    @Test
    fun opensAStationWithoutInventingADistanceWhenLocationIsUnavailable() {
        val viewModel = StationDetailsViewModel(catalog, SavedStateHandle())
        viewModel.openStation(other.id, null)

        val state = requireNotNull(viewModel.uiState.value)
        assertEquals(other, state.station)
        assertNull(state.distanceMeters)
        assertTrue(state.connections.isEmpty())
    }
}
