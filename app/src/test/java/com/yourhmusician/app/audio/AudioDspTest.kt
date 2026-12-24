package com.yourhmusician.app.audio

import com.yourhmusician.app.content.PracticeKind
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.content.expectedPlucks
import com.yourhmusician.app.content.midiNotes
import com.yourhmusician.app.content.midiToFrequency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class AudioDspTest {
    private val sr = GuitarSynthesizer.SampleRate

    private fun harmonicTone(freq: Double, length: Int, amplitude: Double = 0.25): ShortArray {
        val pcm = ShortArray(length)
        for (i in 0 until length) {
            val t = i.toDouble() / sr
            val envelope = (1.0 - i.toDouble() / length).coerceAtLeast(0.1)
            val value = (sin(2 * PI * freq * t) +
                0.55 * sin(4 * PI * freq * t) +
                0.3 * sin(6 * PI * freq * t) +
                0.15 * sin(8 * PI * freq * t)) * amplitude * envelope
            pcm[i] = (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }

    @Test
    fun yinFindsGuitarFundamentals() {
        val targets = mapOf(40 to 82.407, 45 to 110.0, 50 to 146.832, 55 to 195.998, 59 to 246.942, 64 to 329.628)
        for ((midi, expected) in targets) {
            val pcm = harmonicTone(expected, 4096)
            val estimate = PitchDetector.analyze(pcm, sr)
            assertNotNull("No pitch for MIDI $midi", estimate.frequencyHz)
            val cents = abs(PitchDetector.centsBetween(estimate.frequencyHz!!, expected))
            assertTrue("MIDI $midi detected ${estimate.frequencyHz} Hz, error $cents cents", cents < 15.0)
            assertTrue("Low confidence for MIDI $midi: ${estimate.confidence}", estimate.confidence > 0.7f)
        }
    }

    @Test
    fun silenceHasNoPitch() {
        val estimate = PitchDetector.analyze(ShortArray(4096), sr)
        assertEquals(null, estimate.frequencyHz)
        assertTrue(estimate.rmsDb < -100.0)
    }

    @Test
    fun synthesizedLessonIsRecognizedByEvaluator() {
        val lesson = StudioContent.lesson("lesson-03")!!
        val exercise = lesson.exercise
        assertEquals(PracticeKind.Picking, exercise.kind)
        val pcm = GuitarSynthesizer.renderGuide(
            exercise = exercise,
            bpm = lesson.defaultBpm,
            includeMetronome = false,
            countInBeats = StudioContent.CountInBeats,
            sampleRate = sr,
        )
        val expected = exercise.expectedPlucks()
        assertEquals(8, expected.size)
        val outcomes = PluckEvaluator.evaluate(
            recording = pcm,
            sampleRate = sr,
            expected = expected,
            bpm = lesson.defaultBpm,
            countInBeats = StudioContent.CountInBeats,
            playbackOffsetMs = 0.0,
            noiseGateDb = -60.0,
            capturedWallDurationMs = pcm.size * 1000.0 / sr,
        )
        val summary = PluckEvaluator.summarize(outcomes, lesson.defaultBpm)
        assertEquals("All correct notes should be recognised in clean synthetic audio", 8, summary.correct)
        assertEquals(0, summary.unclear)
        assertTrue("Expected accurate pitch score", summary.accuracyPercent >= 95)
        assertTrue("Expected high coverage", summary.coveragePercent >= 95)
        assertTrue("Expected timing near grid", summary.timingSdMs < 35.0)
    }

    @Test
    fun silenceProducesNoFalseHit() {
        val lesson = StudioContent.lesson("lesson-03")!!
        val totalMs = (StudioContent.CountInBeats + lesson.exercise.totalBeats) * 60000.0 / lesson.defaultBpm + 420.0
        val silence = ShortArray((totalMs * sr / 1000.0).toInt())
        val outcomes = PluckEvaluator.evaluate(
            recording = silence,
            sampleRate = sr,
            expected = lesson.exercise.expectedPlucks(),
            bpm = lesson.defaultBpm,
            countInBeats = StudioContent.CountInBeats,
            playbackOffsetMs = 0.0,
            noiseGateDb = -55.0,
        )
        val summary = PluckEvaluator.summarize(outcomes, lesson.defaultBpm)
        assertEquals(0, summary.correct)
        assertEquals(0, summary.wrongPitch)
        assertEquals(8, summary.unclear)
        assertEquals(0, summary.accuracyPercent)
        assertEquals(null, summary.rhythmPercent)
        assertEquals(null, summary.evennessPercent)
    }

    @Test
    fun whiteNoiseBurstsOnEveryBeatNeverCountAsPlucks() {
        val lesson = StudioContent.lesson("lesson-03")!!
        val bpm = lesson.defaultBpm
        val beatMs = 60000.0 / bpm
        val totalMs = (StudioContent.CountInBeats + lesson.exercise.totalBeats) * beatMs + 420.0
        val pcm = ShortArray((totalMs * sr / 1000.0).toInt())
        val random = Random(20261223)
        lesson.exercise.expectedPlucks().forEach { target ->
            val expectedMs = (StudioContent.CountInBeats + target.beat) * beatMs
            val from = ((expectedMs - 80.0) * sr / 1000.0).toInt().coerceAtLeast(0)
            val to = ((expectedMs + 220.0) * sr / 1000.0).toInt().coerceAtMost(pcm.size)
            for (i in from until to) pcm[i] = (random.nextDouble(-1.0, 1.0) * 0.22 * 32768.0).toInt().toShort()
        }
        val outcomes = PluckEvaluator.evaluate(
            recording = pcm,
            sampleRate = sr,
            expected = lesson.exercise.expectedPlucks(),
            bpm = bpm,
            countInBeats = StudioContent.CountInBeats,
            playbackOffsetMs = 0.0,
            noiseGateDb = -55.0,
        )
        val summary = PluckEvaluator.summarize(outcomes, bpm)
        assertEquals("Broadband noise cannot be a correct pluck", 0, summary.correct)
        assertEquals("Ordinary noise has no identifiable wrong note", 0, summary.wrongPitch)
        assertEquals("Noise gives no coverage credit", 0, summary.coveragePercent)
        assertTrue("White noise must not be offered as uncertain playing", outcomes.all { it.outcome == EventOutcome.Unclear && !it.heardSignal })
    }

    @Test
    fun lowPassedNoiseBurstsAreStillNotGuitarPlucks() {
        val lesson = StudioContent.lesson("lesson-03")!!
        val bpm = lesson.defaultBpm
        val beatMs = 60000.0 / bpm
        val totalMs = (StudioContent.CountInBeats + lesson.exercise.totalBeats) * beatMs + 420.0
        val pcm = ShortArray((totalMs * sr / 1000.0).toInt())
        val random = Random(77)
        var filtered = 0.0
        lesson.exercise.expectedPlucks().forEach { target ->
            val expectedMs = (StudioContent.CountInBeats + target.beat) * beatMs
            val from = ((expectedMs - 80.0) * sr / 1000.0).toInt().coerceAtLeast(0)
            val to = ((expectedMs + 240.0) * sr / 1000.0).toInt().coerceAtMost(pcm.size)
            filtered = 0.0
            for (i in from until to) {
                filtered = filtered * 0.92 + random.nextDouble(-1.0, 1.0) * 0.07
                pcm[i] = (filtered.coerceIn(-1.0, 1.0) * 32768.0).toInt().toShort()
            }
        }
        val outcomes = PluckEvaluator.evaluate(
            recording = pcm,
            sampleRate = sr,
            expected = lesson.exercise.expectedPlucks(),
            bpm = bpm,
            countInBeats = StudioContent.CountInBeats,
            playbackOffsetMs = 0.0,
            noiseGateDb = -55.0,
        )
        val summary = PluckEvaluator.summarize(outcomes, bpm)
        assertEquals("Low-passed noise is not the target note", 0, summary.correct)
        assertEquals("Low-passed noise is not a wrong guitar note", 0, summary.wrongPitch)
        assertEquals("Noise cannot advance completion or skill percentages", 0, summary.coveragePercent)
    }

    @Test
    fun metronomeClicksAloneNeverEarnCorrectPluckCredit() {
        val lesson = StudioContent.lesson("lesson-03")!!
        val clicks = GuitarSynthesizer.renderMetronomeOnly(lesson.exercise, lesson.defaultBpm, StudioContent.CountInBeats)
        val outcomes = PluckEvaluator.evaluate(
            recording = clicks,
            sampleRate = sr,
            expected = lesson.exercise.expectedPlucks(),
            bpm = lesson.defaultBpm,
            countInBeats = StudioContent.CountInBeats,
            playbackOffsetMs = 0.0,
            noiseGateDb = -60.0,
        )
        val summary = PluckEvaluator.summarize(outcomes, lesson.defaultBpm)
        assertEquals("Metronome is not a correct pluck", 0, summary.correct)
        assertEquals("Metronome is not a wrong pitched note", 0, summary.wrongPitch)
        assertEquals(0, summary.coveragePercent)
        assertTrue(outcomes.none { PluckEvaluator.gradeFor(it, lesson.defaultBpm) == PluckGrade.Good })
    }

    @Test
    fun freshWrongGuitarPitchIsStillDetectedAsWrongNote() {
        val lesson = StudioContent.lesson("lesson-01")!!
        val bpm = lesson.defaultBpm
        val beatMs = 60000.0 / bpm
        val totalMs = (StudioContent.CountInBeats + lesson.exercise.totalBeats) * beatMs + 420.0
        val pcm = ShortArray((totalMs * sr / 1000.0).toInt())
        val wrongNote = harmonicTone(midiToFrequency(48), (0.42 * sr).toInt(), amplitude = 0.24) // C3 instead of E
        lesson.exercise.expectedPlucks().forEach { target ->
            val start = ((StudioContent.CountInBeats + target.beat) * beatMs * sr / 1000.0).toInt()
            val length = minOf(wrongNote.size, pcm.size - start)
            for (i in 0 until length) pcm[start + i] = (pcm[start + i] + wrongNote[i].toInt()).coerceIn(-32768, 32767).toShort()
        }
        val outcomes = PluckEvaluator.evaluate(
            recording = pcm,
            sampleRate = sr,
            expected = lesson.exercise.expectedPlucks(),
            bpm = bpm,
            countInBeats = StudioContent.CountInBeats,
            playbackOffsetMs = 0.0,
            noiseGateDb = -55.0,
        )
        val summary = PluckEvaluator.summarize(outcomes, bpm)
        assertEquals("A different clearly pitched note is not the target", 0, summary.correct)
        assertTrue("A different guitar note must still be diagnosed, got ${summary.wrongPitch}", summary.wrongPitch >= 7)
    }

    @Test
    fun quietRoomNoiseDoesNotHideRealSyntheticPlaying() {
        val lesson = StudioContent.lesson("lesson-03")!!
        val clean = GuitarSynthesizer.renderGuide(lesson.exercise, lesson.defaultBpm, includeMetronome = false, countInBeats = StudioContent.CountInBeats)
        val random = Random(9001)
        val noisy = ShortArray(clean.size) { i -> (clean[i] + random.nextDouble(-1.0, 1.0) * 0.018 * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort() }
        val outcomes = PluckEvaluator.evaluate(
            recording = noisy,
            sampleRate = sr,
            expected = lesson.exercise.expectedPlucks(),
            bpm = lesson.defaultBpm,
            countInBeats = StudioContent.CountInBeats,
            playbackOffsetMs = 0.0,
            noiseGateDb = -55.0,
        )
        val summary = PluckEvaluator.summarize(outcomes, lesson.defaultBpm)
        assertEquals("Real periodic plucks should survive ordinary room hiss", 8, summary.correct)
    }

    @Test
    fun shiftedRecordingIsMeasuredAsLate() {
        val lesson = StudioContent.lesson("lesson-01")!!
        val clean = GuitarSynthesizer.renderGuide(lesson.exercise, lesson.defaultBpm, includeMetronome = false, countInBeats = StudioContent.CountInBeats)
        // Pad the start of the microphone capture by 35 ms to simulate a late response.
        val pad = IntArray((sr * 0.035).toInt())
        val shifted = ShortArray(pad.size + clean.size)
        clean.copyInto(shifted, pad.size)
        val outcomes = PluckEvaluator.evaluate(
            recording = shifted,
            sampleRate = sr,
            expected = lesson.exercise.expectedPlucks(),
            bpm = lesson.defaultBpm,
            countInBeats = StudioContent.CountInBeats,
            playbackOffsetMs = 0.0,
            noiseGateDb = -60.0,
        )
        val summary = PluckEvaluator.summarize(outcomes, lesson.defaultBpm)
        println("Shifted lesson summary: $summary")
        assertTrue(summary.correct >= 7)
        assertTrue("Expected positive timing bias, got ${summary.timingMeanMs}", summary.timingMeanMs > 15.0)
    }

    @Test
    fun pausedClockIsMappedBackOntoContinuousCapture() {
        val lesson = StudioContent.lesson("lesson-01")!!
        val clean = GuitarSynthesizer.renderGuide(lesson.exercise, lesson.defaultBpm, includeMetronome = false, countInBeats = StudioContent.CountInBeats)
        val pauseActiveMs = 4_500.0
        val pauseDurationMs = 1_600.0
        val pauseAt = (pauseActiveMs * sr / 1000.0).toInt()
        val pauseFrames = (pauseDurationMs * sr / 1000.0).toInt()
        val recorded = ShortArray(clean.size + pauseFrames)
        clean.copyInto(recorded, 0, 0, pauseAt)
        // During the pause the microphone still records the room: here that is silence.
        clean.copyInto(recorded, pauseAt + pauseFrames, pauseAt, clean.size)
        val outcomes = PluckEvaluator.evaluate(
            recording = recorded,
            sampleRate = sr,
            expected = lesson.exercise.expectedPlucks(),
            bpm = lesson.defaultBpm,
            countInBeats = StudioContent.CountInBeats,
            playbackOffsetMs = 0.0,
            pauses = listOf(PauseInterval(pauseActiveMs, pauseDurationMs)),
            noiseGateDb = -60.0,
        )
        val summary = PluckEvaluator.summarize(outcomes, lesson.defaultBpm)
        assertEquals(8, summary.correct)
        assertEquals(0, summary.unclear)
        assertTrue("Pause introduced timing jitter: ${summary.timingSdMs} ms, mean ${summary.timingMeanMs} ms", summary.timingSdMs < 10.0)
        assertEquals(100, summary.rhythmPercent)
        assertEquals(100, summary.evennessPercent)
    }

    @Test
    fun rendererProducesAudibleMixedPcmWithoutClippingRunaway() {
        val song = StudioContent.songs.first()
        val pcm = GuitarSynthesizer.renderGuide(song.exercise, song.defaultBpm, includeMetronome = true, countInBeats = 0)
        assertTrue(pcm.size > sr * 20)
        var sum = 0.0
        var peak = 0
        for (v in pcm) {
            sum += v.toDouble() * v
            peak = maxOf(peak, abs(v.toInt()))
        }
        val rmsDb = 20 * kotlin.math.log10(sqrt(sum / pcm.size) / 32768.0)
        println("Rendered ${song.title}: frames=${pcm.size}, rms=${"%.1f".format(rmsDb)} dBFS, peak=$peak")
        assertTrue("Renderer is silent", rmsDb > -40.0)
        assertTrue("Renderer clips hard", peak <= 30425)
        // Expected duration at 76 BPM: 64 beats ≈ 50.5 s plus a short ring tail.
        val seconds = pcm.size.toDouble() / sr
        assertTrue("Unexpected duration $seconds", seconds in 50.0..52.0)
    }

    @Test
    fun allContentHasPlayableEventsAndConsistentTimes() {
        for (lesson in StudioContent.lessons) {
            if (lesson.exercise.kind == PracticeKind.Theory) {
                // Lesson 00 is a readable primer: it deliberately has no audio events or scoring.
                assertTrue("Theory primer must not contain playable events", lesson.exercise.events.isEmpty())
                assertEquals(0f, lesson.exercise.totalBeats)
                continue
            }
            assertTrue(lesson.exercise.events.isNotEmpty())
            assertTrue(lesson.exercise.totalBeats > 0f)
            if (lesson.exercise.kind == PracticeKind.Picking) {
                assertTrue("Picking lesson must have at least 8 expected notes", lesson.exercise.expectedPlucks().size >= 8)
            }
            for (event in lesson.exercise.events) {
                assertTrue(event.beat >= 0f && event.beat < lesson.exercise.totalBeats)
                if (lesson.exercise.kind == PracticeKind.Picking) {
                    assertNotNull(event.midi)
                    val chord = StudioContent.chords.getValue(event.chordName!!)
                    assertEquals(com.yourhmusician.app.content.midiForLane(chord, event.lane), event.midi)
                } else {
                    assertNotNull("Guided event must be a strum", event.strum)
                    assertTrue(StudioContent.chords.getValue(event.chordName!!).midiNotes().isNotEmpty())
                }
            }
        }
        for (song in StudioContent.songs) {
            val notes = song.exercise.expectedPlucks().size
            if (song.exercise.kind == PracticeKind.Picking) assertTrue(notes >= 32) else assertEquals(0, notes)
            assertEquals(song.progression.joinToString("").length > 0, song.chordNames.isNotEmpty())
            val item = StudioContent.songAsItem(song)
            assertTrue(StudioContent.arrangementSeconds(item) >= 20)
        }
        // Default E2..E4 tuning is the standard guitar tuning.
        assertEquals(listOf(82.41, 110.0, 146.83, 196.0, 246.94, 329.63), StudioContent.tuning.map { Math.round(midiToFrequency(it.midi) * 100) / 100.0 })
    }

    @Test
    fun autoTunerMatchesEveryOpenStringAndFoldsUpperHarmonics() {
        StudioContent.tuning.forEachIndexed { index, target ->
            val match = AutoTunerMatcher.match(midiToFrequency(target.midi))
            assertNotNull("No automatic match for ${target.octave}", match)
            assertEquals(index, match!!.targetIndex)
            assertEquals(1, match.harmonic)
            assertTrue(abs(match.centsError) < 0.01)
        }
        // A slightly detuned open G remains G, not a harmonic of a neighbouring string.
        val flatG = midiToFrequency(55) * 2.0.pow(17.0 / 1200.0)
        val g = AutoTunerMatcher.match(flatG)!!
        assertEquals(3, g.targetIndex)
        assertEquals(17.0, g.centsError, 0.1)
        // B3 +10 cents must stay a direct B string match despite 3 × E2 being close.
        val sharpB = midiToFrequency(59) * 2.0.pow(10.0 / 1200.0)
        val b = AutoTunerMatcher.match(sharpB)!!
        assertEquals(4, b.targetIndex)
        assertEquals(1, b.harmonic)
        // Stable natural harmonics fold back to the string that produced them.
        val a3 = AutoTunerMatcher.match(220.0)!!
        assertEquals(1, a3.targetIndex)
        assertEquals(2, a3.harmonic)
        assertEquals(110.0, a3.normalizedHz, 0.01)
        val e3 = AutoTunerMatcher.match(midiToFrequency(64) * 2.0)!!
        assertEquals(5, e3.targetIndex)
        assertEquals(2, e3.harmonic)
        // A note far outside the open-string set is not forced onto an arbitrary string.
        assertEquals(null, AutoTunerMatcher.match(174.61))
        assertEquals(null, AutoTunerMatcher.match(0.0))
    }

    @Test
    fun autoTunerTrackerNeedsConsistentFramesAndClearsInSilence() {
        val tracker = AutoTunerTracker()
        val gate = -60.0
        fun estimate(freq: Double, rmsDb: Double = -20.0, confidence: Float = 0.95f) =
            PitchEstimate(freq, confidence, rmsDb, if (rmsDb > -100) 0.1 else 0.0)

        val g3 = midiToFrequency(55) * 2.0.pow((-12.0) / 1200.0)
        assertEquals(AutoTunerReading.Searching, tracker.onEstimate(estimate(g3), gate))
        assertEquals(AutoTunerReading.Searching, tracker.onEstimate(estimate(g3), gate))
        val locked = tracker.onEstimate(estimate(g3), gate) as AutoTunerReading.Tracking
        assertEquals("G", locked.target.letter)
        assertEquals(-12, locked.cents)

        // One or two quiet frames hold the tuning display; four clear it completely.
        repeat(3) { assertTrue(tracker.onEstimate(estimate(0.0, -95.0, 0f), gate) is AutoTunerReading.Tracking) }
        assertEquals(AutoTunerReading.Searching, tracker.onEstimate(estimate(0.0, -95.0, 0f), gate))

        // A new string commits only after a short stable run, so single noisy frames do not flip.
        val a2 = midiToFrequency(45)
        assertEquals(AutoTunerReading.Searching, tracker.onEstimate(estimate(a2), gate))
        assertEquals(AutoTunerReading.Searching, tracker.onEstimate(estimate(a2), gate))
        val aLocked = tracker.onEstimate(estimate(a2), gate) as AutoTunerReading.Tracking
        assertEquals("A", aLocked.target.letter)
    }

    @Test
    fun autoTunerTrackerReportsStablePitchOutsideOpenStrings() {
        val tracker = AutoTunerTracker()
        val gate = -60.0
        val f3 = midiToFrequency(53) // F3: not an open string of standard tuning
        fun est(db: Double = -20.0) = PitchEstimate(f3, 0.96f, db, 0.1)
        assertEquals(AutoTunerReading.Searching, tracker.onEstimate(est(), gate))
        assertEquals(AutoTunerReading.Searching, tracker.onEstimate(est(), gate))
        val outside = tracker.onEstimate(est(), gate) as AutoTunerReading.Outside
        assertEquals(f3, outside.frequencyHz, 1.0)
        repeat(3) { assertTrue(tracker.onEstimate(est(-95.0), gate) is AutoTunerReading.Outside) }
        assertEquals(AutoTunerReading.Searching, tracker.onEstimate(est(-95.0), gate))
    }

    @Test
    fun pluckGradesCoverAllThreeColoursHonestly() {
        val target = StudioContent.lesson("lesson-01")!!.exercise.expectedPlucks().first()
        val bpm = 70
        val tolerance = PluckEvaluator.rhythmToleranceMs(bpm)
        assertEquals(PluckGrade.Good, PluckEvaluator.gradeFor(ScoredEvent(target, EventOutcome.Correct, 0.0, detectedHz = midiToFrequency(target.targetMidi)), bpm))
        assertEquals(PluckGrade.Almost, PluckEvaluator.gradeFor(ScoredEvent(target, EventOutcome.Correct, tolerance + 1.0), bpm))
        assertEquals(PluckGrade.Bad, PluckEvaluator.gradeFor(ScoredEvent(target, EventOutcome.WrongPitch, 0.0, heardSignal = true), bpm))
        assertEquals(PluckGrade.Almost, PluckEvaluator.gradeFor(ScoredEvent(target, EventOutcome.Unclear, heardSignal = true), bpm))
        assertEquals(PluckGrade.Bad, PluckEvaluator.gradeFor(ScoredEvent(target, EventOutcome.Unclear, heardSignal = false), bpm))
        assertEquals(null, PluckEvaluator.gradeFor(ScoredEvent(target, EventOutcome.Unclear, evaluated = false), bpm))
    }

    @Test
    fun liveWindowEvaluatorMatchesFinalPassForEveryPick() {
        val lesson = StudioContent.lesson("lesson-03")!!
        val bpm = lesson.defaultBpm
        val full = GuitarSynthesizer.renderGuide(lesson.exercise, bpm, includeMetronome = false, countInBeats = StudioContent.CountInBeats)
        val expected = lesson.exercise.expectedPlucks()
        val beatMs = 60000.0 / bpm
        expected.forEachIndexed { index, pluck ->
            val expectedRawMs = (StudioContent.CountInBeats + pluck.beat) * beatMs
            val startFrame = kotlin.math.floor((expectedRawMs - 240.0) * sr / 1000.0).toInt().coerceAtLeast(0)
            val endFrame = kotlin.math.ceil((expectedRawMs + 330.0) * sr / 1000.0).toInt().coerceAtMost(full.size)
            val window = full.copyOfRange(startFrame, endFrame)
            val expectedOffsetMs = expectedRawMs - startFrame * 1000.0 / sr
            val outcome = PluckEvaluator.evaluateWindow(window, sr, pluck, expectedOffsetMs, -60.0)
            assertEquals("Live window $index pitch", EventOutcome.Correct, outcome.outcome)
            assertEquals("Live window $index grade", PluckGrade.Good, PluckEvaluator.gradeFor(outcome, bpm))
            assertTrue("Live window $index should be evaluated", outcome.evaluated)
        }
    }

    @Test
    fun signedLatencyCompensationShiftsTheExpectedGridInBothDirections() {
        val lesson = StudioContent.lesson("lesson-03")!!
        val bpm = lesson.defaultBpm
        val pcm = GuitarSynthesizer.renderGuide(lesson.exercise, bpm, includeMetronome = false, countInBeats = StudioContent.CountInBeats)
        val expected = lesson.exercise.expectedPlucks()
        fun meanTiming(compensationMs: Double): Double {
            val outcomes = PluckEvaluator.evaluate(
                recording = pcm,
                sampleRate = sr,
                expected = expected,
                bpm = bpm,
                countInBeats = StudioContent.CountInBeats,
                playbackOffsetMs = compensationMs,
                noiseGateDb = -60.0,
                capturedWallDurationMs = pcm.size * 1000.0 / sr,
            )
            val summary = PluckEvaluator.summarize(outcomes, bpm)
            assertEquals("All picks still audible at $compensationMs ms", expected.size, summary.correct)
            return summary.timingMeanMs
        }
        val neutral = meanTiming(0.0)
        val positive = meanTiming(60.0)
        val negative = meanTiming(-60.0)
        // Positive compensation expects the captured attack later, so the measured error drops.
        assertTrue("+60 ms should move perceived timing earlier: $neutral -> $positive", abs((neutral - positive) - 60.0) < 18.0)
        assertTrue("-60 ms should move perceived timing later: $neutral -> $negative", abs((negative - neutral) - 60.0) < 18.0)
    }
}
