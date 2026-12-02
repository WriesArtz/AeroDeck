package com.droiddeck.launcher.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.droiddeck.launcher.R
import kotlinx.coroutines.launch

@Composable
internal fun MenuMediaRows() {
    val context = LocalContext.current.applicationContext
    remember { MenuMediaStore.load(context) }
    PickRow(
        MenuMediaStore.Kind.INTRO, "video/*", stringResource(R.string.menu_intro),
        stringResource(if (MenuMediaStore.intro == null) R.string.menu_intro_hint_none else R.string.menu_intro_hint_set),
        MenuMediaStore.intro != null,
    )
    PickRow(
        MenuMediaStore.Kind.MUSIC, "audio/*", stringResource(R.string.menu_music),
        stringResource(if (MenuMediaStore.music == null) R.string.menu_music_hint_none else R.string.menu_music_hint_set),
        MenuMediaStore.music != null,
    )
    SliderRow(
        stringResource(R.string.menu_music_volume), null,
        MenuMediaStore.volume, 0..100, step = 5, enabled = MenuMediaStore.music != null, format = { "$it%" },
    ) { MenuMediaStore.setVolume(context, it) }
}

@Composable
private fun PickRow(kind: MenuMediaStore.Kind, mime: String, label: String, hint: String, has: Boolean) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        working = true
        scope.launch {
            val result = MenuMediaStore.import(context, kind, uri)
            working = false
            val message = when (result) {
                MenuMediaStore.Result.OK -> null
                MenuMediaStore.Result.TOO_BIG -> context.getString(R.string.menu_media_too_big, (kind.maxBytes shr 20).toInt())
                MenuMediaStore.Result.UNSUPPORTED -> context.getString(R.string.menu_media_unsupported)
                MenuMediaStore.Result.FAILED -> context.getString(R.string.menu_media_failed)
            }
            if (message != null) Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    SettingsRow(label, hint) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier) {
            SecondaryButton(
                if (working) stringResource(R.string.common_working) else stringResource(R.string.menu_media_choose),
                enabled = !working,
            ) { picker.launch(arrayOf(mime)) }
            if (has) SecondaryButton(stringResource(R.string.menu_media_remove), enabled = !working) { MenuMediaStore.clear(context, kind) }
        }
    }
}
