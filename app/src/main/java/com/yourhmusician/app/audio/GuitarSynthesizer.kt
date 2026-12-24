package com.yourhmusician.app.audio

import com.yourhmusician.app.content.Exercise
import com.yourhmusician.app.content.PatternEvent
import com.yourhmusician.app.content.PracticeKind
import com.yourhmusician.app.content.StrumDirection
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.content.midiNotes
import com.yourhmusician.app.content.midiToFrequency
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Offline Karplus–Strong acoustic guitar renderer. A whole short take is mixed into PCM in
 * memory, giving the transport one sample clock for the metronome, guitar and animated playhead.
 */
object GuitarSynthesizer {
    const val SampleRate = 44100
    private const val TailMillis = 420

    fun render(
        exercise: Exercise,
        bpm: Int,
        includeGuitar: Boolean,
        includeMetronome: Boolean,
        countInBeats: Int = 0,
        sampleRate: Int = SampleRate,
    ): ShortArray {
        val beatSec = 60.0 / bpm.coerceAtLeast(20)
        val totalBeats = exercise.totalBeats
        val totalSeconds = (countInBeats + totalBeats) * beatSec + TailMillis / 1000.0
        val pcm = FloatArray((totalSeconds * sampleRate).roundToInt().coerceAtLeast(1))

        if (includeMetronome) {
            val clicks = countInBeats + kotlin.math.ceil(totalBeats.toDouble()).toInt()
            for (audioBeat in 0 until clicks) {
                val start = (audioBeat * beatSec * sampleRate).roundToInt()
                addClick(pcm, start, sampleRate, accent = audioBeat % 4 == 0)
            }
        }

        if (includeGuitar) {
            for ((eventIndex, event) in exercise.events.withIndex()) {
                val start = ((countInBeats + event.beat) * beatSec * sampleRate).roundToInt()
                if (event.strum != null) {
                    addStrum(pcm, start, sampleRate, event, eventIndex)
                } else {
                    val midi = event.midi ?: continue
                    addPlucked(pcm, start, sampleRate, midi, event.velocity, eventIndex)
                }
            }
        }
        return toPcm16(pcm)
    }

    private fun addClick(out: FloatArray, start: Int, sr: Int, accent: Boolean) {
        if (start !in out.indices) return
        val frequency = if (accent) 1760.0 else 1320.0
        val length = (sr * 0.028).roundToInt()
        val amp = if (accent) 0.24f else 0.15f
        var i = 0
        while (i < length && start + i < out.size) {
            val t = i.toDouble() / sr
            val env = exp(-t / 0.007)
            out[start + i] += (sin(2.0 * PI * frequency * t) * env * amp).toFloat()
            i++
        }
    }

    private fun addStrum(out: FloatArray, start: Int, sr: Int, event: PatternEvent, eventIndex: Int) {
        val chord = StudioContent.chords[event.chordName] ?: return
        val notes = chord.midiNotes()
        if (notes.isEmpty()) return
        val ordered = if (event.strum == StrumDirection.Down) notes else notes.reversed()
        val spacing = if (event.strum == StrumDirection.Down) 0.016 else 0.011
        val velocityScale = if (event.strum == StrumDirection.Up) 0.62f else 0.86f
        ordered.forEachIndexed { index, midi ->
            val delay = (index * spacing * sr).roundToInt()
            addPlucked(out, start + delay, sr, midi, event.velocity * velocityScale, eventIndex * 13 + index)
        }
    }

    private fun addPlucked(
        out: FloatArray,
        start: Int,
        sr: Int,
        midi: Int,
        velocity: Float,
        salt: Int,
    ) {
        if (start >= out.size || start < 0) return
        val frequency = midiToFrequency(midi)
        val delayLength = max(2, (sr / frequency - 0.5).roundToInt())
        val ring = FloatArray(delayLength)
        var seed = (midi * 73856093) xor (salt * 19349663) xor 0x5bd1e995
        var previousNoise = 0f
        val brightness = 0.58f
        for (i in ring.indices) {
            seed = seed * 1664525 + 1013904223
            val white = ((seed ushr 8) and 0xFFFF) / 32768f - 1f
            val softened = brightness * white + (1f - brightness) * previousNoise
            previousNoise = softened
            ring[i] = softened
        }
        // Remove initial DC so the pluck does not produce a low thump.
        var dc = 0f
        for (v in ring) dc += v
        dc /= ring.size
        for (i in ring.indices) ring[i] -= dc

        val t60 = when {
            midi <= 47 -> 2.9f
            midi <= 55 -> 2.4f
            midi <= 62 -> 1.9f
            else -> 1.55f
        }
        val decay = exp(-6.9078 / (t60 * sr)).toFloat()
        val duration = min(out.size - start, (t60 * 1.05f * sr).roundToInt())
        val gain = 0.34f * velocity.coerceIn(0.15f, 1f)
        var index = 0
        var sample = 0
        while (sample < duration) {
            val current = ring[index]
            val nextIndex = if (index + 1 == delayLength) 0 else index + 1
            val smoothed = 0.5f * (current + ring[nextIndex])
            ring[index] = smoothed * decay
            out[start + sample] += current * gain
            index = nextIndex
            sample++
        }
    }

    private fun toPcm16(input: FloatArray): ShortArray {
        val result = ShortArray(input.size)
        for (i in input.indices) {
            val soft = tanh(input[i] * 1.15f)
            result[i] = (soft * 0.93f * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return result
    }

    /** Renders only the click grid; used by the guide-only scored picking session. */
    fun renderMetronomeOnly(
        exercise: Exercise,
        bpm: Int,
        countInBeats: Int,
        sampleRate: Int = SampleRate,
    ): ShortArray = render(
        exercise = exercise,
        bpm = bpm,
        includeGuitar = false,
        includeMetronome = true,
        countInBeats = countInBeats,
        sampleRate = sampleRate,
    )

    fun renderGuide(
        exercise: Exercise,
        bpm: Int,
        includeMetronome: Boolean,
        countInBeats: Int,
        sampleRate: Int = SampleRate,
    ): ShortArray = render(
        exercise = exercise,
        bpm = bpm,
        includeGuitar = true,
        includeMetronome = includeMetronome,
        countInBeats = countInBeats,
        sampleRate = sampleRate,
    )

    fun isGuided(kind: PracticeKind): Boolean = kind == PracticeKind.Guided
}
