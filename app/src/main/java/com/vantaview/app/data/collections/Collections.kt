// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app.data.collections

import android.content.Context
import com.vantaview.app.data.addon.AddonRepository
import com.vantaview.app.data.addon.CatalogRef
import com.vantaview.app.data.addon.MetaPreview
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** A row of your own: titles from several add-on catalogues mixed together ("Friday films", "Kids' favourites"). */
data class Collection(val id: String, val name: String, val rows: List<String>)

/**
 * Your collections (Settings › Collections), shown as rows on Home and on Movies and TV Series. Each collection
 * keeps the keys of the catalogues it mixes ([CatalogRef.key]); a catalogue whose add-on was removed is skipped.
 */
@Singleton
class Collections @Inject constructor(
    @ApplicationContext context: Context,
    private val addons: AddonRepository,
) {
    private val sp = context.getSharedPreferences("collections", Context.MODE_PRIVATE)
    private val _all = MutableStateFlow(read())
    val all: StateFlow<List<Collection>> = _all

    private fun read(): List<Collection> = runCatching {
        val a = JSONArray(sp.getString("all", "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val rows = o.getJSONArray("rows")
            Collection(o.getString("id"), o.getString("name"), (0 until rows.length()).map { rows.getString(it) })
        }
    }.getOrDefault(emptyList())

    private fun write(list: List<Collection>) {
        val a = JSONArray()
        list.forEach { c -> a.put(JSONObject().put("id", c.id).put("name", c.name).put("rows", JSONArray(c.rows))) }
        sp.edit().putString("all", a.toString()).apply()
        _all.value = list
    }

    fun save(c: Collection) = write(_all.value.filter { it.id != c.id } + c)

    fun delete(id: String) = write(_all.value.filter { it.id != id })

    fun move(id: String, by: Int) {
        val l = _all.value.toMutableList()
        val i = l.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        val j = (i + by).coerceIn(0, l.lastIndex)
        l.add(j, l.removeAt(i))
        write(l)
    }

    /** Every catalogue that can go in a collection: films, then series. */
    suspend fun choices(): List<CatalogRef> = addons.catalogs("movie") + addons.catalogs("series")

    /**
     * The titles of [c], taking turns from each catalogue so one doesn't crowd out the rest. With [type], only that
     * type's catalogues (for Movies or TV Series).
     */
    suspend fun titles(c: Collection, type: String? = null): List<MetaPreview> = coroutineScope {
        val refs = choices().filter { it.key in c.rows && (type == null || it.catalog.type == type) }
        val lists = refs.map { r -> async { runCatching { addons.loadCatalog(r) }.getOrDefault(emptyList()) } }.awaitAll()
        val mixed = mutableListOf<MetaPreview>()
        val longest = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until longest) lists.forEach { l -> l.getOrNull(i)?.let(mixed::add) }
        mixed.distinctBy { it.id }.take(60)
    }
}
