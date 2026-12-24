package com.yourhmusician.app.content

import kotlin.math.ceil
import kotlin.math.min

/** One chord block on the exercise timeline, measured in musical beats. */
data class ChordStep(
    val chord: String,
    val startBeat: Float,
    val endBeat: Float,
    val progressionIndex: Int,
)

/** At [beat] the next shape [chord] begins; used for the amber marker on the ribbon. */
data class ChordTransition(val beat: Float, val chord: String)

/**
 * What the chord card should show at a given musical beat.
 *
 * [upcoming] is populated only shortly before a real chord change. It never wraps around at
 * the end of an exercise and never substitutes for [current].
 */
data class ChordGuide(
    val current: String,
    val progressionIndex: Int,
    val upcoming: String? = null,
    val beatsUntilUpcoming: Float? = null,
)

/**
 * Pure timeline for the chord card. All times are beats, so previews follow the tempo, pauses
 * and count-in exactly like the transport and the picking ribbon do.
 */
object ChordTimeline {
    /** The next shape is announced one beat before the accompaniment changes to it. */
    const val PreviewLeadBeats = 1f

    /**
     * Beats at which the sounding chord actually changes. A repeated chord at a cycle boundary
     * is not a transition and therefore gets no marker on the scrolling ribbon.
     */
    fun transitions(item: PracticeItem): List<ChordTransition> {
        val timeline = steps(item)
        return timeline.zipWithNext().mapNotNull { (previous, next) ->
            if (next.chord != previous.chord) ChordTransition(next.startBeat, next.chord) else null
        }
    }

    fun transitionBeats(item: PracticeItem): List<Float> = transitions(item).map { it.beat }

    fun steps(item: PracticeItem): List<ChordStep> {
        val total = item.exercise.totalBeats.coerceAtLeast(0f)
        val source = item.progression.ifEmpty { item.chordNames }.ifEmpty { listOf("Am") }
        val blockwise = item.kind == PracticeKind.Guided || item.isSong || item.id == "lesson-05"
        if (blockwise) {
            val beatsPerChord = item.beatsPerChord.coerceAtLeast(1)
            val blocks = ceil(total / beatsPerChord).toInt().coerceAtLeast(1)
            return buildList {
                for (index in 0 until blocks) {
                    val start = index * beatsPerChord.toFloat()
                    val end = min(total, start + beatsPerChord)
                    if (end <= start) break
                    add(
                        ChordStep(
                            chord = source[index % source.size],
                            startBeat = start,
                            endBeat = end,
                            progressionIndex = index % source.size,
                        ),
                    )
                }
            }.ifEmpty {
                listOf(ChordStep(source.first(), 0f, total, 0))
            }
        }

        // Picking lessons change shape at the first event that names a different chord.
        val chordEvents = item.exercise.events
            .filter { it.chordName != null && it.beat < total + 0.001f }
            .sortedBy { it.beat }
        val starts = mutableListOf<Pair<Float, String>>()
        chordEvents.forEach { event ->
            val chord = event.chordName ?: return@forEach
            if (starts.isEmpty()) {
                starts += 0f to chord
            } else if (chord != starts.last().second) {
                starts += event.beat.coerceIn(0f, total) to chord
            }
        }
        if (starts.isEmpty()) starts += 0f to source.first()
        return starts.mapIndexed { index, (start, chord) ->
            val end = if (index + 1 < starts.size) starts[index + 1].first else total
            ChordStep(
                chord = chord,
                startBeat = start,
                endBeat = end,
                progressionIndex = index % source.size,
            )
        }.filter { it.endBeat > it.startBeat || it.startBeat == 0f }
    }

    fun guide(
        item: PracticeItem,
        beat: Float,
        leadBeats: Float = PreviewLeadBeats,
    ): ChordGuide {
        val steps = steps(item)
        val safeBeat = beat.coerceIn(0f, item.exercise.totalBeats.coerceAtLeast(0f))
        val currentIndex = steps
            .indexOfLast { safeBeat + 0.001f >= it.startBeat }
            .coerceAtLeast(0)
        val current = steps[currentIndex]
        val upcoming = steps.drop(currentIndex + 1).firstOrNull { it.chord != current.chord }
        val remaining = upcoming?.let { it.startBeat - safeBeat }
        val showUpcoming = upcoming != null &&
            remaining != null &&
            leadBeats > 0f &&
            remaining > 0.001f &&
            remaining <= leadBeats + 0.001f
        return ChordGuide(
            current = current.chord,
            progressionIndex = current.progressionIndex,
            upcoming = if (showUpcoming) upcoming.chord else null,
            beatsUntilUpcoming = if (showUpcoming) remaining.coerceAtLeast(0f) else null,
        )
    }
}
