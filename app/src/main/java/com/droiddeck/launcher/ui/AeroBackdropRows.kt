package com.droiddeck.launcher.ui

import android.os.Build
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
internal fun AeroBackdropRows() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    remember { AeroBackdropStore.load(context) }
    val custom = AeroBackdropStore.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        working = true
        scope.launch {
            val result = AeroBackdropStore.import(context, uri)
            working = false
            val message = when (result) {
                AeroBackdropStore.Result.OK -> null
                AeroBackdropStore.Result.TOO_BIG -> context.getString(R.string.aero_backdrop_too_big, (AeroBackdropStore.MAX_BYTES shr 20).toInt())
                AeroBackdropStore.Result.UNSUPPORTED -> context.getString(R.string.aero_backdrop_unsupported)
                AeroBackdropStore.Result.FAILED -> context.getString(R.string.aero_backdrop_failed)
            }
            if (message != null) Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    val hint = stringResource(
        when {
            custom == null -> R.string.aero_backdrop_hint_default
            custom.video -> R.string.aero_backdrop_hint_video
            else -> R.string.aero_backdrop_hint_image
        },
    )
    SliderRow(
        stringResource(R.string.aero_opacity), stringResource(R.string.aero_opacity_hint),
        AeroStyle.opacity, AeroStyle.OPACITY_MIN..AeroStyle.OPACITY_MAX, step = 5, format = { "$it%" },
    ) { AeroStyle.setOpacity(context, it) }
    SliderRow(
        stringResource(R.string.aero_blur), stringResource(R.string.aero_blur_hint),
        AeroStyle.blur, 0..AeroStyle.BLUR_MAX, step = 1, enabled = Build.VERSION.SDK_INT >= 31, format = { if (it == 0) context.getString(R.string.aero_off) else "$it" },
    ) { AeroStyle.setBlur(context, it) }
    SliderRow(
        stringResource(R.string.aero_shine), null,
        AeroStyle.shine, 0..100, step = 5, format = { "$it%" },
    ) { AeroStyle.setShine(context, it) }
    SliderRow(
        stringResource(R.string.aero_motion), stringResource(R.string.aero_motion_hint),
        AeroStyle.motion, 0..100, step = 10, format = { if (it == 0) context.getString(R.string.aero_off) else "$it%" },
    ) { AeroStyle.setMotion(context, it) }
    SettingsRow(stringResource(R.string.aero_style_reset), null) {
        SecondaryButton(stringResource(R.string.aero_style_reset_button)) { AeroStyle.reset(context) }
    }
    SettingsRow(stringResource(R.string.aero_backdrop), hint) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier) {
            SecondaryButton(
                if (working) stringResource(R.string.common_working) else stringResource(R.string.aero_backdrop_choose),
                enabled = !working,
            ) { picker.launch(arrayOf("video/*", "image/*")) }
            if (custom != null) SecondaryButton(stringResource(R.string.aero_backdrop_reset), enabled = !working) { AeroBackdropStore.clear(context) }
        }
    }
}
