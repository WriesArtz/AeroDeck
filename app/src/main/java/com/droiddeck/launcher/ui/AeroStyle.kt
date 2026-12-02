package com.droiddeck.launcher.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.droiddeck.launcher.session.SessionPrefs

/** Adjustable look shared by every Aero theme. */
object AeroStyle {
    const val OPACITY_MIN = 40
    const val OPACITY_MAX = 100
    const val BLUR_MAX = 25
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

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        opacity = SessionPrefs.aeroSetting(context, "opacity", DEFAULT_OPACITY).coerceIn(OPACITY_MIN, OPACITY_MAX)
        blur = SessionPrefs.aeroSetting(context, "blur", 0).coerceIn(0, BLUR_MAX)
        shine = SessionPrefs.aeroSetting(context, "shine", DEFAULT_SHINE).coerceIn(0, 100)
        motion = SessionPrefs.aeroSetting(context, "motion", DEFAULT_MOTION).coerceIn(0, 100)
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
    }
}
