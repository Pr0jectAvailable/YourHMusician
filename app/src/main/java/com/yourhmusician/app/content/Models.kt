package com.yourhmusician.app.content

data class TunerTarget(
    val letter: String,
    val shortLabel: String,
    val name: String,
    val octave: String,
    val midi: Int,
)

enum class ArtworkKind { QuietEvening, Campfire, FirstSnow, RoadHome }

enum class StrumDirection { Down, Up }

enum class PracticeKind { Picking, Guided, Theory }

data class ChordSpec(
    val name: String,
    val ru: String,
    /** Low E, A, D, G, B, high e. -1 means muted, 0 means open. */
    val frets: List<Int>,
    val fingers: List<Int>,
    val open: Set<Int>,
    val muted: Set<Int>,
)

/**
 * Visual lanes are ordered like the diagram, treble string first:
 * lane 0 = high e (string 1), ..., lane 5 = low E (string 6).
 */
val LaneOpenMidi = intArrayOf(64, 59, 55, 50, 45, 40)

fun midiForLane(chord: ChordSpec, lane: Int): Int? {
    val fret = chord.frets.getOrNull(5 - lane) ?: return null
    if (fret < 0) return null
    return LaneOpenMidi[lane] + fret
}

/** The lowest sounding string of a chord, expressed as a visual lane. */
val ChordSpec.bassLane: Int
    get() {
        for (stringIndex in 0..5) {
            if (frets[stringIndex] >= 0) return 5 - stringIndex
        }
        return 5
    }

/** MIDI notes of a chord ordered from the lowest string to the highest. */
fun ChordSpec.midiNotes(): List<Int> = frets.indices.mapNotNull { stringIndex ->
    val fret = frets[stringIndex]
    if (fret < 0) null else LaneOpenMidi[5 - stringIndex] + fret
}

fun midiToFrequency(midi: Int): Double = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

data class PatternEvent(
    /** Offset in beats from the beginning of the exercise. May be fractional for strumming. */
    val beat: Float,
    val chordName: String? = null,
    val finger: String? = null,
    val lane: Int = 0,
    /** Target MIDI pitch for a single picked note. */
    val midi: Int? = null,
    /** Set for a generated strum; all sounding chord strings are played. */
    val strum: StrumDirection? = null,
    val velocity: Float = 0.8f,
)

data class Exercise(
    val kind: PracticeKind,
    val events: List<PatternEvent>,
    val totalBeats: Float,
    val patternTitle: String,
    val totalPlucks: Int = events.count { it.midi != null },
)

data class ExpectedPluck(
    val index: Int,
    val beat: Float,
    val targetMidi: Int,
    val chordName: String,
    val finger: String,
    val lane: Int,
)

data class ExpectedStrum(
    val index: Int,
    val beat: Float,
    val chordName: String,
    val direction: StrumDirection,
    val targetMidiNotes: List<Int>,
)

fun Exercise.expectedPlucks(): List<ExpectedPluck> = events.mapNotNull { event ->
    val midi = event.midi ?: return@mapNotNull null
    ExpectedPluck(
        index = 0,
        beat = event.beat,
        targetMidi = midi,
        chordName = event.chordName.orEmpty(),
        finger = event.finger.orEmpty(),
        lane = event.lane,
    )
}.mapIndexed { index, pluck -> pluck.copy(index = index) }

fun Exercise.expectedStrums(): List<ExpectedStrum> = events.mapNotNull { event ->
    val direction = event.strum ?: return@mapNotNull null
    val chordName = event.chordName ?: return@mapNotNull null
    val notes = StudioContent.chords[chordName]?.midiNotes().orEmpty()
    if (notes.isEmpty()) return@mapNotNull null
    ExpectedStrum(
        index = 0,
        beat = event.beat,
        chordName = chordName,
        direction = direction,
        targetMidiNotes = notes,
    )
}.sortedBy { it.beat }.mapIndexed { index, strum -> strum.copy(index = index) }

data class CourseLesson(
    val id: String,
    val number: String,
    /** Short title used in lists. */
    val title: String,
    /** Optional compact title; falls back to [title]. */
    val shortTitle: String = title,
    val description: String,
    val defaultBpm: Int,
    val minBpm: Int,
    val maxBpm: Int,
    val bpmStep: Int,
    val exercise: Exercise,
    val chordNames: List<String>,
)

data class Song(
    val id: String,
    val title: String,
    val description: String,
    val difficulty: Int,
    val artwork: ArtworkKind,
    val techniqueLabel: String,
    val chordNames: List<String>,
    /** The progression shown on the road. It repeats through the arrangement. */
    val progression: List<String>,
    val beatsPerChord: Int,
    val defaultBpm: Int,
    val minBpm: Int,
    val maxBpm: Int,
    val bpmStep: Int,
    val exercise: Exercise,
    val isNew: Boolean,
    val requiresBarre: Boolean = false,
)

/** Announced future lesson shown in the course list as a non-playable placeholder. */
data class UpcomingLesson(
    val id: String,
    val number: String,
    val title: String,
    val techniqueLabel: String,
    val summary: String,
)

data class PracticeItem(
    val id: String,
    val title: String,
    val shortTitle: String,
    val kind: PracticeKind,
    val exercise: Exercise,
    val defaultBpm: Int,
    val minBpm: Int,
    val maxBpm: Int,
    val bpmStep: Int,
    val isSong: Boolean,
    val description: String,
    val chordNames: List<String>,
    val progression: List<String> = chordNames,
    val beatsPerChord: Int = 4,
    val lessonNumber: String? = null,
)
