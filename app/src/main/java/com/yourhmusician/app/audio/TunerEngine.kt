package com.yourhmusician.app.audio

import android.annotation.SuppressLint
import android.media.AudioRecord
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Continuously reads short microphone frames and reports YIN estimates. The engine itself does
 * not decide whether a pitch is in tune; that belongs to the tuner state holder and its target.
 */
class TunerEngine(
    private val sampleRate: Int = GuitarSynthesizer.SampleRate,
    private val onEstimate: (PitchEstimate) -> Unit,
) {
    private var record: AudioRecord? = null
    private var thread: Thread? = null
    private val running = AtomicBoolean(false)
    @Volatile var lastError: String? = null
        private set

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running.get()) return true
        val rec = AudioRecordFactory.create(sampleRate) ?: run {
            lastError = "Микрофон недоступен на этом устройстве"
            return false
        }
        try {
            rec.startRecording()
        } catch (_: Throwable) {
            rec.release()
            lastError = "Не удалось запустить микрофон"
            return false
        }
        record = rec
        lastError = null
        running.set(true)
        thread = Thread({
            val chunk = ShortArray(2048)
            val rolling = ShortArray(4096)
            var filled = 0
            try {
                while (running.get()) {
                    val count = rec.read(chunk, 0, chunk.size)
                    if (count > 0) {
                        if (count >= rolling.size) {
                            chunk.copyInto(rolling, 0, count - rolling.size, count)
                            filled = rolling.size
                        } else {
                            val keep = (filled + count - rolling.size).coerceAtLeast(0)
                            if (keep > 0) rolling.copyInto(rolling, 0, keep, filled)
                            val remaining = (filled - keep).coerceAtLeast(0)
                            chunk.copyInto(rolling, remaining, 0, count)
                            filled = remaining + count
                        }
                        if (filled >= rolling.size) onEstimate(PitchDetector.analyze(rolling, sampleRate))
                    } else if (count < 0) {
                        lastError = "Захват звука прервался"
                        break
                    }
                }
            } catch (_: Throwable) {
                if (running.get()) lastError = "Захват звука прервался"
            }
        }, "studio-tuner-input").apply {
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
