package com.luxxcas.notilab.app.ui

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppContainer
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class AppEntry(val pkg: String, val label: String, val icon: ImageBitmap?)

fun toImageBitmap(pkg: String, pm: PackageManager): ImageBitmap? = runCatching {
    val info = pm.getApplicationInfo(pkg, 0)
    val drawable = pm.getApplicationIcon(info) ?: return@runCatching null
    val w = drawable.intrinsicWidth.coerceAtLeast(1)
    val h = drawable.intrinsicHeight.coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, w, h)
    drawable.draw(canvas)
    bmp.asImageBitmap()
}.getOrNull()

/** All user-installed apps with a launcher intent, cached for the composable lifetime. */
@Composable
fun rememberInstalledApps(): List<AppEntry> {
    val ctx = AppContainer.context ?: return emptyList()
    val pm = ctx.packageManager
    return remember {
        pm.getInstalledApplications(PackageManager.MATCH_UNINSTALLED_PACKAGES)
            .filter {
                it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0 &&
                    pm.getLaunchIntentForPackage(it.packageName) != null
            }
            .map { info ->
                val label = pm.getApplicationLabel(info)?.toString() ?: info.packageName
                AppEntry(info.packageName, label, toImageBitmap(info.packageName, pm))
            }
            .sortedBy { it.label }
    }
}

/**
 * A self-drawn checkbox circle + whole-row click target. Deliberately avoids Miuix Checkbox
 * inside a nested verticalScroll, where its pressable/triStateToggleable gesture can be swallowed
 * by the parent scroll container (the original "app page taps do nothing" bug).
 */
@Composable
private fun PickCircle(checked: Boolean) {
    val accent = MiuixTheme.colorScheme.primary
    val box = Modifier.size(24.dp).clip(CircleShape)
    if (checked) {
        Box(box.background(accent))
    } else {
        Box(box.border(2.dp, Color.Gray, CircleShape))
    }
}

/**
 * Multi-select app list for a rule's source packages.
 * @param selected current set of package names
 * @param onToggle called with (pkg, newCheckedState)
 */
@Composable
fun AppMultiSelect(
    selected: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    val apps = rememberInstalledApps()
    val listModifier = if (scrollable) modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                       else modifier.fillMaxWidth()
    Column(listModifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        apps.forEach { app ->
            val checked = app.pkg in selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(app.pkg, !checked) }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PickCircle(checked)
                app.icon?.let {
                    Image(it, contentDescription = null, modifier = Modifier.size(30.dp).padding(horizontal = 8.dp))
                }
                MText("${app.label}  (${app.pkg})", style = MiuixTheme.textStyles.body2)
            }
        }
    }
}
