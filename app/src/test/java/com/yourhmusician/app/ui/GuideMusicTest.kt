package com.yourhmusician.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideMusicTest {
    @Test
    fun sandboxUsesRealStudyAtItsOwnTempoRange() {
        assertEquals("song-campfire", GuideMusic.item.id)
        assertEquals(76, GuideMusic.defaultBpm)
        assertEquals(64f, GuideMusic.totalBeats)
        assertEquals(50, GuideMusic.minBpm)
        assertEquals(110, GuideMusic.maxBpm)
    }

    @Test
    fun tempoChangesStayWithinLessonLimits() {
        assertEquals(78, GuideMusic.tempoAfter(76, 2))
        assertEquals(74, GuideMusic.tempoAfter(76, -2))
        assertEquals(110, GuideMusic.tempoAfter(110, 2))
        assertEquals(50, GuideMusic.tempoAfter(50, -2))
        assertEquals(110, GuideMusic.clampBpm(999))
        assertEquals(50, GuideMusic.clampBpm(-10))
    }

    @Test
    fun listeningClockMatchesBpmAndPracticeIncludesCountIn() {
        val oneBeatFrames = (44_100.0 * 60.0 / 76.0).toInt()
        assertEquals(1f, GuideMusic.beatsAt(oneBeatFrames, 76, PracticeMode.Listen), 0.01f)
        assertEquals(-4f, GuideMusic.beatsAt(0, 76, PracticeMode.Practice), 0.001f)
        assertEquals(-3f, GuideMusic.beatsAt(oneBeatFrames, 76, PracticeMode.Practice), 0.01f)
    }

    @Test
    fun scrubbedBeatRoundTripsThroughPreparedAudioFrame() {
        for (beat in listOf(0f, 1.5f, 7.75f, 31.2f, 64f)) {
            for (mode in PracticeMode.entries) {
                val frame = GuideMusic.frameForBeat(beat, 76, mode)
                val roundTrip = GuideMusic.beatsAt(frame, 76, mode)
                assertEquals(beat, roundTrip, 0.03f)
            }
        }
    }

    @Test
    fun actionTasksNeedEveryControl() {
        var mask = 0
        for (bit in listOf(
            GuideProgress.ActionPlay,
            GuideProgress.ActionPause,
            GuideProgress.ActionTempo,
            GuideProgress.ActionMetronome,
            GuideProgress.ActionMode,
        )) {
            assertFalse(GuideProgress.allActionsTried(mask))
            mask = mask or bit
        }
        assertTrue(GuideProgress.allActionsTried(mask))
        assertEquals(5, GuideProgress.actionCount(mask))
        assertEquals(1, GuideProgress.actionCount(GuideProgress.ActionMode))
    }

    @Test
    fun gestureAndGradeTasksAreIndependent() {
        assertFalse(GuideProgress.allGesturesTried(GuideProgress.GestureZoom))
        assertTrue(GuideProgress.allGesturesTried(GuideProgress.GestureZoom or GuideProgress.GestureScrub))
        assertEquals(2, GuideProgress.gestureCount(GuideProgress.AllGestures))
        assertFalse(GuideProgress.allGradesOpened(GuideProgress.GradeGood or GuideProgress.GradeAlmost))
        assertTrue(
            GuideProgress.allGradesOpened(
                GuideProgress.GradeGood or GuideProgress.GradeAlmost or GuideProgress.GradeBad,
            ),
        )
        assertEquals(3, GuideProgress.gradeCount(GuideProgress.AllGrades))
        assertEquals(6, GuideProgress.ChapterCount)
    }

    @Test
    fun microphoneMeterUsesRealEnergyAndBroadbandThreshold() {
        assertEquals(0f, GuideMicMeter.normalized(-120.0), 0.0001f)
        assertEquals(0f, GuideMicMeter.normalized(GuideMicMeter.FloorDb), 0.0001f)
        assertEquals(0.5f, GuideMicMeter.normalized(-33.0), 0.0001f)
        assertEquals(1f, GuideMicMeter.normalized(0.0), 0.0001f)
        assertEquals(0f, GuideMicMeter.normalized(Double.NaN), 0.0001f)
        assertTrue(GuideMicMeter.isAudible(GuideMicMeter.DetectDb))
        assertTrue(GuideMicMeter.isAudible(-20.0))
        assertFalse(GuideMicMeter.isAudible(GuideMicMeter.DetectDb - 0.1))
        assertFalse(GuideMicMeter.isAudible(Double.NEGATIVE_INFINITY))
        assertEquals(2, GuideMicMeter.RequiredFrames)
    }

    @Test
    fun tabExplorerNeedsAllFiveVisits() {
        val four = 0b01111
        val five = 0b11111
        assertEquals(4, GuideProgress.tabCount(four))
        assertFalse(GuideProgress.allTabsVisited(four))
        assertEquals(5, GuideProgress.tabCount(five))
        assertTrue(GuideProgress.allTabsVisited(five))
        assertTrue(GuideProgress.allTabsVisited(five or 0b100000))
    }
}
