package com.fadi.stations_autour_de_moi

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METERS = 6_371_000.0
internal const val NEARBY_RADIUS_KILOMETERS = 2

internal fun Station.distanceFrom(latitude: Double, longitude: Double): Double {
    val originLatitude = Math.toRadians(latitude)
    val stationLatitude = Math.toRadians(this.latitude)
    val halfLatitudeDelta = (stationLatitude - originLatitude) / 2
    val halfLongitudeDelta = Math.toRadians(this.longitude - longitude) / 2
    val latitudeTerm = sin(halfLatitudeDelta)
    val longitudeTerm = sin(halfLongitudeDelta)
    val haversine = (
        latitudeTerm * latitudeTerm +
            cos(originLatitude) * cos(stationLatitude) * longitudeTerm * longitudeTerm
        ).coerceIn(0.0, 1.0)
    return 2 * EARTH_RADIUS_METERS * atan2(sqrt(haversine), sqrt(1 - haversine))
}

internal fun List<Station>.withinNearbyRadius(latitude: Double, longitude: Double): List<Station> =
    filter { it.distanceFrom(latitude, longitude) <= NEARBY_RADIUS_KILOMETERS * 1_000 }
