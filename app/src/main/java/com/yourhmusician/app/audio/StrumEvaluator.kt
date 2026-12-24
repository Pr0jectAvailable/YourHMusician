package com.yourhmusician.app.audio

import com.yourhmusician.app.content.ExpectedStrum
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.content.midiNotes
import com.yourhmusician.app.content.midiToFrequency
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Result of checking whether one planned accompaniment strum was actually heard. */
data class ScoredStrum(
    val expected: ExpectedStrum,
    val outcome: EventOutcome,
    val timingErrorMs: Double? = null,
    val heardSignal: Boolean = outcome != EventOutcome.Unclear,
    val evaluated: Boolean = true,
    val heardChord: String? = null,
)

/**
 * Microphone assessment for strummed accompaniment. A strum is one musical event built from
 * several guitar tones, unlike [PluckEvaluator]'s single picked note. We deliberately grade
 * presence, chord content and timing only: a phone microphone cannot reliably tell a downward
 * strum from an upward one. Direction remains visual guidance on the ribbon.
 */
object StrumEvaluator {
    private const val EarlySearchMs = 190.0
    private const val LateSearchMs = 230.0
    private const val WindowMs = 110.0
    private const val MinPeriodicity = 0.40f
    /** Narrow-band power relative to the calibrated gate floor: rejects empty/transient-only bins. */
    private const val MinPresentPowerRatio = 500.0

    fun gradeFor(event: ScoredStrum, bpm: Int): PluckGrade? {
        if (!event.evaluated) return null
        return when (event.outcome) {
            EventOutcome.Correct -> {
                val error = event.timingErrorMs
                if (error != null && abs(error) <= PluckEvaluator.rhythmToleranceMs(bpm)) PluckGrade.Good else PluckGrade.Almost
            }
            EventOutcome.WrongPitch -> PluckGrade.Bad
            EventOutcome.Unclear -> if (event.heardSignal) PluckGrade.Almost else PluckGrade.Bad
        }
    }

    fun evaluate(
        recording: ShortArray,
        sampleRate: Int,
        expected: List<ExpectedStrum>,
        bpm: Int,
        countInBeats: Int,
        playbackOffsetMs: Double = 0.0,
        pauses: List<PauseInterval> = emptyList(),
        noiseGateDb: Double = -55.0,
    ): List<ScoredStrum> {
        if (recording.isEmpty() || expected.isEmpty()) return expected.map { ScoredStrum(it, EventOutcome.Unclear, evaluated = false) }
        val beatMs = 60_000.0 / bpm.coerceAtLeast(20)
        val capturedMs = recording.size * 1000.0 / sampleRate
        return expected.map { target ->
            val activeMs = (countInBeats + target.beat) * beatMs
            val pausedBefore = pauses.filter { it.activeTimeMs + 0.5 < activeMs }.sumOf { it.durationMs }
            val wallMs = playbackOffsetMs + activeMs + pausedBefore
            if (wallMs - EarlySearchMs - 40.0 > capturedMs || wallMs + LateSearchMs + 80.0 > capturedMs) {
                ScoredStrum(target, EventOutcome.Unclear, evaluated = false)
            } else {
                evaluateOne(recording, sampleRate, target, wallMs, noiseGateDb)
            }
        }
    }

    /** Live window already sliced around the expected strum (about −240…+330 ms). */
    fun evaluateWindow(
        window: ShortArray,
        sampleRate: Int,
        target: ExpectedStrum,
        expectedOffsetMs: Double,
        noiseGateDb: Double,
    ): ScoredStrum = evaluateOne(window, sampleRate, target, expectedOffsetMs, noiseGateDb)

    private data class Candidate(val timeMs: Double, val riseDb: Double, val levelDb: Double)
    private data class ClassObservation(val pitchClass: Int, val riseDb: Double, val powerRatio: Double)

    private fun evaluateOne(recording: ShortArray, sr: Int, target: ExpectedStrum, expectedWallMs: Double, gateDb: Double): ScoredStrum {
        val preRoll = 40.0
        val sliceStartMs = expectedWallMs - EarlySearchMs - preRoll
        val sliceEndMs = expectedWallMs + LateSearchMs + 90.0
        val sliceStart = (sliceStartMs * sr / 1000.0).roundToInt().coerceAtLeast(0)
        val sliceEnd = (sliceEndMs * sr / 1000.0).roundToInt().coerceAtMost(recording.size)
        if (sliceEnd - sliceStart < sr / 4) return ScoredStrum(target, EventOutcome.Unclear, evaluated = false)

        val hop = max(1, sr / 400)
        val frame = max(64, sr / 100)
        val frames = ((sliceEnd - sliceStart - frame) / hop).coerceAtLeast(1) + 1
        val db = DoubleArray(frames) { Double.NEGATIVE_INFINITY }
        for (f in 0 until frames) {
            val pos = sliceStart + f * hop
            var sum = 0.0
            var i = 0
            while (i < frame) {
                val v = recording[pos + i] / 32768.0
                sum += v * v
                i++
            }
            db[f] = 20.0 * log10(max(sqrt(sum / frame), 1e-7))
        }
        val candidates = ArrayList<Candidate>()
        for (f in 3 until frames) {
            if (db[f] < gateDb + 3.0) continue
            val before = min(db[f - 1], min(db[f - 2], db[f - 3]))
            val rise = db[f] - before
            if (rise < 1.5) continue
            val centerMs = sliceStartMs + (f * hop + frame / 2.0) * 1000.0 / sr
            if (centerMs !in (expectedWallMs - EarlySearchMs)..(expectedWallMs + LateSearchMs)) continue
            candidates += Candidate(centerMs, rise, db[f])
        }
        if (candidates.isEmpty()) return ScoredStrum(target, EventOutcome.Unclear, heardSignal = false)
        candidates.sortByDescending { it.riseDb }

        var heardPeriodic = false
        var bestWrong: ScoredStrum? = null
        var bestCorrect: ScoredStrum? = null
        for (candidate in candidates.take(6)) {
            val onsetMs = candidate.timeMs - frame * 500.0 / sr
            val estimate = periodicity(recording, sr, onsetMs)
            if (estimate.confidence < MinPeriodicity) continue
            heardPeriodic = true
            val targetObs = chordEvidence(recording, sr, onsetMs, target.targetMidiNotes, gateDb) ?: continue
            val targetNeeded = requiredToneClasses(targetObs.size)
            val targetHits = targetObs.count { it.powerRatio >= MinPresentPowerRatio }
            if (targetHits >= targetNeeded) {
                val hit = ScoredStrum(
                    expected = target,
                    outcome = EventOutcome.Correct,
                    timingErrorMs = onsetMs - expectedWallMs,
                    heardSignal = true,
                    heardChord = target.chordName,
                )
                if (bestCorrect == null || abs(hit.timingErrorMs!!) < abs(bestCorrect.timingErrorMs!!)) bestCorrect = hit
                continue
            }
            // Only diagnose a different chord when another shape explains clearly more chord
            // tones than the expected one. A single unpitched/open string stays uncertain.
            if (bestWrong == null) {
                for ((name, chord) in StudioContent.chords) {
                    if (name == target.chordName) continue
                    val notes = chord.midiNotes()
                    val other = chordEvidence(recording, sr, onsetMs, notes, gateDb) ?: continue
                    val hits = other.count { it.powerRatio >= MinPresentPowerRatio }
                    if (hits >= requiredToneClasses(other.size) && hits > targetHits) {
                        bestWrong = ScoredStrum(
                            expected = target,
                            outcome = EventOutcome.WrongPitch,
                            timingErrorMs = onsetMs - expectedWallMs,
                            heardSignal = true,
                            heardChord = name,
                        )
                        break
                    }
                }
            }
        }
        if (bestCorrect != null) return bestCorrect
        return bestWrong ?: ScoredStrum(target, EventOutcome.Unclear, heardSignal = heardPeriodic)
    }

    private fun requiredToneClasses(total: Int): Int = when {
        total <= 0 -> 99
        total <= 3 -> total
        else -> (total * 2 + 2) / 3
    }

    private fun periodicity(recording: ShortArray, sr: Int, onsetMs: Double): PitchEstimate {
        val start = ((onsetMs + 80.0) * sr / 1000.0).roundToInt().coerceIn(0, recording.size)
        val length = min(3072, recording.size - start)
        if (length < 1024) return PitchEstimate(null, 0f, -120.0, 0.0)
        return PitchDetector.analyze(recording.copyOfRange(start, start + length), sr)
    }

    private fun chordEvidence(recording: ShortArray, sr: Int, onsetMs: Double, midiNotes: List<Int>, gateDb: Double): List<ClassObservation>? {
        val length = (WindowMs * sr / 1000.0).roundToInt().coerceAtLeast(512)
        val postStart = ((onsetMs + 34.0) * sr / 1000.0).roundToInt()
        val preEnd = ((onsetMs - 12.0) * sr / 1000.0).roundToInt()
        val preStart = preEnd - length
        if (preStart < 0 || postStart + length > recording.size) return null
        val amplitudeFloor = 0.5 * 10.0.pow((gateDb - 25.0) / 20.0)
        val powerFloor = amplitudeFloor * amplitudeFloor
        return midiNotes.groupBy { it % 12 }.map { (pc, notes) ->
            var bestAfter = 0.0
            var rise = Double.NEGATIVE_INFINITY
            for (midi in notes) {
                val hz = midiToFrequency(midi)
                val before = goertzelPower(recording, preStart, length, hz, sr)
                val after = goertzelPower(recording, postStart, length, hz, sr)
                if (after > bestAfter) {
                    bestAfter = after
                    if (after > powerFloor) rise = 10.0 * log10(after / max(before, powerFloor))
                }
            }
            ClassObservation(pc, rise, bestAfter / max(powerFloor, 1e-15))
        }
    }

    private fun goertzelPower(samples: ShortArray, start: Int, length: Int, frequencyHz: Double, sr: Int): Double {
        if (frequencyHz <= 0.0 || frequencyHz >= sr * 0.49) return 0.0
        val omega = 2.0 * Math.PI * frequencyHz / sr
        val coeff = 2.0 * cos(omega)
        var s1 = 0.0
        var s2 = 0.0
        var i = 0
        val denominator = (length - 1).coerceAtLeast(1).toDouble()
        while (i < length) {
            val hann = 0.5 * (1.0 - cos(2.0 * Math.PI * i / denominator))
            val s = samples[start + i] / 32768.0 * hann + coeff * s1 - s2
            s2 = s1
            s1 = s
            i++
        }
        return (s1 * s1 + s2 * s2 - coeff * s1 * s2) / (length.toDouble() * length.toDouble() / 4.0)
    }

    fun summarize(outcomes: List<ScoredStrum>, bpm: Int): ScoreStats {
        val total = outcomes.size
        val tolerance = PluckEvaluator.rhythmToleranceMs(bpm)
        val correctEvents = outcomes.filter { it.outcome == EventOutcome.Correct }
        val timing = correctEvents.mapNotNull { it.timingErrorMs?.takeIf(Double::isFinite) }
        val count = timing.size
        val sum = timing.sum()
        val sumSq = timing.sumOf { it * it }
        val mean = if (count > 0) sum / count else 0.0
        val variance = if (count > 1) max(0.0, sumSq / count - mean * mean) else 0.0
        val sd = sqrt(variance)
        val timed = timing.count { abs(it) <= tolerance }
        return ScoreStats(
            totalExpected = total,
            correct = correctEvents.size,
            wrongPitch = outcomes.count { it.outcome == EventOutcome.WrongPitch },
            unclear = outcomes.count { it.outcome == EventOutcome.Unclear },
            timedCorrect = timed,
            timingMeanMs = mean,
            timingSdMs = sd,
            timingSumMs = sum,
            timingSumSqMs = sumSq,
            timingSampleCount = count,
            accuracyPercent = if (total > 0) (correctEvents.size * 100.0 / total).roundToInt() else 0,
            rhythmPercent = if (count > 0) (timed * 100.0 / count).roundToInt() else null,
            evennessPercent = if (count >= 2) ((1.0 - sd / 100.0).coerceIn(0.0, 1.0) * 100.0).roundToInt() else null,
            coveragePercent = if (total > 0) ((correctEvents.size + outcomes.count { it.outcome == EventOutcome.WrongPitch }) * 100.0 / total).roundToInt() else 0,
        )
    }
}
