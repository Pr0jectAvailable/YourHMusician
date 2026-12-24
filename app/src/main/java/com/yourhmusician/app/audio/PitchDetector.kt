package com.yourhmusician.app.audio

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

data class PitchEstimate(
    /** Fundamental frequency, or null when no stable periodic signal was found. */
    val frequencyHz: Double?,
    /** 0..1 confidence derived from the YIN aperiodicity minimum. */
    val confidence: Float,
    /** RMS level in dBFS. */
    val rmsDb: Double,
    /** Linear RMS of the analysed PCM. */
    val rms: Double,
)

/**
 * Pure-Kotlin YIN pitch tracker used by both the tuner and the picking evaluator.
 * Keeping the DSP free of Android types makes it testable against synthetic PCM.
 */
object PitchDetector {
    private const val MinFrequencyHz = 65.0
    private const val MaxFrequencyHz = 700.0

    fun analyze(samples: ShortArray, sampleRate: Int): PitchEstimate {
        if (samples.size < 256 || sampleRate <= 0) return PitchEstimate(null, 0f, -120.0, 0.0)
        // Averages adjacent samples, which is enough anti-aliasing for the pitched guitar band.
        val decimated = FloatArray(samples.size / 2)
        var sum = 0.0
        for (i in samples.indices) {
            val v = samples[i] / 32768.0
            sum += v * v
            if (i % 2 == 1) decimated[i / 2] += (v / 2.0).toFloat()
            else decimated[i / 2] = (v / 2.0).toFloat()
        }
        val rms = sqrt(max(0.0, sum / samples.size))
        val rmsDb = 20.0 * log10(max(rms, 1e-6))

        var mean = 0.0
        for (v in decimated) mean += v
        mean /= decimated.size
        for (i in decimated.indices) decimated[i] = (decimated[i] - mean).toFloat()

        val sr = sampleRate / 2.0
        val n = decimated.size
        val tauMin = max(2, (sr / MaxFrequencyHz).toInt())
        val tauMax = min(n / 2 - 1, (sr / MinFrequencyHz).toInt())
        if (tauMax <= tauMin + 2) return PitchEstimate(null, 0f, rmsDb, rms)
        val w = n - tauMax
        if (w < 128) return PitchEstimate(null, 0f, rmsDb, rms)

        val diff = DoubleArray(tauMax + 1)
        for (tau in 1..tauMax) {
            var acc = 0.0
            var j = 0
            while (j < w) {
                val d = decimated[j] - decimated[j + tau]
                acc += d * d
                j++
            }
            diff[tau] = acc
        }
        val cmndf = DoubleArray(tauMax + 1)
        cmndf[0] = 1.0
        var running = 0.0
        for (tau in 1..tauMax) {
            running += diff[tau]
            cmndf[tau] = if (running <= 1e-12) 1.0 else diff[tau] * tau / running
        }

        var bestTau = -1
        var tau = tauMin
        while (tau < tauMax) {
            if (cmndf[tau] < 0.15) {
                while (tau + 1 < tauMax && cmndf[tau + 1] < cmndf[tau]) tau++
                bestTau = tau
                break
            }
            tau++
        }
        if (bestTau == -1) {
            var minValue = Double.MAX_VALUE
            for (t in tauMin..tauMax) {
                if (cmndf[t] < minValue) {
                    minValue = cmndf[t]
                    bestTau = t
                }
            }
            if (minValue > 0.40) {
                return PitchEstimate(null, (1.0 - minValue).coerceIn(0.0, 1.0).toFloat(), rmsDb, rms)
            }
        }

        var refined = bestTau.toDouble()
        if (bestTau in (tauMin + 1) until tauMax) {
            val left = cmndf[bestTau - 1]
            val center = cmndf[bestTau]
            val right = cmndf[bestTau + 1]
            val denom = left - 2 * center + right
            if (kotlin.math.abs(denom) > 1e-12) {
                refined += 0.5 * (left - right) / denom
            }
        }
        if (refined <= 0.0) return PitchEstimate(null, 0f, rmsDb, rms)
        val frequency = sr / refined
        if (frequency !in MinFrequencyHz..MaxFrequencyHz) {
            return PitchEstimate(null, (1.0 - cmndf[bestTau]).coerceIn(0.0, 1.0).toFloat(), rmsDb, rms)
        }
        val confidence = (1.0 - cmndf[bestTau]).coerceIn(0.0, 1.0).toFloat()
        return PitchEstimate(frequency, confidence, rmsDb, rms)
    }

    fun centsBetween(frequencyHz: Double, referenceHz: Double): Double =
        1200.0 * (log2(frequencyHz / referenceHz))

    fun nearestMidi(frequencyHz: Double): Int = (69 + 12 * log2(frequencyHz / 440.0)).toInt().let {
        val exact = 69 + 12 * log2(frequencyHz / 440.0)
        kotlin.math.round(exact).toInt()
    }

    fun midiName(midi: Int): String {
        val names = arrayOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
        return names[((midi % 12) + 12) % 12]
    }

    private fun log2(value: Double): Double = kotlin.math.ln(value) / kotlin.math.ln(2.0)
}
