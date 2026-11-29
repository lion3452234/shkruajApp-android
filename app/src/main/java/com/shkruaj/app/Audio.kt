package com.shkruaj.app

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.*
import java.io.File
import java.util.UUID

const val MAX_VOICE_SECONDS = 60

fun voiceFile(context: Context, name: String) = File(File(context.filesDir, "voice").apply { mkdirs() }, name)
fun newVoiceName() = UUID.randomUUID().toString() + ".m4a"
fun duration(seconds: Int) = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var started = 0L

    fun start(): Boolean {
        cancel()
        val target = voiceFile(context, newVoiceName())
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(16_000)
            r.setAudioEncodingBitRate(24_000)
            r.setOutputFile(target.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = target
            started = SystemClock.elapsedRealtime()
            true
        } catch (e: Exception) {
            r.release()
            target.delete()
            false
        }
    }

    /** Beendet die Aufnahme. Null, wenn sie zu kurz oder fehlerhaft war. */
    fun finish(): Pair<File, Int>? {
        val r = recorder ?: return null
        val target = file ?: return null
        val millis = SystemClock.elapsedRealtime() - started
        recorder = null
        file = null
        val ok = try { r.stop(); true } catch (e: Exception) { false }
        r.release()
        if (!ok || millis < 1000) {
            target.delete()
            return null
        }
        return target to (millis / 1000).toInt().coerceAtMost(MAX_VOICE_SECONDS)
    }

    fun cancel() {
        finish()?.first?.delete()
    }
}

object VoicePlayer {
    var playing by mutableStateOf<String?>(null)
        private set
    private var player: MediaPlayer? = null

    fun toggle(file: File, key: String) {
        val same = playing == key
        stop()
        if (same) return
        val p = MediaPlayer()
        try {
            p.setDataSource(file.absolutePath)
            p.setOnCompletionListener { stop() }
            p.prepare()
            p.start()
            player = p
            playing = key
        } catch (e: Exception) {
            p.release()
        }
    }

    fun stop() {
        player?.release()
        player = null
        playing = null
    }
}
