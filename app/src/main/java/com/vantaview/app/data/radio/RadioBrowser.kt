// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app.data.radio

import com.vantaview.app.data.country.CountryDetect
import com.vantaview.app.data.db.CategoryEntity
import com.vantaview.app.data.db.ChannelEntity
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

/**
 * Free radio from Radio Browser (radio-browser.info): an open, community-run list of internet radio stations,
 * free to use with no key; its station data is public domain. Only added when the user asks, and loaded from
 * Radio Browser each time (never bundled). The most-listened stations that are working come first.
 */
object RadioBrowser {
    /** How many stations to load: the most popular working ones, from every country. */
    const val LIMIT = 10_000

    /** A remote id prefix, so a play can be counted on Radio Browser (as it asks apps to). */
    const val PREFIX = "rb:"

    private val fallback = listOf("de1.api.radio-browser.info", "fi1.api.radio-browser.info", "de2.api.radio-browser.info")
    @Volatile private var server: String? = null

    data class Station(val uuid: String, val name: String, val url: String, val favicon: String?, val countryCode: String, val hls: Boolean)

    /** Radio Browser's own servers, in a random order (it asks apps to pick one this way rather than use a fixed one). */
    private fun servers(http: OkHttpClient, ua: String): List<String> = runCatching {
        val req = Request.Builder().url("https://all.api.radio-browser.info/json/servers").header("User-Agent", ua).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return@use emptyList()
            val a = org.json.JSONArray(r.body?.string().orEmpty())
            (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("name")?.ifBlank { null } }.distinct()
        }
    }.getOrDefault(emptyList()).ifEmpty { fallback }.shuffled()

    /** Downloads the stations, reading them as they arrive so a big list fits in a TV's memory. */
    fun stations(http: OkHttpClient, ua: String): List<Station> {
        var last: Exception? = null
        for (host in listOfNotNull(server) + servers(http, ua)) {
            try {
                val url = "https://$host/json/stations/search?hidebroken=true&order=clickcount&reverse=true&limit=$LIMIT"
                val req = Request.Builder().url(url).header("User-Agent", ua).build()
                val list = http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) throw IllegalStateException("Radio Browser answered with error ${r.code}")
                    read(android.util.JsonReader(r.body!!.charStream()))
                }
                if (list.isEmpty()) throw IllegalStateException("Radio Browser sent no stations")
                server = host
                return list
            } catch (e: Exception) {
                last = e
            }
        }
        throw last ?: IllegalStateException("Could not reach Radio Browser")
    }

    private fun read(j: android.util.JsonReader): List<Station> {
        val out = ArrayList<Station>(LIMIT)
        j.beginArray()
        while (j.hasNext()) {
            var uuid = ""; var name = ""; var url = ""; var resolved = ""; var icon = ""; var cc = ""; var hls = false
            j.beginObject()
            while (j.hasNext()) {
                val key = j.nextName()
                if (j.peek() == android.util.JsonToken.NULL) { j.skipValue(); continue }
                when (key) {
                    "stationuuid" -> uuid = j.nextString()
                    "name" -> name = j.nextString()
                    "url" -> url = j.nextString()
                    "url_resolved" -> resolved = j.nextString()
                    "favicon" -> icon = j.nextString()
                    "countrycode" -> cc = j.nextString()
                    "hls" -> hls = runCatching { j.nextInt() == 1 }.getOrDefault(false)
                    else -> j.skipValue()
                }
            }
            j.endObject()
            station(uuid, name, resolved.ifBlank { url }, icon, cc, hls)?.let(out::add)
        }
        j.endArray()
        return out
    }

    /** One station, cleaned up; null when it has no name or address. */
    fun station(uuid: String, name: String, url: String, favicon: String, countryCode: String, hls: Boolean): Station? {
        val n = name.trim().replace(Regex("\\s+"), " ")
        val u = url.trim()
        if (uuid.isBlank() || n.isEmpty() || !(u.startsWith("http://", true) || u.startsWith("https://", true))) return null
        return Station(uuid, n, u, favicon.trim().takeIf { it.startsWith("http", true) }, countryCode.trim().uppercase(), hls)
    }

    /** The stations as Live TV radio stations, grouped by country (this device's country first). */
    fun toChannels(providerId: Long, stations: List<Station>, device: String? = Locale.getDefault().country): Pair<List<CategoryEntity>, List<ChannelEntity>> {
        val byCountry = stations.groupBy { it.countryCode.ifBlank { "ZZ" } }
        val order = byCountry.keys.sortedWith(compareBy<String>({ if (it.equals(device, true)) 0 else 1 }, { -byCountry.getValue(it).size }))
        val cats = order.mapIndexed { i, cc ->
            CategoryEntity(providerId = providerId, remoteId = cc, name = countryName(cc), position = i)
        }
        var n = 0
        val channels = order.flatMap { cc ->
            val code = if (cc == "ZZ") CountryDetect.OTHER else CountryDetect.deviceCountry(Locale("", cc)) ?: CountryDetect.OTHER
            byCountry.getValue(cc).map { s ->
                n++
                ChannelEntity(
                    providerId = providerId, remoteId = PREFIX + s.uuid, name = s.name, sortKey = s.name.lowercase(),
                    number = n, logo = s.favicon, categoryRemoteId = cc, streamUrl = s.url, country = code, isRadio = true,
                )
            }
        }
        return cats to channels
    }

    fun countryName(cc: String): String =
        if (cc == "ZZ") "Other stations" else Locale("", cc).getDisplayCountry(Locale.getDefault()).ifBlank { cc }

    /** Tells Radio Browser a station was played (it asks apps to, so popular stations rank higher). Best effort. */
    fun countPlay(http: OkHttpClient, ua: String, remoteId: String) {
        if (!remoteId.startsWith(PREFIX)) return
        val host = server ?: fallback.first()
        runCatching {
            val req = Request.Builder().url("https://$host/json/url/${remoteId.removePrefix(PREFIX)}").header("User-Agent", ua).build()
            http.newCall(req).execute().close()
        }
    }
}
