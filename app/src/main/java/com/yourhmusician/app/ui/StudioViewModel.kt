package com.yourhmusician.app.ui

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.yourhmusician.app.audio.AutoTunerReading
import com.yourhmusician.app.audio.AutoTunerTracker
import com.yourhmusician.app.audio.EventOutcome
import com.yourhmusician.app.audio.GuideMicInputEngine
import com.yourhmusician.app.audio.GuitarSynthesizer
import com.yourhmusician.app.audio.MicCapture
import com.yourhmusician.app.audio.PauseInterval
import com.yourhmusician.app.audio.PitchEstimate
import com.yourhmusician.app.audio.PluckEvaluator
import com.yourhmusician.app.audio.PluckGrade
import com.yourhmusician.app.audio.ScoreStats
import com.yourhmusician.app.audio.ScoredEvent
import com.yourhmusician.app.audio.ScoredStrum
import com.yourhmusician.app.audio.StrumEvaluator
import com.yourhmusician.app.audio.TrackingPlayer
import com.yourhmusician.app.audio.TunerEngine
import com.yourhmusician.app.content.CourseLesson
import com.yourhmusician.app.content.ExpectedPluck
import com.yourhmusician.app.content.ExpectedStrum
import com.yourhmusician.app.content.PracticeItem
import com.yourhmusician.app.content.PracticeKind
import com.yourhmusician.app.content.SkillLevel
import com.yourhmusician.app.content.SkillMetric
import com.yourhmusician.app.content.Song
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.content.expectedPlucks
import com.yourhmusician.app.content.expectedStrums
import com.yourhmusician.app.data.PracticeLatency
import com.yourhmusician.app.data.SessionRecord
import com.yourhmusician.app.data.SettingsData
import com.yourhmusician.app.data.StudioStore
import com.yourhmusician.app.notifications.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sqrt

enum class AppScreen(val isMain: Boolean) {
    Home(true), Lessons(true), Songs(true), Progress(true), Tuner(true),
    Lesson(false), Song(false), Result(false), Intro(false),
}

enum class PracticeMode { Listen, Practice }

enum class PracticePhase { Idle, Preparing, CountIn, Running, Paused }

data class PracticeUiState(
    val mode: PracticeMode = PracticeMode.Listen,
    val phase: PracticePhase = PracticePhase.Idle,
    val bpm: Int = 70,
    val metroOn: Boolean = true,
    val elapsedBeats: Float = 0f,
    val progress: Float = 0f,
    val micListening: Boolean = false,
    val completedPreview: Boolean = false,
    val message: String? = null,
    /** Live three-colour feedback per picking token; empty outside a mic-scored attempt. */
    val tokenGrades: List<PluckGrade?> = emptyList(),
    /** A seek happened during Practice: playback continues, but this attempt earns no credit. */
    val uncreditedBySeek: Boolean = false,
)

data class GuidePracticeUi(
    val mode: PracticeMode = PracticeMode.Listen,
    val phase: PracticePhase = PracticePhase.Idle,
    val bpm: Int = GuideMusic.defaultBpm,
    val metroOn: Boolean = true,
    val elapsedBeats: Float = 0f,
    val message: String? = null,
)

data class GuideMicUi(
    val listening: Boolean = false,
    /** Smoothed input energy converted to 0..1 for the live bars and rings. */
    val level: Float = 0f,
    val levelDb: Double = -120.0,
    /** Sticky success for this guide session: becomes true only after a real signal is heard. */
    val heard: Boolean = false,
    val error: String? = null,
)

data class TunerUiState(
    val active: Boolean = false,
    val calibrating: Boolean = false,
    val calibrationProgress: Float = 0f,
    val calibrationResultDb: Double? = null,
    val calibratedNow: Boolean = false,
    /** Index into StudioContent.tuning chosen automatically, or null while searching/outside. */
    val detectedStringIndex: Int? = null,
    /** Normalized fundamental estimate in Hz (harmonics are folded down to the string). */
    val frequencyHz: Double? = null,
    val targetCents: Int? = null,
    val confidence: Float = 0f,
    val levelDb: Double = -120.0,
    val signalPresent: Boolean = false,
    /** A stable pitched sound was heard, but it does not match an open string of standard tuning. */
    val outsideOpenStrings: Boolean = false,
    val error: String? = null,
)

data class WeekStats(
    val thisWeekMs: Long,
    val lastWeekMs: Long,
    val dailyMs: List<Long>,
    val streakDays: Int,
    val deltaPercent: Int?,
)

data class SessionSummary(
    val record: SessionRecord,
    val itemId: String,
    val isSong: Boolean,
    val lessonNumber: String?,
    val kind: PracticeKind,
    val outcomes: List<ScoredEvent>,
    val stats: ScoreStats,
    val topLabel: String,
    val eyebrow: String,
    val heading: String,
    val description: String,
    val advice: String,
    val streakDays: Int,
    val persisted: Boolean,
    /** Result of a practice run that was scrubbed; it is saved as time but never as credit. */
    val uncreditedBySeek: Boolean = false,
)

class StudioViewModel(app: Application) : AndroidViewModel(app) {
    private val store = StudioStore(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var settings by mutableStateOf(store.loadSettings())
        private set
    var records by mutableStateOf(store.loadSessions())
        private set

    var screen by mutableStateOf(AppScreen.Home)
        private set
    private var introReturnScreen = AppScreen.Lessons
    var settingsOpen by mutableStateOf(false)
        private set
    var openSkillId by mutableStateOf<String?>(null)
        private set
    var selectedChip by mutableIntStateOf(0)
        private set
    var songsHardFirst by mutableStateOf(false)
        private set
    var searchQuery by mutableStateOf("")
        private set
    var tunerCalibrationMode by mutableStateOf(false)
        private set
    var tunerUi by mutableStateOf(TunerUiState())
        private set
    var activeItem by mutableStateOf<PracticeItem?>(null)
        private set
    var practiceUi by mutableStateOf(PracticeUiState())
        private set
    var result by mutableStateOf<SessionSummary?>(null)
        private set

    /** True while the first-launch / replayable interactive guide owns the whole screen. */
    var guideOpen by mutableStateOf(!store.isGuideCompleted())
        private set
    /** Replay from settings: closing returns to the app instead of treating it as a first run. */
    var guideReplay by mutableStateOf(false)
        private set
    var guidePracticeUi by mutableStateOf(GuidePracticeUi())
        private set
    var guideMicUi by mutableStateOf(GuideMicUi())
        private set

    private var guideMicEngine: GuideMicInputEngine? = null
    private var guideMicToken = 0
    private var guideMicLoudFrames = 0

    private var guidePlayer: TrackingPlayer? = null
    private var guidePcm: ShortArray? = null
    private var guideClock: Job? = null
    private var guideRender: Job? = null
    private var guideGeneration = 0
    private var guideScrubbing = false
    private var guideScrubBase = 0f

    private var playbackJob: Job? = null
    private var player: TrackingPlayer? = null
    private var capture: MicCapture? = null
    private var finishing = false
    private var attemptStartedAtEpochMs = 0L
    private var playbackStartWallNanos = 0L
    private val pauseLog = ArrayList<PauseInterval>()
    private var activePausePositionMs = 0.0
    private var activePauseWallNanos = 0L
    /** Full PCM (including count-in and ring tail) kept so a paused seek can reopen at any frame. */
    private var renderedPcm: ShortArray? = null
    /** Real unpaused playback time accumulated across pauses and seeks during this attempt. */
    private var playedActiveMs = 0.0
    private var lastPlaybackClockNanos = 0L
    private var seekInvalidatedAttempt = false
    private var pendingSeekResumeBeat: Float? = null
    /** First beat of the currently assessed pass and count-in offset for capture mapping. */
    private var assessmentStartBeat = 0f
    private var assessmentCountIn = StudioContent.CountInBeats
    private var assessmentFirstEventIndex = 0
    private val evaluationGate = kotlinx.coroutines.sync.Mutex()

    // Incremental in-attempt assessment. Buffers are tiny (one short per expected pick).
    private var liveGeneration = 0
    private var liveExpected: List<ExpectedPluck> = emptyList()
    private var liveOutcomes: Array<ScoredEvent?> = emptyArray()
    private var liveInFlight = BooleanArray(0)
    private var liveStrums: List<ExpectedStrum> = emptyList()
    private var liveStrumDone = BooleanArray(0)

    private var tunerEngine: TunerEngine? = null
    private var tunerToken = 0
    private var tunerCalibrationStartNanos = 0L
    private var tunerPowerSum = 0.0
    private var tunerPowerCount = 0
    private val autoTunerTracker = AutoTunerTracker()

    // ---------- Navigation and settings ----------

    fun navigate(target: AppScreen) {
        if (screen == AppScreen.Lesson && target != AppScreen.Lesson) abandonActiveAttempt()
        if (screen == AppScreen.Song && target != AppScreen.Song) abandonActiveAttempt()
        if (screen == AppScreen.Tuner && target != AppScreen.Tuner) tunerCalibrationMode = false
        screen = target
        settingsOpen = false
        openSkillId = null
    }

    fun openSettings() {
        settingsOpen = true
    }

    fun closeSettings() {
        settingsOpen = false
    }

    /**
     * Deletes all credited and uncredited attempts, statistics, completion marks and skill
     * samples. Profile, weekly goal, sound, reminders, autorotate and mic calibration remain.
     */
    fun resetLearningProgress() {
        if (finishing) return
        abandonActiveAttempt()
        result = null
        store.clearSessions()
        records = emptyList()
        openSkillId = null
        selectedChip = 0
        searchQuery = ""
        ReminderScheduler.scheduleNext(getApplication())
    }

    fun openSkill(id: String?) {
        openSkillId = id
    }

    fun handleBack(): Boolean {
        if (settingsOpen) {
            settingsOpen = false
            return true
        }
        if (openSkillId != null) {
            openSkillId = null
            return true
        }
        return when (screen) {
            AppScreen.Home -> false
            AppScreen.Lessons, AppScreen.Songs, AppScreen.Progress, AppScreen.Tuner -> {
                if (screen == AppScreen.Tuner) tunerCalibrationMode = false
                screen = AppScreen.Home
                true
            }
            AppScreen.Lesson -> {
                abandonActiveAttempt()
                screen = AppScreen.Home
                true
            }
            AppScreen.Song -> {
                abandonActiveAttempt()
                screen = AppScreen.Songs
                true
            }
            AppScreen.Result -> {
                screen = AppScreen.Home
                true
            }
            AppScreen.Intro -> {
                screen = introReturnScreen
                true
            }
        }
    }

    private fun updateSettings(newSettings: SettingsData, reschedule: Boolean = false) {
        settings = newSettings
        store.saveSettings(newSettings)
        if (reschedule) ReminderScheduler.scheduleNext(getApplication())
    }

    fun updateGoal(minutes: Int) {
        val clamped = minutes.coerceIn(StudioContent.MinWeeklyGoalMinutes, StudioContent.MaxWeeklyGoalMinutes)
        if (clamped != settings.weeklyGoalMinutes) updateSettings(settings.copy(weeklyGoalMinutes = clamped))
    }

    fun updateName(raw: String) {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ").take(24)
        val name = cleaned.ifEmpty { StudioContent.DefaultName }
        if (name != settings.name) updateSettings(settings.copy(name = name))
    }

    fun setMetronomeSound(enabled: Boolean) {
        updateSettings(settings.copy(metroSound = enabled))
    }

    /** Moves the microphone-vs-backing alignment by one settings step; saved with the profile. */
    fun changeLatencyCompensation(deltaMs: Int) {
        val next = PracticeLatency.adjust(settings.latencyCompensationMs, deltaMs)
        if (next != settings.latencyCompensationMs) {
            updateSettings(settings.copy(latencyCompensationMs = next))
        }
    }

    fun setLatencyCompensation(valueMs: Int) {
        val next = PracticeLatency.clamp(valueMs)
        if (next != settings.latencyCompensationMs) {
            updateSettings(settings.copy(latencyCompensationMs = next))
        }
    }

    fun setAutoRotate(enabled: Boolean) {
        updateSettings(settings.copy(autoRotate = enabled))
    }

    fun setRemindersEnabled(enabled: Boolean) {
        updateSettings(settings.copy(remindersEnabled = enabled), reschedule = true)
    }

    fun setReminderMinutes(minutes: Int) {
        updateSettings(settings.copy(reminderMinutes = minutes.coerceIn(0, 23 * 60 + 59)), reschedule = true)
    }

    fun selectFilter(index: Int) {
        selectedChip = index.coerceIn(0, StudioContent.filters.lastIndex)
    }

    fun toggleSongsSort() {
        songsHardFirst = !songsHardFirst
    }

    fun updateSearchQuery(value: String) {
        searchQuery = value.take(48)
    }

    /** Real filtering and search over the bundled original studies. */
    fun visibleSongs(): List<Song> {
        val done = completedSongIds()
        val query = searchQuery.trim().lowercase()
        val filtered = StudioContent.songs.filter { song ->
            val passesFilter = when (selectedChip) {
                0 -> song.id !in done || done.containsAll(StudioContent.songs.map { it.id })
                1 -> !song.requiresBarre
                2 -> song.techniqueLabel == "Перебор"
                3 -> song.techniqueLabel == "Бой"
                4 -> song.isNew
                else -> true
            }
            val haystack = buildString {
                append(song.title).append(' ').append(song.techniqueLabel).append(' ').append(song.description).append(' ')
                append(song.chordNames.joinToString(" "))
            }.lowercase()
            passesFilter && (query.isEmpty() || haystack.contains(query))
        }
        return if (songsHardFirst) filtered.sortedByDescending { it.difficulty } else filtered.sortedBy { it.difficulty }
    }

    fun openTunerForCalibration() {
        tunerCalibrationMode = true
        settingsOpen = false
        screen = AppScreen.Tuner
    }

    fun leaveTunerCalibrationMode() {
        tunerCalibrationMode = false
    }

    // ---------- Dashboard and progress calculations ----------

    fun avatarLetter(): String = settings.name.trim().firstOrNull()?.uppercase() ?: "Г"

    fun greeting(): String {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val phrase = when {
            hour < 5 -> "Доброй ночи"
            hour < 12 -> "Доброе утро"
            hour < 18 -> "Добрый день"
            else -> "Добрый вечер"
        }
        return "$phrase, ${settings.name}"
    }

    fun completedLessonIds(): Set<String> =
        records.asSequence().filter { it.completed && it.itemType == "lesson" }.map { it.itemId }.toSet()

    fun completedSongIds(): Set<String> =
        records.asSequence().filter { it.completed && it.itemType == "song" }.map { it.itemId }.toSet()

    fun currentLesson(): CourseLesson {
        val done = completedLessonIds()
        return StudioContent.lessons.firstOrNull { it.id !in done } ?: StudioContent.lessons.last()
    }

    fun isCourseComplete(): Boolean = completedLessonIds().containsAll(StudioContent.lessons.map { it.id })

    fun nextLesson(): CourseLesson? {
        if (isCourseComplete()) return null
        val done = completedLessonIds()
        val current = currentLesson()
        val index = StudioContent.lessons.indexOfFirst { it.id == current.id }
        return StudioContent.lessons.drop(index + 1).firstOrNull { it.id !in done }
    }

    fun recommendedSong(): Song {
        val done = completedSongIds()
        return StudioContent.songs.filter { it.id !in done }.minByOrNull { it.difficulty } ?: StudioContent.songs.first()
    }

    fun weeklyStats(nowMs: Long = System.currentTimeMillis()): WeekStats {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val lastWeekStart = weekStart.minusDays(7)
        val daily = LongArray(7)
        var thisWeek = 0L
        var lastWeek = 0L
        for (record in records) {
            val date = Instant.ofEpochMilli(record.startedAt).atZone(zone).toLocalDate()
            val duration = record.durationMs.coerceAtLeast(0)
            if (!date.isBefore(weekStart) && date.isBefore(weekStart.plusDays(7))) {
                val index = date.dayOfWeek.value - 1
                if (index in 0..6) daily[index] += duration
                thisWeek += duration
            } else if (!date.isBefore(lastWeekStart) && date.isBefore(lastWeekStart.plusDays(7))) {
                lastWeek += duration
            }
        }
        val delta = if (lastWeek > 0) ((thisWeek - lastWeek) * 100.0 / lastWeek).roundToInt() else null
        val activeDays = records.asSequence()
            .filter { it.durationMs >= 1_000L }
            .map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
            .toSet()
        var cursor = if (today in activeDays) today else if (today.minusDays(1) in activeDays) today.minusDays(1) else null
        var streak = 0
        while (cursor != null && cursor in activeDays) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return WeekStats(thisWeek, lastWeek, daily.toList(), streak, delta)
    }

    fun skills(nowMs: Long = System.currentTimeMillis()): List<SkillMetric> {
        val cutoff = nowMs - 30L * 24 * 60 * 60 * 1000
        val eligible = records.filter {
            it.completed && it.isScored && it.startedAt >= cutoff &&
                StudioContent.practiceItem(it.itemId)?.kind == PracticeKind.Picking
        }
        val totalExpected = eligible.sumOf { it.totalExpected }
        val correct = eligible.sumOf { it.correct }
        val wrong = eligible.sumOf { it.wrongPitch }
        val recognized = correct + wrong
        val coverage = if (totalExpected > 0) recognized.toDouble() / totalExpected else 0.0
        val timingCount = eligible.sumOf { it.timingCount }
        val timingTimed = eligible.sumOf { it.timedCorrect }
        val sum = eligible.sumOf { it.timingSumMs }
        val sumSq = eligible.sumOf { it.timingSumSqMs }
        val mean = if (timingCount > 0) sum / timingCount else 0.0
        val variance = if (timingCount > 1) max(0.0, sumSq / timingCount - mean * mean) else 0.0
        val sd = sqrt(variance)

        val enoughOverall = totalExpected >= 8 && coverage >= 0.5
        val accuracy = if (enoughOverall) (correct * 100.0 / totalExpected).roundToInt() else null
        val rhythm = if (enoughOverall && timingCount > 0) (timingTimed * 100.0 / timingCount).roundToInt() else null
        val evenness = if (enoughOverall && timingCount >= 2) ((1.0 - sd / 100.0).coerceIn(0.0, 1.0) * 100.0).roundToInt() else null

        val practiceHint = "Сыграйте занятие «Перебор: бас и три пальца» целиком с включённым микрофоном."
        val noDataSummary = if (eligible.isEmpty()) {
            "Пока нет завершённых занятий с оценкой перебора за последние 30 дней. Показатель появится после первой полной попытки, когда микрофон уверенно услышит достаточно щипков."
        } else {
            "Данных пока недостаточно: уверенно распознано $recognized из $totalExpected ожидаемых щипков. Для процента нужно не меньше восьми щипков и покрытие не ниже 50%. Проверьте расстояние до гитары и калибровку микрофона."
        }
        val noDataIssues = listOf(
            "Упражнение не доведено до конца или содержит слишком мало щипков для устойчивой оценки.",
            "Микрофон стоит далеко от гитары, в комнате шумно или звук слишком тихий.",
            "Микрофон ещё не откалиброван под ваш телефон и помещение.",
        )
        val noDataAdvice = listOf(
            practiceHint,
            "Откройте настройки → «Калибровка микрофона» и измерьте фон в тишине.",
            "Держите телефон на расстоянии 30–60 см от гитары и играйте без подключённого усилителя.",
        )

        fun levelOf(value: Int?): SkillLevel = when {
            value == null -> SkillLevel.NoData
            value >= 80 -> SkillLevel.Strong
            value >= 60 -> SkillLevel.Steady
            else -> SkillLevel.NeedsWork
        }

        val accuracySkill = SkillMetric(
            id = "accuracy",
            name = "Точность нот",
            value = accuracy,
            level = levelOf(accuracy),
            tip = when {
                accuracy == null -> "Нужна полная попытка перебора, которую микрофон уверенно услышал."
                accuracy >= 80 -> "Большинство ожидаемых щипков прозвучали нужной нотой."
                accuracy >= 60 -> "Основа уже есть. Сверяйте струну и лад перед каждым щипком."
                else -> "Сначала нужная нота, затем скорость. Начните медленнее."
            },
            summary = if (accuracy != null) {
                "Верных щипков: $correct из $totalExpected ожидаемых за 30 дней. Это $accuracy%. Уверенно распознано $recognized из $totalExpected (${(coverage * 100).roundToInt()}%)."
            } else noDataSummary,
            possibleIssues = if (accuracy == null) noDataIssues else listOf(
                "Палец задевает соседнюю струну или недожимает лад, поэтому звучит другая нота.",
                "Положение аккорда меняется уже после начала перебора.",
                "Часть щипков тише остальных и не распознаётся уверенно.",
            ),
            advice = if (accuracy == null) noDataAdvice else buildList {
                add(if (accuracy < 75) "Уменьшите темп на один шаг и играйте только те струны, которые указаны в схеме." else "Сохраняйте текущий темп и следите за чистотой каждой ноты.")
                add("Перед сменой аккорда ставьте пальцы целиком, затем начинайте перебор.")
                add("Если много нераспознанных щипков, проверьте калибровку и играйте ближе к микрофону.")
            },
            sampleCount = totalExpected,
            sampleLabel = "Ожидаемых щипков за 30 дней: $totalExpected",
        )

        val rhythmSkill = SkillMetric(
            id = "rhythm",
            name = "Ритм",
            value = rhythm,
            level = levelOf(rhythm),
            tip = when {
                rhythm == null -> "Нужны верно распознанные ноты, чтобы измерить попадание в долю."
                rhythm >= 80 -> "Большинство нот приходит вместе с долей метронома."
                rhythm >= 60 -> "Пульс в целом держится, но часть щипков опаздывает или спешит."
                else -> "Потренируйте ровный счёт вслух под медленный метроном."
            },
            summary = if (rhythm != null) {
                "Из $timingCount верно сыгранных нот $timingTimed попали в допустимое окно доли. Это $rhythm%. Допуск зависит от темпа и составляет примерно ${PluckEvaluator.rhythmToleranceMs(70).roundToInt()} мс на 70 BPM."
            } else noDataSummary,
            possibleIssues = if (rhythm == null) noDataIssues else listOf(
                "Щипок запаздывает, пока пальцы ищут новую струну или аккорд.",
                "Темп выбран выше, чем позволяет текущая координация рук.",
                "Внимание переключается на схему, и пульс метронома теряется.",
            ),
            advice = if (rhythm == null) noDataAdvice else buildList {
                add(if (rhythm < 75) "Снизьте темп на 5–8 BPM и считайте вслух «раз-и-два-и»." else "Пробуйте удерживать тот же пульс при смене аккорда.")
                add("Сначала прохлопайте или проговорите ритм перебора без гитары.")
                add("Возвращайтесь к исходному темпу, когда два полных круга подряд звучат ровно.")
            },
            sampleCount = timingCount,
            sampleLabel = "Распознанных нот для оценки ритма: $timingCount",
        )

        val evennessSkill = SkillMetric(
            id = "evenness",
            name = "Ровность",
            value = evenness,
            level = levelOf(evenness),
            tip = when {
                evenness == null -> "Нужно хотя бы две верно распознанные ноты в завершённых попытках."
                evenness >= 80 -> "Отклонения от долей небольшие и стабильные."
                evenness >= 60 -> "Ритм уже держится, но отдельные щипки выбиваются из общего потока."
                else -> "Интервалы между щипками заметно плавают. Работайте медленно."
            },
            summary = if (evenness != null) {
                "Среднее отклонение от долей: ${formatSignedMs(mean)}. Разброс отклонений: ${formatMs(sd)}. Ровность $evenness% тем выше, чем меньше разброс. Выборка: $timingCount верно сыгранных нот."
            } else noDataSummary,
            possibleIssues = if (evenness == null) noDataIssues else listOf(
                "После смены аккорда перебор ускоряется или на мгновение останавливается.",
                "Большой палец и остальные пальцы звучат с разной силой и задержкой.",
                "К концу упражнения кисть напрягается, и движения становятся короче.",
            ),
            advice = if (evenness == null) noDataAdvice else buildList {
                add(if (evenness < 75) "Играйте p–i–m–a медленно и одинаково тихо, слушая каждый щипок." else "Держите найденную ровность при переходе между аккордами.")
                add("Записывайте не только попадание в долю, но и одинаковую силу звука.")
                add("Увеличивайте темп на один шаг только после ровной полной попытки.")
            },
            sampleCount = timingCount,
            sampleLabel = "Нот в выборке ровности: $timingCount",
        )
        return listOf(accuracySkill, rhythmSkill, evennessSkill)
    }

    // ---------- Practice screen ----------

    fun openLesson(id: String) {
        val lesson = StudioContent.lesson(id) ?: return
        if (lesson.exercise.kind == PracticeKind.Theory) {
            introReturnScreen = if (screen == AppScreen.Home) AppScreen.Home else AppScreen.Lessons
            abandonActiveAttempt()
            activeItem = null
            practiceUi = PracticeUiState()
            screen = AppScreen.Intro
            settingsOpen = false
            openSkillId = null
            return
        }
        openPractice(StudioContent.lessonAsItem(lesson), AppScreen.Lesson)
    }

    /**
     * Finishes or skips lesson 00. It has no microphone scoring: completion is one unscored,
     * zero-minute journal row, so course progress advances but practice minutes/skills do not.
     * Re-reading an already completed primer never duplicates the record.
     */
    fun completeIntroLesson() {
        if (StudioContent.IntroLessonId !in completedLessonIds()) {
            val lesson = StudioContent.lesson(StudioContent.IntroLessonId)
            val record = SessionRecord(
                itemId = StudioContent.IntroLessonId,
                itemType = "lesson",
                itemTitle = lesson?.shortTitle ?: "Нулевой урок",
                startedAt = System.currentTimeMillis(),
                durationMs = 0L,
                bpm = 0,
                completed = true,
            )
            records = listOf(store.insertSession(record)) + records
        }
        activeItem = null
        practiceUi = PracticeUiState()
        screen = AppScreen.Lessons
        settingsOpen = false
        openSkillId = null
    }

    fun openSong(id: String) {
        val song = StudioContent.song(id) ?: return
        openPractice(StudioContent.songAsItem(song), AppScreen.Song)
    }

    private fun openPractice(item: PracticeItem, target: AppScreen) {
        abandonActiveAttempt()
        activeItem = item
        practiceUi = PracticeUiState(mode = PracticeMode.Listen, bpm = item.defaultBpm, metroOn = true)
        screen = target
        settingsOpen = false
        openSkillId = null
    }

    fun repeatLastResult() {
        val summary = result ?: return
        if (summary.isSong) openSong(summary.itemId) else openLesson(summary.itemId)
    }

    fun closeResultToHome() {
        result = null
        screen = AppScreen.Home
    }

    fun setPracticeMode(mode: PracticeMode) {
        val item = activeItem ?: return
        if (finishing) return
        if (player != null || practiceUi.phase != PracticePhase.Idle) abandonActiveAttempt()
        practiceUi = practiceUi.copy(
            mode = mode,
            phase = PracticePhase.Idle,
            elapsedBeats = 0f,
            progress = 0f,
            micListening = false,
            completedPreview = false,
            message = null,
            tokenGrades = emptyList(),
            uncreditedBySeek = false,
        )
        seekInvalidatedAttempt = false
        activeItem = item
    }

    fun toggleMetronome() {
        if (finishing) return
        if (player != null || playbackJob != null || practiceUi.phase != PracticePhase.Idle) abandonActiveAttempt()
        seekInvalidatedAttempt = false
        practiceUi = practiceUi.copy(metroOn = !practiceUi.metroOn, phase = PracticePhase.Idle, elapsedBeats = 0f, progress = 0f, completedPreview = false, micListening = false, tokenGrades = emptyList(), uncreditedBySeek = false)
    }

    fun changeTempo(delta: Int) {
        val item = activeItem ?: return
        if (finishing) return
        if (player != null || playbackJob != null || practiceUi.phase != PracticePhase.Idle) abandonActiveAttempt()
        seekInvalidatedAttempt = false
        val bpm = (practiceUi.bpm + delta).coerceIn(item.minBpm, item.maxBpm)
        practiceUi = practiceUi.copy(bpm = bpm, phase = PracticePhase.Idle, elapsedBeats = 0f, progress = 0f, completedPreview = false, micListening = false, message = null, tokenGrades = emptyList(), uncreditedBySeek = false)
    }

    fun restartPractice() {
        val item = activeItem ?: return
        if (finishing) return
        if (player != null || playbackJob != null || practiceUi.phase != PracticePhase.Idle) abandonActiveAttempt()
        practiceUi = practiceUi.copy(
            phase = PracticePhase.Idle,
            bpm = item.defaultBpm,
            metroOn = true,
            elapsedBeats = 0f,
            progress = 0f,
            micListening = false,
            completedPreview = false,
            message = null,
            tokenGrades = emptyList(),
            uncreditedBySeek = false,
        )
        seekInvalidatedAttempt = false
    }

    fun needsMicPermissionToStart(): Boolean =
        player == null &&
            practiceUi.mode == PracticeMode.Practice

    fun onMicrophoneDenied() {
        if (finishing) return
        practiceUi = practiceUi.copy(
            phase = PracticePhase.Idle,
            message = "Без доступа к микрофону перебор нельзя оценить. Разрешите микрофон в системных настройках или выберите «Слушать».",
            micListening = false,
            tokenGrades = emptyList(),
        )
    }

    fun togglePlayback() {
        val item = activeItem ?: return
        if (finishing) return
        val p = player
        if (p == null) {
            if (pendingSeekResumeBeat != null) {
                pendingSeekResumeBeat = null
                startAttempt(item, forcedUncredited = true)
            } else {
                startAttempt(item)
            }
            return
        }
        if (p.isPaused) {
            val now = System.nanoTime()
            val pausedMs = (now - activePauseWallNanos) / 1_000_000.0
            pauseLog.add(PauseInterval(activePausePositionMs, pausedMs.coerceAtLeast(0.0)))
            lastPlaybackClockNanos = now
            p.resume()
            val beats = beatsAt(p.positionFrames(), practiceUi.bpm)
            practiceUi = practiceUi.copy(phase = if (beats < 0) PracticePhase.CountIn else PracticePhase.Running)
        } else {
            activePausePositionMs = p.positionFrames() * 1000.0 / GuitarSynthesizer.SampleRate
            activePauseWallNanos = System.nanoTime()
            p.pause()
            practiceUi = practiceUi.copy(phase = PracticePhase.Paused)
        }
    }

    /**
     * UI-only scrub preview. The AudioTrack is still frozen at its old position, so dragging
     * can redraw the ribbon, chord and counter cheaply; [commitSeek] moves real playback.
     */
    fun previewSeek(beat: Float) {
        val item = activeItem ?: return
        val idle = practiceUi.phase == PracticePhase.Idle && player == null
        val pausedWithPlayer = practiceUi.phase == PracticePhase.Paused && player?.isPaused == true
        // Practice scrub releases its old player and keeps the chosen position as a pending
        // start. That is still a valid paused state and must accept further drags before Play.
        val pausedPendingStart = practiceUi.phase == PracticePhase.Paused && player == null && pendingSeekResumeBeat != null
        if (!idle && !pausedWithPlayer && !pausedPendingStart) return
        val total = item.exercise.totalBeats.coerceAtLeast(0.001f)
        val target = beat.coerceIn(0f, total)
        practiceUi = practiceUi.copy(
            elapsedBeats = target,
            progress = (target / total).coerceIn(0f, 1f),
            completedPreview = false,
        )
    }

    /**
     * Commits a paused scrub. A fresh TrackingPlayer is prepared already paused at the target
     * frame, so nothing is audible until Play. During Practice this permanently marks the
     * attempt as uncredited and stops microphone grading; the actual sound still resumes at
     * the chosen moment and real playing time continues to accumulate.
     */
    fun commitSeek() {
        val item = activeItem ?: return
        val total = item.exercise.totalBeats.coerceAtLeast(0.001f)
        val old = player
        if (old == null) {
            val targetBeat = practiceUi.elapsedBeats.coerceIn(0f, total)
            if (practiceUi.phase == PracticePhase.Paused && pendingSeekResumeBeat != null) {
                // Repeated scrub while waiting for Play after an earlier seek: simply move the
                // pending start again. The attempt was already marked uncredited by the first seek.
                pendingSeekResumeBeat = targetBeat
                practiceUi = practiceUi.copy(
                    elapsedBeats = targetBeat,
                    progress = (targetBeat / total).coerceIn(0f, 1f),
                    completedPreview = false,
                    uncreditedBySeek = true,
                )
                return
            }
            // Before the first Play there is no AudioTrack to move: keep the chosen starting
            // beat as a pending transport position. Practice attempts that start mid-exercise
            // are saved as uncredited from the outset (still no microphone needed).
            if (practiceUi.phase != PracticePhase.Idle) return
            val startsMidway = targetBeat > StartSelectionEpsilonBeats
            if (practiceUi.mode == PracticeMode.Practice) {
                seekInvalidatedAttempt = startsMidway
                practiceUi = practiceUi.copy(
                    uncreditedBySeek = startsMidway,
                    progress = (targetBeat / total).coerceIn(0f, 1f),
                    elapsedBeats = if (startsMidway) targetBeat else 0f,
                )
            }
            return
        }
        if (practiceUi.phase != PracticePhase.Paused || !old.isPaused) return
        val pcm = renderedPcm ?: return
        val sr = GuitarSynthesizer.SampleRate
        val bpm = practiceUi.bpm
        val targetBeat = practiceUi.elapsedBeats.coerceIn(0f, total)
        val targetFrame = frameForBeat(targetBeat, bpm, sr).coerceIn(0, pcm.size)
        val currentFrame = old.positionFrames()
        if (abs(targetFrame - currentFrame) <= sr / 250) {
            // A tap or a drag that returned to its origin is not a seek.
            val actual = beatsAt(currentFrame, bpm).coerceIn(0f, total)
            practiceUi = practiceUi.copy(elapsedBeats = actual, progress = (actual / total).coerceIn(0f, 1f))
            return
        }
        if (practiceUi.mode == PracticeMode.Practice) {
            // Scrubbing keeps the attempt useful but uncredited. Stop the old capture and the
            // old partial grades; Play below starts one fresh assessed pass from targetBeat.
            clearLiveAssessment()
            val captureToStop = capture
            capture = null
            try {
                captureToStop?.cancel()
            } catch (_: Throwable) {
            }
            player = null
            renderedPcm = null
            try {
                old.release()
            } catch (_: Throwable) {
            }
            pendingSeekResumeBeat = targetBeat
            lastPlaybackClockNanos = 0L
            practiceUi = practiceUi.copy(
                phase = PracticePhase.Paused,
                elapsedBeats = targetBeat,
                progress = (targetBeat / total).coerceIn(0f, 1f),
                micListening = false,
                completedPreview = false,
                message = null,
                tokenGrades = emptyList(),
                uncreditedBySeek = true,
            )
            return
        }
        val replacement = TrackingPlayer(getApplication(), pcm, sr, targetFrame)
        if (!replacement.start(pausedAtStart = true)) {
            val error = replacement.lastError
            replacement.release()
            val actual = beatsAt(currentFrame, bpm).coerceIn(0f, total)
            lastPlaybackClockNanos = 0L
            practiceUi = practiceUi.copy(
                elapsedBeats = actual,
                progress = (actual / total).coerceIn(0f, 1f),
                message = error ?: "Не удалось перемотать запись",
            )
            return
        }
        val practice = practiceUi.mode == PracticeMode.Practice
        if (practice) {
            seekInvalidatedAttempt = true
            clearLiveAssessment()
            val captureToStop = capture
            capture = null
            try {
                captureToStop?.cancel()
            } catch (_: Throwable) {
            }
        }
        player = replacement
        try {
            old.release()
        } catch (_: Throwable) {
        }
        lastPlaybackClockNanos = 0L
        val progress = (targetBeat / total).coerceIn(0f, 1f)
        practiceUi = practiceUi.copy(
            phase = PracticePhase.Paused,
            elapsedBeats = targetBeat,
            progress = progress,
            micListening = false,
            completedPreview = false,
            message = null,
            tokenGrades = emptyList(),
            uncreditedBySeek = practiceUi.uncreditedBySeek || practice,
        )
    }

    private fun frameForBeat(beat: Float, bpm: Int, sampleRate: Int): Int {
        val countIn = if (practiceUi.mode == PracticeMode.Practice) StudioContent.CountInBeats else 0
        val activeMs = (countIn + beat.coerceAtLeast(0f)) * 60_000.0 / bpm.coerceAtLeast(20)
        return (activeMs * sampleRate / 1000.0).roundToInt()
    }

    private fun startAttempt(item: PracticeItem, forcedUncredited: Boolean = false) {
        val mode = practiceUi.mode
        val bpm = practiceUi.bpm
        val sr = GuitarSynthesizer.SampleRate
        val totalBeats = item.exercise.totalBeats.coerceAtLeast(0.001f)
        val chosenBeat = practiceUi.elapsedBeats.coerceIn(0f, totalBeats)
        val startsFromSelection = chosenBeat > StartSelectionEpsilonBeats
        // Starting after a seek is allowed and still assessed, but never earns credit.
        seekInvalidatedAttempt = mode == PracticeMode.Practice && (startsFromSelection || forcedUncredited)
        val countIn = if (mode == PracticeMode.Practice) StudioContent.CountInBeats else 0
        val includeGuitar = mode == PracticeMode.Listen
        val includeMetronome = practiceUi.metroOn && settings.metroSound
        val scoredMic = mode == PracticeMode.Practice
        assessmentStartBeat = if (mode == PracticeMode.Practice && startsFromSelection) chosenBeat else 0f
        assessmentCountIn = if (assessmentStartBeat > 0f) 0 else StudioContent.CountInBeats
        val initialFrame = if (startsFromSelection) frameForBeat(chosenBeat, bpm, sr) else 0
        val gateDb = settings.signalGateDb
        finishing = false
        pauseLog.clear()
        renderedPcm = null
        playedActiveMs = 0.0
        lastPlaybackClockNanos = 0L
        liveGeneration++
        val generation = liveGeneration
        val picking = item.kind == PracticeKind.Picking
        val allPlucks = if (scoredMic && picking) item.exercise.expectedPlucks() else emptyList()
        val allStrums = if (scoredMic && !picking) item.exercise.expectedStrums() else emptyList()
        val origin = assessmentStartBeat
        assessmentFirstEventIndex = if (origin > 0f) {
            if (picking) allPlucks.indexOfFirst { it.beat >= origin - 0.001f }.coerceAtLeast(0)
            else allStrums.indexOfFirst { it.beat >= origin - 0.001f }.coerceAtLeast(0)
        } else 0
        liveExpected = allPlucks.drop(assessmentFirstEventIndex).map { it.copy(beat = (it.beat - origin).coerceAtLeast(0f)) }
        liveStrums = allStrums.drop(assessmentFirstEventIndex).map { it.copy(beat = (it.beat - origin).coerceAtLeast(0f)) }
        val liveCount = if (picking) liveExpected.size else liveStrums.size
        val totalTokenCount = if (picking) allPlucks.size else allStrums.size
        liveOutcomes = arrayOfNulls(liveExpected.size)
        liveStrumDone = BooleanArray(liveStrums.size)
        liveInFlight = BooleanArray(liveCount)
        attemptStartedAtEpochMs = System.currentTimeMillis()
        practiceUi = practiceUi.copy(
            phase = PracticePhase.Preparing,
            elapsedBeats = when {
                startsFromSelection -> chosenBeat
                countIn > 0 -> -countIn.toFloat()
                else -> 0f
            },
            progress = (chosenBeat / totalBeats).coerceIn(0f, 1f),
            micListening = scoredMic,
            completedPreview = false,
            message = null,
            tokenGrades = if (scoredMic) List(totalTokenCount) { null } else emptyList(),
            uncreditedBySeek = seekInvalidatedAttempt,
        )
        playbackJob = scope.launch {
            try {
                if (scoredMic) {
                    val mic = MicCapture(sr)
                    capture = mic
                    if (!mic.start()) {
                        failStart(mic.lastError ?: "Не удалось включить микрофон")
                        return@launch
                    }
                    delay(90)
                }
                val pcm = withContext(Dispatchers.Default) {
                    if (includeGuitar) {
                        GuitarSynthesizer.renderGuide(item.exercise, bpm, includeMetronome, countIn, sr)
                    } else {
                        GuitarSynthesizer.renderMetronomeOnly(item.exercise, bpm, countIn, sr)
                    }
                }
                if (finishing) return@launch
                renderedPcm = pcm
                val audio = TrackingPlayer(getApplication(), pcm, sr, initialFrame)
                if (!audio.start()) {
                    failStart(audio.lastError ?: "Не удалось запустить воспроизведение")
                    return@launch
                }
                player = audio
                playbackStartWallNanos = System.nanoTime()
                lastPlaybackClockNanos = playbackStartWallNanos
                val initialBeats = beatsAt(audio.positionFrames(), bpm)
                practiceUi = practiceUi.copy(
                    phase = if (initialBeats < 0f) PracticePhase.CountIn else PracticePhase.Running,
                    elapsedBeats = initialBeats,
                )
                while (isActive && !finishing) {
                    // ~60 Hz UI clock; positions still come from the audio output, never a timer.
                    delay(16)
                    val p = player ?: return@launch
                    val clockNow = System.nanoTime()
                    if (!p.isPaused && lastPlaybackClockNanos != 0L) {
                        val deltaMs = (clockNow - lastPlaybackClockNanos) / 1_000_000.0
                        // A normal 16 ms tick is small; reject a huge gap after a long stall so
                        // suspended wall time never masquerades as real guitar practice.
                        if (deltaMs in 0.0..250.0) playedActiveMs += deltaMs
                    }
                    lastPlaybackClockNanos = clockNow
                    val position = p.positionFrames()
                    val beats = beatsAt(position, bpm)
                    val clamped = beats.coerceIn(-countIn.toFloat(), item.exercise.totalBeats)
                    val progress = (clamped.coerceAtLeast(0f) / item.exercise.totalBeats.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    practiceUi = practiceUi.copy(
                        phase = when {
                            p.isPaused -> PracticePhase.Paused
                            beats < 0f -> PracticePhase.CountIn
                            else -> PracticePhase.Running
                        },
                        elapsedBeats = clamped,
                        progress = progress,
                    )
                    if (scoredMic) {
                        capture?.let { mic -> scheduleLiveEvaluations(generation, mic, bpm, gateDb) }
                    }
                    if (position >= p.totalFrames && !p.isPaused) {
                        finalizeAttempt(natural = true)
                        return@launch
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (!finishing) failStart("Не удалось начать занятие. Попробуйте ещё раз.")
            }
        }
    }

    /**
     * Schedules each expected pluck as soon as its complete analysis window exists in the live
     * capture buffer. Runs the same classifier as the final pass off the main thread and posts
     * only a tiny grade list back to Compose.
     */
    private fun scheduleLiveEvaluations(generation: Int, mic: MicCapture, bpm: Int, gateDb: Double) {
        val isStrumPass = liveStrums.isNotEmpty()
        if (generation != liveGeneration || (liveExpected.isEmpty() && !isStrumPass)) return
        val available = mic.availableFrames()
        if (available <= 0) return
        val sr = GuitarSynthesizer.SampleRate
        val beatMs = 60000.0 / bpm.coerceAtLeast(20)
        val offsetMs = (playbackStartWallNanos - mic.startTimeNanos) / 1_000_000.0
        val pauses = pauseLog.toList()
        val beforeMs = 240.0
        val afterMs = 330.0
        val count = if (isStrumPass) liveStrums.size else liveExpected.size
        for (index in 0 until count) {
            val alreadyDone = if (isStrumPass) liveStrumDone[index] else liveOutcomes[index] != null
            if (alreadyDone || index >= liveInFlight.size || liveInFlight[index]) continue
            val beat = if (isStrumPass) liveStrums[index].beat else liveExpected[index].beat
            val activeAudioMs = (assessmentCountIn + beat) * beatMs
            val pausedBefore = pauses.filter { it.activeTimeMs + 0.5 < activeAudioMs }.sumOf { it.durationMs }
            // Positive compensation moves the expected capture time later (for a microphone that
            // reports a pluck after the backing beat reached the ears); negative moves it earlier.
            val expectedRawMs = offsetMs + activeAudioMs + pausedBefore + settings.latencyCompensationMs
            val startFrame = floor((expectedRawMs - beforeMs) * sr / 1000.0).toInt().coerceAtLeast(0)
            val endFrame = ceil((expectedRawMs + afterMs) * sr / 1000.0).toInt()
            if (endFrame <= startFrame) continue
            if (endFrame > available) break
            val window = mic.snapshotRange(startFrame, endFrame) ?: continue
            liveInFlight[index] = true
            val expectedOffsetMs = expectedRawMs - startFrame * 1000.0 / sr
            scope.launch {
                val grade = runCatching {
                    withContext(Dispatchers.Default) {
                        evaluationGate.withLock {
                            if (isStrumPass) {
                                val outcome = StrumEvaluator.evaluateWindow(window, sr, liveStrums[index], expectedOffsetMs, gateDb)
                                StrumEvaluator.gradeFor(outcome, bpm)
                            } else {
                                val outcome = PluckEvaluator.evaluateWindow(window, sr, liveExpected[index], expectedOffsetMs, gateDb)
                                PluckEvaluator.gradeFor(outcome, bpm)
                            }
                        }
                    }
                }.getOrNull()
                if (generation != liveGeneration) return@launch
                liveInFlight[index] = false
                if (isStrumPass) liveStrumDone[index] = true else liveOutcomes[index] = ScoredEvent(
                    expected = liveExpected[index],
                    outcome = EventOutcome.Unclear,
                    evaluated = grade != null,
                )
                if (grade == null) return@launch
                val updated = practiceUi.tokenGrades.toMutableList()
                val uiIndex = assessmentFirstEventIndex + index
                if (uiIndex in updated.indices) {
                    updated[uiIndex] = grade
                    practiceUi = practiceUi.copy(tokenGrades = updated.toList())
                }
            }
        }
    }

    private fun beatsAt(positionFrames: Int, bpm: Int): Float =
        (positionFrames.toDouble() / GuitarSynthesizer.SampleRate * bpm / 60.0 - (if (practiceUi.mode == PracticeMode.Practice) StudioContent.CountInBeats else 0)).toFloat()

    private fun clearLiveAssessment() {
        liveGeneration++
        liveExpected = emptyList()
        liveOutcomes = emptyArray()
        liveStrums = emptyList()
        liveStrumDone = BooleanArray(0)
        liveInFlight = BooleanArray(0)
    }

    private fun failStart(message: String) {
        clearLiveAssessment()
        seekInvalidatedAttempt = false
        pendingSeekResumeBeat = null
        assessmentStartBeat = 0f
        assessmentCountIn = StudioContent.CountInBeats
        assessmentFirstEventIndex = 0
        renderedPcm = null
        playedActiveMs = 0.0
        lastPlaybackClockNanos = 0L
        val c = capture
        capture = null
        try {
            c?.cancel()
        } catch (_: Throwable) {
        }
        val p = player
        player = null
        try {
            p?.release()
        } catch (_: Throwable) {
        }
        playbackJob = null
        finishing = false
        practiceUi = practiceUi.copy(
            phase = PracticePhase.Idle,
            elapsedBeats = 0f,
            progress = 0f,
            micListening = false,
            message = message,
            tokenGrades = emptyList(),
            uncreditedBySeek = false,
        )
    }

    fun finishPracticeEarly() {
        if (finishing) return
        val item = activeItem ?: return
        if (practiceUi.mode != PracticeMode.Practice) {
            // Finishing a preview does not create practice history. Stop its audio first, then
            // show an honest empty summary instead of leaving music playing behind Result.
            abandonActiveAttempt()
            scope.launch { showEmptyPracticeSummary(item) }
            return
        }
        val p = player
        if (p == null) {
            scope.launch { showEmptyPracticeSummary(item) }
            return
        }
        val job = playbackJob
        playbackJob = null
        job?.cancel()
        scope.launch { finalizeAttempt(natural = false) }
    }

    private suspend fun finalizeAttempt(natural: Boolean) {
        if (finishing) return
        finishing = true
        clearLiveAssessment()
        val item = activeItem
        val mode = practiceUi.mode
        val bpm = practiceUi.bpm
        val p = player
        player = null
        val c = capture
        capture = null
        val rawFrames = p?.positionFrames() ?: 0
        val pausedNow = p?.isPaused == true
        if (pausedNow) {
            val pausedMs = (System.nanoTime() - activePauseWallNanos) / 1_000_000.0
            if (pausedMs >= 0) pauseLog.add(PauseInterval(activePausePositionMs, pausedMs))
        }
        val recorded = try {
            c?.stop()
        } catch (_: Throwable) {
            null
        }
        try {
            p?.release()
        } catch (_: Throwable) {
        }
        playbackJob = null
        if (item == null) {
            finishing = false
            practiceUi = PracticeUiState()
            return
        }
        if (mode == PracticeMode.Listen) {
            finishing = false
            practiceUi = practiceUi.copy(
                phase = PracticePhase.Idle,
                elapsedBeats = 0f,
                progress = 0f,
                micListening = false,
                completedPreview = natural,
                message = null,
                tokenGrades = emptyList(),
            )
            return
        }

        val sr = GuitarSynthesizer.SampleRate
        val origin = assessmentStartBeat
        val expected = item.exercise.expectedPlucks().drop(assessmentFirstEventIndex)
            .map { it.copy(beat = (it.beat - origin).coerceAtLeast(0f)) }
        val expectedStrums = item.exercise.expectedStrums().drop(assessmentFirstEventIndex)
            .map { it.copy(beat = (it.beat - origin).coerceAtLeast(0f)) }
        val invalidatedBySeek = seekInvalidatedAttempt
        // Every Practice attempt is microphone-assessed now: picking notes and strummed
        // accompaniment use separate evaluators. Scrubbed attempts are never scored.
        val scoredPick = item.kind == PracticeKind.Picking && recorded != null
        val scoredStrum = item.kind == PracticeKind.Guided && recorded != null
        val scored = scoredPick || scoredStrum
        val outcomes: List<ScoredEvent> = if (scoredPick) {
            val offsetMs = (playbackStartWallNanos - recorded!!.startNanos) / 1_000_000.0
            val capturedWallMs = recorded.samples.size * 1000.0 / recorded.sampleRate
            val pauses = pauseLog.toList()
            val gate = settings.signalGateDb
            val alignmentMs = offsetMs + settings.latencyCompensationMs
            withContext(Dispatchers.Default) {
                PluckEvaluator.evaluate(recorded.samples, recorded.sampleRate, expected, bpm, assessmentCountIn, alignmentMs, pauses, gate, capturedWallMs)
            }
        } else emptyList()
        val strumOutcomes: List<ScoredStrum> = if (scoredStrum) {
            val offsetMs = (playbackStartWallNanos - recorded!!.startNanos) / 1_000_000.0
            val pauses = pauseLog.toList()
            val gate = settings.signalGateDb
            val alignmentMs = offsetMs + settings.latencyCompensationMs
            withContext(Dispatchers.Default) {
                runCatching {
                    StrumEvaluator.evaluate(recorded.samples, recorded.sampleRate, expectedStrums, bpm, assessmentCountIn, alignmentMs, pauses, gate)
                }.getOrElse { emptyList() }
            }
        } else emptyList()
        val stats = if (scoredStrum) StrumEvaluator.summarize(strumOutcomes, bpm) else PluckEvaluator.summarize(outcomes, bpm)
        val beatMs = 60000.0 / bpm
        val scheduledMs = (StudioContent.CountInBeats + item.exercise.totalBeats) * beatMs
        val activeRawMs = rawFrames * 1000.0 / sr
        val durationMs = when {
            invalidatedBySeek -> playedActiveMs.roundToLong().coerceAtLeast(0L)
            natural -> scheduledMs.roundToInt().toLong()
            else -> minOf(activeRawMs, scheduledMs).roundToInt().toLong().coerceAtLeast(0)
        }
        val correctEvents = outcomes.filter { it.outcome == EventOutcome.Correct }
        val timingValues = if (scoredStrum) {
            strumOutcomes.filter { it.outcome == EventOutcome.Correct }.mapNotNull { it.timingErrorMs }
        } else correctEvents.mapNotNull { it.timingErrorMs }
        val timingSum = timingValues.sum()
        val timingSumSq = timingValues.sumOf { it * it }
        // Both evaluated kinds need natural finish, confident coverage of at least half of the
        // events, and at least half correct. No evidence means useful practice time, not credit.
        val expectedCount = if (item.kind == PracticeKind.Picking) expected.size else expectedStrums.size
        val microphoneCredited = natural && scored && expectedCount > 0 &&
            stats.coveragePercent >= 50 && stats.correct * 2 >= expectedCount
        val creditedCompletion = natural && !invalidatedBySeek && microphoneCredited
        val record = SessionRecord(
            itemId = item.id,
            itemType = if (item.isSong) "song" else "lesson",
            itemTitle = item.shortTitle,
            startedAt = attemptStartedAtEpochMs,
            durationMs = durationMs,
            bpm = bpm,
            completed = creditedCompletion,
            totalExpected = if (scored) expectedCount else 0,
            correct = if (scored) stats.correct else 0,
            wrongPitch = if (scored) stats.wrongPitch else 0,
            unclear = if (scored) stats.unclear else 0,
            timedCorrect = if (scored) stats.timedCorrect else 0,
            timingSumMs = if (scored) timingSum else 0.0,
            timingSumSqMs = if (scored) timingSumSq else 0.0,
            timingCount = if (scored) timingValues.size else 0,
        )
        val saved = withContext(Dispatchers.IO) { store.insertSession(record) }
        records = listOf(saved) + records
        val summary = buildSummary(saved, item, finishedNaturally = natural, outcomes = outcomes, stats = stats, persisted = true, uncreditedBySeek = invalidatedBySeek)
        result = summary
        finishing = false
        pauseLog.clear()
        renderedPcm = null
        seekInvalidatedAttempt = false
        pendingSeekResumeBeat = null
        assessmentStartBeat = 0f
        assessmentCountIn = StudioContent.CountInBeats
        assessmentFirstEventIndex = 0
        practiceUi = PracticeUiState(mode = PracticeMode.Listen, bpm = item.defaultBpm, metroOn = true)
        screen = AppScreen.Result
        settingsOpen = false
        openSkillId = null
    }

    private suspend fun showEmptyPracticeSummary(item: PracticeItem) {
        val record = SessionRecord(
            itemId = item.id,
            itemType = if (item.isSong) "song" else "lesson",
            itemTitle = item.shortTitle,
            startedAt = System.currentTimeMillis(),
            durationMs = 0,
            bpm = practiceUi.bpm,
            completed = false,
        )
        val summary = buildSummary(record, item, finishedNaturally = false, outcomes = emptyList(), stats = PluckEvaluator.summarize(emptyList(), record.bpm), persisted = false)
        result = summary.copy(
            eyebrow = "ЗАНЯТИЕ НЕ НАЧАТО",
            heading = "Пока нечего оценивать.",
            description = "Вы ещё не запускали игру. Прослушайте композицию или нажмите Play в режиме «Играть самому».",
            advice = "Начните с прослушивания эталона, затем перейдите к самостоятельной игре в удобном темпе.",
        )
        screen = AppScreen.Result
        settingsOpen = false
        openSkillId = null
    }

    private fun buildSummary(
        record: SessionRecord,
        item: PracticeItem,
        finishedNaturally: Boolean,
        outcomes: List<ScoredEvent>,
        stats: ScoreStats,
        persisted: Boolean,
        uncreditedBySeek: Boolean = false,
    ): SessionSummary {
        val week = weeklyStats()
        val picking = item.kind == PracticeKind.Picking
        val strumming = item.kind == PracticeKind.Guided && stats.totalExpected > 0
        val credited = record.completed
        val topLabel = if (item.isSong) "ИТОГ ПЕСНИ" else "ИТОГ ЗАНЯТИЯ"
        val eyebrow = when {
            uncreditedBySeek -> "ПОПЫТКА НЕ ЗАСЧИТАНА"
            item.isSong && credited -> "ПЕСНЯ ПРОЙДЕНА ЦЕЛИКОМ"
            item.isSong && finishedNaturally -> "ПОПЫТКА НЕ ЗАСЧИТАНА"
            item.isSong -> "ПОПЫТКА ПЕСНИ"
            credited -> "ЗАНЯТИЕ ${item.lessonNumber ?: ""} ИЗ ${StudioContent.lessons.size} ПРОЙДЕНО"
            finishedNaturally && picking -> "ПОПЫТКА НЕ ЗАСЧИТАНА"
            else -> "ПОПЫТКА СОХРАНЕНА"
        }
        val heading = when {
            uncreditedBySeek -> "Перемотка: без зачёта."
            !finishedNaturally -> "Попытка сохранена."
            !credited -> "Пока не засчитано."
            item.isSong -> "Песня прозвучала целиком."
            item.kind == PracticeKind.Picking && stats.coveragePercent >= 70 -> "Перебор получился уверенным."
            else -> "Занятие пройдено."
        }
        val recognized = stats.correct + stats.wrongPitch
        val description = when {
            uncreditedBySeek -> "Во время тренировки была перемотка. Звук продолжился с выбранного места, но такая попытка не засчитывается: завершение, проценты и навыки не начисляются. Реально сыгранное время сохранено в практике."
            strumming && stats.coveragePercent < 50 -> "Микрофон уверенно распознал только $recognized из ${stats.totalExpected} ударов: верных ${stats.correct}, не тех аккордов ${stats.wrongPitch}. Для зачёта нужно сыграть больше ударов в нужный момент."
            strumming -> "Микрофон уверенно распознал $recognized из ${stats.totalExpected} ударов: верных ${stats.correct}, не тех аккордов ${stats.wrongPitch}, неуверенных ${stats.unclear}. Направление штриха не оценивалось — только звучание аккорда и момент удара."
            picking && stats.totalExpected > 0 && stats.coveragePercent < 50 -> {
                "Микрофон уверенно распознал только $recognized из ${stats.totalExpected} щипков: верных ${stats.correct}, не тех нот ${stats.wrongPitch}. Такой попытке ещё нельзя доверять для процентов навыка — проверьте расстояние до гитары и калибровку."
            }
            picking && stats.totalExpected > 0 -> {
                "Микрофон уверенно распознал $recognized из ${stats.totalExpected} щипков: верных ${stats.correct}, не тех нот ${stats.wrongPitch}, неуверенных ${stats.unclear}. Ниже — измеримые показатели именно этой попытки."
            }
            picking -> "Эта попытка не дала аудиоданных для оценки щипков. Проверьте разрешение и калибровку микрофона."
            else -> "Звучал сгенерированный аккомпанемент. Микрофон не оценивал звук: для боя и аккордов учитываются только время и завершение упражнения."
        }
        val advice = when {
            uncreditedBySeek -> "Чтобы получить зачёт, нажмите «Повторить» и пройдите упражнение от начала до конца без перемотки."
            strumming && stats.coveragePercent < 50 -> "Микрофону было слышно мало ударов. Сядьте ближе, приглушите фон и сыграйте аккорды чуть увереннее. В самооценке ориентируйтесь на ритм и диаграмму."
            strumming && (stats.rhythmPercent ?: 0) < 75 -> "Удары уже распознаются, но часть приходит мимо доли. Начните с прослушивания эталона и медленного темпа."
            strumming -> "Аккорды и удары слышны. Повторите занятие целиком без перемотки, чтобы закрепить результат."
            !picking -> "Прослушайте эталон ещё раз, затем повторите под аккомпанемент в медленном темпе. Когда движения станут увереннее, прибавьте несколько BPM."
            stats.totalExpected == 0 -> "Разрешите приложению доступ к микрофону и сыграйте упражнение целиком. Перед этим проверьте калибровку в настройках."
            stats.coveragePercent < 50 -> "Микрофону было слышно мало щипков. Сядьте ближе к телефону, приглушите лишний шум и измерьте фон в калибровке. Не снижайте темп из-за этой попытки."
            stats.accuracyPercent < 55 -> "Много не тех нот. Уменьшите темп и перед каждым щипком проверяйте, на какой струне и ладу стоят пальцы."
            (stats.rhythmPercent ?: 0) < 75 && stats.timingSampleCount > 0 -> "Ноты уже узнаются, но часть щипков приходит мимо доли. Считайте вслух и играйте медленнее, не меняя порядок пальцев."
            (stats.evennessPercent ?: 100) < 75 && stats.timingSampleCount >= 2 -> "Нужные ноты звучат, но интервалы между щипками плавают. Играйте p–i–m–a одинаковой силой и не ускоряйтесь к смене аккорда."
            stats.accuracyPercent < 80 -> "Верные щипки уже преобладают. Повторите упражнение в том же темпе и следите за струной, где чаще возникает ошибка."
            else -> "Хорошая попытка: ноты и пульс устойчивы. Закрепите результат ещё раз, затем увеличьте темп на ${item.bpmStep} BPM."
        }
        return SessionSummary(
            record = record,
            itemId = item.id,
            isSong = item.isSong,
            lessonNumber = item.lessonNumber,
            kind = item.kind,
            outcomes = outcomes,
            stats = stats,
            topLabel = topLabel,
            eyebrow = eyebrow,
            heading = heading,
            description = description,
            advice = advice,
            streakDays = week.streakDays,
            persisted = persisted,
            uncreditedBySeek = uncreditedBySeek,
        )
    }

    private fun abandonActiveAttempt() {
        if (finishing) return
        clearLiveAssessment()
        seekInvalidatedAttempt = false
        pendingSeekResumeBeat = null
        assessmentStartBeat = 0f
        assessmentCountIn = StudioContent.CountInBeats
        assessmentFirstEventIndex = 0
        renderedPcm = null
        playedActiveMs = 0.0
        lastPlaybackClockNanos = 0L
        val job = playbackJob
        playbackJob = null
        job?.cancel()
        val c = capture
        capture = null
        try {
            c?.cancel()
        } catch (_: Throwable) {
        }
        val p = player
        player = null
        try {
            p?.release()
        } catch (_: Throwable) {
        }
        pauseLog.clear()
        practiceUi = practiceUi.copy(
            phase = PracticePhase.Idle,
            elapsedBeats = 0f,
            progress = 0f,
            micListening = false,
            completedPreview = false,
            tokenGrades = emptyList(),
            uncreditedBySeek = false,
        )
    }

    // ---------- Tuner ----------

    fun startTuner(calibrate: Boolean) {
        stopTuner()
        val token = ++tunerToken
        tunerCalibrationStartNanos = 0L
        tunerPowerSum = 0.0
        tunerPowerCount = 0
        autoTunerTracker.reset()
        tunerUi = TunerUiState(
            active = true,
            calibrating = calibrate,
            calibrationResultDb = settings.noiseFloorDb,
        )
        val engine = TunerEngine(GuitarSynthesizer.SampleRate) { estimate ->
            scope.launch {
                if (token == tunerToken) handleTunerEstimate(estimate)
            }
        }
        tunerEngine = engine
        if (!engine.start()) {
            tunerUi = TunerUiState(active = false, error = engine.lastError ?: "Не удалось открыть микрофон")
        }
    }

    fun stopTuner() {
        tunerToken++
        try {
            tunerEngine?.stop()
        } catch (_: Throwable) {
        }
        tunerEngine = null
        tunerUi = TunerUiState()
        autoTunerTracker.reset()
    }

    private fun handleTunerEstimate(estimate: PitchEstimate) {
        if (!tunerUi.active) return
        if (tunerUi.calibrating) {
            val now = System.nanoTime()
            if (tunerCalibrationStartNanos == 0L) tunerCalibrationStartNanos = now
            val elapsed = (now - tunerCalibrationStartNanos) / 1_000_000.0
            if (estimate.rmsDb > -110.0) {
                tunerPowerSum += PluckEvaluator.powerFromDb(estimate.rmsDb.coerceIn(-100.0, 0.0))
                tunerPowerCount++
            }
            val progress = (elapsed / 2500.0).coerceIn(0.0, 1.0).toFloat()
            if (elapsed >= 2500.0 && tunerPowerCount > 0) {
                val meanPower = tunerPowerSum / tunerPowerCount
                val noiseDb = 10.0 * kotlin.math.log10(meanPower.coerceAtLeast(1e-12))
                val newSettings = settings.copy(noiseFloorDb = noiseDb)
                updateSettings(newSettings)
                tunerUi = tunerUi.copy(
                    calibrating = false,
                    calibrationProgress = 1f,
                    calibrationResultDb = noiseDb,
                    calibratedNow = true,
                    active = true,
                )
            } else {
                tunerUi = tunerUi.copy(calibrationProgress = progress, levelDb = estimate.rmsDb)
            }
            return
        }
        val gate = settings.signalGateDb
        tunerUi = when (val reading = autoTunerTracker.onEstimate(estimate, gate)) {
            AutoTunerReading.Searching -> tunerUi.copy(
                frequencyHz = null,
                targetCents = null,
                detectedStringIndex = null,
                confidence = 0f,
                levelDb = estimate.rmsDb,
                signalPresent = false,
                outsideOpenStrings = false,
                error = null,
            )
            is AutoTunerReading.Tracking -> tunerUi.copy(
                frequencyHz = reading.frequencyHz,
                targetCents = reading.cents,
                detectedStringIndex = StudioContent.tuning.indexOf(reading.target).takeIf { it >= 0 },
                confidence = reading.confidence,
                levelDb = estimate.rmsDb,
                signalPresent = true,
                outsideOpenStrings = false,
                error = null,
            )
            is AutoTunerReading.Outside -> tunerUi.copy(
                frequencyHz = reading.frequencyHz,
                targetCents = null,
                detectedStringIndex = null,
                confidence = estimate.confidence,
                levelDb = estimate.rmsDb,
                signalPresent = true,
                outsideOpenStrings = true,
                error = null,
            )
        }
    }

    // ---------- First-launch interactive guide ----------

    /**
     * Starts the real input meter for chapter 01. The caller must already hold RECORD_AUDIO and
     * must call [stopGuideMic] as soon as the chapter leaves the foreground. PCM never leaves
     * this engine, is not written anywhere and is released with its AudioRecord.
     */
    fun startGuideMic() {
        if (guideMicEngine != null) return
        val token = ++guideMicToken
        guideMicLoudFrames = 0
        guideMicUi = guideMicUi.copy(listening = false, level = 0f, levelDb = -120.0, error = null)
        val engine = GuideMicInputEngine(GuitarSynthesizer.SampleRate) { measuredDb ->
            scope.launch {
                if (token == guideMicToken) handleGuideMicEstimate(measuredDb)
            }
        }
        guideMicEngine = engine
        if (!engine.start()) {
            guideMicEngine = null
            guideMicUi = guideMicUi.copy(
                listening = false,
                level = 0f,
                levelDb = -120.0,
                error = engine.lastError ?: "Не удалось включить микрофон",
            )
        } else {
            guideMicUi = guideMicUi.copy(listening = true, error = null)
        }
    }

    /** Stops capture immediately. [GuideMicUi.heard] stays sticky so Back/rotation keeps progress. */
    fun stopGuideMic() {
        guideMicToken++
        guideMicLoudFrames = 0
        val engine = guideMicEngine
        guideMicEngine = null
        try {
            engine?.stop()
        } catch (_: Throwable) {
        }
        if (guideMicUi.listening || guideMicUi.level > 0f || guideMicUi.error != null) {
            guideMicUi = guideMicUi.copy(listening = false, level = 0f, levelDb = -120.0, error = null)
        }
    }

    private fun handleGuideMicEstimate(db: Double) {
        if (guideMicEngine == null) return
        // Fast attack and a gentler release keep speech and guitar transients visible without a
        // jittery meter. This value is still derived only from the measured input energy.
        val previous = guideMicUi.levelDb
        val smoothedDb = if (db > previous) db else previous + (db - previous) * 0.35
        val clampedDb = smoothedDb.coerceIn(-120.0, 0.0)
        val level = GuideMicMeter.normalized(clampedDb)
        // Detection uses the instantaneous measurement, never the cosmetic smoothing.
        val loud = db >= GuideMicMeter.DetectDb
        guideMicLoudFrames = if (loud) (guideMicLoudFrames + 1).coerceAtMost(10) else 0
        val heard = guideMicUi.heard || guideMicLoudFrames >= GuideMicMeter.RequiredFrames
        guideMicUi = guideMicUi.copy(
            listening = true,
            level = level,
            levelDb = clampedDb,
            heard = heard,
            error = null,
        )
    }

    /** End the guide (finished or skipped) and remember that it should not open by itself again. */
    fun completeGuide() {
        stopGuideMic()
        guideMicUi = GuideMicUi()
        stopGuideAudio()
        guidePracticeUi = GuidePracticeUi()
        store.markGuideCompleted()
        guideOpen = false
        guideReplay = false
        screen = AppScreen.Home
    }

    /** Re-open the guide from settings without changing progress, profile or audio preferences. */
    fun openGuide() {
        if (guideOpen) return
        abandonActiveAttempt()
        stopTuner()
        settingsOpen = false
        openSkillId = null
        screen = AppScreen.Home
        guideReplay = true
        guidePracticeUi = GuidePracticeUi()
        guideMicUi = GuideMicUi()
        guideOpen = true
    }

    /** Clears transport state when moving between guide chapters. */
    fun guideResetSandbox() {
        stopGuideAudio()
        guidePracticeUi = GuidePracticeUi()
    }

    fun guideSetMode(mode: PracticeMode) {
        val previous = guidePracticeUi
        if (previous.mode == mode) return
        stopGuideAudio()
        // Like the real lesson, switching mode stops the transport but keeps the chosen tempo
        // and metronome switch. Only the play position and any count-in start over.
        guidePracticeUi = GuidePracticeUi(
            mode = mode,
            bpm = previous.bpm,
            metroOn = previous.metroOn,
        )
    }

    fun guideChangeTempo(delta: Int) {
        val previous = guidePracticeUi
        stopGuideAudio()
        guidePracticeUi = GuidePracticeUi(
            mode = previous.mode,
            bpm = GuideMusic.tempoAfter(previous.bpm, delta),
            metroOn = previous.metroOn,
        )
    }

    fun guideToggleMetronome() {
        val previous = guidePracticeUi
        stopGuideAudio()
        guidePracticeUi = GuidePracticeUi(
            mode = previous.mode,
            bpm = previous.bpm,
            metroOn = !previous.metroOn,
        )
    }

    fun guideTogglePlayback() {
        val state = guidePracticeUi
        if (state.phase == PracticePhase.Preparing) return
        val p = guidePlayer
        if (p != null) {
            if (p.isPaused) {
                p.resume()
                val beats = GuideMusic.beatsAt(p.positionFrames(), state.bpm, state.mode)
                    .coerceIn(-GuideMusic.countIn(state.mode).toFloat(), GuideMusic.totalBeats)
                guidePracticeUi = state.copy(
                    phase = if (beats < 0f) PracticePhase.CountIn else PracticePhase.Running,
                    elapsedBeats = beats,
                    message = null,
                )
            } else {
                p.pause()
                val beats = GuideMusic.beatsAt(p.positionFrames(), state.bpm, state.mode)
                    .coerceIn(-GuideMusic.countIn(state.mode).toFloat(), GuideMusic.totalBeats)
                guidePracticeUi = state.copy(
                    phase = PracticePhase.Paused,
                    elapsedBeats = beats,
                    message = null,
                )
            }
            return
        }
        if (state.phase != PracticePhase.Idle) return
        startGuidePlayback(state)
    }

    private fun startGuidePlayback(snapshot: GuidePracticeUi) {
        if (guideRender?.isActive == true) return
        val generation = ++guideGeneration
        val mode = snapshot.mode
        val bpm = snapshot.bpm
        val countIn = GuideMusic.countIn(mode)
        val total = GuideMusic.totalBeats
        val startBeat = snapshot.elapsedBeats.coerceIn(0f, total)
        guidePracticeUi = snapshot.copy(
            phase = PracticePhase.Preparing,
            elapsedBeats = startBeat,
            message = null,
        )
        guideRender = scope.launch {
            try {
                val pcm = withContext(Dispatchers.Default) {
                    GuitarSynthesizer.render(
                        exercise = GuideMusic.item.exercise,
                        bpm = bpm,
                        // In «Играть самому» the app does not demonstrate the solo: the learner plays.
                        // The guide cannot assess a microphone, so its sandbox plays only the click track.
                        includeGuitar = mode == PracticeMode.Listen,
                        includeMetronome = snapshot.metroOn,
                        countInBeats = countIn,
                        sampleRate = GuitarSynthesizer.SampleRate,
                    )
                }
                guideRender = null
                if (generation != guideGeneration || !guideOpen) return@launch
                val initialFrame = if (startBeat > GuideStartEpsilon) {
                    GuideMusic.frameForBeat(startBeat, bpm, mode)
                } else {
                    0
                }
                val audio = TrackingPlayer(getApplication(), pcm, GuitarSynthesizer.SampleRate, initialFrame)
                if (!audio.start()) {
                    audio.release()
                    guidePracticeUi = guidePracticeUi.copy(
                        phase = PracticePhase.Idle,
                        message = audio.lastError ?: "Не удалось запустить звук",
                    )
                    return@launch
                }
                guidePcm = pcm
                guidePlayer = audio
                val initialBeats = GuideMusic.beatsAt(audio.positionFrames(), bpm, mode)
                    .coerceIn(-countIn.toFloat(), total)
                guidePracticeUi = guidePracticeUi.copy(
                    phase = if (initialBeats < 0f) PracticePhase.CountIn else PracticePhase.Running,
                    elapsedBeats = initialBeats,
                    message = null,
                )
                startGuideClock(audio)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (generation == guideGeneration) {
                    guideRender = null
                    guidePracticeUi = guidePracticeUi.copy(
                        phase = PracticePhase.Idle,
                        message = "Не удалось подготовить звук. Попробуйте ещё раз.",
                    )
                }
            }
        }
    }

    private fun startGuideClock(audio: TrackingPlayer) {
        guideClock?.cancel()
        guideClock = scope.launch {
            while (isActive) {
                delay(16)
                if (guidePlayer !== audio) break
                val state = guidePracticeUi
                val position = audio.positionFrames()
                val beats = GuideMusic.beatsAt(position, state.bpm, state.mode)
                    .coerceIn(-GuideMusic.countIn(state.mode).toFloat(), GuideMusic.totalBeats)
                if (position >= audio.totalFrames && !audio.isPaused) {
                    guidePlayer = null
                    guideClock = null
                    guideScrubbing = false
                    guidePcm = null
                    try {
                        audio.release()
                    } catch (_: Throwable) {
                    }
                    guidePracticeUi = guidePracticeUi.copy(
                        phase = PracticePhase.Idle,
                        elapsedBeats = 0f,
                        message = null,
                    )
                    break
                }
                guidePracticeUi = guidePracticeUi.copy(
                    phase = when {
                        audio.isPaused -> PracticePhase.Paused
                        beats < 0f -> PracticePhase.CountIn
                        else -> PracticePhase.Running
                    },
                    elapsedBeats = beats,
                )
            }
        }
    }

    /** Releases guide sound and returns the page to Idle. Used on page changes and backgrounding. */
    private fun stopGuideAudio() {
        guideGeneration++
        guideRender?.cancel()
        guideRender = null
        guideClock?.cancel()
        guideClock = null
        val p = guidePlayer
        guidePlayer = null
        try {
            p?.pause()
            p?.release()
        } catch (_: Throwable) {
        }
        guidePcm = null
        guideScrubbing = false
    }

    /** UI-only preview while a finger drags the paused/idle ribbon. */
    fun guidePreviewSeek(beat: Float) {
        val state = guidePracticeUi
        if (state.phase != PracticePhase.Idle && state.phase != PracticePhase.Paused) return
        val target = beat.coerceIn(0f, GuideMusic.totalBeats)
        if (!guideScrubbing) {
            guideScrubbing = true
            guideScrubBase = state.elapsedBeats.coerceIn(0f, GuideMusic.totalBeats)
        }
        guidePracticeUi = state.copy(elapsedBeats = target, message = null)
    }

    /** A second finger turned a pending drag into a pinch: restore the last valid position. */
    fun guideCancelPreviewSeek(beat: Float) {
        guideScrubbing = false
        guidePracticeUi = guidePracticeUi.copy(elapsedBeats = beat.coerceIn(0f, GuideMusic.totalBeats))
    }

    /**
     * Prepares the paused transport at the scrubbed position. Returns true when the ribbon
     * actually moved. In «Играть самому» the real app keeps the chosen start but marks the
     * attempt as uncredited; the guide mirrors that pause-at-position behaviour.
     */
    fun guideCommitSeek(): Boolean {
        if (!guideScrubbing) return false
        guideScrubbing = false
        val state = guidePracticeUi
        val target = state.elapsedBeats.coerceIn(0f, GuideMusic.totalBeats)
        val moved = abs(target - guideScrubBase) >= GuideSeekEpsilon
        if (state.phase == PracticePhase.Idle) {
            guidePracticeUi = state.copy(elapsedBeats = target)
            return moved
        }
        if (state.phase != PracticePhase.Paused) return false
        val old = guidePlayer ?: return moved
        val pcm = guidePcm ?: return moved
        val targetFrame = GuideMusic.frameForBeat(target, state.bpm, state.mode).coerceIn(0, pcm.size)
        val currentFrame = old.positionFrames()
        if (abs(targetFrame - currentFrame) <= GuitarSynthesizer.SampleRate / 250) {
            val actual = GuideMusic.beatsAt(currentFrame, state.bpm, state.mode)
                .coerceIn(0f, GuideMusic.totalBeats)
            guidePracticeUi = state.copy(elapsedBeats = actual)
            return false
        }
        val replacement = TrackingPlayer(getApplication(), pcm, GuitarSynthesizer.SampleRate, targetFrame)
        if (!replacement.start(pausedAtStart = true)) {
            val error = replacement.lastError
            replacement.release()
            guidePracticeUi = state.copy(message = error ?: "Не удалось перемотать")
            return false
        }
        guideClock?.cancel()
        guideClock = null
        guidePlayer = null
        try {
            old.release()
        } catch (_: Throwable) {
        }
        guidePlayer = replacement
        guidePracticeUi = state.copy(
            phase = PracticePhase.Paused,
            elapsedBeats = target,
            message = null,
        )
        startGuideClock(replacement)
        return moved
    }

    // ---------- Lifecycle ----------

    /** Called when the UI goes to the background. The microphone is never kept in background. */
    fun onAppBackgrounded() {
        stopGuideMic()
        stopGuideAudio()
        if (guideOpen) guidePracticeUi = GuidePracticeUi()
        stopTuner()
        if (finishing) return
        if (capture != null) {
            val message = "Занятие остановлено: приложение было свёрнуто, микрофон выключен."
            abandonActiveAttempt()
            practiceUi = practiceUi.copy(message = message)
        } else if (player == null && playbackJob != null) {
            // Still preparing the audio buffer: cancel so nothing starts in the background.
            abandonActiveAttempt()
        } else if (player != null && player?.isPaused == false) {
            togglePlayback()
        }
    }

    override fun onCleared() {
        tunerToken++
        try {
            tunerEngine?.stop()
        } catch (_: Throwable) {
        }
        val job = playbackJob
        playbackJob = null
        job?.cancel()
        try {
            capture?.cancel()
        } catch (_: Throwable) {
        }
        capture = null
        try {
            player?.release()
        } catch (_: Throwable) {
        }
        player = null
        stopGuideMic()
        stopGuideAudio()
        scope.cancel()
    }

    companion object {
        /** Sub-millisecond wobble from drag rounding is still the from-zero transport. */
        private const val StartSelectionEpsilonBeats = 0.02f
        private const val GuideStartEpsilon = 0.02f
        private const val GuideSeekEpsilon = 0.2f

        fun formatMs(ms: Double): String = "${ms.roundToInt()} мс"
        fun formatSignedMs(ms: Double): String {
            val rounded = ms.roundToInt()
            return when {
                rounded > 0 -> "+$rounded мс"
                else -> "$rounded мс"
            }
        }
    }
}

fun formatPracticeDuration(durationMs: Long): String {
    val seconds = (durationMs.coerceAtLeast(0) / 1000L)
    return when {
        seconds < 1 -> "меньше секунды"
        seconds < 60 -> "$seconds сек"
        else -> {
            val minutes = seconds / 60
            val rest = seconds % 60
            if (rest == 0L) "$minutes мин" else "$minutes мин $rest сек"
        }
    }
}

fun formatWeeklyAmount(durationMs: Long): String {
    val seconds = durationMs.coerceAtLeast(0) / 1000L
    return when {
        seconds < 60 -> "$seconds сек"
        seconds % 60 == 0L -> "${seconds / 60} мин"
        else -> "${seconds / 60} мин ${seconds % 60} сек"
    }
}
