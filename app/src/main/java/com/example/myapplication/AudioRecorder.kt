package com.example.myapplication

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class AudioRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outFile: File? = null

    fun start(): File {
        val dir = File(context.cacheDir, "rec")
        if (!dir.exists()) dir.mkdirs()

        val file = File(dir, "rec_${System.currentTimeMillis()}.m4a")
        outFile = file

        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioEncodingBitRate(128000)
        r.setAudioSamplingRate(44100)
        r.setOutputFile(file.absolutePath)

        r.prepare()
        r.start()

        recorder = r
        return file
    }

    fun stop(): File? {
        val r = recorder ?: return outFile
        try {
            r.stop()
        } catch (_: Throwable) {
            // ignore
        } finally {
            try { r.release() } catch (_: Throwable) {}
            recorder = null
        }
        return outFile
    }
}
