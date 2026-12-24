// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app.feature.christmas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vantaview.app.ui.Text
import kotlin.math.sin

/**
 * Gentle falling snow over the pages, 1 to 26 December (Settings › Appearance › Christmas snow). It doesn't
 * take touches or focus, and isn't drawn behind the players or in low-memory mode.
 */
@Composable
fun Snow(modifier: Modifier = Modifier) {
    // Each flake: where across (0 to 1), how fast, how big, how bright, and a start offset.
    val flakes = remember {
        val r = java.util.Random(25)
        List(55) { floatArrayOf(r.nextFloat(), 0.025f + r.nextFloat() * 0.05f, 1.2f + r.nextFloat() * 2.4f, 0.35f + r.nextFloat() * 0.45f, r.nextFloat()) }
    }
    var t by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        // About 30 frames a second is plenty for snow.
        while (true) withFrameMillis { now -> if (now - start - t >= 33) t = now - start }
    }
    Canvas(modifier.fillMaxSize()) {
        val secs = t / 1000f
        val d = density
        flakes.forEach { f ->
            val y = ((f[4] + secs * f[1]) % 1f) * (size.height + 20 * d) - 10 * d
            val x = (f[0] * size.width + sin(secs * 0.6f + f[4] * 6.28f) * 18 * d + size.width) % size.width
            drawCircle(Color.White.copy(alpha = f[3]), radius = f[2] * d, center = Offset(x, y))
        }
    }
}

/** Home, 1 to 25 December: sleeps until Christmas, the Santa Tracker on Christmas Eve, and Merry Christmas on the day. */
@Composable
fun ChristmasCard(onSanta: () -> Unit, modifier: Modifier = Modifier) {
    val today = java.time.LocalDate.now()
    if (!com.vantaview.app.data.christmas.Christmas.inSeason(today)) return
    val sleeps = com.vantaview.app.data.christmas.Christmas.sleeps(today)
    when {
        sleeps == 1L -> com.vantaview.app.feature.santa.SantaCard(onOpen = onSanta, modifier = modifier)
        sleeps > 1 -> Banner(
            "🎄", com.vantaview.app.ui.tr("{0} sleeps until Christmas!", sleeps),
            com.vantaview.app.ui.tr("On Christmas Eve, follow Santa round the world from Live TV."), modifier,
        )
        sleeps == 0L -> Banner("🎁", com.vantaview.app.ui.tr("Merry Christmas!"), com.vantaview.app.ui.tr("Santa has been. Enjoy your day!"), modifier)
        else -> {}
    }
}

@Composable
private fun Banner(icon: String, title: String, line: String, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF7A1020), Color(0xFF14532D))))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(icon, fontSize = 30.sp)
        Column {
            Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(line, color = Color(0xDDFFFFFF), fontSize = 13.sp)
        }
    }
}
