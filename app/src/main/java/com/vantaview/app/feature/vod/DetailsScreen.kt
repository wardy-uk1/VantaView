// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.vantaview.app.feature.vod

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.vantaview.app.ui.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.vantaview.app.data.addon.Video
import com.vantaview.app.ui.FocusCard
import com.vantaview.app.ui.GradientButton
import com.vantaview.app.ui.Vanta

@Composable
fun DetailsScreen(
    onPlay: () -> Unit,
    onBack: () -> Unit,
    onOpenTitle: (com.vantaview.app.data.addon.MetaPreview) -> Unit = {},
    onPerson: (String) -> Unit = {},
    vm: DetailsViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var noYouTube by remember { mutableStateOf(false) }
    var episodeActions by remember { mutableStateOf<Video?>(null) }
    var comingInfo by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var trailerOn by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(!vm.playback.trailerSound) }
    LaunchedEffect(ui.meta?.trailer) {
        if (vm.playback.autoTrailers && ui.meta?.trailer != null) { kotlinx.coroutines.delay(20_000); trailerOn = true }
    }
    val watchedEps by vm.watchedEps.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.play.collect { onPlay() } }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { vm.refreshProgress() }

    val meta = ui.meta
    val name = meta?.name?.ifBlank { null } ?: vm.fallbackName
    val poster = meta?.poster ?: vm.fallbackPoster
    // Stremio's "other" titles with several videos are shown like a series (episodes to pick).
    val isSeries = vm.type == "series" || (vm.type == "other" && (meta?.videos?.size ?: 0) > 1)

    BoxWithConstraints(Modifier.fillMaxSize().background(Vanta.Bg)) {
        val wide = maxWidth >= 720.dp
        val yt = meta?.trailer
        val art = meta?.background ?: poster
        val logo = meta?.logo ?: vm.id.takeIf { it.startsWith("tt") }?.let { "https://images.metahub.space/logo/medium/$it/img" }
        val saved by vm.saved.collectAsStateWithLifecycle()

        // TVs and wide screens: a film's streams fill the side panel by themselves (as add-ons answer), as they
        // do again on coming back from the player.
        // (Not while Play is looking for a stream: starting the panel then cancelled the play.)
        LaunchedEffect(wide, meta != null, isSeries, ui.choice == null, ui.blocked, ui.finding == null) {
            if (wide && meta != null && !isSeries && ui.choice == null && !ui.blocked && ui.finding == null) vm.showStreams(null)
        }

        val titleBlock: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TitleLogo(logo, name, wide)
                val facts = listOfNotNull(meta?.year, meta?.runtime).joinToString("  ·  ")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    meta?.rating?.let { r ->
                        Text("IMDb $r", color = Color(0xFF1A1300), fontWeight = FontWeight.Black, fontSize = 13.sp,
                            modifier = Modifier.background(Color(0xFFF5C518), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    if (facts.isNotEmpty()) Text(facts, color = Color(0xE6FFFFFF), fontSize = 14.sp)
                }
                if (!meta?.genres.isNullOrEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    meta!!.genres.take(4).forEach { g ->
                        Text(g, color = Color(0xE6FFFFFF), fontSize = 12.sp,
                            modifier = Modifier.background(Color(0x33FFFFFF), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp))
                    }
                }
                // Films: when it would end if started now (or resumed, from where it was left), in this device's time.
                if (!isSeries) endsIfStarted(meta?.runtime, ui.progress?.takeIf { it.resumable }?.remainingMs)?.let {
                    Text(it, color = Vanta.Cyan, fontSize = 13.sp)
                }
                // Which of the provider's groups it's in, so the language or country is clear ("DE - FILME 2025/2026").
                meta?.group?.let { g -> Text(com.vantaview.app.ui.tr("In your playlist: {0}", g), color = Vanta.Cyan, fontSize = 13.sp) }
            }
        }

        val actions: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isSeries) vm.continueVideo()?.let { v ->
                        val p = ui.progress
                        val code = "S${v.season} E${v.episode}"
                        GradientButton(
                            when {
                                ui.finding == v.id -> "Finding streams…"
                                p != null && p.videoId == v.id && p.resumable -> "▶  Resume $code · ${minutesLeft(p.remainingMs)}"
                                else -> "▶  Play $code"
                            },
                            onClick = { vm.play(v, false) }, enabled = ui.finding == null,
                        )
                    }
                    if (!isSeries) {
                        val p = ui.progress?.takeIf { it.resumable }
                        GradientButton(
                            when {
                                ui.finding != null -> "Finding streams…"
                                p != null -> "▶  Resume · ${minutesLeft(p.remainingMs)}"
                                else -> "▶  Play"
                            },
                            onClick = { vm.play(null, false) }, enabled = ui.finding == null,
                        )
                        // On wide screens the streams are already in the side panel.
                        if (!wide) FocusCard(onClick = { vm.play(null, true) }) { Text("Choose stream", color = Vanta.Text) }
                    }
                    FocusCard(onClick = vm::toggleWatchlist, selected = saved.first) {
                        Text(if (saved.first) "✓ On Watchlist" else "+ Watchlist", color = if (saved.first) Vanta.Cyan else Vanta.Text)
                    }
                    FocusCard(onClick = vm::toggleWatched, selected = saved.second) {
                        Text(if (saved.second) "✓ Watched" else "Mark watched", color = if (saved.second) Vanta.Cyan else Vanta.Text)
                    }
                    yt?.let {
                        // Trailers are on YouTube: open the YouTube app, or the website if there's no app.
                        FocusCard(onClick = {
                            val app = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("vnd.youtube:$yt"))
                            val web = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=$yt"))
                            noYouTube = runCatching { context.startActivity(app) }.recoverCatching { context.startActivity(web) }.isFailure
                        }) { Text("▶ Trailer", color = Vanta.Text) }
                        if (trailerOn) FocusCard(onClick = { muted = !muted }) { Text(if (muted) "🔇 Unmute" else "🔊 Mute", color = Vanta.Text) }
                        if (trailerOn) FocusCard(onClick = { trailerOn = false }) { Text("■ Stop trailer", color = Vanta.Text) }
                    }
                }
                if (noYouTube) Text("There's no YouTube app or browser here to play the trailer.", color = Vanta.TextDim, fontSize = 13.sp)
                ui.message?.takeIf { ui.messageFor == null || wide }?.let { m -> Text(m, color = Vanta.Error) }
                if (ui.webLinks.isNotEmpty()) WebLinks(ui.webLinks)
            }
        }

        val about: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                meta?.description?.let { d -> Text(d, color = Vanta.Text, fontSize = 15.sp, lineHeight = 22.sp, maxLines = if (wide) 6 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis) }
                if (!meta?.director.isNullOrEmpty()) Text(com.vantaview.app.ui.tr("Director: {0}", meta!!.director.joinToString(", ")), color = Vanta.TextDim, fontSize = 14.sp)
                if (!meta?.cast.isNullOrEmpty()) {
                    if (vm.browse.hasTmdb) Column {
                        Text("Cast", color = Vanta.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        // Pick someone to see what else they're in.
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(meta!!.cast.take(15)) { person ->
                                FocusCard(onClick = { onPerson(person) }, shape = RoundedCornerShape(50)) { Text(person, color = Vanta.Text, fontSize = 14.sp) }
                            }
                        }
                    } else Text(com.vantaview.app.ui.tr("Cast: {0}", meta!!.cast.take(8).joinToString(", ")), color = Vanta.TextDim, fontSize = 14.sp)
                }
                if (ui.loading) Text("Loading details…", color = Vanta.TextDim)
                else if (meta == null) Text(
                    if (isSeries) "None of your add-ons has details for this title, so its episodes can't be listed. Cinemeta usually fills this in." else "None of your add-ons has details for this title.",
                    color = Vanta.TextDim,
                )
            }
        }

        val moreLike: @Composable () -> Unit = {
            if (ui.moreLike.isNotEmpty()) Column {
                Text("More like this", color = Vanta.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(ui.moreLike) { m -> PosterCard(m, onClick = { vm.openSimilar(m, onOpenTitle) }) }
                }
            }
        }

        // Seasons and episodes, as list items (the page on phones, the side panel on wide screens).
        val pad = Modifier.padding(horizontal = if (wide) 0.dp else 16.dp)
        val episodeItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            if (isSeries && meta != null) {
                val seasons = meta.videos.map { it.season }.distinct().sorted()
                if (seasons.size > 1 || ui.comingSeasons.isNotEmpty()) item(key = "seasons") {
                    LazyRow(pad, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seasons) { s ->
                            FocusCard(onClick = { vm.selectSeason(s) }, selected = ui.season == s, shape = RoundedCornerShape(50)) {
                                Text(if (s == 0) "Specials" else "Season $s", color = if (ui.season == s) Vanta.Cyan else Vanta.Text)
                            }
                        }
                        // Seasons announced but not out yet.
                        items(ui.comingSeasons.filter { (n, _) -> n !in seasons }) { (n, date) ->
                            FocusCard(onClick = { comingInfo = n to date }, shape = RoundedCornerShape(50)) {
                                Text("Season $n · Coming soon", color = Vanta.TextDim, maxLines = 1)
                            }
                        }
                    }
                }
                comingInfo?.let { (n, date) ->
                    item(key = "coming") {
                        Text(
                            (comingDate(date)?.let { com.vantaview.app.ui.tr("Season {0} is coming on {1}.", n, it) } ?: com.vantaview.app.ui.tr("Season {0} is coming (no date yet).", n)) +
                                " " + com.vantaview.app.ui.tr("Add the series to your Watchlist and Home will show a New episode badge when it starts."),
                            color = Vanta.Cyan, fontSize = 14.sp, modifier = pad,
                        )
                    }
                }
                val episodes = meta.videos.filter { ui.season == null || it.season == ui.season }
                if (episodes.isEmpty()) item(key = "none") { Text("No episodes listed.", color = Vanta.TextDim, modifier = pad) }
                items(episodes, key = { it.id }) { v ->
                    val p = ui.progress?.takeIf { it.videoId == v.id }
                    val note = when {
                        v.id in watchedEps -> "✓ Watched"
                        !episodeOut(v) -> comingDate(v.released)?.let { "Coming $it" } ?: "Coming soon"
                        p == null -> null
                        p.finished -> "✓ Watched"
                        p.resumable -> "Resume · ${minutesLeft(p.remainingMs)}"
                        else -> null
                    }
                    EpisodeRow(
                        v, finding = ui.finding == v.id, note = ui.message?.takeIf { ui.messageFor == v.id } ?: note,
                        problem = ui.messageFor == v.id && ui.message != null, compact = wide, modifier = pad,
                        // Settings › Playback › When you press Play: the list (in the side panel here), or the best stream.
                        onPlay = { if (wide && vm.playback.chooseStreams) vm.showStreams(v) else vm.play(v, false) },
                        onMore = { episodeActions = v },
                    )
                }
            }
        }

        if (wide) {
            // The artwork fills the page (or the trailer, after 20 seconds), darkened on the left for the writing.
            if (art != null) AsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (trailerOn && yt != null) TrailerView(yt, muted, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Vanta.Bg.copy(alpha = 0.97f), 0.45f to Vanta.Bg.copy(alpha = 0.8f), 0.75f to Vanta.Bg.copy(alpha = 0.35f), 1f to Vanta.Bg.copy(alpha = 0.55f))))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Vanta.Bg.copy(alpha = 0.9f))))
            Row(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                LazyColumn(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item { FocusCard(onClick = onBack) { Text("‹ Back", color = Vanta.Text) } }
                    if (ui.blocked) {
                        item { Text("This title isn't available on a Kids profile.", color = Vanta.Text, fontSize = 18.sp) }
                        return@LazyColumn
                    }
                    item { titleBlock() }
                    item { actions() }
                    item { about() }
                    item { moreLike() }
                }
                if (!ui.blocked) Column(
                    Modifier.width(400.dp).fillMaxSize().clip(RoundedCornerShape(18.dp)).background(Vanta.Panel.copy(alpha = 0.88f)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val c = ui.choice?.takeIf { it.inPanel }
                    // A series: its episodes, or the streams of the one picked (with the way back to the list).
                    if (isSeries && c?.video != null) {
                        FocusCard(onClick = vm::closeStreams) { Text("‹ Episodes", color = Vanta.Text) }
                        Text(c.subtitle ?: "", color = Vanta.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    } else Text(if (isSeries) "Episodes" else "Streams", color = Vanta.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isSeries && c?.video == null) episodeItems()
                        else if (c != null) {
                            streamRows(c.streams, null, c.loading) { i -> vm.pick(i) }
                            if (!c.loading && c.streams.isEmpty()) item {
                                Text(ui.message ?: "Your add-ons found no playable streams.", color = Vanta.TextDim, fontSize = 14.sp)
                            }
                        } else if (!isSeries && meta == null && !ui.loading) item {
                            Text("None of your add-ons has details for this title.", color = Vanta.TextDim, fontSize = 14.sp)
                        }
                    }
                }
            }
        } else {
            // Phones: big artwork at the top with the title's logo over it, then everything in one list.
            val headerH = 300.dp
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Box(Modifier.fillMaxWidth().height(headerH)) {
                        if (art != null) AsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        if (trailerOn && yt != null) TrailerView(yt, muted, Modifier.fillMaxSize())
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x6607080F), 0.45f to Color.Transparent, 1f to Vanta.Bg)))
                        FocusCard(onClick = onBack, modifier = Modifier.padding(12.dp)) { Text("‹ Back", color = Vanta.Text) }
                        if (!ui.blocked) Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp)) { titleBlock() }
                    }
                }
                if (ui.blocked) {
                    item { Text("This title isn't available on a Kids profile.", color = Vanta.Text, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 16.dp)) }
                    return@LazyColumn
                }
                item { Box(Modifier.padding(horizontal = 16.dp)) { actions() } }
                item { Box(Modifier.padding(horizontal = 16.dp)) { about() } }
                episodeItems()
                item { Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) { moreLike() } }
            }
        }
    }

    val wideNow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 720
    episodeActions?.let { v ->
        EpisodeActionsDialog(
            v,
            watched = watchedEps.let { vm.isEpisodeWatched(v) },
            seasonWatched = watchedEps.let { vm.isSeasonWatched(v.season) },
            onWatched = { vm.setEpisodeWatched(v, it) },
            onSeasonWatched = { vm.setSeasonWatched(v.season, it) },
            // Wide screens: the episode's streams go in the side panel.
            onChooseStream = { episodeActions = null; if (wideNow) vm.showStreams(v) else vm.play(v, true) },
            onDismiss = { episodeActions = null },
        )
    }

    ui.choice?.takeIf { !(it.inPanel && wideNow) }?.let { c ->
        StreamListDialog(
            title = listOfNotNull(c.title, c.subtitle).joinToString(" · "),
            streams = c.streams, current = null, onPick = { i -> vm.pick(i); if (c.inPanel) vm.dismissChoice() }, onDismiss = vm::dismissChoice, loading = c.loading,
        )
    }
}

@Composable
private fun EpisodeRow(v: Video, finding: Boolean, note: String?, problem: Boolean = false, compact: Boolean = false, modifier: Modifier = Modifier, onPlay: () -> Unit, onMore: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FocusCard(onClick = onPlay, onLongClick = onMore, modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = if (compact) 96.dp else 112.dp, height = if (compact) 54.dp else 63.dp).clip(RoundedCornerShape(8.dp)).background(Vanta.Bg)) {
                    if (v.thumbnail != null) AsyncImage(model = v.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${v.episode}. ${v.title.ifBlank { "Episode ${v.episode}" }}",
                        color = Vanta.Text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            finding -> "Finding streams…"
                            note != null -> note
                            else -> v.overview ?: v.released?.take(10) ?: ""
                        },
                        color = if (problem) Vanta.Error else if (finding || note != null) Vanta.Cyan else Vanta.TextDim, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        FocusCard(onClick = onMore, padding = PaddingValues(12.dp), contentAlignment = Alignment.Center) {
            // Watched for this episode or its season, or choose a stream.
            Text("⋯", color = Vanta.Text, fontSize = 18.sp, modifier = Modifier.semantics { contentDescription = "More for this episode" })
        }
    }
}

/** A YouTube trailer in YouTube's own embedded player, without controls, behind the page header. */
@Composable
private fun TrailerView(videoId: String, muted: Boolean, modifier: Modifier) {
    val html = """
        <html style="height:100%"><body style="margin:0;height:100%;background:#000;overflow:hidden">
        <iframe style="position:absolute;top:0;left:0;width:100%;height:100%;border:0" allow="autoplay; encrypted-media"
          src="https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&mute=${if (muted) 1 else 0}&controls=0&loop=1&playlist=$videoId&rel=0&playsinline=1&modestbranding=1"></iframe>
        </body></html>
    """.trimIndent()
    androidx.compose.runtime.key(muted) {
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                android.webkit.WebView(ctx).apply {
                    isFocusable = false
                    isFocusableInTouchMode = false
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    // Android's web view only draws HTML5 video (not just its sound) with a chrome client.
                    webChromeClient = android.webkit.WebChromeClient()
                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    // YouTube's embedded player needs a web address to play from.
                    loadDataWithBaseURL("https://www.youtube-nocookie.com", html, "text/html", "utf-8", null)
                }
            },
            onRelease = { it.destroy() },
            modifier = modifier,
        )
    }
}

/** An episode that has aired (or has no date). */
private fun episodeOut(v: Video): Boolean =
    v.released == null || runCatching { java.time.Instant.parse(v.released) <= java.time.Instant.now() }.getOrDefault(true)

/** "2027-03-12…" as "12 March 2027". */
private fun comingDate(s: String?): String? = runCatching {
    java.time.LocalDate.parse(s!!.take(10)).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", com.vantaview.app.ui.I18n.locale))
}.getOrNull()

fun minutesLeft(ms: Long): String {
    val m = (ms / 60_000).coerceAtLeast(1)
    return if (m >= 60) "${m / 60} h ${m % 60} min left" else "$m min left"
}

/** "Open in browser" for the web pages an add-on offered instead of a stream. */
@kotlin.OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun WebLinks(links: List<Pair<String, String>>) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var noBrowser by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        Text("These pages belong to the add-on, not VantaView.", color = Vanta.TextDim, fontSize = 13.sp)
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            links.forEach { (label, url) ->
                com.vantaview.app.ui.FocusCard(onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure { noBrowser = true }
                }) {
                    Text(com.vantaview.app.ui.tr("Open in browser · {0}", label), color = Vanta.Text, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
        if (noBrowser) Text("This device has no web browser to open it with.", color = Vanta.Error, fontSize = 13.sp)
    }
}

/** "Ends at 22:41 if you start now" (or "if you carry on now", for a film part watched), from a runtime like "1h 47m" or "107 min". */
@Composable
private fun endsIfStarted(runtime: String?, remainingMs: Long?): String? {
    val context = androidx.compose.ui.platform.LocalContext.current
    val minutes = remainingMs?.let { it / 60_000 } ?: runtime?.let { r ->
        val h = Regex("(\\d+)\\s*h").find(r)?.groupValues?.get(1)?.toLongOrNull() ?: 0
        val m = Regex("(\\d+)\\s*m").find(r)?.groupValues?.get(1)?.toLongOrNull() ?: 0
        (h * 60 + m).takeIf { it > 0 }
    } ?: return null
    var now by androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); now = System.currentTimeMillis() } }
    val fmt = java.text.SimpleDateFormat(if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", com.vantaview.app.ui.I18n.locale)
    val at = fmt.format(java.util.Date(now + minutes * 60_000))
    return if (remainingMs != null) com.vantaview.app.ui.tr("Ends at {0} if you carry on now", at) else com.vantaview.app.ui.tr("Ends at {0} if you start now", at)
}

/** The title's logo when there is one (as on film and series pages elsewhere), or its name in big letters. */
@Composable
private fun TitleLogo(logo: String?, name: String, wide: Boolean) {
    var failed by remember(logo) { mutableStateOf(logo == null) }
    if (!failed) AsyncImage(
        model = logo, contentDescription = name, contentScale = ContentScale.Fit, alignment = Alignment.CenterStart,
        onError = { failed = true },
        modifier = Modifier.fillMaxWidth(if (wide) 0.75f else 0.7f).height(if (wide) 110.dp else 80.dp),
    ) else Text(name, color = Color.White, fontSize = if (wide) 34.sp else 26.sp, fontWeight = FontWeight.Black, maxLines = 3, overflow = TextOverflow.Ellipsis)
}
