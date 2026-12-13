package com.fadi.stations_autour_de_moi

import org.junit.Assert.assertEquals
import org.junit.Test

class StationDistancesTest {
    @Test
    fun filtersStationsOnEitherSideOfTheTwoKilometerBoundary() {
        val inside = station("inside", latitude = 0.01798, longitude = 0.0)
        val outside = station("outside", latitude = 0.01799, longitude = 0.0)

        assertEquals(listOf(inside), listOf(inside, outside).withinNearbyRadius(0.0, 0.0))
        assertEquals(listOf(inside, outside), listOf(inside, outside).withinNearbyRadius(0.02, 0.0))
    }

    @Test
    fun accountsForLatitudeWhenCalculatingEastWestDistanceInParis() {
        val originLatitude = 48.8566
        val originLongitude = 2.3522
        val station = station("east", originLatitude, longitude = 2.3722)

        assertEquals(1_463.0, station.distanceFrom(originLatitude, originLongitude), 2.0)
        assertEquals(0.0, station.distanceFrom(station.latitude, station.longitude), 0.0)
    }

    private fun station(id: String, latitude: Double, longitude: Double) = Station(
        id = id,
        name = id,
        latitude = latitude,
        longitude = longitude,
        interchangeId = null,
        lines = emptyList(),
    )
}
