// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app

import com.vantaview.app.data.santa.SantaRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SantaRouteTest {
    private val year = 2026
    private fun at(iso: String) = Instant.parse(iso).toEpochMilli()

    @Test fun startsInThePacificAndEndsInTheLastTimeZone() {
        val t = SantaRoute.times(year)
        assertEquals("Kiritimati", t.first().first.city)
        assertEquals(-11.0, t.last().first.offset, 0.0)
        // NORAD's timetable: take-off at 09:00 UTC, first stop half an hour later.
        assertEquals(at("2026-12-24T09:30:00Z"), t.first().second)
        // London (UTC+0) between 9 and 11 p.m.
        val london = t.first { it.first.city == "London" }.second
        assertTrue(london in at("2026-12-24T21:00:00Z")..at("2026-12-24T23:00:00Z"))
        // New York (UTC-5) between 9 and 11 p.m. local, and the last stop well before midday UTC on the 25th.
        val ny = t.first { it.first.city == "New York" }.second
        assertTrue(ny in at("2026-12-25T02:00:00Z")..at("2026-12-25T04:00:00Z"))
        assertTrue(t.last().second < at("2026-12-25T10:00:00Z"))
        // In time order, with no two at the same moment out of order.
        assertEquals(t.map { it.second }, t.map { it.second }.sorted())
    }

    @Test fun phasesThroughTheNight() {
        assertEquals(SantaRoute.Phase.PREPARING, SantaRoute.position(at("2026-12-24T08:59:00Z"), year).phase)
        assertEquals(SantaRoute.Phase.FLYING, SantaRoute.position(at("2026-12-24T09:10:00Z"), year).phase)
        val mid = SantaRoute.position(at("2026-12-24T23:59:00Z"), year)
        assertTrue(mid.phase == SantaRoute.Phase.FLYING || mid.phase == SantaRoute.Phase.DELIVERING)
        assertTrue(mid.presents in 1 until SantaRoute.ALL_PRESENTS)
        assertEquals(SantaRoute.Phase.HOME, SantaRoute.position(at("2026-12-26T12:00:00Z"), year).phase)
    }

    @Test fun presentsAndDistanceOnlyGoUp() {
        var lastP = -1L; var lastKm = -1.0
        var ms = at("2026-12-24T08:00:00Z")
        while (ms < at("2026-12-25T14:00:00Z")) {
            val p = SantaRoute.position(ms, year)
            assertTrue("presents went down at $ms", p.presents >= lastP)
            assertTrue("distance went down at $ms", p.km >= lastKm - 1e-6)
            assertTrue(p.lat in -90.0..90.0 && p.lon in -180.0..180.0)
            lastP = p.presents; lastKm = p.km
            ms += 37_000
        }
    }

    @Test fun shortWayAcrossTheDateLine() {
        val (_, lon) = SantaRoute.between(-13.8, -171.8, -36.8, 174.8, 0.5)
        assertTrue("went the long way: $lon", lon > 170 || lon < -170)
    }
}
