// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app.data.santa

import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The Santa Tracker on Live TV (1 to 26 December): VantaView's own, just-for-fun estimate of Santa's Christmas
 * Eve flight. He reaches each place at about midnight local time, so he starts in the far Pacific (UTC+14) and
 * works his way west round the world, finishing in American Samoa (UTC−11), then flies home to the North Pole.
 */
object SantaRoute {
    /** A place on the route: [offset] is its time zone on Christmas Eve, in hours from UTC. */
    data class Stop(val city: String, val country: String, val lat: Double, val lon: Double, val offset: Double)

    /** Where Santa is at a moment. */
    data class Position(
        val lat: Double, val lon: Double,
        val phase: Phase,
        /** The stop he's at or just left (null before take-off). */
        val last: Stop?,
        /** Where he's going (null once he's on the way home). */
        val next: Stop?,
        /** Milliseconds until he reaches [next] (or takes off, before take-off; or lands, on the way home). */
        val msToNext: Long,
        val presents: Long,
        val km: Double,
        /** How many stops are done, and how many there are. */
        val done: Int, val total: Int,
    )

    enum class Phase { PREPARING, DELIVERING, FLYING, GOING_HOME, HOME }

    const val POLE_LAT = 89.0
    const val POLE_LON = 0.0
    /** The presents counter reaches this at the last stop. */
    const val ALL_PRESENTS = 2_400_000_000L
    /** How long he stays at each stop, delivering. */
    private const val STAY_MS = 90_000L
    private const val HOUR = 3_600_000L
    /** The flight from the North Pole to the first stop. */
    private const val FIRST_STOP_AFTER = 30 * 60_000L
    /** The shortest time spent on one time zone (the early ones, squeezed in after take-off). */
    private const val MIN_ZONE_MS = 20 * 60_000L
    private const val HOME_FLIGHT_MS = 60 * 60_000L

    val stops: List<Stop> = listOf(
        // UTC+14 and +13: the first to reach midnight.
        Stop("Kiritimati", "Kiribati", 1.87, -157.4, 14.0),
        Stop("Chatham Islands", "New Zealand", -43.95, -176.55, 13.75),
        Stop("Nukuʻalofa", "Tonga", -21.14, -175.2, 13.0),
        Stop("Apia", "Samoa", -13.83, -171.76, 13.0),
        Stop("Auckland", "New Zealand", -36.85, 174.76, 13.0),
        Stop("Wellington", "New Zealand", -41.29, 174.78, 13.0),
        Stop("Christchurch", "New Zealand", -43.53, 172.64, 13.0),
        // UTC+12 and +11.
        Stop("Suva", "Fiji", -18.14, 178.44, 12.0),
        Stop("Petropavlovsk-Kamchatsky", "Russia", 53.02, 158.65, 12.0),
        Stop("Port Vila", "Vanuatu", -17.73, 168.32, 11.0),
        Stop("Nouméa", "New Caledonia", -22.27, 166.46, 11.0),
        Stop("Honiara", "Solomon Islands", -9.43, 159.95, 11.0),
        Stop("Sydney", "Australia", -33.87, 151.21, 11.0),
        Stop("Canberra", "Australia", -35.28, 149.13, 11.0),
        Stop("Melbourne", "Australia", -37.81, 144.96, 11.0),
        Stop("Hobart", "Australia", -42.88, 147.33, 11.0),
        // UTC+10.5 to +9.
        Stop("Adelaide", "Australia", -34.93, 138.6, 10.5),
        Stop("Brisbane", "Australia", -27.47, 153.03, 10.0),
        Stop("Vladivostok", "Russia", 43.12, 131.89, 10.0),
        Stop("Port Moresby", "Papua New Guinea", -9.44, 147.18, 10.0),
        Stop("Hagåtña", "Guam", 13.48, 144.75, 10.0),
        Stop("Darwin", "Australia", -12.46, 130.84, 9.5),
        Stop("Sapporo", "Japan", 43.06, 141.35, 9.0),
        Stop("Tokyo", "Japan", 35.68, 139.69, 9.0),
        Stop("Osaka", "Japan", 34.69, 135.5, 9.0),
        Stop("Seoul", "South Korea", 37.57, 126.98, 9.0),
        Stop("Pyongyang", "North Korea", 39.04, 125.76, 9.0),
        // UTC+8.
        Stop("Manila", "Philippines", 14.6, 120.98, 8.0),
        Stop("Taipei", "Taiwan", 25.03, 121.57, 8.0),
        Stop("Shanghai", "China", 31.23, 121.47, 8.0),
        Stop("Beijing", "China", 39.9, 116.4, 8.0),
        Stop("Hong Kong", "China", 22.32, 114.17, 8.0),
        Stop("Perth", "Australia", -31.95, 115.86, 8.0),
        Stop("Denpasar", "Indonesia", -8.65, 115.22, 8.0),
        Stop("Singapore", "Singapore", 1.35, 103.82, 8.0),
        Stop("Kuala Lumpur", "Malaysia", 3.14, 101.69, 8.0),
        Stop("Ulaanbaatar", "Mongolia", 47.89, 106.91, 8.0),
        // UTC+7 to +5.
        Stop("Hanoi", "Vietnam", 21.03, 105.85, 7.0),
        Stop("Jakarta", "Indonesia", -6.21, 106.85, 7.0),
        Stop("Bangkok", "Thailand", 13.76, 100.5, 7.0),
        Stop("Novosibirsk", "Russia", 55.01, 82.93, 7.0),
        Stop("Yangon", "Myanmar", 16.87, 96.2, 6.5),
        Stop("Dhaka", "Bangladesh", 23.81, 90.41, 6.0),
        Stop("Thimphu", "Bhutan", 27.47, 89.64, 6.0),
        Stop("Kathmandu", "Nepal", 27.72, 85.32, 5.75),
        Stop("Kolkata", "India", 22.57, 88.36, 5.5),
        Stop("Delhi", "India", 28.61, 77.21, 5.5),
        Stop("Mumbai", "India", 19.08, 72.88, 5.5),
        Stop("Colombo", "Sri Lanka", 6.93, 79.86, 5.5),
        Stop("Almaty", "Kazakhstan", 43.24, 76.95, 5.0),
        Stop("Tashkent", "Uzbekistan", 41.3, 69.24, 5.0),
        Stop("Karachi", "Pakistan", 24.86, 67.0, 5.0),
        Stop("Malé", "Maldives", 4.18, 73.51, 5.0),
        Stop("Yekaterinburg", "Russia", 56.84, 60.6, 5.0),
        // UTC+4.5 to +3.
        Stop("Kabul", "Afghanistan", 34.56, 69.21, 4.5),
        Stop("Dubai", "United Arab Emirates", 25.2, 55.27, 4.0),
        Stop("Baku", "Azerbaijan", 40.41, 49.87, 4.0),
        Stop("Port Louis", "Mauritius", -20.16, 57.5, 4.0),
        Stop("Tehran", "Iran", 35.69, 51.39, 3.5),
        Stop("Moscow", "Russia", 55.76, 37.62, 3.0),
        Stop("Istanbul", "Turkey", 41.01, 28.98, 3.0),
        Stop("Riyadh", "Saudi Arabia", 24.71, 46.68, 3.0),
        Stop("Baghdad", "Iraq", 33.31, 44.36, 3.0),
        Stop("Nairobi", "Kenya", -1.29, 36.82, 3.0),
        Stop("Addis Ababa", "Ethiopia", 9.03, 38.74, 3.0),
        // UTC+2.
        Stop("Helsinki", "Finland", 60.17, 24.94, 2.0),
        Stop("Kyiv", "Ukraine", 50.45, 30.52, 2.0),
        Stop("Bucharest", "Romania", 44.43, 26.1, 2.0),
        Stop("Athens", "Greece", 37.98, 23.73, 2.0),
        Stop("Jerusalem", "Israel", 31.77, 35.21, 2.0),
        Stop("Cairo", "Egypt", 30.04, 31.24, 2.0),
        Stop("Johannesburg", "South Africa", -26.2, 28.05, 2.0),
        Stop("Cape Town", "South Africa", -33.92, 18.42, 2.0),
        // UTC+1.
        Stop("Warsaw", "Poland", 52.23, 21.01, 1.0),
        Stop("Kraków", "Poland", 50.06, 19.94, 1.0),
        Stop("Stockholm", "Sweden", 59.33, 18.07, 1.0),
        Stop("Budapest", "Hungary", 47.5, 19.04, 1.0),
        Stop("Vienna", "Austria", 48.21, 16.37, 1.0),
        Stop("Prague", "Czechia", 50.08, 14.44, 1.0),
        Stop("Berlin", "Germany", 52.52, 13.4, 1.0),
        Stop("Copenhagen", "Denmark", 55.68, 12.57, 1.0),
        Stop("Rome", "Italy", 41.9, 12.5, 1.0),
        Stop("Oslo", "Norway", 59.91, 10.75, 1.0),
        Stop("Zürich", "Switzerland", 47.38, 8.54, 1.0),
        Stop("Lagos", "Nigeria", 6.52, 3.38, 1.0),
        Stop("Amsterdam", "Netherlands", 52.37, 4.9, 1.0),
        Stop("Brussels", "Belgium", 50.85, 4.35, 1.0),
        Stop("Paris", "France", 48.86, 2.35, 1.0),
        Stop("Barcelona", "Spain", 41.39, 2.17, 1.0),
        Stop("Madrid", "Spain", 40.42, -3.7, 1.0),
        Stop("Casablanca", "Morocco", 33.57, -7.59, 1.0),
        // UTC+0.
        Stop("London", "United Kingdom", 51.51, -0.13, 0.0),
        Stop("Manchester", "United Kingdom", 53.48, -2.24, 0.0),
        Stop("Cardiff", "United Kingdom", 51.48, -3.18, 0.0),
        Stop("Edinburgh", "United Kingdom", 55.95, -3.19, 0.0),
        Stop("Belfast", "United Kingdom", 54.6, -5.93, 0.0),
        Stop("Dublin", "Ireland", 53.35, -6.26, 0.0),
        Stop("Lisbon", "Portugal", 38.72, -9.14, 0.0),
        Stop("Accra", "Ghana", 5.6, -0.19, 0.0),
        Stop("Dakar", "Senegal", 14.72, -17.47, 0.0),
        Stop("Reykjavík", "Iceland", 64.15, -21.94, 0.0),
        // UTC−1 to −3.5.
        Stop("Ponta Delgada", "Azores", 37.74, -25.67, -1.0),
        Stop("Praia", "Cape Verde", 14.93, -23.51, -1.0),
        Stop("Nuuk", "Greenland", 64.18, -51.69, -2.0),
        Stop("Rio de Janeiro", "Brazil", -22.91, -43.17, -3.0),
        Stop("São Paulo", "Brazil", -23.55, -46.63, -3.0),
        Stop("Montevideo", "Uruguay", -34.9, -56.16, -3.0),
        Stop("Buenos Aires", "Argentina", -34.6, -58.38, -3.0),
        Stop("Santiago", "Chile", -33.45, -70.67, -3.0),
        Stop("St. John's", "Canada", 47.56, -52.71, -3.5),
        // UTC−4.
        Stop("Halifax", "Canada", 44.65, -63.58, -4.0),
        Stop("San Juan", "Puerto Rico", 18.47, -66.11, -4.0),
        Stop("Caracas", "Venezuela", 10.48, -66.9, -4.0),
        Stop("La Paz", "Bolivia", -16.5, -68.15, -4.0),
        // UTC−5.
        Stop("Montreal", "Canada", 45.5, -73.57, -5.0),
        Stop("Boston", "United States", 42.36, -71.06, -5.0),
        Stop("New York", "United States", 40.71, -74.01, -5.0),
        Stop("Washington, D.C.", "United States", 38.91, -77.04, -5.0),
        Stop("Toronto", "Canada", 43.65, -79.38, -5.0),
        Stop("Atlanta", "United States", 33.75, -84.39, -5.0),
        Stop("Miami", "United States", 25.76, -80.19, -5.0),
        Stop("Havana", "Cuba", 23.11, -82.37, -5.0),
        Stop("Kingston", "Jamaica", 17.97, -76.79, -5.0),
        Stop("Bogotá", "Colombia", 4.71, -74.07, -5.0),
        Stop("Lima", "Peru", -12.05, -77.04, -5.0),
        // UTC−6.
        Stop("Chicago", "United States", 41.88, -87.63, -6.0),
        Stop("Winnipeg", "Canada", 49.9, -97.14, -6.0),
        Stop("Dallas", "United States", 32.78, -96.8, -6.0),
        Stop("Houston", "United States", 29.76, -95.37, -6.0),
        Stop("Mexico City", "Mexico", 19.43, -99.13, -6.0),
        Stop("Guatemala City", "Guatemala", 14.63, -90.51, -6.0),
        Stop("San José", "Costa Rica", 9.93, -84.09, -6.0),
        // UTC−7 and −8.
        Stop("Denver", "United States", 39.74, -104.99, -7.0),
        Stop("Calgary", "Canada", 51.05, -114.07, -7.0),
        Stop("Phoenix", "United States", 33.45, -112.07, -7.0),
        Stop("Vancouver", "Canada", 49.28, -123.12, -8.0),
        Stop("Seattle", "United States", 47.61, -122.33, -8.0),
        Stop("San Francisco", "United States", 37.77, -122.42, -8.0),
        Stop("Las Vegas", "United States", 36.17, -115.14, -8.0),
        Stop("Los Angeles", "United States", 34.05, -118.24, -8.0),
        // UTC−9 to −11: the last to reach midnight.
        Stop("Anchorage", "United States", 61.22, -149.9, -9.0),
        Stop("Papeete", "French Polynesia", -17.54, -149.57, -10.0),
        Stop("Honolulu", "United States", 21.31, -157.86, -10.0),
        Stop("Alofi", "Niue", -19.06, -169.92, -11.0),
        Stop("Pago Pago", "American Samoa", -14.28, -170.7, -11.0),
    )

    /**
     * When Santa reaches each stop on Christmas Eve of [year] (UTC ms). This follows the timetable NORAD Tracks
     * Santa gives out each year (none of its data): take-off around 4 a.m. Eastern (09:00 UTC), and each place
     * visited between 9 p.m. and midnight local time (here mostly 10 to 11 p.m.), home by Christmas morning.
     * The first time zones (where 9 p.m. comes before take-off) are visited one after another straight after it.
     */
    fun times(year: Int): List<Pair<Stop, Long>> {
        val midnight = ZonedDateTime.of(LocalDate.of(year, 12, 25).atStartOfDay(), ZoneOffset.UTC).toInstant().toEpochMilli()
        // Time zones in order (east first); inside each, the nearest next place each time, starting from the one
        // nearest where he was, so the sleigh doesn't zigzag across the zone.
        var here: Stop? = null
        var free = midnight - 15 * HOUR + FIRST_STOP_AFTER // 09:00 UTC on the 24th, plus the flight to the first stop
        return stops.groupBy { it.offset }.toSortedMap(compareByDescending { it }).flatMap { (offset, group) ->
            val nine = midnight - (offset * HOUR).roundToLong() - 3 * HOUR
            val base = maxOf(nine, free)
            val window = maxOf(nine + 2 * HOUR - base, MIN_ZONE_MS)
            free = base + window + 60_000L
            val left = group.toMutableList()
            val order = mutableListOf<Stop>()
            var at = here ?: group.maxBy { eastness(it.lon, offset) }
            while (left.isNotEmpty()) {
                val n = left.minBy { km(at, it) }
                order += n; left -= n; at = n
            }
            here = order.last()
            order.mapIndexed { i, s -> s to base + (window * i) / order.size }
        }.sortedBy { it.second }
    }

    /** Longitude measured so that further east within a time zone is bigger, near the date line too. */
    private fun eastness(lon: Double, offset: Double): Double {
        val centre = offset * 15.0
        var d = lon - centre
        while (d > 180) d -= 360
        while (d < -180) d += 360
        return d
    }

    /** True from 1 to 26 December: when the tracker shows on Live TV. */
    fun inSeason(today: LocalDate = LocalDate.now()): Boolean = today.monthValue == 12 && today.dayOfMonth in 1..26

    fun position(nowMs: Long, year: Int): Position {
        val t = times(year)
        val total = t.size
        val first = t.first()
        val last = t.last()
        val dists = DoubleArray(total).also { d ->
            for (i in 1 until total) d[i] = d[i - 1] + km(t[i - 1].first, t[i].first)
        }
        // Take-off: 09:00 UTC (about 4 a.m. Eastern, as NORAD's tracking starts).
        val takeOff = first.second - FIRST_STOP_AFTER
        when {
            nowMs < takeOff -> return Position(POLE_LAT, POLE_LON, Phase.PREPARING, null, first.first, takeOff - nowMs, 0, 0.0, 0, total)
            nowMs < first.second -> {
                val f = (nowMs - takeOff).toDouble() / (first.second - takeOff)
                val (la, lo) = between(POLE_LAT, POLE_LON, first.first.lat, first.first.lon, f)
                return Position(la, lo, Phase.FLYING, null, first.first, first.second - nowMs, 0, 0.0, 0, total)
            }
            nowMs >= last.second + STAY_MS -> {
                val back = nowMs - (last.second + STAY_MS)
                return if (back < HOME_FLIGHT_MS) {
                    val f = back.toDouble() / HOME_FLIGHT_MS
                    val (la, lo) = between(last.first.lat, last.first.lon, POLE_LAT, POLE_LON, f)
                    Position(la, lo, Phase.GOING_HOME, last.first, null, HOME_FLIGHT_MS - back, ALL_PRESENTS, dists.last(), total, total)
                } else Position(POLE_LAT, POLE_LON, Phase.HOME, last.first, null, 0, ALL_PRESENTS, dists.last(), total, total)
            }
        }
        // The last stop reached.
        val i = t.indexOfLast { it.second <= nowMs }
        val (stop, at) = t[i]
        val presentsAt = { k: Double -> (ALL_PRESENTS * (k / (total - 1))).toLong().coerceAtMost(ALL_PRESENTS) }
        if (nowMs < at + STAY_MS || i == total - 1) {
            val f = ((nowMs - at).toDouble() / STAY_MS).coerceIn(0.0, 1.0)
            return Position(stop.lat, stop.lon, Phase.DELIVERING, stop, t.getOrNull(i + 1)?.first,
                (t.getOrNull(i + 1)?.second ?: at) - nowMs, presentsAt(i + f * 0.5), dists[i], i + 1, total)
        }
        val (next, nextAt) = t[i + 1]
        val f = (nowMs - at - STAY_MS).toDouble() / (nextAt - at - STAY_MS).coerceAtLeast(1)
        val (la, lo) = between(stop.lat, stop.lon, next.lat, next.lon, f)
        return Position(la, lo, Phase.FLYING, stop, next, nextAt - nowMs, presentsAt(i + 0.5 + f * 0.5),
            dists[i] + km(stop, next) * f, i + 1, total)
    }

    /** A point [f] of the way from one place to another, the short way round (across the date line if shorter). */
    fun between(lat1: Double, lon1: Double, lat2: Double, lon2: Double, f: Double): Pair<Double, Double> {
        var d = lon2 - lon1
        while (d > 180) d -= 360
        while (d < -180) d += 360
        var lon = lon1 + d * f
        while (lon > 180) lon -= 360
        while (lon < -180) lon += 360
        return (lat1 + (lat2 - lat1) * f) to lon
    }

    fun km(a: Stop, b: Stop): Double {
        val r = 6371.0
        val p1 = Math.toRadians(a.lat); val p2 = Math.toRadians(b.lat)
        val dp = p2 - p1; val dl = Math.toRadians(b.lon - a.lon)
        val h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * r * asin(sqrt(h))
    }
}
