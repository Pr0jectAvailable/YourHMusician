package com.yourhmusician.app.ui

import com.yourhmusician.app.audio.GuitarSynthesizer
import com.yourhmusician.app.content.PracticeItem
import com.yourhmusician.app.content.StudioContent

/**
 * The short, self-contained study used by the first-launch guide's playable sandbox.
 * It is the real accompaniment and the real synthesized guitar, not a recording or a mock-up
 * of the sound. Nothing played here is written to the practice journal.
 */
object GuideMusic {
    const val SongId = "song-campfire"

    val item: PracticeItem by lazy {
        val song = StudioContent.songs.first { it.id == SongId }
        StudioContent.songAsItem(song)
    }

    val title: String get() = item.title
    val totalBeats: Float get() = item.exercise.totalBeats
    val defaultBpm: Int get() = item.defaultBpm
    val minBpm: Int get() = item.minBpm
    val maxBpm: Int get() = item.maxBpm
    val bpmStep: Int get() = item.bpmStep

    fun clampBpm(value: Int): Int = value.coerceIn(minBpm, maxBpm)

    fun tempoAfter(current: Int, delta: Int): Int = clampBpm(current + delta)

    fun countIn(mode: PracticeMode): Int =
        if (mode == PracticeMode.Practice) StudioContent.CountInBeats else 0

    /** Audio-clock position in beats. Count-in beats are negative, exactly as on a lesson screen. */
    fun beatsAt(positionFrames: Int, bpm: Int, mode: PracticeMode): Float {
        val safeBpm = bpm.coerceAtLeast(20)
        return (positionFrames.toDouble() / GuitarSynthesizer.SampleRate * safeBpm / 60.0 -
            countIn(mode)).toFloat()
    }

    fun frameForBeat(beat: Float, bpm: Int, mode: PracticeMode): Int {
        val safeBpm = bpm.coerceAtLeast(20)
        val activeMs = (countIn(mode) + beat.coerceAtLeast(0f)) * 60_000.0 / safeBpm
        return (activeMs * GuitarSynthesizer.SampleRate / 1000.0).toInt().coerceAtLeast(0)
    }
}

/**
 * Detection rules for chapter 01. They intentionally measure broadband energy, not pitch:
 * a guitar note, a whistle, a clap or a voiced vowel must all be able to pass the mic check.
 */
object GuideMicMeter {
    /** RMS level at the virtual microphone required to count as sound. */
    const val DetectDb = -54.0
    /** Consecutive ~46 ms frames above [DetectDb] before the step turns green. */
    const val RequiredFrames = 2
    const val FloorDb = -60.0
    const val CeilDb = -6.0

    /** Maps dBFS into 0..1 for the live bars. Values below the display floor are simply zero. */
    fun normalized(db: Double): Float {
        if (!db.isFinite()) return 0f
        return ((db - FloorDb) / (CeilDb - FloorDb)).coerceIn(0.0, 1.0).toFloat()
    }

    fun isAudible(db: Double): Boolean = db.isFinite() && db >= DetectDb
}

/** Small, pure progress rules used by the onboarding UI and its unit tests. */
object GuideProgress {
    const val ChapterCount = 6

    const val ActionPlay = 1
    const val ActionPause = 2
    const val ActionTempo = 4
    const val ActionMetronome = 8
    const val ActionMode = 16
    const val AllActions = ActionPlay or ActionPause or ActionTempo or ActionMetronome or ActionMode

    const val GestureZoom = 1
    const val GestureScrub = 2
    const val AllGestures = GestureZoom or GestureScrub

    const val GradeGood = 1
    const val GradeAlmost = 2
    const val GradeBad = 4
    const val AllGrades = GradeGood or GradeAlmost or GradeBad

    fun actionCount(mask: Int): Int = Integer.bitCount(mask and AllActions)

    fun gestureCount(mask: Int): Int = Integer.bitCount(mask and AllGestures)

    fun gradeCount(mask: Int): Int = Integer.bitCount(mask and AllGrades)

    fun allActionsTried(mask: Int): Boolean = (mask and AllActions) == AllActions

    fun allGesturesTried(mask: Int): Boolean = (mask and AllGestures) == AllGestures

    fun allGradesOpened(mask: Int): Boolean = (mask and AllGrades) == AllGrades

    fun tabCount(mask: Int): Int = Integer.bitCount(mask and 0x1F)

    fun allTabsVisited(mask: Int): Boolean = (mask and 0x1F) == 0x1F
}
