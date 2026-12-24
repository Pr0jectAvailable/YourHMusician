package com.yourhmusician.app.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/** Small factory that prefers unprocessed microphone PCM when the device supports it. */
internal object AudioRecordFactory {
    @SuppressLint("MissingPermission")
    fun create(sampleRate: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.UNPROCESSED,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
        )
        for (source in sources) {
            try {
                val min = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                if (min <= 0) continue
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .build()
                val record = AudioRecord.Builder()
                    .setAudioSource(source)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(max(min * 2, sampleRate / 8 * 2))
                    .build()
                if (record.state == AudioRecord.STATE_INITIALIZED) return record
                record.release()
            } catch (_: Throwable) {
                // Try the next source.
            }
        }
        return null
    }
}

data class CaptureResult(
    val samples: ShortArray,
    val sampleRate: Int,
    val startNanos: Long,
)

/**
 * Captures continuous raw PCM for the duration of a scored picking attempt. Everything stays
 * in RAM and is released as soon as the attempt ends; no audio file is written.
 */
class MicCapture(private val sampleRate: Int = GuitarSynthesizer.SampleRate) {
    private var record: AudioRecord? = null
    private var thread: Thread? = null
    private val running = AtomicBoolean(false)
    /** Growable raw PCM buffer. [totalSamples] and [pcmBuffer] are guarded by [bufferLock]. */
    private val bufferLock = Any()
    private var pcmBuffer = ShortArray(max(sampleRate * 4, 8192))
    private var totalSamples = 0
    @Volatile private var startNanos: Long = 0L
    @Volatile var lastError: String? = null
        private set

    val isCapturing: Boolean get() = running.get()

    /** Monotonic clock estimate for the first captured frame. */
    val startTimeNanos: Long get() = startNanos

    /** Frames safely readable for incremental evaluation without stopping the capture. */
    fun availableFrames(): Int = synchronized(bufferLock) { totalSamples }

    /** Copies one finished event window. Returns null until both bounds are captured. */
    fun snapshotRange(startInclusive: Int, endExclusive: Int): ShortArray? = synchronized(bufferLock) {
        if (startInclusive < 0 || endExclusive > totalSamples || endExclusive <= startInclusive) return null
        pcmBuffer.copyOfRange(startInclusive, endExclusive)
    }

    private fun append(frames: ShortArray, count: Int) = synchronized(bufferLock) {
        val needed = totalSamples + count
        if (needed > pcmBuffer.size) {
            var capacity = pcmBuffer.size
            while (capacity < needed) capacity = max(capacity * 2, needed)
            pcmBuffer = pcmBuffer.copyOf(capacity)
        }
        frames.copyInto(pcmBuffer, totalSamples, 0, count)
        totalSamples = needed
    }

    private fun clearBuffer() = synchronized(bufferLock) {
        totalSamples = 0
    }

    private fun snapshotAll(): ShortArray = synchronized(bufferLock) {
        pcmBuffer.copyOf(totalSamples)
    }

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
        clearBuffer()
        lastError = null
        running.set(true)
        startNanos = System.nanoTime()
        thread = Thread({
            val buffer = ShortArray(2048)
            try {
                while (running.get()) {
                    val count = rec.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        append(buffer, count)
                    } else if (count < 0) {
                        lastError = "Захват звука прервался"
                        break
                    }
                }
            } catch (_: Throwable) {
                if (running.get()) lastError = "Захват звука прервался"
            }
        }, "studio-mic-capture").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
        return true
    }

    fun stop(): CaptureResult? {
        if (!running.getAndSet(false)) return null
        try {
            record?.stop()
        } catch (_: Throwable) {
        }
        try {
            thread?.join(700)
        } catch (_: InterruptedException) {
        }
        try {
            record?.release()
        } catch (_: Throwable) {
        }
        record = null
        thread = null
        return CaptureResult(snapshotAll(), sampleRate, startNanos)
    }

    fun cancel() {
        running.set(false)
        try {
            record?.stop()
        } catch (_: Throwable) {
        }
        try {
            record?.release()
        } catch (_: Throwable) {
        }
        record = null
        clearBuffer()
    }
}

/**
 * Streams a rendered PCM buffer to AudioTrack. [positionFrames] follows the actual playback
 * head, so pausing freezes the timeline and the visual playhead follows what is heard.
 */
class TrackingPlayer(
    context: Context,
    private val pcm: ShortArray,
    private val sampleRate: Int,
    initialFrame: Int = 0,
) {
    /** Logical starting frame inside [pcm]; seeking creates a new paused player at that offset. */
    private val baseFrame: Int = initialFrame.coerceIn(0, pcm.size)
    private var track: AudioTrack? = null
    private var writer: Thread? = null
    private val running = AtomicBoolean(false)
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    @Volatile private var paused = false
    @Volatile private var startedAtMs = 0L
    @Volatile private var stopStartedAtMs = 0L
    @Volatile private var stopStartedPosition = 0
    @Volatile var lastError: String? = null
        private set

    val totalFrames: Int get() = pcm.size

    fun start(pausedAtStart: Boolean = false): Boolean {
        if (track != null) return false
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) {
            lastError = "Аудиовыход недоступен"
            return false
        }
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val created = try {
            AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(max(minBuffer * 2, 8192))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        } catch (_: Throwable) {
            null
        }
        if (created == null || created.state != AudioTrack.STATE_INITIALIZED) {
            created?.release()
            lastError = "Аудиовыход недоступен"
            return false
        }
        track = created
        running.set(true)
        paused = pausedAtStart
        stopStartedPosition = baseFrame
        startedAtMs = SystemClock.elapsedRealtime()
        if (!paused) {
            try {
                created.play()
            } catch (_: Throwable) {
                running.set(false)
                track = null
                created.release()
                lastError = "Не удалось запустить воспроизведение"
                return false
            }
            requestFocus()
        }
        writer = Thread({
            var offset = baseFrame
            try {
                while (running.get() && offset < pcm.size) {
                    val count = minOf(2048, pcm.size - offset)
                    val written = created.write(pcm, offset, count, AudioTrack.WRITE_BLOCKING)
                    if (written < 0) break
                    offset += written
                }
            } catch (_: Throwable) {
            }
        }, "studio-audio-output").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
        return true
    }

    fun pause() {
        if (paused) return
        paused = true
        stopStartedAtMs = SystemClock.elapsedRealtime()
        stopStartedPosition = nativePosition()
        try {
            track?.pause()
        } catch (_: Throwable) {
        }
    }

    /**
     * Resumes a normal pause or a player prepared at a seek offset. A prepared track is not
     * audible until this call, so scrubbing pauses never leak a short sample.
     */
    fun resume() {
        if (!paused) return
        paused = false
        startedAtMs = SystemClock.elapsedRealtime()
        try {
            track?.play()
        } catch (_: Throwable) {
        }
        requestFocus()
    }

    val isPaused: Boolean get() = paused

    private fun nativePosition(): Int {
        val t = track ?: return baseFrame
        return try {
            val timestamp = AudioTimestamp()
            val relative = if (t.getTimestamp(timestamp)) {
                val ageMs = ((System.nanoTime() - timestamp.nanoTime) / 1_000_000L).coerceAtLeast(0L)
                timestamp.framePosition + ageMs * sampleRate / 1000L
            } else {
                t.playbackHeadPosition.toLong()
            }
            (baseFrame + relative).toInt().coerceIn(baseFrame, totalFrames)
        } catch (_: Throwable) {
            baseFrame
        }
    }

    /** Logical frames presented so far (including those still in the output pipeline). */
    fun positionFrames(): Int {
        val t = track ?: return baseFrame
        if (paused) return stopStartedPosition.coerceIn(baseFrame, totalFrames)
        val raw = try {
            t.playbackHeadPosition
        } catch (_: Throwable) {
            0
        }
        // Some emulators report no presented frames while still rendering. Keep the UI clock
        // honest in that case by following elapsed wall time instead of freezing forever.
        val wall = ((SystemClock.elapsedRealtime() - startedAtMs) * sampleRate / 1000L).toInt()
        val position = if (raw == 0 && wall > 180) wall else max(raw, 0)
        return (baseFrame + position).coerceIn(baseFrame, totalFrames)
    }

    fun release() {
        running.set(false)
        val t = track
        track = null
        try {
            t?.pause()
            t?.flush()
        } catch (_: Throwable) {
        }
        try {
            t?.release()
        } catch (_: Throwable) {
        }
        try {
            writer?.join(600)
        } catch (_: InterruptedException) {
        }
        writer = null
        abandonFocus()
    }

    private fun requestFocus() {
        val am = audioManager ?: return
        try {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
                }
                .build()
            focusRequest = request
            am.requestAudioFocus(request)
        } catch (_: Throwable) {
        }
    }

    private fun abandonFocus() {
        val am = audioManager ?: return
        try {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
        } catch (_: Throwable) {
        }
        focusRequest = null
    }
}
