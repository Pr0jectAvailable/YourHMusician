package com.yourhmusician.app.audio

import com.yourhmusician.app.content.ExpectedPluck
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.content.midiToFrequency
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class EventOutcome { Correct, WrongPitch, Unclear }

/** Three-colour player feedback shown on the ribbon during a microphone-scored attempt. */
enum class PluckGrade { Good, Almost, Bad }

data class ScoredEvent(
    val expected: ExpectedPluck,
    val outcome: EventOutcome,
    /** Detected onset relative to the beat grid. Positive means late. */
    val timingErrorMs: Double? = null,
    val detectedHz: Double? = null,
    val centsFromTarget: Double? = null,
    /** False when the attempt ended before a complete analysis window was captured. */
    val evaluated: Boolean = true,
    /** An attack was audible even if its pitch could not be identified with confidence. */
    val heardSignal: Boolean = outcome != EventOutcome.Unclear,
)

/** A pause while the backing/click clock was stopped. [activeTimeMs] is the position on that clock. */
data class PauseInterval(val activeTimeMs: Double, val durationMs: Double)

data class ScoreStats(
    val totalExpected: Int,
    val correct: Int,
    val wrongPitch: Int,
    val unclear: Int,
    val timedCorrect: Int,
    val timingMeanMs: Double,
    val timingSdMs: Double,
    val timingSumMs: Double,
    val timingSumSqMs: Double,
    val timingSampleCount: Int,
    val accuracyPercent: Int,
    val rhythmPercent: Int?,
    val evennessPercent: Int?,
    val coveragePercent: Int,
)

object PluckEvaluator {
    const val EarlySearchMs = 190.0
    const val LateSearchMs = 230.0
    private const val MinConfidence = 0.55f
    private const val UncertainPitchConfidence = 0.50f
    /**
     * Confidence of the post-attack YIN estimate, regardless of which ringing string wins the
     * pitch race. A fresh guitar pluck is strongly periodic; claps, hiss, TV static and other
     * broadband room noise stay far below this gate (see AudioDspTest noise cases).
     */
    private const val PluckPeriodicityConfidence = 0.50f
    private const val MinRiseDb = 1.5

    fun rhythmToleranceMs(bpm: Int): Double {
        val beatMs = 60000.0 / bpm.coerceAtLeast(20)
        return (beatMs * 0.14).coerceIn(70.0, 120.0)
    }

    /**
     * Evaluates a continuous microphone capture against the audio clock of the backing track.
     * [playbackOffsetMs] is how long after the first captured frame the backing clock started.
     * Pause durations are removed from the grid mapping while the raw capture keeps running.
     */
    fun evaluate(
        recording: ShortArray,
        sampleRate: Int,
        expected: List<ExpectedPluck>,
        bpm: Int,
        countInBeats: Int,
        playbackOffsetMs: Double,
        pauses: List<PauseInterval> = emptyList(),
        noiseGateDb: Double = -55.0,
        capturedWallDurationMs: Double = recording.size * 1000.0 / sampleRate,
    ): List<ScoredEvent> {
        if (recording.isEmpty() || expected.isEmpty()) return expected.map { ScoredEvent(it, EventOutcome.Unclear, evaluated = false) }
        val beatMs = 60000.0 / bpm.coerceAtLeast(20)
        return expected.map { target ->
            val activeAudioMs = (countInBeats + target.beat) * beatMs
            val pausedBefore = pauses.filter { it.activeTimeMs + 0.5 < activeAudioMs }.sumOf { it.durationMs }
            val expectedWallMs = playbackOffsetMs + activeAudioMs + pausedBefore
            if (expectedWallMs - EarlySearchMs - 40.0 > capturedWallDurationMs ||
                expectedWallMs + LateSearchMs + 80.0 > capturedWallDurationMs
            ) {
                ScoredEvent(target, EventOutcome.Unclear, evaluated = false)
            } else {
                evaluateOne(recording, sampleRate, target, expectedWallMs, noiseGateDb)
            }
        }
    }

    /**
     * Live counterpart of [evaluate]: [window] already contains the slice from roughly 240 ms
     * before the expected beat through 330 ms after it. [expectedOffsetMs] is the beat position
     * relative to the beginning of that slice. The exact same attack/harmonic/YIN classifier is
     * used as in the final offline pass, so live colours match the stored result.
     */
    fun evaluateWindow(
        window: ShortArray,
        sampleRate: Int,
        target: ExpectedPluck,
        expectedOffsetMs: Double,
        noiseGateDb: Double,
    ): ScoredEvent = evaluateOne(window, sampleRate, target, expectedOffsetMs, noiseGateDb)

    /**
     * Green: correct note and inside the same rhythm tolerance used by results.
     * Orange: correct note but off the beat, or an audible attack whose pitch stayed uncertain.
     * Red: a confidently different note, or a clearly missed pluck with no fresh attack.
     */
    fun gradeFor(event: ScoredEvent, bpm: Int): PluckGrade? {
        if (!event.evaluated) return null
        return when (event.outcome) {
            EventOutcome.Correct -> {
                val error = event.timingErrorMs
                if (error != null && abs(error) <= rhythmToleranceMs(bpm)) PluckGrade.Good else PluckGrade.Almost
            }
            EventOutcome.WrongPitch -> PluckGrade.Bad
            EventOutcome.Unclear -> if (event.heardSignal) PluckGrade.Almost else PluckGrade.Bad
        }
    }

    private data class OnsetCandidate(val timeMs: Double, val riseDb: Double, val levelDb: Double)

    private fun evaluateOne(
        recording: ShortArray,
        sr: Int,
        target: ExpectedPluck,
        expectedWallMs: Double,
        gateDb: Double,
    ): ScoredEvent {
        val preRollMs = 40.0
        val searchStartMs = expectedWallMs - EarlySearchMs
        val sliceStartMs = searchStartMs - preRollMs
        val sliceEndMs = expectedWallMs + LateSearchMs + 90.0
        val sliceStart = (sliceStartMs * sr / 1000.0).roundToInt().coerceAtLeast(0)
        val sliceEnd = (sliceEndMs * sr / 1000.0).roundToInt().coerceAtMost(recording.size)
        if (sliceEnd - sliceStart < sr / 4) return ScoredEvent(target, EventOutcome.Unclear, evaluated = false)

        val hop = max(1, sr / 400)
        val window = max(64, sr / 100)
        val frames = ((sliceEnd - sliceStart - window) / hop).coerceAtLeast(1) + 1
        val db = DoubleArray(frames) { Double.NEGATIVE_INFINITY }
        for (f in 0 until frames) {
            val pos = sliceStart + f * hop
            var sum = 0.0
            var i = 0
            while (i < window) {
                val v = recording[pos + i] / 32768.0
                sum += v * v
                i++
            }
            db[f] = 20.0 * log10(max(sqrt(sum / window), 1e-7))
        }

        val candidates = ArrayList<OnsetCandidate>()
        for (f in 3 until frames) {
            val level = db[f]
            if (level < gateDb + 3.0) continue
            val before = min(db[f - 1], min(db[f - 2], db[f - 3]))
            val rise = level - before
            if (rise < MinRiseDb) continue
            val frameCenterMs = sliceStartMs + (f * hop + window / 2.0) * 1000.0 / sr
            if (frameCenterMs < searchStartMs || frameCenterMs > expectedWallMs + LateSearchMs) continue
            candidates += OnsetCandidate(frameCenterMs, rise, level)
        }
        if (candidates.isEmpty()) return ScoredEvent(target, EventOutcome.Unclear, heardSignal = false)
        candidates.sortByDescending { it.riseDb }
        val targetHz = midiToFrequency(target.targetMidi)

        // A previously plucked string keeps ringing, so a global pitch estimate is easily captured
        // by the old note. Instead, ask whether new energy appeared specifically in the harmonics
        // of the expected note at the moment of the attack.
        data class TargetHit(val candidate: OnsetCandidate, val onsetMs: Double, val riseDb: Double)
        var bestCorrect: TargetHit? = null
        for (candidate in candidates.take(8)) {
            val onsetMs = candidate.timeMs - window * 500.0 / sr
            val profile = attackProfile(recording, sr, onsetMs, targetHz, gateDb) ?: continue
            val prominences = (1..3).map { partialProminenceDb(recording, sr, profile, targetHz, it) }
            // At least one freshly rising target harmonic must be a genuine narrow peak, not just
            // a bin lifted by broadband energy from noise or by another note's transient. A
            // re-plucked ringing open string may add only a small amount to one partial, hence
            // the modest rise threshold when the narrow peak itself is clear.
            val tonalPeak = (0..2).any { index ->
                profile.risesDb[index] >= TargetPeakRiseDb && prominences[index] >= TargetPeakProminenceDb
            }
            if (!tonalPeak) continue
            val periodicity = postAttackEstimate(recording, sr, onsetMs)
            if (periodicity.confidence < PluckPeriodicityConfidence) continue
            // A fresh pluck is periodic. Previously plucked chord tones may dominate YIN, but
            // they are harmonically related to the expected string (e.g. ringing A2 while A3 is
            // expected). A periodic different note such as C3 during an E string exercise is
            // not in that harmonic series and must be diagnosed as wrong rather than counted.
            val dominantHz = periodicity.frequencyHz
            if (dominantHz != null && !isHarmonicallyCompatible(targetHz, dominantHz)) continue
            // Candidates are already ordered by the strength of their broadband attack.
            // The first one carrying fresh target partials is the pluck, not a later beat
            // maximum caused by two ringing strings interfering with each other.
            bestCorrect = TargetHit(candidate, onsetMs, profile.risesDb.filter { it.isFinite() }.maxOrNull() ?: 0.0)
            break
        }
        if (bestCorrect != null) {
            return ScoredEvent(
                expected = target,
                outcome = EventOutcome.Correct,
                timingErrorMs = bestCorrect.onsetMs - expectedWallMs,
                detectedHz = targetHz,
                centsFromTarget = 0.0,
                heardSignal = true,
            )
        }

        // No convincing target partials. Only report a wrong note when an independently estimated
        // new pitch is also rising at this attack. Its own fundamental must carry fresh energy:
        // a metronome beep or high overtone whose YIN estimate is only a subharmonic has no such
        // fundamental and must stay a neutral miss rather than a confident "wrong note".
        var heardUncertainPitch = false
        for (candidate in candidates.take(5)) {
            val onsetMs = candidate.timeMs - window * 500.0 / sr
            val pitchStart = ((onsetMs + 16.0) * sr / 1000.0).roundToInt().coerceAtLeast(0)
            val pitchLength = min(2048, recording.size - pitchStart)
            if (pitchLength < 768) continue
            val estimate = PitchDetector.analyze(recording.copyOfRange(pitchStart, pitchStart + pitchLength), sr)
            val frequency = estimate.frequencyHz ?: continue
            if (frequency < 75.0) continue
            if (estimate.rmsDb < gateDb) continue
            // A plausible periodic guitar-range pitch with fresh fundamental energy, but not
            // enough clarity to decide the note, is the honest "something is off" (orange) case.
            val fundamentalRise = harmonicRiseDb(recording, sr, onsetMs, frequency, gateDb, maxHarmonic = 1)
            if (fundamentalRise >= TargetEvidenceRiseDb && estimate.confidence >= UncertainPitchConfidence) {
                heardUncertainPitch = true
            }
            if (estimate.confidence < MinConfidence) continue
            val nearest = PitchDetector.nearestMidi(frequency)
            if (nearest == target.targetMidi) continue
            if (fundamentalRise < TargetEvidenceRiseDb) continue
            val pitchRise = harmonicRiseDb(recording, sr, onsetMs, frequency, gateDb)
            if (pitchRise < TargetEvidenceRiseDb) continue
            return ScoredEvent(
                expected = target,
                outcome = EventOutcome.WrongPitch,
                timingErrorMs = onsetMs - expectedWallMs,
                detectedHz = frequency,
                centsFromTarget = PitchDetector.centsBetween(frequency, targetHz),
                heardSignal = true,
            )
        }
        return ScoredEvent(target, EventOutcome.Unclear, heardSignal = heardUncertainPitch)
    }

    private const val TargetEvidenceRiseDb = 2.0
    private const val TargetPeakRiseDb = 1.5
    private const val TargetPeakProminenceDb = 8.0
    private const val EvidenceWindowMs = 90.0
    private const val MaxHarmonicMultiple = 6

    private fun postAttackEstimate(recording: ShortArray, sr: Int, onsetMs: Double): PitchEstimate {
        val pitchStart = ((onsetMs + 16.0) * sr / 1000.0).roundToInt().coerceAtLeast(0)
        val pitchLength = min(2048, recording.size - pitchStart)
        if (pitchLength < 768) return PitchEstimate(null, 0f, -120.0, 0.0)
        return PitchDetector.analyze(recording.copyOfRange(pitchStart, pitchStart + pitchLength), sr)
    }

    /**
     * True when YIN's periodic fundamental and the expected open/fretted pitch belong to the
     * same harmonic series. Ringing lower strings often win global YIN (A2 under an expected
     * A3, A2 under E4), while an unrelated wrong note has a non-integer ratio and fails here.
     */
    private fun isHarmonicallyCompatible(targetHz: Double, periodicHz: Double): Boolean {
        if (targetHz <= 0.0 || periodicHz <= 0.0) return false
        val ratio = if (targetHz >= periodicHz) targetHz / periodicHz else periodicHz / targetHz
        if (ratio > MaxHarmonicMultiple + 0.25) return false
        val nearest = ratio.roundToInt()
        return nearest in 1..MaxHarmonicMultiple && abs(ratio - nearest) <= 0.06
    }

    /** New energy in the requested harmonics of [frequencyHz] over a short window around onset. */
    private fun harmonicRiseDb(
        recording: ShortArray,
        sr: Int,
        onsetMs: Double,
        frequencyHz: Double,
        gateDb: Double,
        maxHarmonic: Int = 3,
    ): Double {
        val profile = attackProfile(recording, sr, onsetMs, frequencyHz, gateDb, maxHarmonic)
            ?: return Double.NEGATIVE_INFINITY
        return profile.risesDb.filter { it.isFinite() }.maxOrNull() ?: Double.NEGATIVE_INFINITY
    }

    private data class HarmonicProfile(
        val risesDb: DoubleArray,
        val afterPowers: DoubleArray,
        val postStart: Int,
        val length: Int,
        val powerFloor: Double,
    )

    private fun attackProfile(
        recording: ShortArray,
        sr: Int,
        onsetMs: Double,
        frequencyHz: Double,
        gateDb: Double,
        maxHarmonic: Int = 3,
    ): HarmonicProfile? {
        val length = (EvidenceWindowMs * sr / 1000.0).roundToInt().coerceAtLeast(256)
        val preEnd = ((onsetMs - 14.0) * sr / 1000.0).roundToInt()
        val preStart = preEnd - length
        val postStart = ((onsetMs + 22.0) * sr / 1000.0).roundToInt()
        val postEnd = postStart + length
        if (preStart < 0 || postEnd > recording.size || frequencyHz < 60.0) return null
        // The Hann window halves coherent amplitude. This is a conservative power floor for a
        // signal just above the calibrated room-noise gate.
        val amplitudeFloor = 0.5 * 10.0.pow((gateDb - 25.0) / 20.0)
        val powerFloor = amplitudeFloor * amplitudeFloor
        val rises = DoubleArray(maxHarmonic) { Double.NEGATIVE_INFINITY }
        val afterPowers = DoubleArray(maxHarmonic)
        for (harmonic in 1..maxHarmonic) {
            val before = goertzelPower(recording, preStart, length, frequencyHz * harmonic, sr)
            val after = goertzelPower(recording, postStart, length, frequencyHz * harmonic, sr)
            afterPowers[harmonic - 1] = after
            if (after > powerFloor) {
                rises[harmonic - 1] = 10.0 * log10(after / max(before, powerFloor))
            }
        }
        return HarmonicProfile(rises, afterPowers, postStart, length, powerFloor)
    }

    /**
     * How far a target partial stands out from neighbouring non-harmonic frequencies in the
     * post-attack window. A real string produces narrow spectral peaks; a noise burst or a
     * broadband excitation from a different note raises the target bins and their neighbours
     * almost equally. Frequencies below ~150 Hz are too close to the 90 ms Hann main lobe for
     * this contrast and are left out (lower partials still participate via the rise test).
     */
    private fun partialProminenceDb(recording: ShortArray, sr: Int, profile: HarmonicProfile, frequencyHz: Double, harmonic: Int): Double {
        val f = frequencyHz * harmonic
        if (f < 150.0 || f > sr * 0.42) return Double.NEGATIVE_INFINITY
        val after = profile.afterPowers.getOrElse(harmonic - 1) { 0.0 }
        if (after <= profile.powerFloor) return Double.NEGATIVE_INFINITY
        val sidebands = doubleArrayOf(-3.0, -2.0, 2.0, 3.0).map { semitones ->
            goertzelPower(recording, profile.postStart, profile.length, f * 2.0.pow(semitones / 12.0), sr)
        }.sorted()
        // Median of four sidebands: robust if one happens to hit another ringing string.
        val localFloor = (sidebands[1] + sidebands[2]) * 0.5
        return 10.0 * log10(after / max(localFloor, profile.powerFloor))
    }

    private fun goertzelPower(samples: ShortArray, start: Int, length: Int, frequencyHz: Double, sr: Int): Double {
        if (frequencyHz <= 0.0 || frequencyHz >= sr * 0.49) return 0.0
        val omega = 2.0 * Math.PI * frequencyHz / sr
        val coeff = 2.0 * kotlin.math.cos(omega)
        var s1 = 0.0
        var s2 = 0.0
        var i = 0
        val hannDenominator = (length - 1).coerceAtLeast(1).toDouble()
        while (i < length) {
            val window = 0.5 * (1.0 - kotlin.math.cos(2.0 * Math.PI * i / hannDenominator))
            val s = samples[start + i] / 32768.0 * window + coeff * s1 - s2
            s2 = s1
            s1 = s
            i++
        }
        val power = s1 * s1 + s2 * s2 - coeff * s1 * s2
        return power / (length.toDouble() * length.toDouble() / 4.0)
    }

    fun summarize(outcomes: List<ScoredEvent>, bpm: Int): ScoreStats {
        val total = outcomes.size
        val tolerance = rhythmToleranceMs(bpm)
        val correctEvents = outcomes.filter { it.outcome == EventOutcome.Correct }
        val wrong = outcomes.count { it.outcome == EventOutcome.WrongPitch }
        val unclear = outcomes.count { it.outcome == EventOutcome.Unclear }
        val timing = correctEvents.mapNotNull { sc ->
            sc.timingErrorMs?.takeIf { it.isFinite() }
        }
        val count = timing.size
        val sum = timing.sum()
        val sumSq = timing.sumOf { it * it }
        val mean = if (count > 0) sum / count else 0.0
        val variance = if (count > 1) max(0.0, sumSq / count - mean * mean) else 0.0
        val sd = sqrt(variance)
        val timed = timing.count { abs(it) <= tolerance }
        val accuracy = if (total > 0) (correctEvents.size * 100.0 / total).roundToInt() else 0
        val rhythm = if (count > 0) (timed * 100.0 / count).roundToInt() else null
        val evenness = if (count >= 2) ((1.0 - sd / 100.0).coerceIn(0.0, 1.0) * 100.0).roundToInt() else null
        val coverage = if (total > 0) ((correctEvents.size + wrong) * 100.0 / total).roundToInt() else 0
        return ScoreStats(
            totalExpected = total,
            correct = correctEvents.size,
            wrongPitch = wrong,
            unclear = unclear,
            timedCorrect = timed,
            timingMeanMs = mean,
            timingSdMs = sd,
            timingSumMs = sum,
            timingSumSqMs = sumSq,
            timingSampleCount = count,
            accuracyPercent = accuracy,
            rhythmPercent = rhythm,
            evennessPercent = evenness,
            coveragePercent = coverage,
        )
    }

    /** RMS (in dBFS) of a raw PCM block. Used for the quiet-room microphone calibration. */
    fun rmsDb(samples: ShortArray, start: Int = 0, length: Int = samples.size - start): Double {
        if (length <= 0) return -120.0
        var sum = 0.0
        val end = min(samples.size, start + length)
        var i = start
        while (i < end) {
            val v = samples[i] / 32768.0
            sum += v * v
            i++
        }
        val count = (end - start).coerceAtLeast(1)
        return 20.0 * log10(max(sqrt(sum / count), 1e-7))
    }

    fun powerFromDb(db: Double): Double = 10.0.pow(db / 10.0)
}
