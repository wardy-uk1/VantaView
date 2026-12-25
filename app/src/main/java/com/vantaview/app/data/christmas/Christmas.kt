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

    /** New Year, 29 December to 2 January: a countdown banner, fireworks and a New Year group in Live TV. */
    fun newYearSeason(today: LocalDate = LocalDate.now()): Boolean =
        (today.monthValue == 12 && today.dayOfMonth >= 29) || (today.monthValue == 1 && today.dayOfMonth <= 2)

    /** The year being welcomed: next year in December, this year in January. */
    fun newYear(today: LocalDate = LocalDate.now()): Int = if (today.monthValue == 12) today.year + 1 else today.year

    /** Fireworks time: the first hour of New Year's Day, local time. */
    fun fireworksNow(now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Boolean =
        now.monthValue == 1 && now.dayOfMonth == 1 && now.hour == 0

    /** Words that make a channel a New Year one, in the app's languages. */
    private val newYearWords = Regex(
        """(?iu)(?<![\p{L}\p{N}])(new\s?year\p{L}*|hogmanay|silvester\p{L}*|neujahr\p{L}*|réveillon|nouvel an|año nuevo|nochevieja|capodanno|oud en nieuw|oudejaars\p{L}*|nieuwjaar\p{L}*|sylwester\p{L}*|nowy rok|yılbaşı\p{L}*|ano novo|passagem de ano)(?![\p{L}\p{N}])""",
    )

    fun isNewYeary(name: String): Boolean = newYearWords.containsMatchIn(name)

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
