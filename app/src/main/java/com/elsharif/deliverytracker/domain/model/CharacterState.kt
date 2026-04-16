package com.elsharif.deliverytracker.domain.model

/**
 * CharacterState — drives which animation branch the WalkingCharacter renders.
 *
 * IDLE    : standing still; a subtle breathing animation pulses the torso scale.
 * WALKING : full walk cycle — limb swing, vertical body bob, slight head nod.
 * TURNING : smooth bearing transition; character leans into the curve.
 */
enum class CharacterState {
    IDLE,
    WALKING,
    TURNING
}

/**
 * RoutePoint — a single GPS waypoint used for simulation / testing.
 *
 * @param latitude  WGS-84 latitude in decimal degrees.
 * @param longitude WGS-84 longitude in decimal degrees.
 * @param label     Optional human-readable name shown on the map.
 */
data class RoutePoint(
    val latitude: Double,
    val longitude: Double,
    val label: String = ""
)

/**
 * Sample test route — downtown Cairo walking loop.
 * Replace with Mapbox Directions waypoints in production.
 */
val SAMPLE_CAIRO_ROUTE = listOf(
    RoutePoint(30.0444,  31.2357,  "Tahrir Square"),
    RoutePoint(30.0452,  31.2370,  "Egyptian Museum side"),
    RoutePoint(30.0462,  31.2385,  "Corniche El Nil"),
    RoutePoint(30.0471,  31.2374,  "Qasr El Nil Bridge approach"),
    RoutePoint(30.0480,  31.2358,  "Qasr El Nil Bridge midpoint"),
    RoutePoint(30.0490,  31.2342,  "Zamalek entry"),
    RoutePoint(30.0498,  31.2330,  "26th July St corner"),
    RoutePoint(30.0505,  31.2318,  "Zamalek park"),
)
