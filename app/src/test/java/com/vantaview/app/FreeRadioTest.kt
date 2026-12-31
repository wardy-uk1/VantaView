// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app

import com.vantaview.app.data.db.ChannelEntity
import com.vantaview.app.data.radio.RadioBrowser
import com.vantaview.app.feature.live.isWorldNews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeRadioTest {
    @Test fun cleansStations() {
        val s = RadioBrowser.station("u1", "  Radio   One ", "https://x.test/live", "ftp://bad", "gb", false)!!
        assertEquals("Radio One", s.name)
        assertEquals("GB", s.countryCode)
        assertNull(s.favicon)
        assertNull(RadioBrowser.station("u2", "", "https://x.test", "", "GB", false))
        assertNull(RadioBrowser.station("u3", "No address", "rtsp://x.test", "", "GB", false))
    }

    @Test fun groupsByCountryWithThisDeviceFirst() {
        val st = listOf(
            RadioBrowser.station("a", "Paris FM", "https://a.test", "", "FR", false)!!,
            RadioBrowser.station("b", "Lyon FM", "https://b.test", "", "FR", false)!!,
            RadioBrowser.station("c", "London FM", "https://c.test", "", "GB", false)!!,
            RadioBrowser.station("d", "Nowhere FM", "https://d.test", "", "", false)!!,
        )
        val (cats, chans) = RadioBrowser.toChannels(7, st, device = "GB")
        assertEquals(listOf("GB", "FR", "ZZ"), cats.map { it.remoteId })
        assertEquals("London FM", chans.first().name)
        assertTrue(chans.all { it.isRadio && it.providerId == 7L && it.remoteId.startsWith(RadioBrowser.PREFIX) })
        assertEquals("UK", chans.first().country)
        assertEquals(listOf(1, 2, 3, 4), chans.map { it.number })
    }

    @Test fun worldNewsIsFreeTvsNewsGroups() {
        fun ch(name: String, group: String?) = ChannelEntity(providerId = 1, remoteId = name, name = name, sortKey = name, number = 1, categoryRemoteId = group, streamUrl = "https://x.test")
        assertTrue(isWorldNews(ch("DW", "News")))
        assertTrue(isWorldNews(ch("DW Español", "News (ES)")))
        assertFalse(isWorldNews(ch("CBS News – Pluto TV", "News")))
        assertFalse(isWorldNews(ch("BBC One", "UK")))
        assertFalse(isWorldNews(ch("Newsroom", "Newsroom")))
    }
}
