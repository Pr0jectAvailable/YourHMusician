package com.yourhmusician.app.audio

import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.content.expectedStrums
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StrumDspTest {
    private val sr = GuitarSynthesizer.SampleRate

    @Test
    fun softDownStrumLessonIsHeardWhenUserActuallyPlaysIt() {
        val lesson = StudioContent.lesson("lesson-02")!!
        val bpm = lesson.defaultBpm
        val guide = GuitarSynthesizer.renderGuide(lesson.exercise, bpm, includeMetronome = false, countInBeats = StudioContent.CountInBeats)
        val outcomes = StrumEvaluator.evaluate(guide, sr, lesson.exercise.expectedStrums(), bpm, StudioContent.CountInBeats, noiseGateDb = -60.0)
        val summary = StrumEvaluator.summarize(outcomes, bpm)
        outcomes.forEach { println("STRUM_POS $it") }
        assertEquals("Every soft strum should be recognised in clean synthetic audio", 8, summary.correct)
        assertEquals(100, summary.accuracyPercent)
        assertTrue("Most onsets should be on the beat, got ${summary.rhythmPercent}%", (summary.rhythmPercent ?: 0) >= 80)
    }

    @Test
    fun silentPerformanceAndMetronomeAloneCannotPassStrumLesson() {
        val lesson = StudioContent.lesson("lesson-02")!!
        val bpm = lesson.defaultBpm
        val expected = lesson.exercise.expectedStrums()
        assertEquals(8, expected.size)
        val totalMs = (StudioContent.CountInBeats + lesson.exercise.totalBeats) * 60_000.0 / bpm + 420.0
        val silence = ShortArray((totalMs * sr / 1000.0).toInt())
        val quiet = StrumEvaluator.summarize(StrumEvaluator.evaluate(silence, sr, expected, bpm, StudioContent.CountInBeats, noiseGateDb = -55.0), bpm)
        assertEquals(0, quiet.correct)
        assertEquals(0, quiet.coveragePercent)

        val clicks = GuitarSynthesizer.renderMetronomeOnly(lesson.exercise, bpm, StudioContent.CountInBeats)
        val clickOutcomes = StrumEvaluator.evaluate(clicks, sr, expected, bpm, StudioContent.CountInBeats, noiseGateDb = -60.0)
        val clickSummary = StrumEvaluator.summarize(clickOutcomes, bpm)
        clickOutcomes.forEach { println("STRUM_CLICK $it") }
        assertEquals(0, clickSummary.correct)
        assertEquals(0, clickSummary.wrongPitch)
        assertEquals(0, clickSummary.coveragePercent)
    }

    @Test
    fun whiteNoiseBurstsCannotEarnStrumCredit() {
        val lesson = StudioContent.lesson("lesson-02")!!
        val bpm = lesson.defaultBpm
        val expected = lesson.exercise.expectedStrums()
        val beatMs = 60_000.0 / bpm
        val totalMs = (StudioContent.CountInBeats + lesson.exercise.totalBeats) * beatMs + 420.0
        val pcm = ShortArray((totalMs * sr / 1000.0).toInt())
        val random = Random(42)
        expected.forEach { target ->
            val center = (StudioContent.CountInBeats + target.beat) * beatMs
            val from = ((center - 80.0) * sr / 1000.0).toInt().coerceAtLeast(0)
            val to = ((center + 240.0) * sr / 1000.0).toInt().coerceAtMost(pcm.size)
            for (i in from until to) pcm[i] = (random.nextDouble(-1.0, 1.0) * 0.22 * 32768).toInt().toShort()
        }
        val outcomes = StrumEvaluator.evaluate(pcm, sr, expected, bpm, StudioContent.CountInBeats, noiseGateDb = -55.0)
        val summary = StrumEvaluator.summarize(outcomes, bpm)
        assertEquals(0, summary.correct)
        assertEquals(0, summary.wrongPitch)
        assertEquals(0, summary.coveragePercent)
    }
}
