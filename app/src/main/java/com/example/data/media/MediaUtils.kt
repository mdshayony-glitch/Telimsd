package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MediaUtils {
    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingStartMs: Long = 0L
    private var player: MediaPlayer? = null

    fun compressUriToBase64(context: Context, uri: Uri, maxDim: Int = 900, quality: Int = 62): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)

            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null

            var curQuality = quality
            val out = ByteArrayOutputStream()
            do {
                out.reset()
                bmp.compress(Bitmap.CompressFormat.JPEG, curQuality, out)
                curQuality -= 10
            } while (out.size() > 420_000 && curQuality >= 22)

            bmp.recycle()
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    fun startVoiceRecording(context: Context): Boolean {
        return try {
            stopVoiceRecordingDiscard()
            val file = File(context.cacheDir, "alap_voice_${System.currentTimeMillis()}.m4a")
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(32000)
                setAudioSamplingRate(16000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            recordingFile = file
            recordingStartMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            stopVoiceRecordingDiscard()
            false
        }
    }

    fun stopVoiceRecordingAndEncode(): Pair<String, Int>? {
        val rec = recorder ?: return null
        val file = recordingFile ?: return null
        val durationSec = ((System.currentTimeMillis() - recordingStartMs) / 1000L).toInt().coerceAtLeast(1)
        return try {
            rec.stop()
            rec.release()
            recorder = null
            val bytes = file.readBytes()
            file.delete()
            recordingFile = null
            if (bytes.size > 480_000 || bytes.isEmpty()) null
            else Base64.encodeToString(bytes, Base64.NO_WRAP) to durationSec
        } catch (_: Exception) {
            stopVoiceRecordingDiscard()
            null
        }
    }

    fun stopVoiceRecordingDiscard() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        recordingFile?.delete()
        recordingFile = null
    }

    fun playBase64Voice(context: Context, base64: String, onComplete: () -> Unit) {
        stopPlayback()
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val temp = File(context.cacheDir, "alap_play_tmp.m4a")
            FileOutputStream(temp).use { it.write(bytes) }
            val mp = MediaPlayer().apply {
                setDataSource(temp.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                    onComplete()
                }
                start()
            }
            player = mp
        } catch (_: Exception) {
            stopPlayback()
            onComplete()
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    fun toBengaliDigits(input: String): String {
        val map = mapOf(
            '0' to '০', '1' to '১', '2' to '২', '3' to '৩', '4' to '৪',
            '5' to '৫', '6' to '৬', '7' to '৭', '8' to '৮', '9' to '৯',
        )
        return buildString(input.length) {
            for (ch in input) append(map[ch] ?: ch)
        }
    }

    fun formatTimeBn(millis: Long): String {
        if (millis <= 0L) return ""
        val sdf = SimpleDateFormat("h:mm a", Locale.US)
        val raw = sdf.format(Date(millis))
            .replace("AM", "পূর্বাহ্ণ")
            .replace("PM", "অপরাহ্ণ")
        return toBengaliDigits(raw)
    }

    fun formatDateBn(millis: Long): String {
        val sdf = SimpleDateFormat("d MMM yyyy", Locale.US)
        return toBengaliDigits(sdf.format(Date(millis)))
    }

    fun formatDurationBn(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        return toBengaliDigits(String.format(Locale.US, "%02d:%02d", m, s))
    }

    fun formatBytesBn(bytes: Long): String {
        return when {
            bytes < 1024 -> "${toBengaliDigits(bytes.toString())} B"
            bytes < 1024 * 1024 -> "${toBengaliDigits(String.format(Locale.US, "%.1f", bytes / 1024.0))} KB"
            else -> "${toBengaliDigits(String.format(Locale.US, "%.2f", bytes / (1024.0 * 1024.0)))} MB"
        }
    }
}
