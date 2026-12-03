package com.droiddeck.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.droiddeck.launcher.R

@Composable
internal fun Wordmark(height: Dp, modifier: Modifier = Modifier, ink: Color = MaterialTheme.colorScheme.onBackground, ball: Color = LocalPalette.current.signal) {
    val name = stringResource(R.string.wordmark_aero_deck)
    val density = LocalDensity.current
    val fontSize = TextUnit(height.value * 0.72f / density.fontScale, TextUnitType.Sp)
    Row(
        modifier.height(height).semantics { contentDescription = name },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(height * 0.14f),
    ) {
        Canvas(Modifier.size(height * 0.72f)) {
            val r = size.minDimension / 2f
            val c = Offset(r, r)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f), ball, ball.copy(alpha = 0.55f)), center = Offset(r * 0.7f, r * 0.6f), radius = r * 1.5f), r, c)
            drawCircle(Color.White.copy(alpha = 0.55f), r * 0.2f, Offset(r * 0.68f, r * 0.62f))
        }
        Text(name, color = ink, fontSize = fontSize, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}
