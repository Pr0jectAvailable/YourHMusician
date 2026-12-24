package com.yourhmusician.app.ui.screens

import com.yourhmusician.app.content.PracticeKind
import com.yourhmusician.app.content.StudioContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonsListTest {
    @Test
    fun catalogHasZeroPrimerFivePlayableLessonsAndFiveClearlySeparateTemplates() {
        assertEquals(6, StudioContent.lessons.size)
        assertEquals(5, StudioContent.upcomingLessons.size)
        val primer = StudioContent.lessons.first()
        assertEquals("lesson-00", primer.id)
        assertEquals("00", primer.number)
        assertEquals(PracticeKind.Theory, primer.exercise.kind)
        assertTrue(primer.exercise.events.isEmpty())
        assertEquals(5, StudioContent.lessons.count { it.exercise.kind != PracticeKind.Theory })

        val allNumbers = StudioContent.lessons.map { it.number } + StudioContent.upcomingLessons.map { it.number }
        assertEquals((0..10).map { "%02d".format(it) }, allNumbers)
        val ids = StudioContent.lessons.map { it.id } + StudioContent.upcomingLessons.map { it.id }
        assertEquals(11, ids.distinct().size)

        // Templates are list-only announcements: they never become playable content.
        StudioContent.upcomingLessons.forEach { upcoming ->
            assertTrue(upcoming.title.isNotBlank() && upcoming.summary.isNotBlank())
            assertNull(StudioContent.lesson(upcoming.id))
            assertNull(StudioContent.practiceItem(upcoming.id))
        }
        assertEquals(6, StudioContent.lessons.count { it.id !in StudioContent.upcomingLessons.map { p -> p.id } })
    }

    @Test
    fun listAnchorIsLastCompletedLessonOrFirstWhenEmpty() {
        val ids = StudioContent.lessons.map { it.id }
        assertEquals(0, lessonListAnchor(emptySet()))
        assertEquals(0, lessonListAnchor(setOf(ids[0])))
        assertEquals(2, lessonListAnchor(setOf(ids[0], ids[1], ids[2])))
        // Completing lessons out of order anchors on the furthest completed course item.
        assertEquals(3, lessonListAnchor(setOf(ids[0], ids[3])))
        assertEquals(5, lessonListAnchor(ids.toSet()))
        // Unknown ids (for example a removed template) never move the anchor.
        assertEquals(1, lessonListAnchor(setOf(ids[1], "upcoming-06", "unknown")))
    }
}
