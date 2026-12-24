package com.yourhmusician.app.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChordTimelineTest {
    private fun item(id: String): PracticeItem = requireNotNull(StudioContent.practiceItem(id))

    @Test
    fun pickingLessonAnnouncesNextChordExactlyOneBeatBeforeChange() {
        val lesson = item("lesson-03")
        val beforeLead = ChordTimeline.guide(lesson, 2.99f)
        assertEquals("Am", beforeLead.current)
        assertNull(beforeLead.upcoming)

        val atLead = ChordTimeline.guide(lesson, 3f)
        assertEquals("Am", atLead.current)
        assertEquals("C", atLead.upcoming)
        assertEquals(1f, atLead.beatsUntilUpcoming!!, 0.0001f)
        assertEquals(0, atLead.progressionIndex)

        val midway = ChordTimeline.guide(lesson, 3.25f)
        assertEquals("Am", midway.current)
        assertEquals("C", midway.upcoming)
        assertEquals(0.75f, midway.beatsUntilUpcoming!!, 0.0001f)

        val boundary = ChordTimeline.guide(lesson, 4f)
        assertEquals("C", boundary.current)
        assertNull(boundary.upcoming)
        assertEquals(1, boundary.progressionIndex)
    }

    @Test
    fun guidedLessonKeepsCurrentShapeDuringPreview() {
        val lesson = item("lesson-02")
        assertEquals("Em", ChordTimeline.guide(lesson, -0.5f).current)
        assertNull(ChordTimeline.guide(lesson, 2.99f).upcoming)

        val preview = ChordTimeline.guide(lesson, 3.2f)
        assertEquals("Em", preview.current)
        assertEquals("C", preview.upcoming)
        assertEquals(0.8f, preview.beatsUntilUpcoming!!, 0.0001f)

        val next = ChordTimeline.guide(lesson, 4f)
        assertEquals("C", next.current)
        assertEquals("C", StudioContent.chords.getValue(next.current).name)
        assertNull(next.upcoming)
    }

    @Test
    fun singleChordExerciseNeverInventsPreview() {
        val lesson = item("lesson-01")
        listOf(-1f, 0f, 3.5f, 7.99f, 8f).forEach { beat ->
            val guide = ChordTimeline.guide(lesson, beat)
            assertEquals("Em", guide.current)
            assertNull("No next chord at beat $beat", guide.upcoming)
            assertNull(guide.beatsUntilUpcoming)
        }
    }

    @Test
    fun finalChordDoesNotWrapOrPreviewBeginningAgain() {
        val song = item("song-campfire")
        assertEquals(64f, song.exercise.totalBeats, 0.0001f)

        val approachingFinal = ChordTimeline.guide(song, 55f)
        assertEquals("G", approachingFinal.current)
        assertEquals("Am", approachingFinal.upcoming)
        assertEquals(2, approachingFinal.progressionIndex)

        val finalChord = ChordTimeline.guide(song, 56f)
        assertEquals("Am", finalChord.current)
        assertEquals(3, finalChord.progressionIndex)
        assertNull(finalChord.upcoming)

        listOf(63f, 64f).forEach { beat ->
            val end = ChordTimeline.guide(song, beat)
            assertEquals("Am", end.current)
            assertEquals(3, end.progressionIndex)
            assertNull("Exercise end must not advertise a wrap-around", end.upcoming)
        }
    }

    @Test
    fun transitionMarkersFollowRealChordChangesOnly() {
        assertEquals(emptyList<Float>(), ChordTimeline.transitionBeats(item("lesson-01")))
        assertEquals(listOf(4f), ChordTimeline.transitionBeats(item("lesson-03")))
        assertEquals(listOf(4f, 8f, 12f), ChordTimeline.transitionBeats(item("lesson-02")))
        // Campfire spans two cycles. The Am→Am join at beat 32 is not a change; all others are.
        assertEquals(listOf(8f, 16f, 24f, 40f, 48f, 56f), ChordTimeline.transitionBeats(item("song-campfire")))
        assertEquals(listOf(ChordTransition(4f, "C")), ChordTimeline.transitions(item("lesson-03")))
        assertEquals(listOf("G", "Am", "Fmaj7", "C"), ChordTimeline.transitions(item("song-first-snow")).take(4).map { it.chord })
    }

    @Test
    fun repeatedProgressionStillPreviewsOnlyImmediateMusicalNeighbour() {
        val song = item("song-campfire")
        val cBlock = ChordTimeline.guide(song, 8f)
        assertEquals("C", cBlock.current)
        assertEquals(1, cBlock.progressionIndex)
        assertNull(cBlock.upcoming)

        val endOfC = ChordTimeline.guide(song, 15.5f)
        assertEquals("C", endOfC.current)
        assertEquals("G", endOfC.upcoming)
        assertEquals(0.5f, endOfC.beatsUntilUpcoming!!, 0.0001f)

        val secondCycleG = ChordTimeline.guide(song, 23f)
        assertEquals("G", secondCycleG.current)
        assertEquals("Am", secondCycleG.upcoming)
        assertEquals(2, secondCycleG.progressionIndex)
    }
}
