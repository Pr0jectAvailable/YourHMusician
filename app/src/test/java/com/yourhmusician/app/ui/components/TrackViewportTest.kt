package com.yourhmusician.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackViewportTest {
    private val width = TrackViewport.viewportWidth(1000f, 1f)

    @Test
    fun zoomIsClampedToUsableHorizontalRange() {
        assertEquals(0.5f, TrackViewport.clampZoom(0.1f), 0.0001f)
        assertEquals(3f, TrackViewport.clampZoom(8f), 0.0001f)
        assertEquals(1.25f, TrackViewport.clampZoom(1.25f), 0.0001f)
        assertEquals(1f, TrackViewport.clampZoom(Float.NaN), 0.0001f)
        assertTrue(TrackViewport.MinZoom < 1f && TrackViewport.MaxZoom > 1f)
    }

    @Test
    fun zoomOnlyChangesHorizontalPixelsPerBeat() {
        val normal = TrackViewport.pxPerBeat(width, 1f)
        val enlarged = TrackViewport.pxPerBeat(width, 2f)
        val narrowed = TrackViewport.pxPerBeat(width, 0.5f)
        assertEquals(normal * 2f, enlarged, 0.0001f)
        assertEquals(normal / 2f, narrowed, 0.0001f)
        assertEquals(width / 8.5f, normal, 0.0001f)
        // The helper accepts only viewport width, so height can never be part of the scale.
        assertEquals(normal, TrackViewport.pxPerBeat(width, 1f), 0.0001f)
    }

    @Test
    fun pausedDragMovesTimelineInDirectionOfTheRibbon() {
        val spacing = TrackViewport.pxPerBeat(width, 1f)
        // Pulling the ribbon to the left reveals a later beat under the fixed playhead.
        assertEquals(5f, TrackViewport.beatAfterDrag(4f, -spacing, width, 1f, 16f), 0.0001f)
        // Pulling it to the right reveals an earlier beat.
        assertEquals(3f, TrackViewport.beatAfterDrag(4f, spacing, width, 1f, 16f), 0.0001f)
    }

    @Test
    fun dragDirectionUsesCurrentHorizontalZoom() {
        val normal = TrackViewport.pxPerBeat(width, 1f)
        val zoomedIn = TrackViewport.pxPerBeat(width, 2f)
        // The same finger travel covers half as many beats when the ribbon is twice as wide.
        assertEquals(4.5f, TrackViewport.beatAfterDrag(4f, -normal, width, 2f, 16f), 0.0001f)
        assertEquals(4.5f, TrackViewport.beatAfterDrag(4f, -zoomedIn / 2f, width, 2f, 16f), 0.0001f)
    }

    @Test
    fun scrubNeverLeavesTheExercise() {
        assertEquals(0f, TrackViewport.beatAfterDrag(1f, 10_000f, width, 1f, 16f), 0.0001f)
        assertEquals(16f, TrackViewport.beatAfterDrag(15f, -10_000f, width, 1f, 16f), 0.0001f)
    }
}
