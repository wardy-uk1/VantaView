// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app

import com.vantaview.app.data.christmas.Christmas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ChristmasTest {
    @Test fun christmasChannels() {
        listOf("Christmas 24", "XMAS Hits Radio", "Weihnachtsradio", "Kerst TV", "Radio Noël", "Navidad FM", "Święta TV").forEach {
            assertTrue(it, Christmas.isChristmassy(it))
        }
        listOf("BBC One", "Natal TV", "Santa Fe News", "Sky Sports").forEach { assertFalse(it, Christmas.isChristmassy(it)) }
    }

    @Test fun sleepsAndSeason() {
        assertEquals(1, Christmas.sleeps(LocalDate.of(2026, 12, 24)))
        assertEquals(0, Christmas.sleeps(LocalDate.of(2026, 12, 25)))
        assertTrue(Christmas.inSeason(LocalDate.of(2026, 12, 1)))
        assertFalse(Christmas.inSeason(LocalDate.of(2026, 12, 27)))
        assertFalse(Christmas.inSeason(LocalDate.of(2026, 11, 30)))
    }
}
