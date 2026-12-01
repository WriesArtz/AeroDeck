package com.droiddeck.launcher.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.droiddeck.launcher.session.SessionPrefs
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AeroBackdropStore {
    const val MAX_BYTES = 200L shl 20
    private const val DIR = "aero-backdrop"

    class Custom(val file: File, val video: Boolean)

    enum class Result { OK, TOO_BIG, UNSUPPORTED, FAILED }

    var current by mutableStateOf<Custom?>(null)
        private set

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        current = SessionPrefs.aeroBackdrop(context)?.let(::File)?.takeIf { it.isFile }?.let { Custom(it, it.extension == "mp4") }
    }

    suspend fun import(context: Context, uri: Uri): Result {
        val result = withContext(Dispatchers.IO) { copyIn(context, uri) }
        if (result is Imported) {
            SessionPrefs.setAeroBackdrop(context, result.custom.file.absolutePath)
            current = result.custom
            return Result.OK
        }
        return (result as Failed).reason
    }

    fun clear(context: Context) {
        File(context.filesDir, DIR).deleteRecursively()
        SessionPrefs.setAeroBackdrop(context, null)
        current = null
    }

    private sealed interface Outcome
    private class Imported(val custom: Custom) : Outcome
    private class Failed(val reason: Result) : Outcome

    private fun copyIn(context: Context, uri: Uri): Outcome {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val video = mime.startsWith("video/")
        if (!video && !mime.startsWith("image/")) return Failed(Result.UNSUPPORTED)
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        val temp = File(dir, "incoming.tmp")
        return try {
            var total = 0L
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_BYTES) return@use false
                        output.write(buffer, 0, read)
                    }
                    true
                }
            } ?: false
            if (!copied) {
                temp.delete()
                return Failed(if (total > MAX_BYTES) Result.TOO_BIG else Result.FAILED)
            }
            dir.listFiles()?.filter { it != temp }?.forEach { it.delete() }
            val target = File(dir, "background-${System.currentTimeMillis()}.${if (video) "mp4" else "img"}")
            if (!temp.renameTo(target)) {
                temp.delete()
                return Failed(Result.FAILED)
            }
            Imported(Custom(target, video))
        } catch (e: Exception) {
            temp.delete()
            Failed(Result.FAILED)
        }
    }
}
