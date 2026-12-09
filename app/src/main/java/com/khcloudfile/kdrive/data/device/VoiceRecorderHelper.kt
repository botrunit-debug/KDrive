package com.khcloudfile.kdrive.data.device

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

data class RecordedVoiceNote(
    val file: File,
    val durationSec: Int
)

class VoiceRecorderHelper(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun startRecording(): Boolean {
        if (recorder != null) return false
        return runCatching {
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val useOgg = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            val file = File(dir, "voice_${System.currentTimeMillis()}.${if (useOgg) "ogg" else "m4a"}")
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            if (useOgg) {
                rec.setOutputFormat(MediaRecorder.OutputFormat.OGG)
                rec.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
            } else {
                rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            }
            rec.setAudioEncodingBitRate(32_000)
            rec.setAudioSamplingRate(48_000)
            rec.setOutputFile(file.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            outputFile = file
            startTimeMs = System.currentTimeMillis()
            true
        }.getOrElse {
            cleanup()
            false
        }
    }

    fun stopRecording(): RecordedVoiceNote? {
        val active = recorder ?: return null
        val file = outputFile
        val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(1)
        return runCatching {
            active.stop()
            active.reset()
            active.release()
            recorder = null
            outputFile = null
            if (file != null && file.exists() && file.length() > 256L) {
                RecordedVoiceNote(file = file, durationSec = elapsedSec)
            } else {
                file?.delete()
                null
            }
        }.getOrElse {
            cleanup()
            null
        }
    }

    fun cancelRecording() {
        val file = outputFile
        cleanup()
        file?.delete()
    }

    private fun cleanup() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
    }
}
