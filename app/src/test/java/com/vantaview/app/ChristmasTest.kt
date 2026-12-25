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

    @Test fun newYear() {
        listOf("New Year Live", "Hogmanay TV", "Silvesterstadl", "Nochevieja HD", "Capodanno Rai", "Sylwester Radio", "Yılbaşı Özel", "NewYears FM").forEach {
            assertTrue(it, Christmas.isNewYeary(it))
        }
        listOf("BBC One", "Newsnight", "New York 1", "Sky News").forEach { assertFalse(it, Christmas.isNewYeary(it)) }
        assertFalse(Christmas.newYearSeason(LocalDate.of(2026, 12, 28)))
        assertTrue(Christmas.newYearSeason(LocalDate.of(2026, 12, 29)))
        assertTrue(Christmas.newYearSeason(LocalDate.of(2027, 1, 2)))
        assertFalse(Christmas.newYearSeason(LocalDate.of(2027, 1, 3)))
        assertEquals(2027, Christmas.newYear(LocalDate.of(2026, 12, 30)))
        assertEquals(2027, Christmas.newYear(LocalDate.of(2027, 1, 1)))
        assertTrue(Christmas.fireworksNow(java.time.LocalDateTime.of(2027, 1, 1, 0, 30)))
        assertFalse(Christmas.fireworksNow(java.time.LocalDateTime.of(2027, 1, 1, 1, 0)))
        assertFalse(Christmas.fireworksNow(java.time.LocalDateTime.of(2026, 12, 31, 23, 59)))
    }
}
