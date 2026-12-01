package com.droiddeck.launcher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrutigerAeroThemeTest {
    @Test fun frutigerAeroIsInTheThemeListAndResolvesById() {
        assertTrue(Themes.all.any { it.id == Themes.FRUTIGER_AERO })
        assertEquals(Themes.FRUTIGER_AERO, Themes.byId(Themes.FRUTIGER_AERO).id)
    }

    @Test fun textStaysReadableOnThePageAndOnPanels() {
        val p = Themes.byId(Themes.FRUTIGER_AERO)
        assertTrue(contrast(p.onBackground, p.background) >= 4.5f)
        assertTrue(contrast(p.onBackground, p.surface) >= 4.5f)
        assertTrue(contrast(p.onSurfaceVariant, p.surface) >= 4.4f)
    }

    private fun contrast(a: Color, b: Color): Float {
        val light = maxOf(a.luminance(), b.luminance())
        val dark = minOf(a.luminance(), b.luminance())
        return (light + 0.05f) / (dark + 0.05f)
    }
}
