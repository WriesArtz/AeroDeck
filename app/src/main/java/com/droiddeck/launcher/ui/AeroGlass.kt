package com.droiddeck.launcher.ui

import android.animation.ValueAnimator
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaPlayer
import android.os.Build
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.isActive

private const val TWO_PI = 6.2831855f
private const val FRAME_NANOS = 30_000_000L

private class AeroBubble(val x: Float, val speed: Float, val phase: Float, val radius: Float, val sway: Float)

private val AeroBubbles: List<AeroBubble> = run {
    val random = java.util.Random(7L)
    List(18) {
        AeroBubble(
            x = random.nextFloat(),
            speed = 0.010f + random.nextFloat() * 0.030f,
            phase = random.nextFloat(),
            radius = 0.018f + random.nextFloat() * 0.075f,
            sway = 0.008f + random.nextFloat() * 0.030f,
        )
    }
}

@Composable
private fun rememberAeroSeconds(): State<Float> {
    val animate = remember { ValueAnimator.areAnimatorsEnabled() }
    return produceState(0f, animate) {
        if (!animate) return@produceState
        var origin = -1L
        var last = 0L
        while (isActive) {
            withFrameNanos { t ->
                if (origin < 0L) origin = t
                if (t - last >= FRAME_NANOS) {
                    last = t
                    value = (t - origin) / 1_000_000_000f
                }
            }
        }
    }
}

/** The video, image or GIF the person chose, or else bright sky with light rays and rising glass bubbles, filling its parent. */
@Composable
internal fun AeroBackdrop(modifier: Modifier = Modifier) {
    val appContext = LocalContext.current.applicationContext
    remember { AeroBackdropStore.load(appContext) }
    val custom = AeroBackdropStore.current
    when {
        custom == null -> AeroSkyBackdrop(modifier)
        else -> {
            if (custom.video) AeroVideoBackdrop(custom.file, modifier) else AeroImageBackdrop(custom.file, modifier)
            Box(modifier.fillMaxSize().background(Color(0x33062B52)))
        }
    }
}

@Composable
private fun AeroSkyBackdrop(modifier: Modifier) {
    val seconds = rememberAeroSeconds()
    val ray = remember { Path() }
    Canvas(modifier = modifier.fillMaxSize()) {
        val t = seconds.value
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0F6FC0), Color(0xFF2E9BE0), Color(0xFF63CBEF), Color(0xFFA7EBD0))))
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0x66FFFFFF), Color.Transparent),
                center = Offset(w * 0.18f, -h * 0.08f),
                radius = w * 0.75f,
            ),
        )
        val rayBrush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f + 0.035f * sin(t * 0.4f)), Color.Transparent))
        for (i in 0..2) {
            val x0 = w * (0.05f + i * 0.17f)
            ray.reset()
            ray.moveTo(x0, 0f)
            ray.lineTo(x0 + w * 0.10f, 0f)
            ray.lineTo(x0 + w * 0.42f, h)
            ray.lineTo(x0 + w * 0.22f, h)
            ray.close()
            drawPath(ray, rayBrush)
        }
        drawRect(Brush.verticalGradient(colors = listOf(Color.Transparent, Color(0x5539D98A)), startY = h * 0.55f, endY = h))
        for (b in AeroBubbles) {
            val progress = (b.phase + t * b.speed) % 1f
            val cy = h * (1.12f - progress * 1.3f)
            val cx = w * (b.x + sin(t * 0.35f + b.phase * TWO_PI) * b.sway)
            drawAeroBubble(Offset(cx, cy), size.minDimension * b.radius)
        }
    }
}

private fun DrawScope.drawAeroBubble(center: Offset, r: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0x00FFFFFF),
            0.72f to Color(0x14FFFFFF),
            1f to Color(0x55FFFFFF),
            center = center,
            radius = r,
        ),
        radius = r,
        center = center,
    )
    drawCircle(Color(0x66FFFFFF), r, center, style = Stroke(width = max(r * 0.04f, 1f)))
    drawArc(
        color = Color(0x44BFFFFF),
        startAngle = 15f,
        sweepAngle = 65f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.82f, center.y - r * 0.82f),
        size = Size(r * 1.64f, r * 1.64f),
        style = Stroke(width = max(r * 0.07f, 1f)),
    )
    rotate(degrees = -35f, pivot = center) {
        drawOval(
            color = Color(0x99FFFFFF),
            topLeft = Offset(center.x - r * 0.62f, center.y - r * 0.66f),
            size = Size(r * 0.5f, r * 0.26f),
        )
    }
}

private fun TextureView.cropToFill(videoWidth: Int, videoHeight: Int) {
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f || videoWidth <= 0 || videoHeight <= 0) return
    val scale = max(w / videoWidth, h / videoHeight)
    setTransform(Matrix().apply { setScale(videoWidth * scale / w, videoHeight * scale / h, w / 2f, h / 2f) })
}

@Composable
private fun AeroVideoBackdrop(file: File, modifier: Modifier) {
    val player = remember(file) { arrayOfNulls<MediaPlayer>(1) }
    val size = remember(file) { intArrayOf(0, 0) }
    DisposableEffect(file) {
        onDispose {
            runCatching { player[0]?.release() }
            player[0] = null
        }
    }
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { viewContext ->
            val view = TextureView(viewContext)
            view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                    val mp = MediaPlayer()
                    player[0] = mp
                    try {
                        mp.setDataSource(file.absolutePath)
                        mp.setSurface(Surface(texture))
                        mp.isLooping = true
                        mp.setVolume(0f, 0f)
                        mp.setOnVideoSizeChangedListener { _, w, h ->
                            size[0] = w
                            size[1] = h
                            view.cropToFill(w, h)
                        }
                        mp.setOnPreparedListener { it.start() }
                        mp.setOnErrorListener { _, _, _ -> true }
                        mp.prepareAsync()
                    } catch (e: Exception) {
                        runCatching { mp.release() }
                        player[0] = null
                    }
                }

                override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = view.cropToFill(size[0], size[1])

                override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                    runCatching { player[0]?.release() }
                    player[0] = null
                    return true
                }

                override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
            }
            view
        },
    )
}

private const val MAX_BACKDROP_EDGE = 2048

private fun decodeBackdropImage(file: File): Drawable? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val longest = max(info.size.width, info.size.height)
            if (longest > MAX_BACKDROP_EDGE) {
                val scale = MAX_BACKDROP_EDGE.toFloat() / longest
                decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            }
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_BACKDROP_EDGE) sample *= 2
        BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })?.let { BitmapDrawable(null, it) }
    }
}.getOrNull()

private fun startIfAnimated(drawable: Drawable) {
    if (Build.VERSION.SDK_INT >= 28 && drawable is AnimatedImageDrawable) {
        drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        drawable.start()
    }
}

@Composable
private fun AeroImageBackdrop(file: File, modifier: Modifier) {
    val drawable by produceState<Drawable?>(null, file) { value = withContext(Dispatchers.IO) { decodeBackdropImage(file) } }
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { viewContext -> ImageView(viewContext).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
        update = { view ->
            val shown = drawable
            view.setImageDrawable(shown)
            if (shown != null) startIfAnimated(shown)
        },
    )
}

/** Glass sheen over a panel: a bright upper half that fades out, and a thin white rim. Only drawn for the Frutiger Aero theme. */
@Composable
internal fun Modifier.aeroGlass(shape: Shape): Modifier {
    if (LocalPalette.current.id != Themes.FRUTIGER_AERO) return this
    return drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        val sheen = Path().apply { addOutline(outline) }
        clipPath(sheen) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.30f),
                    0.5f to Color.White.copy(alpha = 0.06f),
                    0.51f to Color.Transparent,
                    1f to Color(0x1A8AF5D2),
                    endY = size.height,
                ),
            )
        }
        drawOutline(outline, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.2f))), style = Stroke(width = 1.2f))
    }
}
