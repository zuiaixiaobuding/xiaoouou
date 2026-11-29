package com.example.xiaoouou.util

import android.content.Context
import android.media.MediaRecorder
import android.media.MediaPlayer
import android.os.Environment
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

class AudioRecorderHelper {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startAt: Long = 0L

    fun isRecording(): Boolean = recorder != null

    fun startRecording(context: Context): File? {
        if (recorder != null) return currentFile

        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        if (dir == null) return null

        val name = "memo_" + SimpleDateFormat("yyyyMMdd_HHmmss").format(Date()) + ".m4a"
        val file = File(dir, name)

        @Suppress("deprecation")
        val rec = MediaRecorder()
        try {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setOutputFile(file.absolutePath)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.prepare()
            rec.start()
            recorder = rec
            currentFile = file
            startAt = System.currentTimeMillis()
            return file
        } catch (e: Exception) {
            try { rec.release() } catch (_: Exception) {}
            recorder = null
            currentFile = null
            return null
        }
    }

    fun stopRecording(): File? {
        val rec = recorder ?: return null
        val file = currentFile
        try {
            rec.stop()
        } catch (e: Exception) {
            // ignore, fall through to release
        } finally {
            try { rec.release() } catch (_: Exception) {}
        }
        recorder = null
        currentFile = null
        return if (file != null && file.exists()) file else null
    }

    fun durationSec(): Int {
        if (startAt == 0L) return 0
        return maxOf(1, ((System.currentTimeMillis() - startAt) / 1000L).toInt())
    }

    fun release() {
        if (recorder != null) {
            try { recorder?.release() } catch (_: Exception) {}
            recorder = null
        }
    }
}

class AudioPlayerHelper {
    private var player: MediaPlayer? = null

    fun isPlaying(): Boolean = player != null

    fun play(filePath: String, onCompletion: () -> Unit = {}) {
        stop()
        try {
            val mp = MediaPlayer()
            mp.setDataSource(filePath)
            mp.prepare()
            mp.setOnCompletionListener {
                try { mp.release() } catch (_: Exception) {}
                if (player === mp) player = null
                onCompletion()
            }
            mp.start()
            player = mp
        } catch (e: Exception) {
            try { player?.release() } catch (_: Exception) {}
            player = null
        }
    }

    fun stop() {
        val mp = player ?: return
        try {
            if (mp.isPlaying()) mp.stop()
            mp.release()
        } catch (e: Exception) {
            // ignore
        }
        player = null
    }
}
