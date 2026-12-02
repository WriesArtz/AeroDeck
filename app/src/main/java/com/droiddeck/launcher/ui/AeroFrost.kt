package com.droiddeck.launcher.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.io.File
import kotlin.math.max

/** What the frosted glass shows behind a panel: a small, already softened copy of the backdrop. */
internal object AeroFrostSource {
    var origin by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(IntSize.Zero)
    var image by mutableStateOf<ImageBitmap?>(null)
    var sky by mutableStateOf<List<Color>?>(null)
}

internal fun frostEdge(amount: Int): Int = (480 - amount * 4.5f).toInt().coerceAtLeast(24)

internal fun decodeFrostBitmap(file: File, longEdge: Int): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= longEdge) sample *= 2
    val decoded = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching null
    val scale = longEdge.toFloat() / max(decoded.width, decoded.height)
    val small = if (scale < 1f) {
        Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true)
    } else {
        decoded
    }
    small.asImageBitmap()
}.getOrNull()

private fun DrawScope.drawFrost(box: IntSize) {
    val image = AeroFrostSource.image
    val sky = AeroFrostSource.sky
    val whole = Size(box.width.toFloat(), box.height.toFloat())
    if (image != null) {
        val scale = max(box.width.toFloat() / image.width, box.height.toFloat() / image.height)
        val srcW = (box.width / scale).toInt().coerceIn(1, image.width)
        val srcH = (box.height / scale).toInt().coerceIn(1, image.height)
        drawImage(
            image,
            srcOffset = IntOffset((image.width - srcW) / 2, (image.height - srcH) / 2),
            srcSize = IntSize(srcW, srcH),
            dstSize = box,
            filterQuality = FilterQuality.Low,
        )
    } else if (sky != null) {
        drawRect(Brush.verticalGradient(sky, startY = 0f, endY = whole.height), size = whole)
    } else {
        return
    }
    if (AeroStyle.dim > 0) drawRect(Color(0xFF062B52).copy(alpha = AeroStyle.dim / 100f), size = whole)
}

/** Frosted glass: paints the softened backdrop under this panel's fill. Place it before the background and after any clip. */
@Composable
internal fun Modifier.aeroFrost(): Modifier {
    if (!Themes.isAero(LocalPalette.current.id)) return this
    var origin by remember { mutableStateOf(Offset.Zero) }
    return this
        .clipToBounds()
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawBehind {
            val box = AeroFrostSource.size
            if (AeroStyle.frost <= 0 || box.width == 0 || box.height == 0) return@drawBehind
            val shift = AeroFrostSource.origin - origin
            translate(shift.x, shift.y) { drawFrost(box) }
        }
}
