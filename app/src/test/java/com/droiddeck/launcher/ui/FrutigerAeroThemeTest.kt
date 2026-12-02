package com.droiddeck.launcher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrutigerAeroThemeTest {
    @Test fun everyAeroThemeIsInTheThemeListAndResolvesById() {
        for (id in Themes.AERO_IDS) {
            assertTrue(Themes.all.any { it.id == id })
            assertEquals(id, Themes.byId(id).id)
            assertTrue(Themes.isAero(id))
        }
        assertFalse(Themes.isAero(Themes.GRAPHITE))
    }

    @Test fun textStaysReadableOnThePageAndOnPanels() {
        for (id in Themes.AERO_IDS) {
            val p = Themes.byId(id)
            assertTrue(id, contrast(p.onBackground, p.background) >= 4.5f)
            assertTrue(id, contrast(p.onBackground, p.surface) >= 4.5f)
            assertTrue(id, contrast(p.onSurfaceVariant, p.surface) >= 4.4f)
        }
    }

    @Test fun panelOpacityOnlyChangesTheFills() {
        val base = Themes.byId(Themes.AERO_AQUARIUM)
        val glass = base.withPanelOpacity(0.5f)
        assertEquals(0.5f, glass.surface.alpha, 0.01f)
        assertEquals(0.5f, glass.surfaceVariant.alpha, 0.01f)
        assertEquals(base.background, glass.background)
        assertEquals(base.primary, glass.primary)
        assertEquals(base.id, glass.id)
    }

    @Test fun everyAeroThemeHasAScene() {
        for (id in Themes.AERO_IDS) assertTrue(aeroScene(id).sky.size >= 2)
        assertTrue(aeroScene(Themes.AERO_AQUARIUM).fish > 0)
        assertEquals(0, aeroScene(Themes.FRUTIGER_AERO).fish)
    }

    private fun contrast(a: Color, b: Color): Float {
        val light = maxOf(a.luminance(), b.luminance())
        val dark = minOf(a.luminance(), b.luminance())
        return (light + 0.05f) / (dark + 0.05f)
    }
}
