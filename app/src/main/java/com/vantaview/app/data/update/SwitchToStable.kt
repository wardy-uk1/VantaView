// SPDX-License-Identifier: GPL-3.0-or-later
package com.vantaview.app.data.update

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * Going back from a test build to the normal version when the normal one is older (Settings › Updates).
 * Android only installs an older version once the app has been removed, which removes its settings too,
 * so the settings are saved to Downloads first, where they outlast the app and can be restored afterwards.
 */
object SwitchToStable {
    /** Saves [text] as [name] in Downloads. Returns false if it couldn't be written. */
    fun saveToDownloads(context: Context, name: String, text: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } ?: return false
        } else {
            // Android 9 and older (most Fire TVs): straight into the Downloads folder (needs the storage permission).
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
            File(dir, name).writeText(text)
        }
        true
    }.getOrDefault(false)

    /** Opens Android's "uninstall this app?" question for VantaView. */
    fun uninstall(context: Context): Boolean = runCatching {
        @Suppress("DEPRECATION")
        context.startActivity(
            Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess

    /** The permanent download link (it always gives the newest normal version). */
    const val LINK = "https://github.com/wardy-uk1/VantaView/releases/latest/download/VantaView.apk"
}
