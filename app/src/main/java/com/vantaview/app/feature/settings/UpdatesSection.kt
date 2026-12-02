// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app.feature.settings

import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import com.vantaview.app.ui.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.vantaview.app.BuildConfig
import com.vantaview.app.data.update.UpdateInfo
import com.vantaview.app.data.update.UpdateManager
import com.vantaview.app.data.update.UpdateState
import com.vantaview.app.ui.FocusCard
import com.vantaview.app.ui.GradientButton
import com.vantaview.app.ui.Vanta
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Settings › Updates. */
@Composable
fun UpdatesSection(m: UpdateManager) {
    val state by m.state.collectAsState()
    var test by remember { mutableStateOf(m.testBuilds) }
    val fmt = SimpleDateFormat("EEE d MMM, HH:mm", com.vantaview.app.ui.I18n.locale)

    Section("This version") {
        Text("VantaView ${BuildConfig.VERSION_NAME}", color = Vanta.Text, fontSize = 16.sp)
        Text("Build ${BuildConfig.VERSION_CODE}", color = Vanta.TextDim, fontSize = 13.sp)
        Text(
            "VantaView checks for a new version every time it starts.",
            color = Vanta.TextDim, fontSize = 13.sp,
        )
        when (val s = state) {
            UpdateState.Checking -> Text("Checking…", color = Vanta.Cyan)
            is UpdateState.UpToDate -> Text("Up to date. Checked ${fmt.format(Date(s.at))}.", color = Vanta.Cyan)
            is UpdateState.Failed -> Text(s.message, color = Vanta.Error)
            else -> if (m.lastCheck > 0 && s == UpdateState.Idle) {
                Text("Last checked ${fmt.format(Date(m.lastCheck))}.", color = Vanta.TextDim, fontSize = 13.sp)
            }
        }
        // Kept in place while downloading (doing nothing then), so nothing on the page moves under the remote.
        FocusCard(onClick = { if (state !is UpdateState.Downloading) m.checkNow() }) { Text("Check now", color = Vanta.Text) }
    }

    // One card for "available" and "downloading", so pressing Update now on a TV keeps the remote on it
    // (two separate cards swapped places, focus fell back to the top of Settings).
    val card = (state as? UpdateState.Available)?.info?.let { it to null }
        ?: (state as? UpdateState.Downloading)?.let { it.info to it.percent }
    card?.let { (info, percent) -> UpdateCard(info, percent, m) }
    // Test builds switched off on a test build newer than the normal version: the way back to it.
    m.switchTo.collectAsState().value?.let { SwitchToStableCard(it) }
    (state as? UpdateState.NeedsPermission)?.let { s ->
        Section("Allow VantaView to install updates", alwaysOpen = true) {
            var noPage by remember { mutableStateOf(false) }
            Text(
                if (m.isFireTv || noPage)
                    "On Fire TV: Settings › My Fire TV › Developer options › Install unknown apps › VantaView: On. " +
                        "(On some Fire TVs: Settings › Applications › Install unknown apps.) Then come back and press Update now."
                else "Android needs you to allow VantaView to install apps. Turn on \"Allow from this source\", come back, then press Update now again.",
                color = Vanta.TextDim, fontSize = 14.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!m.isFireTv) GradientButton("Open the setting", onClick = { noPage = !m.openInstallPermission() })
                FocusCard(onClick = { m.install(s.info) }) { Text("Update now", color = Vanta.Text) }
            }
        }
    }

    Section("What's new") {
        var show by remember { mutableStateOf(m.showWhatsNew) }
        var preview by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Show what's new after an update", color = Vanta.Text)
                Text("A short list of changes the first time VantaView opens after updating.", color = Vanta.TextDim, fontSize = 13.sp)
            }
            Switch(checked = show, onCheckedChange = { show = it; m.showWhatsNew = it })
        }
        com.vantaview.app.ui.FocusCard(onClick = { preview = true }) { Text("See what's new in this version", color = Vanta.Text) }
        if (preview) WhatsNewDialog(m.bundledWhatsNew(), onClose = { preview = false })
    }

    Section("Test builds") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Offer test builds", color = Vanta.Text)
                Text(
                    "Also offer the newest test build from GitHub. They have the latest changes but may have bugs.",
                    color = Vanta.TextDim, fontSize = 13.sp,
                )
            }
            Switch(checked = test, onCheckedChange = { test = it; m.testBuilds = it; m.checkNow() })
        }
    }
}

@Composable
private fun UpdateCard(info: UpdateInfo, percent: Int?, m: UpdateManager) {
    Section("${info.name} is available", alwaysOpen = true) {
        if (info.size > 0) Text("%.1f MB".format(Locale.UK, info.size / 1_048_576.0), color = Vanta.TextDim, fontSize = 13.sp)
        if (info.notes.isNotBlank()) {
            Text("What's new", color = Vanta.Text, fontWeight = FontWeight.Bold)
            Text(info.notes, color = Vanta.TextDim, fontSize = 14.sp, lineHeight = 20.sp)
        }
        // The same button throughout: "Update now", then the download's progress in its place, so a TV
        // remote's focus stays on it.
        FocusCard(onClick = { if (percent == null) m.install(info) }, modifier = Modifier.fillMaxWidth()) {
            if (percent == null) {
                Text("Update now", color = Vanta.Cyan, fontWeight = FontWeight.Bold)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Downloading… $percent%", color = Vanta.Cyan)
                    LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        Text(
            if (percent == null) "Android asks you to confirm before installing. Your profiles, playlists and settings stay."
            else "Android's installer opens when it's done.",
            color = Vanta.TextDim, fontSize = 13.sp,
        )
    }
}

/** The update notice shown on launch. */
@Composable
fun UpdateNotice(info: UpdateInfo, m: UpdateManager, onSettings: () -> Unit) {
    val state by m.state.collectAsState()
    val downloading = state as? UpdateState.Downloading
    AlertDialog(
        onDismissRequest = { if (downloading == null) m.later(info) },
        containerColor = Vanta.Panel,
        title = { Text("${info.name} is available", color = Vanta.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (info.notes.isNotBlank()) {
                    Text("What's new", color = Vanta.Text, fontWeight = FontWeight.Bold)
                    Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                        Text(info.notes, color = Vanta.TextDim, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
                when {
                    downloading != null -> {
                        Text("Downloading… ${downloading.percent}%", color = Vanta.Cyan)
                        LinearProgressIndicator(progress = { downloading.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                    state is UpdateState.NeedsPermission -> Text(
                        "Android needs you to allow VantaView to install apps first. Settings › Updates shows how.",
                        color = Vanta.Error, fontSize = 13.sp,
                    )
                    state is UpdateState.Failed -> Text((state as UpdateState.Failed).message, color = Vanta.Error, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            if (state is UpdateState.NeedsPermission) GradientButton("Open Settings", onClick = { m.dismissNotice(); onSettings() })
            else if (downloading == null) GradientButton("Update now", onClick = { m.install(info) })
        },
        dismissButton = { if (downloading == null) TextButton(onClick = { m.later(info) }) { Text("Later") } },
    )
}

/** The "What's new" pop-up: this version's changes as short bullets. */
@Composable
fun WhatsNewDialog(bullets: List<String>, onClose: () -> Unit, onTurnOff: (() -> Unit)? = null) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        containerColor = Vanta.Panel,
        title = { Text("What's new in VantaView ${com.vantaview.app.BuildConfig.VERSION_NAME}", color = Vanta.Text) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(
                Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (bullets.isEmpty()) item { Text("Nothing listed for this version.", color = Vanta.TextDim) }
                items(bullets.size) { i ->
                    Row {
                        Text("•  ", color = Vanta.Cyan, fontSize = 15.sp)
                        Text(bullets[i], color = Vanta.Text, fontSize = 15.sp, lineHeight = 21.sp)
                    }
                }
            }
        },
        confirmButton = { com.vantaview.app.ui.GradientButton("Got it", onClick = onClose) },
        dismissButton = onTurnOff?.let { off -> { androidx.compose.material3.TextButton(onClick = off) { Text("Don't show again") } } },
    )
}

/**
 * Going back to the normal version from a newer test build. Android only installs an older version after the
 * app is removed (which removes its settings), so the settings are saved to Downloads first.
 */
@Composable
private fun SwitchToStableCard(info: UpdateInfo) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val backup = remember {
        dagger.hilt.android.EntryPointAccessors.fromApplication(context.applicationContext, SwitchEntry::class.java).backup()
    }
    var saved by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    fun save() = scope.launch {
        val name = "VantaView-settings-" + backup.stamp() + ".vvbackup"
        // With a password, playlist logins and debrid keys come along too (locked with it).
        val text = runCatching { backup.build(password.ifEmpty { null }) }.getOrNull()
        val ok = text != null && kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.vantaview.app.data.update.SwitchToStable.saveToDownloads(context, name, text)
        }
        if (ok) { saved = name; failed = false } else failed = true
    }
    // Android 9 and older ask for permission to write to Downloads.
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) save() else failed = true }

    Section(com.vantaview.app.ui.tr("Go back to the normal version ({0})", info.name), alwaysOpen = true) {
        Text(
            "You're on a test build that's newer than the latest normal version. Android only installs an older " +
                "version after the app is removed, which also removes its settings, so save them first.",
            color = Vanta.TextDim, fontSize = 14.sp,
        )
        Text("1. Save your settings to Downloads", color = Vanta.Text, fontWeight = FontWeight.Bold)
        com.vantaview.app.ui.OutlinedTextField(
            value = password, onValueChange = { password = it }, singleLine = true,
            label = { Text("Password (optional)") }, modifier = Modifier.fillMaxWidth(),
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
        )
        Text("With a password, your playlist logins and debrid keys are saved too, locked with it. Without one, you'll type the logins in again.", color = Vanta.TextDim, fontSize = 13.sp)
        GradientButton(if (saved == null) "Save my settings" else "Save again", onClick = {
            if (android.os.Build.VERSION.SDK_INT < 29) ask.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) else save()
        })
        saved?.let { Text(com.vantaview.app.ui.tr("Saved to Downloads as {0}", it), color = Vanta.Cyan, fontSize = 14.sp) }
        if (failed) Text("Your settings couldn't be saved to Downloads, so don't remove VantaView yet.", color = Vanta.Error, fontSize = 14.sp)
        Text("2. Remove this test build", color = Vanta.Text, fontWeight = FontWeight.Bold)
        FocusCard(onClick = { if (saved != null) com.vantaview.app.data.update.SwitchToStable.uninstall(context) }, selected = saved != null) {
            Text(if (saved != null) "Remove VantaView" else "Save your settings first", color = if (saved != null) Vanta.Text else Vanta.TextDim)
        }
        Text("3. Install VantaView again", color = Vanta.Text, fontWeight = FontWeight.Bold)
        Text(
            com.vantaview.app.ui.tr("Use the usual link or Downloader code: it always gives the normal version. {0}", com.vantaview.app.data.update.SwitchToStable.LINK),
            color = Vanta.TextDim, fontSize = 14.sp,
        )
        Text("4. Put your settings back", color = Vanta.Text, fontWeight = FontWeight.Bold)
        Text(
            "Open VantaView, go to Settings › Backup and restore › Restore from a file, and pick the settings file from Downloads (and type the password, if you set one).",
            color = Vanta.TextDim, fontSize = 14.sp,
        )
    }
}

@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
internal interface SwitchEntry {
    fun backup(): com.vantaview.app.data.backup.BackupManager
}
