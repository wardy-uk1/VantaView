// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app.data.christmas

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Christmas in VantaView, 1 to 26 December: falling snow (Settings › Appearance), a countdown on Home, a
 * Christmas group in Live TV and Christmas rows of films and series.
 */
object Christmas {
    /** True from 1 to 26 December. */
    fun inSeason(today: LocalDate = LocalDate.now()): Boolean = today.monthValue == 12 && today.dayOfMonth in 1..26

    /** Sleeps until Christmas Day (0 on the day itself, negative after). */
    fun sleeps(today: LocalDate = LocalDate.now()): Long = ChronoUnit.DAYS.between(today, LocalDate.of(today.year, 12, 25))

    /** Words that make a channel or title a Christmas one, in the app's languages. */
    private val words = Regex(
        // Whole words only (letters in any alphabet count as word letters, so "Święta" works and "Natal" doesn't).
        """(?iu)(?<![\p{L}\p{N}])(christmas|xmas|x-mas|navidad|navideñ\p{L}*|no[eë]l|weihnacht\p{L}*|natale|kerst\p{L}*|boże narodzenie|święt\p{L}*|yule|julkanal\p{L}*)(?![\p{L}\p{N}])""",
    )

    fun isChristmassy(name: String): Boolean = words.containsMatchIn(name)

    private val _snow = MutableStateFlow(true)
    /** Settings › Appearance › Christmas snow (on unless switched off). */
    val snow: StateFlow<Boolean> = _snow
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences("christmas", Context.MODE_PRIVATE)
        _snow.value = prefs!!.getBoolean("snow", true)
    }

    fun setSnow(on: Boolean) { _snow.value = on; prefs?.edit()?.putBoolean("snow", on)?.apply() }
}
