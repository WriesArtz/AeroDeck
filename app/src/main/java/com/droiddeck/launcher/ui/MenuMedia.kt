package com.droiddeck.launcher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.droiddeck.launcher.session.SessionPrefs
import java.io.File
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An intro video played when the app starts, and a music file played on the menus. */
object MenuMediaStore {
    private const val DIR = "menu-media"
    const val MAX_VIDEO_BYTES = 200L shl 20
    const val MAX_AUDIO_BYTES = 100L shl 20
    const val DEFAULT_VOLUME = 70

    enum class Kind(val key: String, val mimePrefix: String, val maxBytes: Long) {
        INTRO("intro", "video/", MAX_VIDEO_BYTES),
        MUSIC("music", "audio/", MAX_AUDIO_BYTES),
    }

    enum class Result { OK, TOO_BIG, UNSUPPORTED, FAILED }

    var intro by mutableStateOf<File?>(null)
        private set
    var music by mutableStateOf<File?>(null)
        private set
    var volume by mutableIntStateOf(DEFAULT_VOLUME)
        private set

    /** "v:<video id>" or "p:<playlist id>" when the menu music comes from a YouTube link. */
    var youtube by mutableStateOf<String?>(null)
        private set

    /** True while the intro video is on screen; the YouTube player waits for it. */
    var introPlaying by mutableStateOf(false)

    /** Set once the intro has started in this process, so recreating the screen does not replay it. */
    var introStarted = false

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        intro = SessionPrefs.menuMediaPath(context, Kind.INTRO.key)?.let(::File)?.takeIf { it.isFile }
        music = SessionPrefs.menuMediaPath(context, Kind.MUSIC.key)?.let(::File)?.takeIf { it.isFile }
        volume = SessionPrefs.aeroSetting(context, "musicVolume", DEFAULT_VOLUME).coerceIn(0, 100)
        youtube = SessionPrefs.menuMediaPath(context, "youtube")?.takeIf { it.startsWith("v:") || it.startsWith("p:") }
    }

    fun setYoutube(context: Context, link: String): Boolean {
        val target = parseYoutube(link) ?: return false
        clear(context, Kind.MUSIC)
        SessionPrefs.setMenuMediaPath(context, "youtube", target)
        youtube = target
        return true
    }

    fun clearYoutube(context: Context) {
        SessionPrefs.setMenuMediaPath(context, "youtube", null)
        youtube = null
    }

    fun setVolume(context: Context, value: Int) {
        volume = value.coerceIn(0, 100)
        SessionPrefs.setAeroSetting(context, "musicVolume", volume)
    }

    suspend fun import(context: Context, kind: Kind, uri: Uri): Result {
        val result = withContext(Dispatchers.IO) { copyIn(context, kind, uri) }
        if (result !is File) return result as Result
        SessionPrefs.setMenuMediaPath(context, kind.key, result.absolutePath)
        if (kind == Kind.INTRO) intro = result else {
            music = result
            clearYoutube(context)
        }
        return Result.OK
    }

    fun clear(context: Context, kind: Kind) {
        File(context.filesDir, DIR).listFiles()?.filter { it.name.startsWith(kind.key + "-") }?.forEach { it.delete() }
        SessionPrefs.setMenuMediaPath(context, kind.key, null)
        if (kind == Kind.INTRO) intro = null else music = null
    }

    private fun copyIn(context: Context, kind: Kind, uri: Uri): Any {
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (!mime.startsWith(kind.mimePrefix)) return Result.UNSUPPORTED
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        val temp = File(dir, "${kind.key}-incoming.tmp")
        return try {
            var total = 0L
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > kind.maxBytes) return@use false
                        output.write(buffer, 0, read)
                    }
                    true
                }
            } ?: false
            if (!copied) {
                temp.delete()
                return if (total > kind.maxBytes) Result.TOO_BIG else Result.FAILED
            }
            dir.listFiles()?.filter { it.name.startsWith(kind.key + "-") && it != temp }?.forEach { it.delete() }
            val target = File(dir, "${kind.key}-${System.currentTimeMillis()}.media")
            if (!temp.renameTo(target)) {
                temp.delete()
                return Result.FAILED
            }
            target
        } catch (e: Exception) {
            temp.delete()
            Result.FAILED
        }
    }
}

/** Plays the intro video once per start, then keeps the menu music going while the launcher is in front. */
@Composable
internal fun MenuMediaHost() {
    val context = LocalContext.current.applicationContext
    remember { MenuMediaStore.load(context) }
    val intro = MenuMediaStore.intro
    var playing by remember {
        val start = intro != null && !MenuMediaStore.introStarted
        if (start) MenuMediaStore.introStarted = true
        mutableStateOf(start)
    }
    if (playing && intro != null) IntroVideo(intro) { playing = false }
    val allowed = !(playing && intro != null)
    SideEffect { MenuMediaStore.introPlaying = !allowed }
    if (MenuMediaStore.youtube != null) {
        if (!Themes.isAero(LocalPalette.current.id)) YouTubeLayer()
    } else MenuMusic(allowed)
}

private val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
private val LIST_ID = Regex("^[A-Za-z0-9_-]{10,64}$")

/** Reads a YouTube, YouTube Music or youtu.be link into "v:<video id>" or "p:<playlist id>". Auto-generated mixes (RD…) fall back to the video. */
internal fun parseYoutube(input: String): String? {
    val text = input.trim()
    if (text.isEmpty()) return null
    val uri = runCatching { java.net.URI(if (text.startsWith("http", ignoreCase = true)) text else "https://$text") }.getOrNull() ?: return null
    val host = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return null
    val path = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
    val query = uri.rawQuery.orEmpty().split('&').mapNotNull { part -> part.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
    val video = when (host) {
        "youtu.be" -> path.firstOrNull()
        "youtube.com", "music.youtube.com" -> when (path.firstOrNull()) {
            "watch" -> query["v"]
            "shorts", "embed", "live", "v" -> path.getOrNull(1)
            else -> null
        }
        else -> return null
    }?.takeIf { VIDEO_ID.matches(it) }
    val list = query["list"]?.takeIf { LIST_ID.matches(it) && !it.startsWith("RD") }
    return when {
        list != null -> "p:$list"
        video != null -> "v:$video"
        else -> null
    }
}

private fun youtubeHtml(target: String, volume: Int): String {
    val playlist = target.startsWith("p:")
    val id = target.drop(2)
    val source = if (playlist) "playerVars:{listType:'playlist',list:'$id',autoplay:1,playsinline:1,rel:0,loop:1}"
    else "videoId:'$id',playerVars:{autoplay:1,playsinline:1,rel:0,loop:1,playlist:'$id'}"
    return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>" +
        "<style>html,body{margin:0;height:100%;background:#000}#p{width:100%;height:100%}</style></head><body><div id='p'></div>" +
        "<script src='https://www.youtube.com/iframe_api'></script><script>" +
        "var player;" +
        "function onYouTubeIframeAPIReady(){player=new YT.Player('p',{width:'100%',height:'100%',$source," +
        "events:{onReady:function(e){e.target.setVolume($volume);e.target.playVideo();}}});}" +
        "function setVol(v){if(player&&player.setVolume){player.setVolume(v);}}" +
        "</script></body></html>"
}

/** Whether the launcher is on screen with no game running. Menu music, the YouTube player and the animated background all stop when it is false. */
internal object UiPower {
    var gameRunning by mutableStateOf(false)
}

@Composable
internal fun rememberUiActive(): Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumed = true
            if (event == Lifecycle.Event.ON_PAUSE) resumed = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return resumed && !UiPower.gameRunning
}

/**
 * Plays the YouTube link in YouTube's embedded player. The player is a 200 x 200 view in a corner; with the Aero themes it is placed
 * beneath the animated background so nothing shows, and any other theme draws it on top. Leaving the launcher, starting a game or
 * playing the intro removes it, which stops the sound.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun YouTubeLayer() {
    val target = MenuMediaStore.youtube ?: return
    val active = rememberUiActive() && !MenuMediaStore.introPlaying
    val level = MenuMediaStore.volume
    val web = remember { arrayOfNulls<WebView>(1) }
    LaunchedEffect(level) { web[0]?.evaluateJavascript("setVol($level)", null) }
    if (!active) return
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
        AndroidView(
            modifier = Modifier.padding(12.dp).size(200.dp).clip(RoundedCornerShape(14.dp)),
            factory = { viewContext ->
                WebView(viewContext).apply {
                    isFocusable = false
                    isFocusableInTouchMode = false
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    setBackgroundColor(android.graphics.Color.BLACK)
                    setOnTouchListener { _, _ -> true }
                    web[0] = this
                    loadDataWithBaseURL("https://" + viewContext.packageName, youtubeHtml(target, level), "text/html", "utf-8", null)
                }
            },
            onRelease = {
                it.stopLoading()
                it.destroy()
                web[0] = null
            },
        )
    }
}

private fun TextureView.fitInside(videoWidth: Int, videoHeight: Int) {
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f || videoWidth <= 0 || videoHeight <= 0) return
    val scale = min(w / videoWidth, h / videoHeight)
    setTransform(Matrix().apply { setScale(videoWidth * scale / w, videoHeight * scale / h, w / 2f, h / 2f) })
}

@Composable
private fun IntroVideo(file: File, onDone: () -> Unit) {
    val done = rememberUpdatedState(onDone)
    val focus = remember { FocusRequester() }
    val player = remember(file) { arrayOfNulls<MediaPlayer>(1) }
    val size = remember(file) { intArrayOf(0, 0) }
    DisposableEffect(file) {
        onDispose {
            runCatching { player[0]?.release() }
            player[0] = null
        }
    }
    val glide = LocalFocusGlide.current
    DisposableEffect(glide) {
        glide?.hidden = true
        onDispose { glide?.hidden = false }
    }
    BackHandler { done.value() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(focus).focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) done.value()
                true
            }
            .pointerInput(Unit) { detectTapGestures { done.value() } },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                val view = TextureView(viewContext)
                view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                        val mp = MediaPlayer()
                        player[0] = mp
                        try {
                            mp.setDataSource(file.absolutePath)
                            mp.setSurface(Surface(texture))
                            mp.setOnVideoSizeChangedListener { _, w, h ->
                                size[0] = w
                                size[1] = h
                                view.fitInside(w, h)
                            }
                            mp.setOnPreparedListener { it.start() }
                            mp.setOnCompletionListener { done.value() }
                            mp.setOnErrorListener { _, _, _ ->
                                done.value()
                                true
                            }
                            mp.prepareAsync()
                        } catch (e: Exception) {
                            runCatching { mp.release() }
                            player[0] = null
                            done.value()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = view.fitInside(size[0], size[1])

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
}

@Composable
private fun MenuMusic(allowed: Boolean) {
    val file = MenuMediaStore.music
    val volume = rememberUpdatedState(MenuMediaStore.volume)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) foreground = true
            if (event == Lifecycle.Event.ON_PAUSE) foreground = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val active = file != null && allowed && foreground && !UiPower.gameRunning
    val holder = remember { arrayOfNulls<MediaPlayer>(1) }
    val resumeAt = remember(file) { intArrayOf(0) }
    DisposableEffect(file, active) {
        if (!active || file == null) return@DisposableEffect onDispose { }
        val mp = MediaPlayer()
        holder[0] = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
            )
            mp.setDataSource(file.absolutePath)
            mp.isLooping = true
            mp.setVolume(volume.value / 100f, volume.value / 100f)
            mp.setOnPreparedListener {
                if (resumeAt[0] > 0) runCatching { it.seekTo(resumeAt[0]) }
                it.start()
            }
            mp.setOnErrorListener { _, _, _ -> true }
            mp.prepareAsync()
        } catch (e: Exception) {
            runCatching { mp.release() }
            holder[0] = null
        }
        onDispose {
            runCatching { resumeAt[0] = holder[0]?.currentPosition ?: resumeAt[0] }
            runCatching { holder[0]?.release() }
            holder[0] = null
        }
    }
    val level = MenuMediaStore.volume
    LaunchedEffect(level, active) {
        holder[0]?.let { runCatching { it.setVolume(level / 100f, level / 100f) } }
    }
}
