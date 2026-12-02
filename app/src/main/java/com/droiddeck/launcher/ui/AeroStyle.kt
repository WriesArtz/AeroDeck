package com.droiddeck.launcher.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.droiddeck.launcher.session.SessionPrefs

/** Adjustable look shared by every Aero theme. */
object AeroStyle {
    const val OPACITY_MIN = 40
    const val OPACITY_MAX = 100
    const val BLUR_MAX = 40
    const val TINT_MAX = 60
    const val DIM_MAX = 70
    const val DEFAULT_DIM = 10
    const val DEFAULT_EDGE = 100
    const val DEFAULT_TINT_STRENGTH = 25

    /** Null keeps the theme's own glass color. */
    val TINTS: List<Color?> = listOf(
        null, Color(0xFF35D0F0), Color(0xFF3FE0B5), Color(0xFFFF8FC8), Color(0xFF9B7BFF), Color(0xFFFFC04D), Color(0xFF031A33),
    )
    const val DEFAULT_CUSTOM_TINT = 0xFF35D0F0.toInt()
    val CUSTOM_TINT_INDEX = TINTS.size
    const val DEFAULT_FROST = 50
    const val DEFAULT_OPACITY = 85
    const val DEFAULT_SHINE = 60
    const val DEFAULT_MOTION = 100

    var opacity by mutableIntStateOf(DEFAULT_OPACITY)
        private set
    var blur by mutableIntStateOf(0)
        private set
    var shine by mutableIntStateOf(DEFAULT_SHINE)
        private set
    var motion by mutableIntStateOf(DEFAULT_MOTION)
        private set
    var frost by mutableIntStateOf(DEFAULT_FROST)
        private set
    var dim by mutableIntStateOf(DEFAULT_DIM)
        private set
    var edge by mutableIntStateOf(DEFAULT_EDGE)
        private set
    var tint by mutableIntStateOf(0)
        private set
    var tintStrength by mutableIntStateOf(DEFAULT_TINT_STRENGTH)
        private set
    var customTint by mutableIntStateOf(DEFAULT_CUSTOM_TINT)
        private set

    fun tintColor(): Color? = when {
        tint == 0 -> null
        tint == CUSTOM_TINT_INDEX -> Color(customTint)
        else -> TINTS[tint]
    }

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        opacity = SessionPrefs.aeroSetting(context, "opacity", DEFAULT_OPACITY).coerceIn(OPACITY_MIN, OPACITY_MAX)
        blur = SessionPrefs.aeroSetting(context, "blur", 0).coerceIn(0, BLUR_MAX)
        shine = SessionPrefs.aeroSetting(context, "shine", DEFAULT_SHINE).coerceIn(0, 100)
        motion = SessionPrefs.aeroSetting(context, "motion", DEFAULT_MOTION).coerceIn(0, 100)
        frost = SessionPrefs.aeroSetting(context, "frost", DEFAULT_FROST).coerceIn(0, 100)
        dim = SessionPrefs.aeroSetting(context, "dim", DEFAULT_DIM).coerceIn(0, DIM_MAX)
        edge = SessionPrefs.aeroSetting(context, "edge", DEFAULT_EDGE).coerceIn(0, 100)
        tint = SessionPrefs.aeroSetting(context, "tint", 0).coerceIn(0, CUSTOM_TINT_INDEX)
        customTint = SessionPrefs.aeroSetting(context, "tintColor", DEFAULT_CUSTOM_TINT)
        tintStrength = SessionPrefs.aeroSetting(context, "tintStrength", DEFAULT_TINT_STRENGTH).coerceIn(0, TINT_MAX)
    }

    fun setFrost(context: Context, value: Int) {
        frost = value.coerceIn(0, 100)
        SessionPrefs.setAeroSetting(context, "frost", frost)
    }

    fun setDim(context: Context, value: Int) {
        dim = value.coerceIn(0, DIM_MAX)
        SessionPrefs.setAeroSetting(context, "dim", dim)
    }

    fun setEdge(context: Context, value: Int) {
        edge = value.coerceIn(0, 100)
        SessionPrefs.setAeroSetting(context, "edge", edge)
    }

    fun setTint(context: Context, value: Int) {
        tint = value.coerceIn(0, CUSTOM_TINT_INDEX)
        SessionPrefs.setAeroSetting(context, "tint", tint)
    }

    fun setCustomTint(context: Context, argb: Int) {
        customTint = argb or 0xFF000000.toInt()
        SessionPrefs.setAeroSetting(context, "tintColor", customTint)
        setTint(context, CUSTOM_TINT_INDEX)
        if (tintStrength == 0) setTintStrength(context, DEFAULT_TINT_STRENGTH)
    }

    fun setTintStrength(context: Context, value: Int) {
        tintStrength = value.coerceIn(0, TINT_MAX)
        SessionPrefs.setAeroSetting(context, "tintStrength", tintStrength)
    }

    fun setOpacity(context: Context, value: Int) {
        opacity = value.coerceIn(OPACITY_MIN, OPACITY_MAX)
        SessionPrefs.setAeroSetting(context, "opacity", opacity)
    }

    fun setBlur(context: Context, value: Int) {
        blur = value.coerceIn(0, BLUR_MAX)
        SessionPrefs.setAeroSetting(context, "blur", blur)
    }

    fun setShine(context: Context, value: Int) {
        shine = value.coerceIn(0, 100)
        SessionPrefs.setAeroSetting(context, "shine", shine)
    }

    fun setMotion(context: Context, value: Int) {
        motion = value.coerceIn(0, 100)
        SessionPrefs.setAeroSetting(context, "motion", motion)
    }

    fun reset(context: Context) {
        setOpacity(context, DEFAULT_OPACITY)
        setBlur(context, 0)
        setShine(context, DEFAULT_SHINE)
        setMotion(context, DEFAULT_MOTION)
        setDim(context, DEFAULT_DIM)
        setFrost(context, DEFAULT_FROST)
        setEdge(context, DEFAULT_EDGE)
        setTint(context, 0)
        SessionPrefs.setAeroSetting(context, "tintColor", DEFAULT_CUSTOM_TINT)
        customTint = DEFAULT_CUSTOM_TINT
        setTintStrength(context, DEFAULT_TINT_STRENGTH)
    }
}
