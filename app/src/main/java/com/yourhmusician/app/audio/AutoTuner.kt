package com.yourhmusician.app.audio

import com.yourhmusician.app.content.TunerTarget
import com.yourhmusician.app.content.midiToFrequency
import kotlin.math.abs
import kotlin.math.roundToInt

data class AutoTunerMatch(
    val targetIndex: Int,
    val target: TunerTarget,
    /** 1 for the fundamental, 2…4 when an upper harmonic was folded to its fundamental. */
    val harmonic: Int,
    /** Cents from the matched open-string target, after harmonic folding. */
    val centsError: Double,
    /** Frequency converted to the fundamental register for display and smoothing. */
    val normalizedHz: Double,
)

/**
 * Pure automatic string matcher for standard guitar tuning (E2 A2 D3 G3 B3 E4).
 * A nearby fundamental always wins. Only when a pitch is not close to any open string do we try
 * conservative harmonic folding (2nd–4th partial), which lets natural harmonics tune a string
 * without making a slightly detuned open string jump to its neighbour.
 */
object AutoTunerMatcher {
    const val DirectToleranceCents = 120.0
    const val HarmonicToleranceCents = 28.0

    fun match(
        frequencyHz: Double,
        tuning: List<TunerTarget> = com.yourhmusician.app.content.StudioContent.tuning,
    ): AutoTunerMatch? {
        if (!frequencyHz.isFinite() || frequencyHz <= 0.0 || tuning.isEmpty()) return null
        val direct = nearest(frequencyHz, tuning)
        if (abs(direct.second) <= DirectToleranceCents) {
            return AutoTunerMatch(direct.first, tuning[direct.first], 1, direct.second, frequencyHz)
        }
        // Upper partials are more likely to be slightly off equal temperament; still require
        // them to be very close to an exact harmonic, otherwise report "not an open string".
        for (harmonic in 2..4) {
            val folded = frequencyHz / harmonic
            val candidate = nearest(folded, tuning)
            if (abs(candidate.second) <= HarmonicToleranceCents) {
                return AutoTunerMatch(candidate.first, tuning[candidate.first], harmonic, candidate.second, folded)
            }
        }
        return null
    }

    private fun nearest(frequencyHz: Double, tuning: List<TunerTarget>): Pair<Int, Double> {
        var bestIndex = 0
        var bestCents = Double.POSITIVE_INFINITY
        tuning.forEachIndexed { index, target ->
            val cents = PitchDetector.centsBetween(frequencyHz, midiToFrequency(target.midi))
            if (abs(cents) < abs(bestCents)) {
                bestCents = cents
                bestIndex = index
            }
        }
        return bestIndex to bestCents
    }
}

sealed interface AutoTunerReading {
    data object Searching : AutoTunerReading
    data class Tracking(
        val target: TunerTarget,
        /** Smoothed fundamental frequency in Hz. */
        val frequencyHz: Double,
        val cents: Int,
        val confidence: Float,
    ) : AutoTunerReading

    /** A stable pitched sound was heard, but it is not one of the six open strings. */
    data class Outside(val frequencyHz: Double) : AutoTunerReading
}

/**
 * Stateful frame filter for the automatic tuner. It commits a string only after three consistent
 * confident frames (~140 ms at the 44.1 kHz capture cadence), then reports a median of the most
 * recent normalized frequencies. Four quiet/noisy frames clear the display.
 */
class AutoTunerTracker {
    private var committedIndex: Int? = null
    private val committedSamples = ArrayDeque<Double>()
    private var outside = false
    private val outsideSamples = ArrayDeque<Double>()
    private var pendingKey: Int? = null
    private val pendingSamples = ArrayDeque<Double>()
    private var invalidFrames = 0
    private var last: AutoTunerReading = AutoTunerReading.Searching

    fun reset(): AutoTunerReading {
        committedIndex = null
        committedSamples.clear()
        outside = false
        outsideSamples.clear()
        pendingKey = null
        pendingSamples.clear()
        invalidFrames = 0
        last = AutoTunerReading.Searching
        return last
    }

    fun onEstimate(
        estimate: PitchEstimate,
        gateDb: Double,
        tuning: List<TunerTarget> = com.yourhmusician.app.content.StudioContent.tuning,
    ): AutoTunerReading {
        val frequency = estimate.frequencyHz
        val confident = frequency != null && frequency.isFinite() &&
            estimate.confidence >= MinConfidence && estimate.rmsDb >= gateDb
        if (!confident) {
            invalidFrames++
            if (invalidFrames >= ReleaseFrames) return reset()
            return last
        }
        invalidFrames = 0
        val raw = frequency
        val match = AutoTunerMatcher.match(raw, tuning)
        if (match == null) return acceptOutside(raw)

        // A valid frame close to the currently locked string just refines its median.
        if (!outside && committedIndex == match.targetIndex) {
            pendingKey = null
            pendingSamples.clear()
            committedSamples.addLast(match.normalizedHz)
            while (committedSamples.size > SmoothingFrames) committedSamples.removeFirst()
            return publishTracking(match.targetIndex, match.target, estimate.confidence)
        }

        // A different string (or a new pitch after Outside) must prove itself for three frames.
        if (pendingKey != match.targetIndex) {
            pendingKey = match.targetIndex
            pendingSamples.clear()
        }
        pendingSamples.addLast(match.normalizedHz)
        while (pendingSamples.size > RequiredFrames) pendingSamples.removeFirst()
        last = AutoTunerReading.Searching
        if (pendingSamples.size < RequiredFrames) return last

        committedIndex = match.targetIndex
        outside = false
        outsideSamples.clear()
        committedSamples.clear()
        pendingSamples.forEach { committedSamples.addLast(it) }
        pendingKey = null
        pendingSamples.clear()
        return publishTracking(match.targetIndex, match.target, estimate.confidence)
    }

    private fun acceptOutside(rawHz: Double): AutoTunerReading {
        // Leave a locked open string immediately; a fretted note should not keep showing the old
        // string. Three consistent frames then identify the stable non-open pitch.
        committedIndex = null
        committedSamples.clear()
        pendingKey = null
        pendingSamples.clear()
        if (!outside) {
            outside = true
            outsideSamples.clear()
        }
        outsideSamples.addLast(rawHz)
        while (outsideSamples.size > SmoothingFrames) outsideSamples.removeFirst()
        val recent = outsideSamples.takeLast(RequiredFrames)
        val stable = recent.size == RequiredFrames &&
            (recent.max() - recent.min()) <= rawHz * 0.02 // within ~35 cents of each other
        if (!stable) {
            last = AutoTunerReading.Searching
            return last
        }
        val sorted = outsideSamples.sorted()
        last = AutoTunerReading.Outside(sorted[sorted.size / 2])
        return last
    }

    private fun publishTracking(index: Int, target: TunerTarget, confidence: Float): AutoTunerReading {
        val sorted = committedSamples.sorted()
        val median = sorted[sorted.size / 2]
        val cents = PitchDetector.centsBetween(median, midiToFrequency(target.midi)).roundToInt()
        return AutoTunerReading.Tracking(target, median, cents, confidence).also { last = it }
    }

    private companion object {
        const val MinConfidence = 0.55f
        const val RequiredFrames = 3
        const val ReleaseFrames = 4
        const val SmoothingFrames = 5
    }
}
