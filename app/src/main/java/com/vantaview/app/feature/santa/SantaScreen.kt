// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app.feature.santa

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vantaview.app.data.santa.SantaRoute
import com.vantaview.app.ui.FocusCard
import com.vantaview.app.ui.Text
import com.vantaview.app.ui.Vanta
import com.vantaview.app.ui.tr
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** The map's top and bottom (degrees of latitude): the far south of the oceans isn't needed. */
private const val TOP = 84.0
private const val BOTTOM = -58.0

/** Land outlines (Natural Earth, public domain): each a list of lon, lat pairs. */
private object Land {
    @Volatile private var cache: List<FloatArray>? = null
    fun get(context: android.content.Context): List<FloatArray> = cache ?: runCatching {
        val a = org.json.JSONArray(context.assets.open("santa/land.json").bufferedReader().readText())
        (0 until a.length()).map { i -> val p = a.getJSONArray(i); FloatArray(p.length()) { p.getDouble(it).toFloat() } }
    }.getOrDefault(emptyList()).also { cache = it }
}

/** Live TV › Santa Tracker: where Santa is on his Christmas Eve flight, on a map of the world. */
@OptIn(ExperimentalLayoutApi::class)
/** Santa in a small window: Android's picture-in-picture (phones), or a corner of the live TV player. */
object SantaPip {
    /** The Santa Tracker page is showing, so leaving the app should shrink it into picture-in-picture. */
    var screen by mutableStateOf(false)
    /** The player's 🎅 button: a small Santa map in the corner while you watch. */
    var corner by mutableStateOf(false)
}

@Composable
fun SantaScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    DisposableEffect(Unit) { SantaPip.screen = true; onDispose { SantaPip.screen = false } }
    // In the picture-in-picture window: just the map, following Santa.
    if (com.vantaview.app.feature.player.PlayerPip.inPip) { SantaMini(Modifier.fillMaxSize(), rounded = false); return }
    val land = remember { Land.get(context) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1_000) } }
    val year = remember { LocalDate.now().year }
    val times = remember(year) { SantaRoute.times(year) }
    val pos = SantaRoute.position(now, year)
    var follow by remember { mutableStateOf(false) }
    val miles = remember { java.util.Locale.getDefault().country in setOf("GB", "US", "LR", "MM") }

    BoxWithConstraints(Modifier.fillMaxSize().background(Vanta.Bg)) {
        val wide = maxWidth >= 720.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (wide) 28.dp else 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusCard(onClick = onBack) { Text("‹ Live TV", color = Vanta.Text) }
                Text("🎅 Santa Tracker", color = Vanta.Text, fontSize = if (wide) 28.sp else 22.sp, fontWeight = FontWeight.Black)
                if (pos.phase == SantaRoute.Phase.FLYING || pos.phase == SantaRoute.Phase.DELIVERING) LiveBadge()
            }
            Text(headline(pos), color = Vanta.Cyan, fontSize = if (wide) 20.sp else 17.sp, fontWeight = FontWeight.Bold)

            // The map: as wide as the page, its own shape (a little wider than 2.5 to 1).
            Box(
                Modifier.fillMaxWidth().aspectRatio(if (follow) 1.9f else (360.0 / (TOP - BOTTOM)).toFloat())
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                WorldMap(land, times, pos, now, follow)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusCard(onClick = { follow = !follow }, selected = follow) {
                    Text(if (follow) "🌍  Whole world" else "🔍  Follow Santa", color = Vanta.Text)
                }
                // Phones and tablets: shrink Santa into a floating window (pressing Home does it too).
                val activity = context as? android.app.Activity
                if (com.vantaview.app.feature.player.PlayerPip.supported(activity)) {
                    FocusCard(onClick = { com.vantaview.app.feature.player.PlayerPip.enter(activity) }) {
                        Text("⧉  Picture-in-picture", color = Vanta.Text)
                    }
                }
            }

            val nf = remember { NumberFormat.getIntegerInstance() }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Fact("Presents delivered", nf.format(pos.presents))
                Fact(
                    "Distance flown",
                    if (miles) tr("{0} miles", nf.format((pos.km * 0.621371).toLong())) else tr("{0} km", nf.format(pos.km.toLong())),
                )
                Fact("Stops", "${pos.done} / ${pos.total}")
                pos.next?.let { n ->
                    Fact("Next stop", "${n.city}, ${n.country}", sub = if (pos.phase != SantaRoute.Phase.PREPARING) tr("in {0}", span(pos.msToNext)) else null)
                }
                youArrival(now, times)?.let { Fact("Reaching you", it.first, sub = it.second) }
            }
            Text(
                "Just for fun: VantaView's own Santa route, timed to NORAD Tracks Santa's published timetable. He takes off at about 4 a.m. Eastern time and visits each place between 9 p.m. and midnight, starting in the Pacific and travelling west round the world. Map: Natural Earth.",
                color = Vanta.TextDim, fontSize = 12.sp, modifier = Modifier.widthIn(max = 760.dp),
            )
        }
    }
}

/** A small map following Santa, with where he is underneath: the picture-in-picture window and the player's corner. */
@Composable
fun SantaMini(modifier: Modifier = Modifier, rounded: Boolean = true) {
    val context = LocalContext.current
    val land = remember { Land.get(context) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1_000) } }
    val year = remember { LocalDate.now().year }
    val times = remember(year) { SantaRoute.times(year) }
    val pos = SantaRoute.position(now, year)
    Box(modifier.then(if (rounded) Modifier.clip(RoundedCornerShape(14.dp)) else Modifier).background(Vanta.Bg)) {
        WorldMap(land, times, pos, now, follow = true)
        Text(
            "🎅 " + headline(pos), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                .padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun LiveBadge() {
    Text(
        "LIVE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFFE53935)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun Fact(label: String, value: String, sub: String? = null) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Vanta.Panel).padding(horizontal = 16.dp, vertical = 12.dp).widthIn(min = 150.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, color = Vanta.TextDim, fontSize = 13.sp)
        Text(value, color = Vanta.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2)
        sub?.let { Text(it, color = Vanta.Cyan, fontSize = 13.sp) }
    }
}

/** The line at the top: what Santa's doing now. */
private fun headline(p: SantaRoute.Position): String = when (p.phase) {
    SantaRoute.Phase.PREPARING -> tr("Santa is getting ready at the North Pole. He takes off in {0}.", span(p.msToNext))
    SantaRoute.Phase.DELIVERING -> tr("Santa is delivering presents in {0}, {1}!", p.last!!.city, p.last.country)
    SantaRoute.Phase.FLYING -> if (p.last == null) tr("Santa has taken off! First stop: {0}.", p.next!!.city)
        else tr("Santa is flying from {0} to {1}.", p.last.city, p.next!!.city)
    SantaRoute.Phase.GOING_HOME -> tr("All the presents are delivered! Santa is flying home to the North Pole.")
    SantaRoute.Phase.HOME -> tr("Santa is back at the North Pole, having a well-earned rest. Merry Christmas!")
}

/** "2 h 15 min", "4 min", "less than a minute". */
private fun span(ms: Long): String {
    val m = (ms / 60_000).coerceAtLeast(0)
    return when {
        m >= 60 -> tr("{0} h {1} min", m / 60, m % 60)
        m >= 1 -> tr("{0} min", m)
        else -> tr("less than a minute")
    }
}

/** When Santa reaches where this device is: between 9 p.m. and midnight here (NORAD's timetable). Null once he's been. */
private fun youArrival(now: Long, times: List<Pair<SantaRoute.Stop, Long>>): Pair<String, String>? {
    val zone = ZoneId.systemDefault()
    val year = LocalDate.now(zone).year
    val midnight = LocalDate.of(year, 12, 25).atStartOfDay(zone).toInstant().toEpochMilli()
    val nine = midnight - 3 * 3_600_000L
    return when {
        now < nine -> tr("Between 9 p.m. and midnight") to tr("in {0}. Time for bed soon!", span(nine - now))
        now < midnight -> tr("Any time now!") to tr("He only comes when you're asleep.")
        now < midnight + 2 * 3_600_000 -> tr("He's been!") to tr("Have you been good?")
        else -> null
    }
}

/** Where the sun is overhead (for the night side of the map): latitude and longitude, in degrees. */
private fun subsolar(ms: Long): Pair<Double, Double> {
    val days = (ms / 86_400_000.0) - 10957.5 // days since 1 Jan 2000, 12:00 UTC
    val g = Math.toRadians((357.529 + 0.98560028 * days) % 360)
    val q = (280.459 + 0.98564736 * days) % 360
    val l = Math.toRadians((q + 1.915 * sin(g) + 0.020 * sin(2 * g)) % 360)
    val e = Math.toRadians(23.439 - 0.00000036 * days)
    val decl = Math.toDegrees(kotlin.math.asin(sin(e) * sin(l)))
    val utcHours = (ms % 86_400_000) / 3_600_000.0
    var lon = (12.0 - utcHours) * 15.0
    while (lon > 180) lon -= 360
    while (lon < -180) lon += 360
    return decl to lon
}

@Composable
private fun WorldMap(land: List<FloatArray>, times: List<Pair<SantaRoute.Stop, Long>>, pos: SantaRoute.Position, now: Long, follow: Boolean) {
    val measurer = rememberTextMeasurer()
    val pulse = if (com.vantaview.app.data.LowMemory.active) 0.5f else {
        val t = rememberInfiniteTransition(label = "santa")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse").value
    }
    // The land, once, in map units: x = longitude + 180 (0 to 360), y = degrees below the top.
    val landPath = remember(land) {
        Path().apply {
            land.forEach { p ->
                for (i in p.indices step 2) {
                    val x = p[i] + 180f; val y = (TOP - p[i + 1]).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        }
    }
    val sun = subsolar(now)
    Canvas(Modifier.fillMaxSize()) {
        val worldW = 360f
        val worldH = (TOP - BOTTOM).toFloat()
        // Whole world: fit the map's width. Following Santa: 2.6 times closer, centred on him.
        val scale = if (follow) size.width / worldW * 2.6f else size.width / worldW
        val sx = (pos.lon + 180).toFloat()
        val sy = (TOP - pos.lat.coerceAtMost(TOP - 2)).toFloat()
        val cx = if (follow) size.width / 2 - sx * scale else 0f
        val cy = if (follow) (size.height / 2 - sy * scale).coerceIn(size.height - worldH * scale, 0f) else (size.height - worldH * scale) / 2
        fun toScreen(lat: Double, lon: Double, shift: Float = 0f) =
            Offset(cx + ((lon + 180).toFloat() + shift) * scale, cy + (TOP - lat).toFloat() * scale)

        // Night-time sky and sea.
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0B1D3A), Color(0xFF07122A))))
        // Following Santa near the date line, the map repeats either side.
        val shifts = if (follow) listOf(-360f, 0f, 360f) else listOf(0f)
        clipRect {
            shifts.forEach { shift ->
                withTransform({ translate(cx + shift * scale, cy); scale(scale, scale, Offset.Zero) }) {
                    drawPath(landPath, Color(0xFF2F6B57))
                    drawPath(landPath, Color(0xFF6FC2A0).copy(alpha = 0.55f), style = Stroke(width = 0.35f))
                    // Where it's night now: the side of the world away from the sun.
                    drawPath(nightPath(sun.first, sun.second), Color(0x99000814))
                }
            }
            // Snowy North Pole marker.
            shifts.forEach { shift -> drawCircle(Color.White.copy(alpha = 0.8f), radius = 4.dp.toPx(), center = toScreen(TOP - 1.5, 0.0, shift)) }

            // The route: where he's been (gold) and where he's going (faint).
            val done = times.filter { it.second <= now }
            shifts.forEach { shift ->
                routeLine(done.map { it.first }, ::toScreen, shift, Color(0xFFFFC94D), 2.dp.toPx(), dashed = false)
                times.forEach { (s, at) ->
                    val o = toScreen(s.lat, s.lon, shift)
                    drawCircle(if (at <= now) Color(0xFFFFC94D) else Color(0x66FFFFFF), radius = (if (at <= now) 2.6f else 1.8f).dp.toPx(), center = o)
                }
                // Santa: a glowing red dot with his face on it.
                val o = toScreen(pos.lat, pos.lon, shift)
                drawCircle(Color(0xFFE53935).copy(alpha = 0.25f + 0.25f * pulse), radius = (14 + 8 * pulse).dp.toPx(), center = o)
                drawCircle(Color(0xFFE53935), radius = 9.dp.toPx(), center = o)
                val face = measurer.measure("🎅", TextStyle(fontSize = 16.sp))
                drawText(face, topLeft = Offset(o.x - face.size.width / 2f, o.y - face.size.height / 2f))
            }
            // Next stop's name, beside it.
            pos.next?.let { n ->
                val o = toScreen(n.lat, n.lon)
                val label = measurer.measure(n.city, TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                drawText(label, topLeft = Offset(o.x + 6.dp.toPx(), o.y - label.size.height - 2.dp.toPx()))
            }
        }
    }
}

/** The route as one line (split where it crosses the date line, so it doesn't streak across the map). */
private fun DrawScope.routeLine(
    stops: List<SantaRoute.Stop>, at: (Double, Double, Float) -> Offset, shift: Float,
    colour: Color, width: Float, dashed: Boolean,
) {
    if (stops.size < 2) return
    val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(width * 3, width * 3)) else null
    var path = Path().apply { at(stops[0].lat, stops[0].lon, shift).let { moveTo(it.x, it.y) } }
    for (i in 1 until stops.size) {
        val a = stops[i - 1]; val b = stops[i]
        val o = at(b.lat, b.lon, shift)
        if (kotlin.math.abs(b.lon - a.lon) > 180) {
            drawPath(path, colour, style = Stroke(width, cap = StrokeCap.Round, pathEffect = effect))
            path = Path().apply { moveTo(o.x, o.y) }
        } else path.lineTo(o.x, o.y)
    }
    drawPath(path, colour, style = Stroke(width, cap = StrokeCap.Round, pathEffect = effect))
}

/** The night half of the world, in map units, for the sun overhead at [decl], [sunLon]. */
private fun nightPath(decl: Double, sunLon: Double): Path {
    val d = Math.toRadians(if (kotlin.math.abs(decl) < 0.1) 0.1 else decl)
    val path = Path()
    // In northern winter (sun south of the equator) the night side reaches the North Pole, and the other way round.
    val darkTop = decl < 0
    val edge = if (darkTop) 0f else (TOP - BOTTOM).toFloat()
    path.moveTo(0f, edge)
    var lon = -180.0
    while (lon <= 180.0) {
        val h = Math.toRadians(lon - sunLon)
        val lat = Math.toDegrees(atan(-cos(h) / tan(d)))
        path.lineTo((lon + 180).toFloat(), (TOP - lat).toFloat().coerceIn(0f, (TOP - BOTTOM).toFloat()))
        lon += 2.0
    }
    path.lineTo(360f, edge)
    path.close()
    return path
}

/** At the top of Live TV from 1 to 26 December: the way into the Santa Tracker, with what he's doing now. */
@Composable
fun SantaCard(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    if (!SantaRoute.inSeason()) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(15_000) } }
    val pos = SantaRoute.position(now, LocalDate.now().year)
    FocusCard(onClick = onOpen, modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("🎅", fontSize = 28.sp)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Santa Tracker", color = Vanta.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    if (pos.phase == SantaRoute.Phase.FLYING || pos.phase == SantaRoute.Phase.DELIVERING) LiveBadge()
                }
                Text(headline(pos), color = Vanta.TextDim, fontSize = 13.sp, maxLines = 2)
            }
            Text("›", color = Vanta.Text, fontSize = 24.sp)
        }
    }
}
