package com.yourhmusician.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Tiny broadband input meter for the first-run microphone chapter. Unlike the tuner's raw-input
 * path this deliberately opens the ordinary MIC source: it applies the platform's normal input
 * processing and is also the source supplied by the Android Emulator when host audio is allowed.
 * Audio stays in one reusable PCM chunk, is never persisted and the callback reports only dBFS.
 */
class GuideMicInputEngine(
    private val sampleRate: Int = GuitarSynthesizer.SampleRate,
    private val onLevelDb: (Double) -> Unit,
) {
    private var record: AudioRecord? = null
    private var thread: Thread? = null
    private val running = AtomicBoolean(false)

    @Volatile
    var lastError: String? = null
        private set

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running.get()) return true
        val min = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (min <= 0) {
            lastError = "Микрофон недоступен на этом устройстве"
            return false
        }
        val created = try {
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .build()
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(format)
                .setBufferSizeInBytes(max(min * 2, sampleRate / 5 * 2))
                .build()
        } catch (_: Throwable) {
            null
        }
        if (created == null || created.state != AudioRecord.STATE_INITIALIZED) {
            try {
                created?.release()
            } catch (_: Throwable) {
            }
            lastError = "Микрофон недоступен на этом устройстве"
            return false
        }
        try {
            created.startRecording()
        } catch (_: Throwable) {
            created.release()
            lastError = "Не удалось включить микрофон"
            return false
        }
        record = created
        lastError = null
        running.set(true)
        thread = Thread({
            val chunk = ShortArray(2048)
            var failures = 0
            try {
                while (running.get()) {
                    val count = created.read(chunk, 0, chunk.size)
                    if (count > 0) {
                        failures = 0
                        var sum = 0.0
                        for (i in 0 until count) {
                            val value = chunk[i].toDouble()
                            sum += value * value
                        }
                        val rms = sqrt(sum / count)
                        val db = if (rms <= 0.0) -120.0 else 20.0 * log10(rms / 32768.0)
                        if (running.get()) onLevelDb(db.coerceIn(-120.0, 0.0))
                    } else if (count < 0) {
                        failures++
                        if (failures >= 3) {
                            lastError = "Захват звука прервался"
                            break
                        }
                    }
                }
            } catch (_: Throwable) {
                if (running.get()) lastError = "Захват звука прервался"
            }
        }, "guide-mic-meter").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
        return true
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        try {
            record?.stop()
        } catch (_: Throwable) {
        }
        try {
            thread?.join(600)
        } catch (_: InterruptedException) {
        }
        try {
            record?.release()
        } catch (_: Throwable) {
        }
        record = null
        thread = null
    }
}
