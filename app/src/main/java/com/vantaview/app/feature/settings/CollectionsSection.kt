// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vantaview.app.data.addon.CatalogRef
import com.vantaview.app.data.collections.Collection
import com.vantaview.app.ui.FocusCard
import com.vantaview.app.ui.GradientButton
import com.vantaview.app.ui.Text
import com.vantaview.app.ui.Vanta

/** Settings › Collections: rows of your own, mixing catalogues from several add-ons. */
@Composable
fun CollectionsSection() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember {
        dagger.hilt.android.EntryPointAccessors.fromApplication(context.applicationContext, CollectionsEntry::class.java).collections()
    }
    val all by store.all.collectAsState()
    var choices by remember { mutableStateOf<List<CatalogRef>>(emptyList()) }
    LaunchedEffect(Unit) { choices = runCatching { store.choices() }.getOrDefault(emptyList()) }
    var editing by remember { mutableStateOf<Collection?>(null) }

    Section("Collections", alwaysOpen = true) {
        Text(
            "Make rows of your own from the catalogues of several add-ons, like \"Friday films\" or \"Kids' favourites\". They show on Home, and on Movies and TV Series.",
            color = Vanta.TextDim, fontSize = 13.sp,
        )
        all.forEachIndexed { i, c ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusCard(onClick = { editing = c }, modifier = Modifier.weight(1f)) {
                    Column {
                        Text(c.name, color = Vanta.Text, fontWeight = FontWeight.Bold)
                        Text(com.vantaview.app.ui.tr("{0} catalogues", c.rows.size), color = Vanta.TextDim, fontSize = 12.sp)
                    }
                }
                if (i > 0) FocusCard(onClick = { store.move(c.id, -1) }) { Text("▲", color = Vanta.Text) }
                if (i < all.lastIndex) FocusCard(onClick = { store.move(c.id, 1) }) { Text("▼", color = Vanta.Text) }
            }
        }
        GradientButton("+  New collection", onClick = { editing = Collection(java.util.UUID.randomUUID().toString(), "", emptyList()) })
        if (choices.isEmpty()) Text("Install an add-on with catalogues (on the Sources page) to make a collection.", color = Vanta.TextDim, fontSize = 13.sp)
    }

    editing?.let { c ->
        var name by remember(c.id) { mutableStateOf(c.name) }
        var picked by remember(c.id) { mutableStateOf(c.rows.toSet()) }
        val isNew = all.none { it.id == c.id }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editing = null }, containerColor = Vanta.DialogBg,
            title = { Text(if (isNew) "New collection" else "Edit collection", color = Vanta.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.vantaview.app.ui.OutlinedTextField(
                        value = name, onValueChange = { name = it.take(40) }, singleLine = true,
                        label = { Text("Name") }, modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Catalogues to mix", color = Vanta.Text, fontWeight = FontWeight.Bold)
                    LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(choices, key = { it.key }) { r ->
                            val on = r.key in picked
                            FocusCard(onClick = { picked = if (on) picked - r.key else picked + r.key }, selected = on, modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (on) "☑ " else "☐ ", color = if (on) Vanta.Cyan else Vanta.Text)
                                    Column {
                                        Text(r.catalog.name.ifBlank { r.title }, color = Vanta.Text, maxLines = 1)
                                        Text(
                                            (if (r.catalog.type == "series") com.vantaview.app.ui.tr("Series") else com.vantaview.app.ui.tr("Movies")) + " · " + r.addon.manifest.name,
                                            color = Vanta.TextDim, fontSize = 12.sp, maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    enabled = name.isNotBlank() && picked.isNotEmpty(),
                    onClick = { store.save(c.copy(name = name.trim(), rows = choices.map { it.key }.filter { it in picked })); editing = null },
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (!isNew) androidx.compose.material3.TextButton(onClick = { store.delete(c.id); editing = null }) { Text("Delete", color = Vanta.Error) }
                    androidx.compose.material3.TextButton(onClick = { editing = null }) { Text("Cancel") }
                }
            },
        )
    }
}

@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
internal interface CollectionsEntry {
    fun collections(): com.vantaview.app.data.collections.Collections
}
