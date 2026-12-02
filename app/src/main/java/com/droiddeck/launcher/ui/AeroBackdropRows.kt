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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.droiddeck.launcher.R
import kotlinx.coroutines.launch

@Composable
internal fun AeroBackdropRows(host: MenuHost) {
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
        stringResource(R.string.aero_frost), stringResource(R.string.aero_frost_hint),
        AeroStyle.frost, 0..100, step = 5, format = { if (it == 0) context.getString(R.string.aero_off) else "$it%" },
    ) { AeroStyle.setFrost(context, it) }
    SliderRow(
        stringResource(R.string.aero_blur), stringResource(R.string.aero_blur_hint),
        AeroStyle.blur, 0..AeroStyle.BLUR_MAX, step = 1, enabled = Build.VERSION.SDK_INT >= 31, format = { if (it == 0) context.getString(R.string.aero_off) else "$it" },
    ) { AeroStyle.setBlur(context, it) }
    ChoiceRow(
        host, "aero-tint", stringResource(R.string.aero_tint), stringResource(R.string.aero_tint_hint),
        (0..AeroStyle.CUSTOM_TINT_INDEX).map { it to stringResource(tintLabels[it]) }, AeroStyle.tint,
    ) { AeroStyle.setTint(context, it) }
    var pickingTint by remember { mutableStateOf(false) }
    val tintWheelLabel = stringResource(R.string.aero_tint_wheel)
    SettingsRow(tintWheelLabel, stringResource(R.string.aero_tint_wheel_hint)) {
        ColorCube(AeroStyle.tintColor() ?: Color(AeroStyle.customTint), tintWheelLabel) { pickingTint = true }
    }
    if (pickingTint) ColorPickerDialog(tintWheelLabel, AeroStyle.customTint, onDismiss = { pickingTint = false }) { argb ->
        AeroStyle.setCustomTint(context, argb)
    }
    SliderRow(
        stringResource(R.string.aero_tint_strength), null,
        AeroStyle.tintStrength, 0..AeroStyle.TINT_MAX, step = 5, enabled = AeroStyle.tint != 0, format = { "$it%" },
    ) { AeroStyle.setTintStrength(context, it) }
    SliderRow(
        stringResource(R.string.aero_edge), null,
        AeroStyle.edge, 0..100, step = 5, format = { "$it%" },
    ) { AeroStyle.setEdge(context, it) }
    SliderRow(
        stringResource(R.string.aero_dim), stringResource(R.string.aero_dim_hint),
        AeroStyle.dim, 0..AeroStyle.DIM_MAX, step = 5, format = { "$it%" },
    ) { AeroStyle.setDim(context, it) }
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

private val tintLabels = listOf(
    R.string.aero_tint_theme, R.string.aero_tint_aqua, R.string.aero_tint_mint, R.string.aero_tint_pink,
    R.string.aero_tint_violet, R.string.aero_tint_amber, R.string.aero_tint_dark, R.string.aero_tint_custom,
)
