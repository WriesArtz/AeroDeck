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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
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

internal class AeroScene(
    val sky: List<Color>,
    val floor: Color,
    val rays: Int,
    val rayAlpha: Float,
    val bubbles: Int,
    val fish: Int,
    val weeds: Boolean,
    val sparkles: Int,
    val fishColors: List<Color>,
)

private val ReefFish = listOf(Color(0xFFFFB347), Color(0xFFFFD84D), Color(0xFFFF7A59), Color(0xFFCFE9FF), Color(0xFFFF9EC4), Color(0xFF9CF2C8))
private val SilverFish = listOf(Color(0xFFCFE9FF), Color(0xFFE8F6FF), Color(0xFFFFD84D))
private val GlowFish = listOf(Color(0xFF5CF0E0), Color(0xFF8AB8FF), Color(0xFFB6F5FF))

internal fun aeroScene(id: String): AeroScene = when (id) {
    Themes.AERO_AQUARIUM -> AeroScene(
        sky = listOf(Color(0xFF0A5FB0), Color(0xFF1989DC), Color(0xFF38B8EE), Color(0xFF6FD8EA)),
        floor = Color(0x5538D98A), rays = 5, rayAlpha = 0.11f, bubbles = 20, fish = 10, weeds = true, sparkles = 26, fishColors = ReefFish,
    )
    Themes.AERO_LAGOON -> AeroScene(
        sky = listOf(Color(0xFF0A8F8C), Color(0xFF1FB8A8), Color(0xFF6FE0C4), Color(0xFFC8F7D8)),
        floor = Color(0x55F2E6A8), rays = 4, rayAlpha = 0.10f, bubbles = 16, fish = 6, weeds = true, sparkles = 14, fishColors = SilverFish,
    )
    Themes.AERO_DEEP -> AeroScene(
        sky = listOf(Color(0xFF021B3A), Color(0xFF06407A), Color(0xFF0A6BA8), Color(0xFF0E8FC0)),
        floor = Color(0x55103A70), rays = 3, rayAlpha = 0.06f, bubbles = 14, fish = 7, weeds = false, sparkles = 40, fishColors = GlowFish,
    )
    else -> AeroScene(
        sky = listOf(Color(0xFF0F6FC0), Color(0xFF2E9BE0), Color(0xFF63CBEF), Color(0xFFA7EBD0)),
        floor = Color(0x5539D98A), rays = 3, rayAlpha = 0.07f, bubbles = 18, fish = 0, weeds = false, sparkles = 0, fishColors = ReefFish,
    )
}

private class AeroBubble(val x: Float, val speed: Float, val phase: Float, val radius: Float, val sway: Float)

private val AeroBubbles: List<AeroBubble> = run {
    val random = java.util.Random(7L)
    List(24) {
        AeroBubble(
            x = random.nextFloat(),
            speed = 0.010f + random.nextFloat() * 0.030f,
            phase = random.nextFloat(),
            radius = 0.018f + random.nextFloat() * 0.075f,
            sway = 0.008f + random.nextFloat() * 0.030f,
        )
    }
}

private class AeroFish(val y: Float, val speed: Float, val phase: Float, val size: Float, val dir: Float, val color: Int, val bob: Float)

private val AeroFishes: List<AeroFish> = run {
    val random = java.util.Random(11L)
    List(12) {
        AeroFish(
            y = 0.14f + random.nextFloat() * 0.56f,
            speed = 0.012f + random.nextFloat() * 0.024f,
            phase = random.nextFloat(),
            size = 0.026f + random.nextFloat() * 0.030f,
            dir = if (random.nextBoolean()) 1f else -1f,
            color = random.nextInt(1000),
            bob = 0.01f + random.nextFloat() * 0.02f,
        )
    }
}

private class AeroSpark(val x: Float, val y: Float, val phase: Float, val radius: Float)

private val AeroSparks: List<AeroSpark> = run {
    val random = java.util.Random(23L)
    List(40) { AeroSpark(random.nextFloat(), random.nextFloat() * 0.85f, random.nextFloat(), 0.0015f + random.nextFloat() * 0.003f) }
}

private val WeedBases = floatArrayOf(0.02f, 0.06f, 0.10f, 0.14f, 0.86f, 0.90f, 0.94f, 0.98f)

@Composable
private fun rememberAeroSeconds(): State<Float> {
    val systemAnimates = remember { ValueAnimator.areAnimatorsEnabled() }
    val speed = AeroStyle.motion / 100f
    val active = rememberUiActive()
    return produceState(0f, systemAnimates, speed > 0f, active) {
        if (!systemAnimates || speed <= 0f || !active) return@produceState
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

/** The video, image or GIF the person chose, or else the animated scene of the current Aero theme, filling its parent. */
@Composable
internal fun AeroBackdrop(modifier: Modifier = Modifier) {
    val appContext = LocalContext.current.applicationContext
    remember {
        AeroBackdropStore.load(appContext)
        AeroStyle.load(appContext)
    }
    val custom = AeroBackdropStore.current
    val scene = aeroScene(LocalPalette.current.id)
    val blur = AeroStyle.blur
    val blurred = if (blur > 0 && Build.VERSION.SDK_INT >= 31) Modifier.blur(blur.dp, BlurredEdgeTreatment.Unbounded) else Modifier
    val frost = AeroStyle.frost
    val sceneSky = if (custom == null) scene.sky else null
    SideEffect { AeroFrostSource.sky = sceneSky }
    LaunchedEffect(custom?.file, custom?.video, frost) {
        val chosen = custom
        if (chosen == null || chosen.video || frost <= 0) {
            AeroFrostSource.image = null
            return@LaunchedEffect
        }
        delay(150)
        AeroFrostSource.image = withContext(Dispatchers.IO) { decodeFrostBitmap(chosen.file, frostEdge(frost)) }
    }
    Box(
        modifier.fillMaxSize().onGloballyPositioned {
            AeroFrostSource.origin = it.positionInRoot()
            AeroFrostSource.size = it.size
        },
    ) {
        Box(Modifier.fillMaxSize().then(blurred)) {
            when {
                custom == null -> AeroSceneBackdrop(scene, Modifier)
                custom.video -> AeroVideoBackdrop(custom.file, Modifier)
                else -> AeroImageBackdrop(custom.file, Modifier)
            }
        }
        if (AeroStyle.dim > 0) Box(Modifier.fillMaxSize().background(Color(0xFF062B52).copy(alpha = AeroStyle.dim / 100f)))
    }
}

@Composable
private fun AeroSceneBackdrop(scene: AeroScene, modifier: Modifier) {
    val seconds = rememberAeroSeconds()
    val path = remember { Path() }
    val speed = AeroStyle.motion / 100f
    Canvas(modifier = modifier.fillMaxSize()) {
        val t = seconds.value * speed
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(scene.sky))
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0x66FFFFFF), Color.Transparent),
                center = Offset(w * 0.18f, -h * 0.08f),
                radius = w * 0.75f,
            ),
        )
        for (i in 0 until scene.rays) {
            val rayBrush = Brush.verticalGradient(listOf(Color.White.copy(alpha = scene.rayAlpha + 0.035f * sin(t * 0.4f + i * 1.7f)), Color.Transparent))
            val x0 = w * (0.04f + i * (0.8f / scene.rays.coerceAtLeast(1)))
            path.reset()
            path.moveTo(x0, 0f)
            path.lineTo(x0 + w * 0.09f, 0f)
            path.lineTo(x0 + w * 0.38f, h)
            path.lineTo(x0 + w * 0.20f, h)
            path.close()
            drawPath(path, rayBrush)
        }
        drawRect(Brush.verticalGradient(colors = listOf(Color.Transparent, scene.floor), startY = h * 0.55f, endY = h))
        for (k in 0 until scene.sparkles.coerceAtMost(AeroSparks.size)) {
            val s = AeroSparks[k]
            val twinkle = 0.35f + 0.35f * sin(t * 1.3f + s.phase * TWO_PI)
            val drift = sin(t * 0.2f + s.phase * TWO_PI) * 0.01f
            drawCircle(Color.White.copy(alpha = twinkle.coerceIn(0f, 1f)), size.minDimension * s.radius * 2f, Offset(w * (s.x + drift), h * s.y))
        }
        if (scene.weeds) drawWeeds(path, t)
        for (k in 0 until scene.fish.coerceAtMost(AeroFishes.size)) {
            val f = AeroFishes[k]
            val progress = (f.phase + t * f.speed) % 1f
            val x = if (f.dir > 0f) w * (-0.1f + 1.2f * progress) else w * (1.1f - 1.2f * progress)
            val y = h * (f.y + sin(t * 0.7f + f.phase * TWO_PI) * f.bob)
            val tail = sin(t * 6f + f.phase * TWO_PI)
            drawAeroFish(path, Offset(x, y), size.minDimension * f.size * 2.2f, f.dir, tail, scene.fishColors[f.color % scene.fishColors.size])
        }
        for (k in 0 until scene.bubbles.coerceAtMost(AeroBubbles.size)) {
            val b = AeroBubbles[k]
            val progress = (b.phase + t * b.speed) % 1f
            val cy = h * (1.12f - progress * 1.3f)
            val cx = w * (b.x + sin(t * 0.35f + b.phase * TWO_PI) * b.sway)
            drawAeroBubble(Offset(cx, cy), size.minDimension * b.radius)
        }
    }
}

private fun DrawScope.drawWeeds(path: Path, t: Float) {
    val w = size.width
    val h = size.height
    for ((i, base) in WeedBases.withIndex()) {
        val height = h * (0.20f + 0.14f * ((i * 37) % 10) / 10f)
        val sway = sin(t * 0.6f + i * 1.3f) * w * 0.012f
        val bx = w * base
        val bw = w * 0.011f
        val tipX = bx + sway * 2f
        val tipY = h - height
        path.reset()
        path.moveTo(bx - bw, h)
        path.cubicTo(bx - bw + sway, h - height * 0.4f, bx + sway * 1.6f - bw, h - height * 0.75f, tipX, tipY)
        path.cubicTo(bx + sway * 1.6f + bw, h - height * 0.7f, bx + bw + sway, h - height * 0.35f, bx + bw, h)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(Color(0xCC6BE08A), Color(0xDD1E9E55)), startY = tipY, endY = h))
    }
}

private fun DrawScope.drawAeroFish(path: Path, center: Offset, length: Float, dir: Float, tailSwing: Float, color: Color) {
    val tailBase = center.x - dir * length * 0.5f
    val swing = tailSwing * length * 0.12f
    path.reset()
    path.moveTo(tailBase + dir * length * 0.08f, center.y)
    path.lineTo(tailBase - dir * length * 0.38f, center.y - length * 0.30f + swing)
    path.lineTo(tailBase - dir * length * 0.38f, center.y + length * 0.30f + swing)
    path.close()
    drawPath(path, color.copy(alpha = 0.85f))
    drawOval(color, Offset(center.x - length * 0.5f, center.y - length * 0.28f), Size(length, length * 0.56f))
    drawOval(Color.White.copy(alpha = 0.35f), Offset(center.x - length * 0.34f, center.y - length * 0.24f), Size(length * 0.66f, length * 0.20f))
    val eye = Offset(center.x + dir * length * 0.28f, center.y - length * 0.06f)
    drawCircle(Color.White, length * 0.075f, eye)
    drawCircle(Color(0xFF0B2A44), length * 0.04f, eye)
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
    val active = rememberUiActive()
    LaunchedEffect(active) {
        runCatching {
            val mp = player[0] ?: return@runCatching
            if (active) mp.start() else if (mp.isPlaying) mp.pause()
        }
    }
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
    val active = rememberUiActive()
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { viewContext -> ImageView(viewContext).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
        update = { view ->
            val shown = drawable
            view.setImageDrawable(shown)
            if (shown != null) {
                if (active) startIfAnimated(shown)
                else if (Build.VERSION.SDK_INT >= 28 && shown is AnimatedImageDrawable) shown.stop()
            }
        },
    )
}

/** Glass sheen over a panel: a bright upper half that fades out, and a thin white rim. Only drawn for the Aero themes. */
@Composable
internal fun Modifier.aeroGlass(shape: Shape): Modifier {
    if (!Themes.isAero(LocalPalette.current.id)) return this
    return drawWithContent {
        drawContent()
        val k = AeroStyle.shine / 100f
        if (k <= 0f) return@drawWithContent
        val outline = shape.createOutline(size, layoutDirection, this)
        val sheen = Path().apply { addOutline(outline) }
        clipPath(sheen) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.50f * k),
                    0.5f to Color.White.copy(alpha = 0.10f * k),
                    0.51f to Color.Transparent,
                    1f to Color(0x1A8AF5D2).copy(alpha = 0.10f * k),
                    endY = size.height,
                ),
            )
        }
        drawOutline(outline, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f * k * AeroStyle.edge / 100f), Color.White.copy(alpha = 0.25f * k * AeroStyle.edge / 100f))), style = Stroke(width = 1.2f))
    }
}
