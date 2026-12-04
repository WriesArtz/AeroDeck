package com.droiddeck.launcher.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droiddeck.launcher.HomeApp
import com.droiddeck.launcher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val LIBRARY_NATIVE = "native"

internal object NativeApps {
    const val GAMES = "games"
    const val APPS = "apps"

    var games by mutableStateOf(emptySet<String>())
        private set
    var apps by mutableStateOf(emptySet<String>())
        private set

    private var loaded = false
    private fun prefs(context: Context) = context.getSharedPreferences("native_apps", Context.MODE_PRIVATE)

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        games = prefs(context).getStringSet(GAMES, emptySet()).orEmpty().toSet()
        apps = prefs(context).getStringSet(APPS, emptySet()).orEmpty().toSet()
    }

    fun keys(kind: String): Set<String> = if (kind == GAMES) games else apps

    fun toggle(context: Context, kind: String, key: String) {
        load(context)
        val current = keys(kind)
        val next = if (key in current) current - key else current + key
        if (kind == GAMES) games = next else apps = next
        prefs(context).edit().putStringSet(kind, next).apply()
    }

    @Volatile
    private var cache: List<HomeApp.LaunchableApp>? = null

    suspend fun installed(context: Context, fresh: Boolean = false): List<HomeApp.LaunchableApp> {
        cache?.takeIf { !fresh }?.let { return it }
        val app = context.applicationContext
        return withContext(Dispatchers.IO) { HomeApp.launchableApps(app) }.also { cache = it }
    }
}

@Composable
internal fun rememberNativeApps(kind: String): List<HomeApp.LaunchableApp> {
    val ctx = LocalContext.current
    remember { NativeApps.load(ctx); true }
    val all by produceState<List<HomeApp.LaunchableApp>>(emptyList()) { value = NativeApps.installed(ctx) }
    val keys = NativeApps.keys(kind)
    return remember(all, keys) { all.filter { it.key in keys } }
}

@Composable
internal fun NativeAppPicker(kind: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    remember { NativeApps.load(ctx); true }
    val shown = rememberShown(onDismiss)
    val close = { shown.targetState = false }
    val all by produceState<List<HomeApp.LaunchableApp>?>(null) { value = NativeApps.installed(ctx, fresh = true) }
    var query by rememberSaveable { mutableStateOf("") }
    val chosen = NativeApps.keys(kind)
    val q = query.trim().lowercase()
    val list = all?.filter { q.isEmpty() || it.label.lowercase().contains(q) }.orEmpty()
    AppDialog(shown, close, "nativeApps", wide = false) {
        DialogHeader(
            stringResource(if (kind == NativeApps.GAMES) R.string.native_games_title else R.string.native_apps_title),
            stringResource(R.string.native_picker_title),
        )
        Small(stringResource(R.string.native_picker_hint))
        AdbTextField(
            query, { query = it.take(60) }, stringResource(R.string.native_search), KeyboardType.Text, ImeAction.Search,
            placeholder = stringResource(R.string.native_search), compact = true,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                all == null -> Small(stringResource(R.string.native_loading))
                list.isEmpty() -> Small(stringResource(R.string.native_no_matches))
                else -> list.forEach { app ->
                    androidx.compose.runtime.key(app.key) {
                        NativeAppRow(app, app.key in chosen) { NativeApps.toggle(ctx, kind, app.key) }
                    }
                }
            }
        }
        DialogFooter(null, stringResource(R.string.native_done), true, onCancel = close, onConfirm = close)
    }
}

@Composable
private fun NativeAppRow(app: HomeApp.LaunchableApp, on: Boolean, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val colors = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val hot = rememberHot(src)
    Row(
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clip(Shape12).background(if (on) pal.signal.copy(alpha = 0.12f) else colors.surface.copy(alpha = 0.6f))
            .glideBorder(hot, Shape12, pal.signal, pal.line)
            .hoverable(src).clickable(interactionSource = src, indication = LocalIndication.current, role = Role.Checkbox, onClick = onClick)
            .controllerConfirm(onClick = onClick).padding(10.dp),
    ) {
        NativeIcon(app, 40)
        Text(
            app.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (on) Icon(Icons.Filled.Check, null, tint = pal.signal, modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun NativeIcon(app: HomeApp.LaunchableApp, size: Int) {
    val bitmap = remember(app.key) { app.icon?.asImageBitmap() }
    if (bitmap != null) Image(bitmap, null, contentScale = ContentScale.Fit, modifier = Modifier.size(size.dp))
    else Icon(Icons.Outlined.Android, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(size.dp))
}

internal fun LazyGridScope.nativeGamesSection(apps: List<HomeApp.LaunchableApp>, onAdd: () -> Unit, onLaunch: (HomeApp.LaunchableApp) -> Unit) {
    item(key = "native-head", span = { GridItemSpan(maxLineSpan) }) {
        Row(
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        ) {
            Text(
                stringResource(R.string.native_games_title), fontSize = 22.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground, maxLines = 1, modifier = Modifier.weight(1f),
            )
            Text(apps.size.toString(), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SecondaryButton(stringResource(R.string.native_add), compact = true, onClick = onAdd)
        }
    }
    if (apps.isEmpty()) item(key = "native-empty", span = { GridItemSpan(maxLineSpan) }) {
        Box(Modifier.padding(vertical = 32.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.native_games_empty), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    else items(apps.size, key = { "native:" + apps[it].key }, contentType = { "native" }) { i ->
        NativeTile(apps[i]) { onLaunch(apps[i]) }
    }
}

@Composable
private fun NativeTile(app: HomeApp.LaunchableApp, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val colors = MaterialTheme.colorScheme
    val src = remember { MutableInteractionSource() }
    val hot = rememberHot(src)
    val shape = RoundedCornerShape(10.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().clip(shape).background(colors.surface)
            .glideBorder(hot, shape, pal.signal, pal.line)
            .hoverable(src).clickable(interactionSource = src, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .controllerConfirm(onClick = onClick).padding(horizontal = 8.dp, vertical = 14.dp),
    ) {
        NativeIcon(app, 64)
        Text(
            app.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground,
            maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp,
        )
    }
}
