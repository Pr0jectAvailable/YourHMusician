package com.yourhmusician.app.content

import kotlin.math.roundToInt

/**
 * The playable curriculum and the original acoustic studies. No recordings or tablature assets
 * are bundled: every event is rendered by the on-device guitar synthesizer.
 */
object StudioContent {
    const val IntroLessonId = "lesson-00"
    const val DefaultName = "Гость"
    const val CourseTitle = "Акустика с нуля"
    const val MinWeeklyGoalMinutes = 5
    const val MaxWeeklyGoalMinutes = 300
    const val GoalStepMinutes = 15
    const val DefaultWeeklyGoalMinutes = 60
    const val DefaultReminderMinutes = 19 * 60
    const val CountInBeats = 4
    const val AccuracyNoteThresholdCents = 38.0
    const val DefaultTunerString = 3

    val tuning: List<TunerTarget> = listOf(
        TunerTarget("E", "6-я", "ми · 6-я струна", "E2", 40),
        TunerTarget("A", "5-я", "ля · 5-я струна", "A2", 45),
        TunerTarget("D", "4-я", "ре · 4-я струна", "D3", 50),
        TunerTarget("G", "3-я", "соль · 3-я струна", "G3", 55),
        TunerTarget("B", "2-я", "си · 2-я струна", "B3", 59),
        TunerTarget("E", "1-я", "ми · 1-я струна", "E4", 64),
    )

    val chords: Map<String, ChordSpec> = listOf(
        ChordSpec("Am", "ля минор", listOf(-1, 0, 2, 2, 1, 0), listOf(0, 0, 2, 3, 1, 0), setOf(1, 4, 5), setOf(0)),
        ChordSpec("C", "до мажор", listOf(-1, 3, 2, 0, 1, 0), listOf(0, 3, 2, 0, 1, 0), setOf(3, 5), setOf(0)),
        ChordSpec("G", "соль мажор", listOf(3, 2, 0, 0, 0, 3), listOf(2, 1, 0, 0, 0, 3), setOf(2, 3, 4), emptySet()),
        ChordSpec("Em", "ми минор", listOf(0, 2, 2, 0, 0, 0), listOf(0, 2, 3, 0, 0, 0), setOf(0, 3, 4, 5), emptySet()),
        ChordSpec("D", "ре мажор", listOf(-1, -1, 0, 2, 3, 2), listOf(0, 0, 0, 1, 3, 2), setOf(2), setOf(0, 1)),
        ChordSpec("Fmaj7", "фа мажор с септимой", listOf(-1, 3, 3, 2, 1, 0), listOf(0, 3, 4, 2, 1, 0), setOf(5), setOf(0)),
    ).associateBy { it.name }

    private fun pick(
        beat: Float,
        chordName: String,
        finger: String,
        velocity: Float = 0.84f,
    ): PatternEvent {
        val chord = chords.getValue(chordName)
        val lane = when (finger) {
            "p" -> chord.bassLane
            "i" -> 2
            "m" -> 1
            "a" -> 0
            else -> error("Unknown picking finger: $finger")
        }
        val midi = requireNotNull(midiForLane(chord, lane)) {
            "Muted string for $chordName / $finger"
        }
        return PatternEvent(
            beat = beat,
            chordName = chordName,
            finger = finger,
            lane = lane,
            midi = midi,
            velocity = velocity,
        )
    }

    private val sixStrokePattern = listOf(
        0f to StrumDirection.Down,
        1f to StrumDirection.Down,
        1.5f to StrumDirection.Up,
        2.5f to StrumDirection.Up,
        3f to StrumDirection.Down,
        3.5f to StrumDirection.Up,
    )

    private fun strumBar(
        startBeat: Float,
        chordName: String,
        pattern: List<Pair<Float, StrumDirection>>,
    ): List<PatternEvent> = pattern.map { (offset, direction) ->
        PatternEvent(
            beat = startBeat + offset,
            chordName = chordName,
            strum = direction,
            velocity = if (direction == StrumDirection.Down) 0.88f else 0.55f,
        )
    }

    private fun lesson(
        number: Int,
        title: String,
        description: String,
        kind: PracticeKind,
        events: List<PatternEvent>,
        totalBeats: Float,
        patternTitle: String,
        chordNames: List<String>,
        defaultBpm: Int,
        minBpm: Int,
        maxBpm: Int,
        bpmStep: Int,
    ): CourseLesson = CourseLesson(
        id = "lesson-%02d".format(number),
        number = "%02d".format(number),
        title = title,
        description = description,
        defaultBpm = defaultBpm,
        minBpm = minBpm,
        maxBpm = maxBpm,
        bpmStep = bpmStep,
        exercise = Exercise(kind, events.sortedBy { it.beat }, totalBeats, patternTitle),
        chordNames = chordNames,
    )

    /** Lesson 1: two open E strings, one soft pluck per beat. */
    private val firstNoteEvents = buildList {
        val sequence = listOf("a", "p", "a", "p", "a", "p", "a", "p")
        sequence.forEachIndexed { index, finger ->
            add(pick(index.toFloat(), "Em", finger, if (finger == "p") 0.88f else 0.72f))
        }
    }

    /** Lesson 3: the original Am -> C p-i-m-a phrase. */
    private val bassAndThreeEvents = buildList {
        var beat = 0f
        listOf("Am", "C").forEach { chord ->
            listOf("p", "i", "m", "a").forEach { finger ->
                add(pick(beat, chord, finger, if (finger == "p") 0.9f else 0.78f))
                beat += 1f
            }
        }
    }

    private val openChordEvents = buildList {
        listOf("Em", "C", "G", "D").forEachIndexed { index, chord ->
            addAll(strumBar(index * 4f, chord, listOf(0f to StrumDirection.Down, 2f to StrumDirection.Down)))
        }
    }

    private val sixStrokeEvents = buildList {
        listOf("Am", "C", "G", "Am").forEachIndexed { index, chord ->
            addAll(strumBar(index * 4f, chord, sixStrokePattern))
        }
    }

    /** Lesson 00: general notation primer. It is read, not scored, and may be skipped as done. */
    private val introLesson = CourseLesson(
        id = IntroLessonId,
        number = "00",
        title = "Как читать аккорды и лады",
        shortTitle = "Как читать аккорды",
        description = "Нулевой урок без микрофона: буквы аккордов, лады и точки на схеме — простыми словами.",
        defaultBpm = 60,
        minBpm = 60,
        maxBpm = 60,
        bpmStep = 1,
        exercise = Exercise(PracticeKind.Theory, emptyList(), 0f, "Теория без игры"),
        chordNames = emptyList(),
    )

    val lessons: MutableList<CourseLesson> = listOf(
        introLesson,
        lesson(
            number = 1,
            title = "Посадка и первая нота",
            description = "Расслабьте плечи и мягко сыграйте открытые струны ми. Большой палец ведёт низкий звук, безымянный — высокий.",
            kind = PracticeKind.Picking,
            events = firstNoteEvents,
            totalBeats = 8f,
            patternTitle = "Открытые струны ми",
            chordNames = listOf("Em"),
            defaultBpm = 60,
            minBpm = 40,
            maxBpm = 90,
            bpmStep = 5,
        ),
        lesson(
            number = 2,
            title = "Чистые открытые аккорды",
            description = "Слушайте, как звучат Em, C, G и D. Меняйте форму целиком и давайте струнам звучать до конца такта.",
            kind = PracticeKind.Guided,
            events = openChordEvents,
            totalBeats = 16f,
            patternTitle = "Мягкие удары вниз",
            chordNames = listOf("Em", "C", "G", "D"),
            defaultBpm = 56,
            minBpm = 40,
            maxBpm = 84,
            bpmStep = 4,
        ),
        lesson(
            number = 3,
            title = "Перебор: бас и три пальца",
            description = "Сыграйте p–i–m–a на Am и повторите на C. Большой палец берёт бас, остальные пальцы идут по своим струнам.",
            kind = PracticeKind.Picking,
            events = bassAndThreeEvents,
            totalBeats = 8f,
            patternTitle = "Перебор p–i–m–a",
            chordNames = listOf("Am", "C"),
            defaultBpm = 70,
            minBpm = 40,
            maxBpm = 100,
            bpmStep = 5,
        ),
        lesson(
            number = 4,
            title = "Мягкий бой «шестёрка»",
            description = "Шесть ударов на такт: вниз, вниз, вверх, вверх, вниз, вверх. Держите кисть свободной и слушайте ровные доли.",
            kind = PracticeKind.Guided,
            events = sixStrokeEvents,
            totalBeats = 16f,
            patternTitle = "Бой «шестёрка»",
            chordNames = listOf("Am", "C", "G", "Am"),
            defaultBpm = 66,
            minBpm = 40,
            maxBpm = 96,
            bpmStep = 2,
        ),
        lesson(
            number = 5,
            title = "Песня «У костра»",
            description = "Соедините знакомый перебор с первой оригинальной пьесой. Слушайте эталон целиком, затем сыграйте её сами.",
            kind = PracticeKind.Picking,
            events = emptyList(),
            totalBeats = 64f,
            patternTitle = "Перебор p–i–m–a",
            chordNames = listOf("Am", "C", "G", "Am"),
            defaultBpm = 76,
            minBpm = 50,
            maxBpm = 104,
            bpmStep = 2,
        ),
    ).toMutableList()

    private fun pickingSong(
        id: String,
        title: String,
        description: String,
        difficulty: Int,
        artwork: ArtworkKind,
        progression: List<String>,
        picksPerChord: Int,
        pattern: List<String>,
        cycles: Int,
        defaultBpm: Int,
        isNew: Boolean,
    ): Song {
        val events = buildList {
            var startBeat = 0f
            repeat(cycles) {
                progression.forEach { chord ->
                    var local = 0f
                    repeat(picksPerChord) { noteIndex ->
                        val finger = pattern[noteIndex % pattern.size]
                        add(pick(startBeat + local, chord, finger, if (finger == "p") 0.9f else 0.76f))
                        local += 1f
                    }
                    startBeat += picksPerChord
                }
            }
        }
        return Song(
            id = id,
            title = title,
            description = description,
            difficulty = difficulty,
            artwork = artwork,
            techniqueLabel = "Перебор",
            chordNames = progression.distinct(),
            progression = progression,
            beatsPerChord = picksPerChord,
            defaultBpm = defaultBpm,
            minBpm = 50,
            maxBpm = 110,
            bpmStep = 2,
            exercise = Exercise(
                kind = PracticeKind.Picking,
                events = events,
                totalBeats = events.size.toFloat(),
                patternTitle = "Перебор p–i–m–a",
            ),
            isNew = isNew,
        )
    }

    private fun strumSong(
        id: String,
        title: String,
        description: String,
        difficulty: Int,
        artwork: ArtworkKind,
        progression: List<String>,
        cycles: Int,
        defaultBpm: Int,
        isNew: Boolean,
    ): Song {
        val events = buildList {
            var startBeat = 0f
            repeat(cycles) {
                progression.forEach { chord ->
                    addAll(strumBar(startBeat, chord, sixStrokePattern))
                    startBeat += 4f
                }
            }
        }
        return Song(
            id = id,
            title = title,
            description = description,
            difficulty = difficulty,
            artwork = artwork,
            techniqueLabel = "Бой",
            chordNames = progression.distinct(),
            progression = progression,
            beatsPerChord = 4,
            defaultBpm = defaultBpm,
            minBpm = 50,
            maxBpm = 110,
            bpmStep = 2,
            exercise = Exercise(
                kind = PracticeKind.Guided,
                events = events,
                totalBeats = events.size.toFloat() / sixStrokePattern.size * 4f,
                patternTitle = "Бой «шестёрка»",
            ),
            isNew = isNew,
        )
    }

    private val campfireSong = pickingSong(
        id = "song-campfire",
        title = "У костра",
        description = "Тёплый перебор Am–C–G–Am в две короткие вариации. Ровный пульс и мягкий бас.",
        difficulty = 1,
        artwork = ArtworkKind.Campfire,
        progression = listOf("Am", "C", "G", "Am"),
        picksPerChord = 8,
        pattern = listOf("p", "i", "m", "a", "p", "i", "m", "a"),
        cycles = 2,
        defaultBpm = 76,
        isNew = false,
    )

    private val firstSnowSong = strumSong(
        id = "song-first-snow",
        title = "Первый снег",
        description = "Светлый бой «шестёрка» на C–G–Am–Fmaj7. Четыре спокойных круга без баррэ.",
        difficulty = 2,
        artwork = ArtworkKind.FirstSnow,
        progression = listOf("C", "G", "Am", "Fmaj7"),
        cycles = 4,
        defaultBpm = 72,
        isNew = true,
    )

    private val roadHomeSong = pickingSong(
        id = "song-road-home",
        title = "Дорога домой",
        description = "Более широкий перебор на Em–C–G–D. Слушайте, как бас переходит на четвёртую струну в аккорде D.",
        difficulty = 3,
        artwork = ArtworkKind.RoadHome,
        progression = listOf("Em", "C", "G", "D"),
        picksPerChord = 8,
        pattern = listOf("p", "i", "m", "a", "m", "i", "p", "a"),
        cycles = 2,
        defaultBpm = 80,
        isNew = true,
    )

    val songs: List<Song> = listOf(campfireSong, firstSnowSong, roadHomeSong)

    /**
     * Five upcoming lesson templates for list/scroll testing. They intentionally have no
     * Exercise and never enter lessons, progress denominators, recommendations or navigation.
     */
    val upcomingLessons: List<UpcomingLesson> = listOf(
        UpcomingLesson("upcoming-06", "06", "Уверенный бой с паузами", "Бой", "Паузы, акценты и ровный пульс в знакомой шестёрке."),
        UpcomingLesson("upcoming-07", "07", "Бас и мелодия", "Перебор", "Отдельная линия большого пальца под верхние струны."),
        UpcomingLesson("upcoming-08", "08", "Переменный штрих", "Бой", "Чередование направлений без лишнего напряжения кисти."),
        UpcomingLesson("upcoming-09", "09", "Плавные смены аккордов", "Аккомпанемент", "Готовить следующую форму заранее и не терять долю."),
        UpcomingLesson("upcoming-10", "10", "Первая импровизация", "Перебор", "Короткая фраза из выученных аккордов и открытых струн."),
    )

    val filters: List<String> = listOf("Для вас", "Без баррэ", "Перебор", "Бой", "Новинки")

    init {
        // Lesson 5 is the same original study as the first song, presented inside the course.
        val index = lessons.indexOfFirst { it.number == "05" }
        val base = lessons[index]
        lessons[index] = base.copy(
            exercise = campfireSong.exercise.copy(patternTitle = base.exercise.patternTitle),
            defaultBpm = campfireSong.defaultBpm,
            minBpm = campfireSong.minBpm,
            maxBpm = campfireSong.maxBpm,
            bpmStep = campfireSong.bpmStep,
        )
    }

    fun lesson(id: String): CourseLesson? = lessons.firstOrNull { it.id == id }

    fun song(id: String): Song? = songs.firstOrNull { it.id == id }

    fun lessonAsItem(lesson: CourseLesson): PracticeItem = PracticeItem(
        id = lesson.id,
        title = lesson.title,
        shortTitle = lesson.shortTitle,
        kind = lesson.exercise.kind,
        exercise = lesson.exercise,
        defaultBpm = lesson.defaultBpm,
        minBpm = lesson.minBpm,
        maxBpm = lesson.maxBpm,
        bpmStep = lesson.bpmStep,
        isSong = false,
        description = lesson.description,
        chordNames = lesson.chordNames,
        beatsPerChord = when (lesson.id) {
            "lesson-01" -> 8
            "lesson-02" -> 4
            "lesson-03" -> 4
            "lesson-04" -> 4
            else -> 8
        },
        lessonNumber = lesson.number,
    )

    fun songAsItem(song: Song): PracticeItem = PracticeItem(
        id = song.id,
        title = song.title,
        shortTitle = song.title,
        kind = song.exercise.kind,
        exercise = song.exercise,
        defaultBpm = song.defaultBpm,
        minBpm = song.minBpm,
        maxBpm = song.maxBpm,
        bpmStep = song.bpmStep,
        isSong = true,
        description = song.description,
        chordNames = song.chordNames,
        progression = song.progression,
        beatsPerChord = song.beatsPerChord,
        lessonNumber = null,
    )

    fun practiceItem(id: String): PracticeItem? = lessons.firstOrNull { it.id == id }?.let(::lessonAsItem)
        ?: songs.firstOrNull { it.id == id }?.let(::songAsItem)

    /** Duration of the generated arrangement at its default tempo, rounded to seconds. */
    fun arrangementSeconds(item: PracticeItem): Int =
        (item.exercise.totalBeats * 60.0 / item.defaultBpm).roundToInt().coerceAtLeast(1)

    fun durationLabel(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }

    fun plannedLabel(item: PracticeItem, includeCountIn: Boolean = true): String {
        val beats = item.exercise.totalBeats + if (includeCountIn) CountInBeats.toFloat() else 0f
        val seconds = (beats * 60.0 / item.defaultBpm).roundToInt().coerceAtLeast(1)
        return when {
            seconds < 60 -> "$seconds сек"
            seconds % 60 == 0 -> "${seconds / 60} мин"
            else -> "${seconds / 60} мин ${seconds % 60} сек"
        }
    }

    fun songMeta(song: Song): String =
        "${song.techniqueLabel} · ${song.progression.joinToString("–")} · ${durationLabel(arrangementSeconds(songAsItem(song)))}"
}
